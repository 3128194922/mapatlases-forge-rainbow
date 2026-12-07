package pepjebs.mapatlases.map_collection;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.jetbrains.annotations.Nullable;
import pepjebs.mapatlases.mixin.MapItemSavedDataAccessor;
import pepjebs.mapatlases.utils.MapDataHolder;
import pepjebs.mapatlases.utils.Slice;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * World-level index of "map region -> canonical map id".
 *
 * <p>Two players exploring the same area would otherwise get two different vanilla map ids
 * (and two 16 KiB color arrays). This registry lets new atlas maps reuse an existing map id,
 * and lets maps created outside an atlas be adopted into the canonical id when added.</p>
 */
public final class MapRegionRegistry extends SavedData {

    public static final String DATA_NAME = "map_atlases_regions";
    private static final String REGIONS_TAG = "regions";

    private final Map<String, Integer> regions = new HashMap<>();

    private MapRegionRegistry() {
    }

    public static MapRegionRegistry get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage()
                .computeIfAbsent(MapRegionRegistry::load, MapRegionRegistry::new, DATA_NAME);
    }

    private static MapRegionRegistry load(CompoundTag tag) {
        MapRegionRegistry data = new MapRegionRegistry();
        CompoundTag regions = tag.getCompound(REGIONS_TAG);
        for (String key : regions.getAllKeys()) {
            data.regions.put(key, regions.getInt(key));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        CompoundTag regions = new CompoundTag();
        this.regions.forEach(regions::putInt);
        tag.put(REGIONS_TAG, regions);
        return tag;
    }

    public static String key(Slice slice, byte scale, int centerX, int centerZ) {
        return slice.dimension().location() + "|" + slice.type().name() + "|" + scale
                + "|" + centerX + "|" + centerZ + "|" + slice.heightOrTop();
    }

    /**
     * @return a valid canonical map id for the region, or null when none exists
     */
    @Nullable
    public Integer find(ServerLevel level, Slice slice, byte scale, int centerX, int centerZ) {
        String key = key(slice, scale, centerX, centerZ);
        Integer id = regions.get(key);
        if (id == null) {
            return null;
        }
        if (!isValid(level, id, slice, scale, centerX, centerZ)) {
            regions.remove(key);
            setDirty();
            return null;
        }
        return id;
    }

    /**
     * Registers a new map or returns the already registered canonical id for its region.
     */
    public int resolve(ServerLevel level, MapDataHolder holder) {
        Slice slice = holder.slice;
        byte scale = holder.data.scale;
        int centerX = holder.data.centerX;
        int centerZ = holder.data.centerZ;
        String key = key(slice, scale, centerX, centerZ);
        Integer existing = regions.get(key);
        if (existing != null && existing != holder.id) {
            MapDataHolder canonical = MapDataHolder.findFromId(level, existing, slice.height());
            if (canonical != null && isValid(canonical, slice, scale, centerX, centerZ)) {
                // The atlas may already point at this canonical id (other player, older map,
                // team share). Merge instead of redirecting to a possibly empty map: the old
                // code could replace a fully explored map with a blank canonical one.
                merge(canonical.data, holder.data);
                return existing;
            }
        }
        if (existing == null || existing != holder.id) {
            regions.put(key, holder.id);
            setDirty();
        }
        return holder.id;
    }

    private static void merge(MapItemSavedData target, MapItemSavedData source) {
        if (target == source) {
            return;
        }
        int copiedColors = 0;
        byte[] targetColors = target.colors;
        byte[] sourceColors = source.colors;
        int length = Math.min(targetColors.length, sourceColors.length);
        for (int i = 0; i < length; i++) {
            if (targetColors[i] == 0 && sourceColors[i] != 0) {
                targetColors[i] = sourceColors[i];
                copiedColors++;
            }
        }

        Map<String, MapDecoration> targetDecorations =
                ((MapItemSavedDataAccessor) target).mapatlases$getDecorations();
        Map<String, MapDecoration> sourceDecorations =
                ((MapItemSavedDataAccessor) source).mapatlases$getDecorations();
        Set<Long> occupied = new HashSet<>();
        for (MapDecoration decoration : targetDecorations.values()) {
            occupied.add(decorationKey(decoration));
        }
        boolean copiedDecorations = false;
        for (Map.Entry<String, MapDecoration> entry : sourceDecorations.entrySet()) {
            MapDecoration decoration = entry.getValue();
            if (occupied.add(decorationKey(decoration))) {
                targetDecorations.put(entry.getKey(), decoration);
                copiedDecorations = true;
            }
        }
        if (copiedColors > 0 || copiedDecorations) {
            target.setDirty();
        }
    }

    private static long decorationKey(MapDecoration decoration) {
        return ((long) decoration.getType().getIcon() << 32)
                | ((long) (decoration.getX() & 0xFF) << 16)
                | (decoration.getY() & 0xFF);
    }

    private static boolean isValid(ServerLevel level, int id, Slice slice, byte scale,
                                   int centerX, int centerZ) {
        MapDataHolder holder = MapDataHolder.findFromId(level, id, slice.height());
        if (holder == null) {
            return false;
        }
        return isValid(holder, slice, scale, centerX, centerZ);
    }

    private static boolean isValid(MapDataHolder holder, Slice slice, byte scale,
                                   int centerX, int centerZ) {
        return holder.data.scale == scale
                && holder.data.centerX == centerX
                && holder.data.centerZ == centerZ
                && holder.slice.equals(slice);
    }
}
