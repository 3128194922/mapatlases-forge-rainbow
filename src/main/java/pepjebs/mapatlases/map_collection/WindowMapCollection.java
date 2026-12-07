package pepjebs.mapatlases.map_collection;

import net.minecraft.core.registries.Registries;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import pepjebs.mapatlases.item.MapAtlasItem;
import pepjebs.mapatlases.mixin.ClientLevelMapDataAccessor;
import pepjebs.mapatlases.networking.C2SRequestMapsPacket;
import pepjebs.mapatlases.networking.MapAtlasesNetworking;
import pepjebs.mapatlases.utils.MapType;
import pepjebs.mapatlases.utils.Slice;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Client-side view of an atlas window. The full atlas lives in the server index;
 * this collection only contains metadata for the current viewport plus whatever
 * map data packets have arrived.
 *
 * <p>Map data that has once been received is kept for the whole session. Dropping
 * it when the player leaves the viewport made the minimap blink while crossing map
 * borders and forced the server to resend full 128x128 arrays (including markers)
 * before the old area could be shown again. A session-sized atlas is only a few
 * megabytes of colours, so keeping it is both cheaper and far less error prone.</p>
 */
public final class WindowMapCollection extends MapCollection {

    private static final Map<UUID, Set<Integer>> ACTIVE_WINDOWS = new HashMap<>();
    private static final Map<ClientLevel, Set<Integer>> COMPLETE_MAP_DATA = new WeakHashMap<>();
    private static final Map<ClientLevel, Set<Integer>> PROTECTED_MAP_DATA = new WeakHashMap<>();
    private static final int FULL_SYNC_BATCH = 64;
    private static final long FULL_SYNC_INTERVAL = 10;

    private final int totalCount;
    private final byte atlasScale;
    private final Map<ResourceKey<Level>, Map<MapType, TreeSet<Integer>>> metaSlices = new HashMap<>();
    private final Set<ResourceKey<Level>> metaDimensions = new HashSet<>();
    private final String indexKey;
    private final Slice windowSlice;
    private final Set<Integer> missingFullSync = new HashSet<>();
    private long lastFullSyncRequest = -1000L;

    public WindowMapCollection(ItemStack stack, Level level) {
        CompoundTag meta = stack.getTagElement(MapAtlasItem.WINDOW_META_NBT);
        this.totalCount = meta == null ? 0 : meta.getInt("count");
        this.atlasScale = meta == null ? 0 : meta.getByte("scale");
        if (meta != null) {
            ListTag slices = meta.getList("slices", Tag.TAG_COMPOUND);
            for (int i = 0; i < slices.size(); i++) {
                CompoundTag slice = slices.getCompound(i);
                ResourceLocation dim = new ResourceLocation(slice.getString("dim"));
                ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, dim);
                int typeOrdinal = slice.getInt("type");
                MapType type = MapType.values()[Math.floorMod(typeOrdinal, MapType.values().length)];
                int height = slice.getInt("height");
                metaDimensions.add(dimension);
                metaSlices.computeIfAbsent(dimension, d -> new HashMap<>())
                        .computeIfAbsent(type, t -> new TreeSet<>())
                        .add(height == Integer.MAX_VALUE ? Integer.MAX_VALUE : height);
            }
        }

