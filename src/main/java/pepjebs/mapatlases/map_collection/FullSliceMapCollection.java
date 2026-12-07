package pepjebs.mapatlases.map_collection;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.jetbrains.annotations.Nullable;
import pepjebs.mapatlases.networking.C2SRequestMapsPacket;
import pepjebs.mapatlases.networking.MapAtlasesNetworking;
import pepjebs.mapatlases.utils.MapDataHolder;
import pepjebs.mapatlases.utils.MapType;
import pepjebs.mapatlases.utils.Slice;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;

/**
 * Client-side collection used by the fullscreen map. Unlike {@link WindowMapCollection}
 * it knows every map cell of one slice, so panning is not limited to the current
 * server window. Map colors are still requested in batches and only retained while
 * the fullscreen map is open.
 */
public final class FullSliceMapCollection implements IMapCollection {

    private static final int REQUEST_BATCH = 64;
    private static final long REQUEST_INTERVAL = 5;

    private final String indexKey;
    private final Slice slice;
    private final Map<Integer, AtlasIndexSavedData.Entry> entries = new LinkedHashMap<>();
    private final Map<Long, Integer> byCell = new HashMap<>();
    private final Map<Integer, MapDataHolder> loaded = new HashMap<>();
    private final Set<Integer> pending = new LinkedHashSet<>();
    private final Set<Integer> visiblePending = new LinkedHashSet<>();
    private byte scale;
    private int minX = Integer.MAX_VALUE;
    private int minZ = Integer.MAX_VALUE;
    private int maxX = Integer.MIN_VALUE;
    private int maxZ = Integer.MIN_VALUE;
    private long lastRequest = -1000L;
    private boolean protectedIds;
    private ClientLevel protectedLevel;
    private boolean viewInitialized;
    private double viewX;
    private double viewZ;
    private double viewRadius = -1.0D;
    private boolean closed;

    public FullSliceMapCollection(String indexKey, Slice slice, byte scale) {
        this.indexKey = indexKey;
        this.slice = slice;
        this.scale = scale;
    }

    public void applyIndex(byte scale, Collection<AtlasIndexSavedData.Entry> newEntries) {
        if (protectedIds && protectedLevel != null) {
            WindowMapCollection.unprotect(protectedLevel, entries.keySet());
        }
        this.scale = scale;
        this.entries.clear();
        this.byCell.clear();
        this.pending.clear();
        this.visiblePending.clear();
        this.protectedIds = false;
        this.protectedLevel = null;
        this.viewInitialized = false;
        this.minX = this.minZ = Integer.MAX_VALUE;
        this.maxX = this.maxZ = Integer.MIN_VALUE;
        for (AtlasIndexSavedData.Entry entry : newEntries) {
            this.entries.put(entry.mapId(), entry);
            this.byCell.put(MapKey.pack(entry.centerX(), entry.centerZ()), entry.mapId());
            if (!loaded.containsKey(entry.mapId())) {
                this.pending.add(entry.mapId());
            }
            this.minX = Math.min(this.minX, entry.centerX());
            this.maxX = Math.max(this.maxX, entry.centerX());
            this.minZ = Math.min(this.minZ, entry.centerZ());
            this.maxZ = Math.max(this.maxZ, entry.centerZ());
        }
        // Entries that disappeared from the index are no longer drawable; keep their
        // client-side colours for a possible re-add, but stop exposing them here.
        this.loaded.keySet().retainAll(this.entries.keySet());
    }

    /**
     * Limits loading to the maps currently visible in the fullscreen viewport.
     * The metadata for the whole slice is kept, so panning can request more.
     */
    public void setView(double x, double z, double radiusBlocks) {
        if (viewInitialized && x == viewX && z == viewZ && radiusBlocks == viewRadius) {
            return;
        }
        this.viewX = x;
        this.viewZ = z;
        this.viewRadius = radiusBlocks;
        this.viewInitialized = true;
        this.visiblePending.clear();
        if (radiusBlocks <= 0) {
            return;
        }
        double radiusSquared = radiusBlocks * radiusBlocks;
        for (AtlasIndexSavedData.Entry entry : entries.values()) {
            int id = entry.mapId();
            if (!pending.contains(id)) {
                continue;
            }
            double dx = entry.centerX() - x;
            double dz = entry.centerZ() - z;
            if (dx * dx + dz * dz <= radiusSquared) {
                visiblePending.add(id);
            }
        }
    }

    public int loadedCount() {
        return loaded.size();
    }

    public boolean hasIndex() {
        return !entries.isEmpty();
    }

    @Override
    public boolean add(int mapId, Level level) {
        return add(mapId, level, slice.height());
    }

    @Override
    public boolean add(int mapId, Level level, @Nullable Integer height) {
        if (!entries.containsKey(mapId)) {
            return false;
        }
        MapDataHolder holder = MapDataHolder.findFromId(level, mapId, height);
        if (holder == null) {
            return false;
        }
        loaded.put(mapId, holder);
        pending.remove(mapId);
        return true;
    }

    @Override
    public boolean remove(MapDataHolder obj) {
        loaded.remove(obj.id);
        return true;
    }

    @Override
    public int getCount() {
        return entries.size();
    }

    @Override
    public boolean isEmpty() {
        return entries.isEmpty();
    }

