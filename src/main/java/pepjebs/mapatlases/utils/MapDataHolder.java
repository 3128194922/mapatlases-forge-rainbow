package pepjebs.mapatlases.utils;

import com.google.common.base.Preconditions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapBanner;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.config.MapAtlasesConfig;
import pepjebs.mapatlases.map_collection.MapKey;
import pepjebs.mapatlases.mixin.MapItemSavedDataAccessor;
import pepjebs.mapatlases.networking.MapAtlasesNetworking;
import pepjebs.mapatlases.networking.S2CDebugUpdateMapPacket;

import java.util.Iterator;
import java.util.Objects;

public class MapDataHolder {
    public final int id;
    public final String stringId;
    public final MapItemSavedData data;

    // redundant info, cache basically as we use this for data structures
    public final Slice slice;
    public final MapType type;
    @Nullable
    public final Integer height;

    public MapDataHolder(String name, @NotNull MapItemSavedData data) {
        this(MapAtlasesAccessUtils.findMapIntFromString(name), name, data, null);
    }

    private MapDataHolder(int id, String stringId, @NotNull MapItemSavedData data,
                          @Nullable Integer heightOverride) {
        Preconditions.checkNotNull(data);
        this.id = id;
        this.stringId = stringId;
        this.data = data;
        this.type = MapType.fromKey(stringId, data);
        this.height = heightOverride != null ? heightOverride : type.getHeight(data);
        this.slice = Slice.of(type, height, data.dimension);
    }

    @Nullable
    public static MapDataHolder findFromId(Level level, int id) {
        return findFromId(level, id, null);
    }

    @Nullable
    public static MapDataHolder findFromId(Level level, int id, @Nullable Integer heightOverride) {
        //try all known types
        for (var t : MapType.values()) {
            var d = t.getMapData(level, id);
            if (d != null) {
                return new MapDataHolder(id, d.getFirst(), d.getSecond(), heightOverride);
            }
        }
        return null;
    }

    public boolean isCaveSlice() {
        return CaveSliceMaps.isCaveSlice(slice);
    }

    public MapKey makeKey() {
        return MapKey.at(data.scale, data.centerX, data.centerZ, slice);
    }

    public void updateMap(ServerPlayer player) {
        if (isCaveSlice()) {
            CaveSliceMapUpdater.update(player.level(), player, data, slice.height());
            if (MapAtlasesConfig.debugUpdate.get()) {
                MapAtlasesNetworking.CHANNEL.sendToClientPlayer(player, new S2CDebugUpdateMapPacket(stringId));
            }
            return;
        }
        // MapItem.update touches player tracking, block entities and decoration maps;
        // running it off the server thread caused races and "lost marker" symptoms.
        ((MapItem) type.filled).update(player.level(), player, data);
        updateMarkers(player, 128);
        if (MapAtlasesConfig.debugUpdate.get()) {
            MapAtlasesNetworking.CHANNEL.sendToClientPlayer(player, new S2CDebugUpdateMapPacket(stringId));
        }
    }

    private void updateMarkers(Player player, int maxRange) {
        int step = data.getHoldingPlayer(player).step;
        int frenquency = MapAtlasesConfig.markersUpdatePeriod.get();
        if (step % frenquency == 0) {
            MapItemSavedDataAccessor accessor = (MapItemSavedDataAccessor) data;
            var markers = accessor.getBannerMarkers();
            Iterator<MapBanner> iterator = markers.values().iterator();

            Level level = player.level();
            while (iterator.hasNext()) {
                var banner = iterator.next();
                BlockPos pos = banner.getPos();
                //update all loaded in range
                if (pos.distToCenterSqr(player.position()) < (maxRange * maxRange)) {
                    if (level.isLoaded(pos)) {
                        MapBanner mapbanner1 = MapBanner.fromWorld(level, pos);
                        if (!banner.equals(mapbanner1)) {
                            iterator.remove();
                            accessor.invokeRemoveDecoration(banner.getId());
                        }
                    }
                }
            }
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MapDataHolder holder = (MapDataHolder) o;
        return Objects.equals(data, holder.data);
    }

    @Override
    public int hashCode() {
        return Objects.hash(data);
    }

    public ItemStack createExistingMapItem() {
        return type.createExistingMapItem(id, slice.height());
    }
}
