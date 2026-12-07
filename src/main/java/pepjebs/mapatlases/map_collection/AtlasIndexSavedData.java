package pepjebs.mapatlases.map_collection;

import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;
import pepjebs.mapatlases.utils.MapType;
import pepjebs.mapatlases.utils.Slice;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Server-side atlas index. The item only stores an atlas UUID plus a small viewport
 * window; the full map set is kept here as metadata (no 16 KiB color arrays).
 */
public final class AtlasIndexSavedData extends SavedData {

    public static final String DATA_NAME = "map_atlases_index";
    private static final String ATLASES_TAG = "atlases";

    private final Map<String, AtlasIndex> atlases = new HashMap<>();

    private AtlasIndexSavedData() {
    }

    public static AtlasIndexSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage()
                .computeIfAbsent(AtlasIndexSavedData::load, AtlasIndexSavedData::new, DATA_NAME);
    }

    private static AtlasIndexSavedData load(CompoundTag tag) {
        AtlasIndexSavedData data = new AtlasIndexSavedData();
        CompoundTag atlases = tag.getCompound(ATLASES_TAG);
        for (String key : atlases.getAllKeys()) {
            data.atlases.put(key, AtlasIndex.load(atlases.getCompound(key)));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        CompoundTag atlases = new CompoundTag();
        this.atlases.forEach((key, index) -> atlases.put(key, index.save()));
        tag.put(ATLASES_TAG, atlases);
        return tag;
    }

    public AtlasIndex getOrCreate(UUID uuid) {
        return getOrCreate(uuid.toString());
    }

    public AtlasIndex getOrCreate(String key) {
        AtlasIndex index = atlases.get(key);
        if (index == null) {
            index = new AtlasIndex();
            atlases.put(key, index);
            setDirty();
        }
        return index;
    }

    @Nullable
    public AtlasIndex get(UUID uuid) {
        return atlases.get(uuid.toString());
    }

    @Nullable
    public AtlasIndex get(String key) {
        return atlases.get(key);
    }

    public void remove(UUID uuid) {
        if (atlases.remove(uuid.toString()) != null) {
            setDirty();
        }
    }

    public static final class AtlasIndex {
        private byte scale;
        private final Map<SliceKey, TreeMap<Long, Integer>> cells = new HashMap<>();
        private final Map<Integer, SliceKey> idSlices = new HashMap<>();
        private final Map<Integer, Long> idCells = new HashMap<>();
        private final Map<ResourceKey<Level>, Map<MapType, TreeSet<Integer>>> sliceIndex = new HashMap<>();

        public byte scale() {
            return scale;
        }

        public int count() {
            return idSlices.size();
        }

        public boolean isEmpty() {
            return idSlices.isEmpty();
        }

        public boolean contains(int mapId) {
            return idSlices.containsKey(mapId);
        }

        public boolean add(Slice slice, byte mapScale, int centerX, int centerZ, int mapId) {
            if (idSlices.isEmpty()) {
                scale = mapScale;
            }
            if (mapScale != scale) {
                return false;
            }
            SliceKey sliceKey = SliceKey.of(slice);
            long cell = pack(centerX, centerZ);
            TreeMap<Long, Integer> existingCells = cells.get(sliceKey);
            Integer occupied = existingCells == null ? null : existingCells.get(cell);
            if (occupied != null && occupied != mapId) {
                return false;
            }
            remove(mapId);
            TreeMap<Long, Integer> sliceCells = cells.computeIfAbsent(
                    sliceKey, k -> new TreeMap<>(Long::compareUnsigned));
            sliceCells.put(cell, mapId);
            idSlices.put(mapId, sliceKey);
            idCells.put(mapId, cell);
            addSliceMeta(sliceKey);
            return true;
        }

        public boolean remove(int mapId) {
            SliceKey slice = idSlices.remove(mapId);
            Long cell = idCells.remove(mapId);
            if (slice == null || cell == null) {
                return false;
            }
            TreeMap<Long, Integer> sliceCells = cells.get(slice);
            if (sliceCells != null) {
                sliceCells.remove(cell);
                if (sliceCells.isEmpty()) {
                    cells.remove(slice);
                    removeSliceMeta(slice);
                }
            } else {
                removeSliceMeta(slice);
            }
            return true;
        }

        private void addSliceMeta(SliceKey slice) {
            sliceIndex.computeIfAbsent(slice.dimension(), k -> new HashMap<>())
                    .computeIfAbsent(slice.type(), k -> new TreeSet<>())
                    .add(slice.height() == null ? Integer.MAX_VALUE : slice.height());
        }

        private void removeSliceMeta(SliceKey slice) {
            Map<MapType, TreeSet<Integer>> byType = sliceIndex.get(slice.dimension());
            if (byType == null) {
                return;
            }
            TreeSet<Integer> heights = byType.get(slice.type());
            if (heights != null) {
                heights.remove(slice.height() == null ? Integer.MAX_VALUE : slice.height());
                if (heights.isEmpty()) {
                    byType.remove(slice.type());
                }
            }
            if (byType.isEmpty()) {
                sliceIndex.remove(slice.dimension());
            }
        }

        @Nullable
        public Entry get(Slice slice, int centerX, int centerZ) {
            Map<Long, Integer> sliceCells = cells.get(SliceKey.of(slice));
            if (sliceCells == null) {
                return null;
            }
            Integer id = sliceCells.get(pack(centerX, centerZ));
            return id == null ? null : new Entry(id, centerX, centerZ, scale);
        }

        @Nullable
        public Entry nearest(Slice slice, double x, double z) {
            Entry best = null;
            double bestDistance = Double.MAX_VALUE;
            for (Entry entry : entries(slice)) {
                double distance = (entry.centerX() - x) * (entry.centerX() - x)
                        + (entry.centerZ() - z) * (entry.centerZ() - z);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = entry;
                }
            }
            return best;
        }

        public List<Entry> entries(Slice slice) {
            Map<Long, Integer> sliceCells = cells.get(SliceKey.of(slice));
            if (sliceCells == null) {
                return List.of();
            }
            List<Entry> result = new ArrayList<>(sliceCells.size());
            sliceCells.forEach((cell, id) -> result.add(new Entry(id, x(cell), z(cell), scale)));
            return result;
        }

        public List<Entry> allEntries() {
            List<Entry> result = new ArrayList<>(idSlices.size());
            idSlices.forEach((id, slice) -> {
                Long cell = idCells.get(id);
                if (cell != null) {
                    result.add(new Entry(id, x(cell), z(cell), scale));
                }
            });
            return result;
        }

        @Nullable
        public Entry entryById(int mapId) {
            Long cell = idCells.get(mapId);
            return cell == null ? null : new Entry(mapId, x(cell), z(cell), scale);
        }

        public List<Entry> entriesInCells(Slice slice, Collection<Long> cellKeys) {
            Map<Long, Integer> sliceCells = cells.get(SliceKey.of(slice));
            if (sliceCells == null || cellKeys.isEmpty()) {
                return List.of();
            }
            List<Entry> result = new ArrayList<>();
            for (long cell : cellKeys) {
                Integer id = sliceCells.get(cell);
                if (id != null) {
                    result.add(new Entry(id, x(cell), z(cell), scale));
                }
            }
            return result;
        }

        public List<Entry> entriesInRange(Slice slice, int minX, int maxX, int minZ, int maxZ) {
            TreeMap<Long, Integer> sliceCells = cells.get(SliceKey.of(slice));
            if (sliceCells == null || minX > maxX || minZ > maxZ) {
                return List.of();
            }
            List<Entry> result = new ArrayList<>();
            long lower = pack(minX, Integer.MIN_VALUE);
            long upper = pack(maxX, Integer.MAX_VALUE);
            for (Map.Entry<Long, Integer> entry : sliceCells.subMap(lower, true, upper, true).entrySet()) {
                int cx = x(entry.getKey());
                int cz = z(entry.getKey());
                if (cz >= minZ && cz <= maxZ) {
                    result.add(new Entry(entry.getValue(), cx, cz, scale));
                }
            }
            return result;
        }

        @Nullable
        public Slice sliceOf(int mapId) {
            SliceKey key = idSlices.get(mapId);
            return key == null ? null : key.toSlice();
        }

        public Set<Integer> ids() {
            return new LinkedHashSet<>(idSlices.keySet());
        }

        public List<Integer> orderedIds() {
            return new ArrayList<>(idSlices.keySet());
        }

        public Collection<ResourceKey<Level>> dimensions() {
            return new HashSet<>(sliceIndex.keySet());
        }

        public Collection<MapType> types(ResourceKey<Level> dimension) {
            Map<MapType, TreeSet<Integer>> byType = sliceIndex.get(dimension);
            return byType == null ? Set.of() : new HashSet<>(byType.keySet());
        }

        public TreeSet<Integer> heights(ResourceKey<Level> dimension, MapType type) {
            Map<MapType, TreeSet<Integer>> byType = sliceIndex.get(dimension);
            TreeSet<Integer> heights = byType == null ? null : byType.get(type);
            return heights == null ? new TreeSet<>() : new TreeSet<>(heights);
        }

        public CompoundTag meta() {
            CompoundTag tag = new CompoundTag();
            tag.putByte("scale", scale);
            tag.putInt("count", count());
            ListTag slices = new ListTag();
            for (var entry : cells.entrySet()) {
                SliceKey key = entry.getKey();
                CompoundTag slice = new CompoundTag();
                slice.putString("dim", key.dimension().location().toString());
                slice.putInt("type", key.type().ordinal());
                slice.putInt("height", key.height() == null ? Integer.MAX_VALUE : key.height());
                slice.putInt("count", entry.getValue().size());
                slices.add(slice);
            }
            tag.put("slices", slices);
            return tag;
        }

        public CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putByte("scale", scale);
            ListTag slices = new ListTag();
            for (var entry : cells.entrySet()) {
                SliceKey key = entry.getKey();
                CompoundTag slice = new CompoundTag();
                slice.putString("dim", key.dimension().location().toString());
                slice.putInt("type", key.type().ordinal());
                slice.putInt("height", key.height() == null ? Integer.MAX_VALUE : key.height());
                ListTag ids = new ListTag();
                entry.getValue().forEach((cell, id) -> {
                    CompoundTag map = new CompoundTag();
                    map.putInt("id", id);
                    map.putInt("x", x(cell));
                    map.putInt("z", z(cell));
                    ids.add(map);
                });
                slice.put("maps", ids);
                slices.add(slice);
            }
            tag.put("slices", slices);
            return tag;
        }

        private static AtlasIndex load(CompoundTag tag) {
            AtlasIndex index = new AtlasIndex();
            index.scale = tag.getByte("scale");
            ListTag slices = tag.getList("slices", Tag.TAG_COMPOUND);
            for (int i = 0; i < slices.size(); i++) {
                CompoundTag sliceTag = slices.getCompound(i);
                ResourceLocation dim = new ResourceLocation(sliceTag.getString("dim"));
                ResourceKey<Level> dimension = ResourceKey.create(Registries.DIMENSION, dim);
                int typeOrdinal = sliceTag.getInt("type");
                MapType type = MapType.values()[Math.floorMod(typeOrdinal, MapType.values().length)];
                int height = sliceTag.getInt("height");
                Slice slice = Slice.of(type, height == Integer.MAX_VALUE ? null : height, dimension);
                ListTag maps = sliceTag.getList("maps", Tag.TAG_COMPOUND);
                for (int j = 0; j < maps.size(); j++) {
                    CompoundTag map = maps.getCompound(j);
                    index.add(slice, index.scale, map.getInt("x"), map.getInt("z"), map.getInt("id"));
                }
            }
            return index;
        }

        public static long pack(int x, int z) {
            return MapKey.pack(x, z);
        }

        private static int x(long packed) {
            return (int) ((packed >>> 32) - 0x80000000L);
        }

        private static int z(long packed) {
            return (int) ((packed & 0xffffffffL) - 0x80000000L);
        }
    }

    public record Entry(int mapId, int centerX, int centerZ, byte scale) {
    }

    public record SliceKey(ResourceKey<Level> dimension, MapType type, @Nullable Integer height) {
        public static SliceKey of(Slice slice) {
            return new SliceKey(slice.dimension(), slice.type(), slice.height());
        }

        public Slice toSlice() {
            return Slice.of(type, height, dimension);
        }
    }
}
