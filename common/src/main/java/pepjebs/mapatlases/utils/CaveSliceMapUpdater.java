package pepjebs.mapatlases.utils;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/**
 * Fills normal vanilla map data with a horizontal slice of the world instead of the
 * surface heightmap. Used when Supplementaries slice maps are not installed.
 */
public final class CaveSliceMapUpdater {

    public static final int BAND_HEIGHT = 16;
    private static final int HEAD_ROOM = 15;
    private static final int FLOOR_DEPTH = 8;

    private CaveSliceMapUpdater() {
    }

    public static void fill(Level level, MapItemSavedData data, int bandBase) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int px = 0; px < 128; px++) {
            for (int pz = 0; pz < 128; pz++) {
                Floor floor = sample(level, data, px, pz, bandBase, pos);
                writePixel(data, px, pz, floor, MapColor.Brightness.NORMAL);
            }
        }
    }

    /**
     * Fills only the pixels around a world position. Creating a full map up front forces
     * generation of every chunk the map covers, which can stall the server for seconds.
     */
    public static void fillAround(Level level, MapItemSavedData data, int bandBase,
                                  double worldX, double worldZ, int radiusPixels) {
        int scale = 1 << data.scale;
        int centerPx = Mth.floor(worldX - (double) data.centerX) / scale + 64;
        int centerPz = Mth.floor(worldZ - (double) data.centerZ) / scale + 64;
        int radiusSqr = radiusPixels * radiusPixels;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int minX = Math.max(0, centerPx - radiusPixels);
        int maxX = Math.min(127, centerPx + radiusPixels);
        int minZ = Math.max(0, centerPz - radiusPixels);
        int maxZ = Math.min(127, centerPz + radiusPixels);
        for (int px = minX; px <= maxX; px++) {
            for (int pz = minZ; pz <= maxZ; pz++) {
                if (Mth.square(px - centerPx) + Mth.square(pz - centerPz) > radiusSqr) {
                    continue;
                }
                Floor floor = sample(level, data, px, pz, bandBase, pos);
                writePixel(data, px, pz, floor, MapColor.Brightness.NORMAL);
            }
        }
    }

    public static void update(Level level, Player player, MapItemSavedData data, int bandBase) {
        if (level.dimension() != data.dimension) {
            return;
        }
        MapItemSavedData.HoldingPlayer holding = data.getHoldingPlayer(player);
        holding.step++;
        int step = holding.step;
        int scale = 1 << data.scale;
        int playerPx = Mth.floor(player.getX() - (double) data.centerX) / scale + 64;
        int playerPz = Mth.floor(player.getZ() - (double) data.centerZ) / scale + 64;
        int radius = 128 / scale;
        if (level.dimensionType().hasCeiling()) {
            radius /= 2;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int px = playerPx - radius + 1; px < playerPx + radius; px++) {
            if ((px & 15) != (step & 15) || px < 0 || px >= 128) {
                continue;
            }
            double previousHeight = 0.0D;
            for (int pz = playerPz - radius - 1; pz < playerPz + radius; pz++) {
                if (pz < 0 || pz >= 128) {
                    continue;
                }
                int distance = Mth.square(px - playerPx) + Mth.square(pz - playerPz);
                boolean farEdge = distance > (radius - 2) * (radius - 2);
                if (farEdge && ((px + pz) & 1) != 0) {
                    continue;
                }
                Floor floor = sample(level, data, px, pz, bandBase, pos);
                double variation = (floor.y() - previousHeight) * 4.0D / (scale + 4.0D)
                        + ((px + pz & 1) - 0.5D) * 0.4D;
                previousHeight = floor.y();
                MapColor.Brightness brightness;
                if (variation > 0.6D) {
                    brightness = MapColor.Brightness.HIGH;
                } else if (variation < -0.6D) {
                    brightness = MapColor.Brightness.LOW;
                } else {
                    brightness = MapColor.Brightness.NORMAL;
                }
                writePixel(data, px, pz, floor, brightness);
            }
        }
    }

    private static void writePixel(MapItemSavedData data, int px, int pz,
                                   Floor floor, MapColor.Brightness brightness) {
        if (floor.y() == Integer.MIN_VALUE) {
            data.updateColor(px, pz, (byte) 0);
            return;
        }
        data.updateColor(px, pz, floor.color().getPackedId(brightness));
    }

    private static Floor sample(Level level, MapItemSavedData data, int px, int pz,
                                int bandBase, BlockPos.MutableBlockPos pos) {
        int scale = 1 << data.scale;
        int worldX = data.centerX + (px - 64) * scale + scale / 2;
        int worldZ = data.centerZ + (pz - 64) * scale + scale / 2;
        int maxY = level.getMaxBuildHeight() - 1;
        int minY = level.getMinBuildHeight();
        int top = Math.min(maxY, bandBase + HEAD_ROOM);
        int bottom = Math.max(minY, bandBase - FLOOR_DEPTH);
        pos.set(worldX, 0, worldZ);
        for (int y = top; y >= bottom; y--) {
            pos.setY(y);
            BlockState state = level.getBlockState(pos);
            if (state.isAir()) {
                continue;
            }
            MapColor color = state.getMapColor(level, pos);
            if (color != MapColor.NONE) {
                return new Floor(y, color);
            }
        }
        return new Floor(Integer.MIN_VALUE, MapColor.NONE);
    }

    private record Floor(int y, MapColor color) {
    }
}
