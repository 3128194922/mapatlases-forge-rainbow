package pepjebs.mapatlases.map_collection;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.jetbrains.annotations.Nullable;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.config.MapAtlasesConfig;
import pepjebs.mapatlases.item.MapAtlasItem;
import pepjebs.mapatlases.utils.MapAtlasesAccessUtils;
import pepjebs.mapatlases.utils.MapDataHolder;
import pepjebs.mapatlases.utils.MapType;
import pepjebs.mapatlases.utils.Slice;
import pepjebs.mapatlases.utils.TriState;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.TreeSet;
import java.util.function.Predicate;

/**
 * Server-side implementation over {@link AtlasIndexSavedData}. Only metadata is resident;
 * individual {@link MapItemSavedData} objects are loaded when a map is selected or synced.
 */
public final class IndexMapCollection implements IMapCollection {

    private final ItemStack stack;
    private final ServerLevel level;
    private final AtlasIndexSavedData.AtlasIndex index;

    public IndexMapCollection(ItemStack stack, ServerLevel level, java.util.UUID atlasId) {
        this(stack, level, atlasId.toString());
    }

    public IndexMapCollection(ItemStack stack, ServerLevel level, String indexKey) {
        this.stack = stack;
        this.level = level;
        this.index = AtlasIndexSavedData.get(level).getOrCreate(indexKey);
    }

    @Override
    public boolean add(int mapId, Level level) {
        return add(mapId, level, null);
    }