    @Override
    public byte getScale() {
        return scale;
    }

    @Override
    public int[] getAllIds() {
        return entries.keySet().stream().mapToInt(Integer::intValue).toArray();
    }

    @Override
    public boolean hasId(int id) {
        return entries.containsKey(id);
    }

    @Nullable
    @Override
    public Slice sliceOf(int mapId) {
        return entries.containsKey(mapId) ? slice : null;
    }

    @Override
    public int[] getContentBounds(Slice requested) {
        if (entries.isEmpty() || !requested.equals(slice)) {
            return null;
        }
        return new int[]{minX, minZ, maxX, maxZ};
    }

    @Override
    public Collection<ResourceKey<Level>> getAvailableDimensions() {
        return List.of(slice.dimension());
    }

    @Override
    public Collection<MapType> getAvailableTypes(ResourceKey<Level> dimension) {
        return dimension.equals(slice.dimension()) ? List.of(slice.type()) : List.of();
    }

    @Override
    public TreeSet<Integer> getHeightTree(ResourceKey<Level> dimension, MapType type) {
        TreeSet<Integer> result = new TreeSet<>();
        if (dimension.equals(slice.dimension()) && type == slice.type()) {
            result.add(slice.heightOrTop());
        }
        return result;
    }

    @Override
    public List<MapDataHolder> selectSection(Slice requested) {
        if (!requested.equals(slice)) {
            return List.of();
        }
        return new ArrayList<>(loaded.values());
    }

    @Override
    public List<MapDataHolder> filterSection(Slice requested, Predicate<MapItemSavedData> predicate) {
        if (!requested.equals(slice)) {
            return List.of();
        }
        List<MapDataHolder> result = new ArrayList<>();
        for (MapDataHolder holder : loaded.values()) {
            if (predicate.test(holder.data)) {
                result.add(holder);
            }
        }
        return result;
    }

    @Override
    public List<MapDataHolder> selectCells(Slice requested, Collection<Long> cells) {
        if (!requested.equals(slice)) {
            return List.of();
        }
        List<MapDataHolder> result = new ArrayList<>();
        for (long cell : cells) {
            Integer id = byCell.get(cell);
            if (id != null && loaded.containsKey(id)) {
                result.add(loaded.get(id));
            }
        }
        return result;
    }

    @Nullable
    @Override
    public MapDataHolder select(MapKey key) {
        if (!key.slice().equals(slice)) {
            return null;
        }
        Integer id = byCell.get(MapKey.pack(key.mapX(), key.mapZ()));
        return id == null ? null : loaded.get(id);
    }

    @Nullable
    @Override
    public MapDataHolder getClosest(double x, double z, Slice requested) {
        if (!requested.equals(slice)) {
            return null;
        }
        MapDataHolder best = null;
        double bestDistance = Double.MAX_VALUE;
        for (AtlasIndexSavedData.Entry entry : entries.values()) {
            MapDataHolder holder = loaded.get(entry.mapId());
            if (holder == null) {
                continue;
            }
            double distance = (entry.centerX() - x) * (entry.centerX() - x)
                    + (entry.centerZ() - z) * (entry.centerZ() - z);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = holder;
            }
        }
        return best;
    }

    @Override
    public List<MapDataHolder> getAll() {
        return new ArrayList<>(loaded.values());
    }

    @Override
    public void addNotSynced(Level level) {
        if (closed || !(level instanceof ClientLevel clientLevel)) {
            return;
        }
        if (!protectedIds) {
            protectedIds = true;
            protectedLevel = clientLevel;
            WindowMapCollection.protect(clientLevel, entries.keySet());
        }
        refreshLoaded(level);
        requestMissing(clientLevel);
    }

    private void refreshLoaded(Level level) {
        if (visiblePending.isEmpty()) {
            return;
        }
        var iterator = visiblePending.iterator();
        while (iterator.hasNext()) {
            int id = iterator.next();
            MapDataHolder holder = MapDataHolder.findFromId(level, id, slice.height());
            if (holder != null) {
                loaded.put(id, holder);
                pending.remove(id);
                iterator.remove();
            }
        }
    }

    private void requestMissing(ClientLevel level) {
        if (visiblePending.isEmpty() || indexKey.isEmpty()) {
            return;
        }
        long now = level.getGameTime();
        if (now - lastRequest < REQUEST_INTERVAL) {
            return;
        }
        lastRequest = now;
        List<Integer> batch = new ArrayList<>(Math.min(REQUEST_BATCH, visiblePending.size()));
        for (int id : visiblePending) {
            batch.add(id);
            if (batch.size() >= REQUEST_BATCH) {
                break;
            }
        }
        if (!batch.isEmpty()) {
            MapAtlasesNetworking.CHANNEL.sendToServer(
                    new C2SRequestMapsPacket(indexKey, slice, batch));
        }
    }

    public void close(Level level) {
        if (closed) {
            return;
        }
        closed = true;
        ClientLevel clientLevel = level instanceof ClientLevel found ? found : protectedLevel;
        if (clientLevel != null) {
            WindowMapCollection.unprotect(clientLevel, entries.keySet());
        }
        loaded.clear();
        pending.clear();
        visiblePending.clear();
    }

    @Override
    public boolean hasOneSlice() {
        return slice.height() != null;
    }
}
