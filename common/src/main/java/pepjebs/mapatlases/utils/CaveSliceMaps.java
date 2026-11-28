package pepjebs.mapatlases.utils;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.jetbrains.annotations.Nullable;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.item.MapAtlasItem;
import pepjebs.mapatlases.map_collection.IMapCollection;
import pepjebs.mapatlases.map_collection.MapKey;

/**
 * Self-contained underground layer maps, used when Supplementaries slice maps are absent.
 * A layer is a normal vanilla map whose colours are sampled from a horizontal world band.
 */
public final class CaveSliceMaps {

    public static final int BAND_HEIGHT = CaveSliceMapUpdater.BAND_HEIGHT;

    private CaveSliceMaps() {
    }

    public static boolean enabled() {
        return !MapAtlasesMod.SUPPLEMENTARIES;
    }

    public static boolean isCaveSlice(@Nullable Slice slice) {
        return enabled() && slice != null && slice.type() == MapType.VANILLA && slice.height() != null;
    }

    public static int bandFor(int y) {
        return Math.floorDiv(y, BAND_HEIGHT) * BAND_HEIGHT;
    }

    /**
     * @return the layer the player should be looking at, or null for the surface map
     */
    @Nullable
    public static Integer desiredHeight(ServerPlayer player, ServerLevel level) {
        if (!enabled()) {
            return null;
        }
        int x = player.getBlockX();
        int z = player.getBlockZ();
        int y = player.getBlockY();
        int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        if (y >= surface - 2) {
            return null;
        }
        int min = level.getMinBuildHeight() + 1;
        int max = level.getMaxBuildHeight() - 2;
        return Mth.clamp(bandFor(y), min, max);
    }

    /**
     * Creates (but does not register) the map data for a cave layer.
     */
    @Nullable
    public static MapDataHolder create(ServerPlayer player, IMapCollection maps, Slice slice,
                                       int destX, int destZ) {
        if (!isCaveSlice(slice)) {
            return null;
        }
        int max = MapAtlasItem.getMaxMapCount();
        if (max != -1 && maps.getCount() >= max) {
            return null;
        }
        Level level = player.level();
        byte scale = maps.getScale();
        MapKey key = MapKey.at(scale, destX, destZ, slice);
        MapDataHolder existing = maps.select(key);
        if (existing != null) {
            return existing;
        }
        MapItemSavedData data = MapItemSavedData.createFresh(key.mapX(), key.mapZ(), scale,
                true, false, level.dimension());
        int id = level.getFreeMapId();
        level.setMapData(MapItem.makeKey(id), data);
        CaveSliceMapUpdater.fillAround(level, data, slice.height(),
                player.getX(), player.getZ(), 40);
        return MapDataHolder.findFromId(level, id, slice.height());
    }
}