    @Override
    public boolean add(int mapId, Level level, @Nullable Integer height) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return false;
        }
        int max = MapAtlasItem.getMaxMapCount();
        if (max != -1 && !index.contains(mapId) && index.count() >= max) {
            return false;
        }
        MapDataHolder holder = MapDataHolder.findFromId(level, mapId, height);
        if (holder == null) {
            return false;
        }
        if (MapAtlasesConfig.sharedMapData.get()) {
            int canonical = MapRegionRegistry.get(serverLevel).resolve(serverLevel, holder);
            if (canonical != mapId) {
                holder = MapDataHolder.findFromId(level, canonical, height);
                if (holder == null) {
                    return false;
                }
                mapId = canonical;
            }
        }
        if (index.contains(mapId)) {
            return true;
        }
        boolean added = index.add(holder.slice, holder.data.scale, holder.data.centerX,
                holder.data.centerZ, mapId);
        AtlasIndexSavedData.get(this.level).setDirty();
        updateWindowMetaCount();
        return added;
    }

    @Override
    public boolean remove(MapDataHolder obj) {
        boolean removed = index.remove(obj.id);
        if (removed) {
            AtlasIndexSavedData.get(level).setDirty();
        }
        updateWindowMetaCount();
        return removed;
    }

    @Override
    public int getCount() {
        return index.count();
    }

    @Override
    public boolean isEmpty() {
        return index.isEmpty();
    }

    @Override
    public byte getScale() {
        return index.scale();
    }

    @Override
    public int[] getAllIds() {
        return index.ids().stream().mapToInt(Integer::intValue).toArray();
    }

    @Override
    public boolean hasId(int id) {
        return index.contains(id);
    }

    @Nullable
    @Override
    public Slice sliceOf(int mapId) {
        return index.sliceOf(mapId);
    }

    @Override
    public Collection<ResourceKey<Level>> getAvailableDimensions() {
        return index.dimensions();
    }

    @Override
    public Collection<MapType> getAvailableTypes(ResourceKey<Level> dimension) {
        return index.types(dimension);
    }

    @Override
    public TreeSet<Integer> getHeightTree(ResourceKey<Level> dimension, MapType type) {
        return index.heights(dimension, type);
    }

    @Override
    public List<MapDataHolder> selectSection(Slice slice) {
        List<MapDataHolder> result = new ArrayList<>();
        for (AtlasIndexSavedData.Entry entry : index.entries(slice)) {
            MapDataHolder holder = load(entry, slice.height());
            if (holder != null) {
                result.add(holder);
            }
        }
        return result;
    }

    @Override
    public List<MapDataHolder> filterSection(Slice slice, Predicate<MapItemSavedData> predicate) {
        List<MapDataHolder> result = new ArrayList<>();
        for (AtlasIndexSavedData.Entry entry : index.entries(slice)) {
            MapDataHolder holder = load(entry, slice.height());
            if (holder != null && predicate.test(holder.data)) {
                result.add(holder);
            }
        }
        return result;
    }

    @Override
    public List<MapDataHolder> selectCells(Slice slice, Collection<Long> cells) {
        List<MapDataHolder> result = new ArrayList<>();
        for (AtlasIndexSavedData.Entry entry : index.entriesInCells(slice, cells)) {
            MapDataHolder holder = load(entry, slice.height());
            if (holder != null) {
                result.add(holder);
            }
        }
        return result;
    }

    @Nullable
    @Override
    public MapDataHolder select(MapKey key) {
        AtlasIndexSavedData.Entry entry = index.get(key.slice(), key.mapX(), key.mapZ());
        return entry == null ? null : load(entry, key.slice().height());
    }

    @Nullable
    @Override
    public MapDataHolder getClosest(double x, double z, Slice slice) {
        AtlasIndexSavedData.Entry entry = index.nearest(slice, x, z);
        return entry == null ? null : load(entry, slice.height());
    }

    @Override
    public List<MapDataHolder> getAll() {
        List<MapDataHolder> result = new ArrayList<>();
        for (AtlasIndexSavedData.Entry entry : index.allEntries()) {
            Slice slice = index.sliceOf(entry.mapId());
            MapDataHolder holder = slice == null ? null : load(entry, slice.height());
            if (holder != null) {
                result.add(holder);
            }
        }
        return result;
    }

    @Nullable
    @Override
    public MapDataHolder getByIndex(int position) {
        List<Integer> ids = index.orderedIds();
        if (position < 0 || position >= ids.size()) {
            return null;
        }
        return getById(ids.get(position));
    }

    @Nullable
    @Override
    public MapDataHolder getById(int id) {
        Slice slice = index.sliceOf(id);
        AtlasIndexSavedData.Entry entry = index.entryById(id);
        return slice == null || entry == null ? null : load(entry, slice.height());
    }

    @Override
    public void addNotSynced(Level level) {
    }

    @Override
    public boolean hasOneSlice() {
        for (ResourceKey<Level> dimension : index.dimensions()) {
            for (MapType type : index.types(dimension)) {
                if (index.heights(dimension, type).size() > 1) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public void refreshWindow(ServerPlayer player, Slice slice, boolean force) {
        refreshWindowAt(player, slice, Mth.floor(player.getX()), Mth.floor(player.getZ()),
                Math.max(1, MapAtlasesConfig.atlasWindowCells.get()), force);
    }

    @Override
    public void refreshWindowAt(ServerPlayer player, Slice slice, int centerX, int centerZ,
                                int radiusCells, boolean force) {
        int radius = Math.max(1, radiusCells);
        int blocks = 128 << Math.max(0, index.scale());
        int half = (radius + 1) * blocks;
        List<AtlasIndexSavedData.Entry> entries = new ArrayList<>(index.entriesInRange(slice,
                centerX - half, centerX + half, centerZ - half, centerZ + half));
        entries.sort(java.util.Comparator.comparingDouble(e ->
                (e.centerX() - centerX) * (e.centerX() - centerX)
                        + (e.centerZ() - centerZ) * (e.centerZ() - centerZ)));
        int max = Math.max(16, MapAtlasesConfig.atlasWindowMaxMaps.get());
        if (entries.size() > max) {
            entries = entries.subList(0, max);
        }
        int[] ids = entries.stream().mapToInt(AtlasIndexSavedData.Entry::mapId).toArray();
        long signature = 31L * slice.hashCode() + java.util.Arrays.hashCode(ids) * 31L;
        CompoundTag tag = stack.getTag();
        long oldSignature = tag == null ? 0 : tag.getLong(MapAtlasItem.WINDOW_SIG_NBT);
        if (!force && oldSignature == signature) {
            return;
        }
        MapAtlasItem.writeWindow(stack, ids, signature, index.meta(), slice.dimension(), slice);
        for (AtlasIndexSavedData.Entry entry : entries) {
            MapDataHolder holder = load(entry, slice.height());
            if (holder != null) {
                MapAtlasesAccessUtils.updateMapDataAndSync(holder, player, stack, TriState.SET_TRUE);
            }
        }
    }

    @Nullable
    private MapDataHolder load(AtlasIndexSavedData.Entry entry, @Nullable Integer height) {
        return MapDataHolder.findFromId(level, entry.mapId(), height);
    }

    private void updateWindowMetaCount() {
        CompoundTag meta = stack.getTagElement(MapAtlasItem.WINDOW_META_NBT);
        if (meta != null) {
            meta.putInt("count", index.count());
        }
    }
}