        Slice slice = readSlice(stack, level);
        this.windowSlice = slice;
        this.indexKey = MapAtlasItem.getIndexKey(stack);
        Integer height = slice == null ? null : slice.height();
        int[] windowIds = MapAtlasItem.getWindowIds(stack);
        for (int id : windowIds) {
            add(id, level, height);
            if (level instanceof ClientLevel clientLevel) {
                if (!isComplete(clientLevel, id) || hasNoColors(clientLevel, id)) {
                    missingFullSync.add(id);
                }
            }
        }
        UUID atlasId = MapAtlasItem.getAtlasId(stack);
        if (atlasId != null) {
            rememberWindow(level, atlasId, windowIds);
        }
    }

    @Nullable
    private static Slice readSlice(ItemStack stack, Level level) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(MapAtlasItem.WINDOW_SLICE_NBT)) {
            return null;
        }
        ResourceLocation dim = new ResourceLocation(tag.getString(MapAtlasItem.WINDOW_DIMENSION_NBT));
        ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, dim);
        return Slice.parse(tag.getCompound(MapAtlasItem.WINDOW_SLICE_NBT), dimension);
    }

    private static void rememberWindow(Level level, UUID atlasId, int[] windowIds) {
        Set<Integer> next = new HashSet<>();
        for (int id : windowIds) {
            next.add(id);
        }
        ACTIVE_WINDOWS.put(atlasId, next);
    }

    public static boolean isComplete(ClientLevel level, int mapId) {
        Set<Integer> complete = COMPLETE_MAP_DATA.get(level);
        return complete != null && complete.contains(mapId);
    }

    private static boolean hasNoColors(ClientLevel level, int mapId) {
        var data = ((ClientLevelMapDataAccessor) level).mapatlases$getMapData().get("map_" + mapId);
        if (data == null) {
            return true;
        }
        for (byte color : data.colors) {
            if (color != 0) {
                return false;
            }
        }
        return true;
    }

    public static void markComplete(ClientLevel level, int mapId) {
        COMPLETE_MAP_DATA.computeIfAbsent(level, l -> new HashSet<>()).add(mapId);
    }

    public static void markIncomplete(ClientLevel level, int mapId) {
        Set<Integer> complete = COMPLETE_MAP_DATA.get(level);
        if (complete != null) {
            complete.remove(mapId);
        }
    }

    public static void protect(ClientLevel level, Collection<Integer> ids) {
        PROTECTED_MAP_DATA.computeIfAbsent(level, l -> new HashSet<>()).addAll(ids);
    }

    public static void unprotect(ClientLevel level, Collection<Integer> ids) {
        Set<Integer> protectedIds = PROTECTED_MAP_DATA.get(level);
        if (protectedIds != null) {
            protectedIds.removeAll(ids);
            if (protectedIds.isEmpty()) {
                PROTECTED_MAP_DATA.remove(level);
            }
        }
    }

    public static boolean isProtected(ClientLevel level, int mapId) {
        Set<Integer> protectedIds = PROTECTED_MAP_DATA.get(level);
        return protectedIds != null && protectedIds.contains(mapId);
    }

    public static boolean isUsedByWindow(int mapId) {
        return ACTIVE_WINDOWS.values().stream().anyMatch(set -> set.contains(mapId));
    }

    public static void releaseUnused(ClientLevel level, Collection<Integer> ids) {
        // Kept as a no-op hook: client map data is now session persistent. Removing
        // entries here was the reason explored terrain and its markers disappeared
        // after walking away, and the blank frames before the resync made the HUD flicker.
    }

    public static void clearSessions() {
        ACTIVE_WINDOWS.clear();
        COMPLETE_MAP_DATA.clear();
        PROTECTED_MAP_DATA.clear();
    }

    @Override
    public void addNotSynced(Level level) {
        super.addNotSynced(level);
        if (level instanceof ClientLevel clientLevel) {
            requestMissingFullSync(clientLevel);
        }
    }

    private void requestMissingFullSync(ClientLevel level) {
        if (missingFullSync.isEmpty() || windowSlice == null || indexKey.isEmpty()) {
            return;
        }
        missingFullSync.removeIf(id -> isComplete(level, id));
        if (missingFullSync.isEmpty()) {
            return;
        }
        long now = level.getGameTime();
        if (now - lastFullSyncRequest < FULL_SYNC_INTERVAL) {
            return;
        }
        lastFullSyncRequest = now;
        List<Integer> batch = new ArrayList<>(Math.min(FULL_SYNC_BATCH, missingFullSync.size()));
        for (int id : missingFullSync) {
            batch.add(id);
            if (batch.size() >= FULL_SYNC_BATCH) {
                break;
            }
        }
        MapAtlasesNetworking.CHANNEL.sendToServer(new C2SRequestMapsPacket(indexKey, windowSlice, batch));
    }

    @Override
    public int getCount() {
        return totalCount;
    }

    @Override
    public boolean isEmpty() {
        return totalCount == 0;
    }

    @Override
    public byte getScale() {
        return atlasScale;
    }

    @Override
    public Collection<ResourceKey<Level>> getAvailableDimensions() {
        return metaDimensions.isEmpty() ? super.getAvailableDimensions() : metaDimensions;
    }

    @Override
    public Collection<MapType> getAvailableTypes(ResourceKey<Level> dimension) {
        Map<MapType, TreeSet<Integer>> types = metaSlices.get(dimension);
        return types == null ? super.getAvailableTypes(dimension) : types.keySet();
    }

    @Override
    public TreeSet<Integer> getHeightTree(ResourceKey<Level> dimension, MapType type) {
        Map<MapType, TreeSet<Integer>> types = metaSlices.get(dimension);
        if (types == null || !types.containsKey(type)) {
            return super.getHeightTree(dimension, type);
        }
        return new TreeSet<>(types.get(type));
    }

    @Override
    public boolean hasOneSlice() {
        for (Map<MapType, TreeSet<Integer>> types : metaSlices.values()) {
            for (TreeSet<Integer> heights : types.values()) {
                if (heights.size() > 1 || !heights.contains(Integer.MAX_VALUE)) {
                    return true;
                }
            }
        }
        return super.hasOneSlice();
    }
}
