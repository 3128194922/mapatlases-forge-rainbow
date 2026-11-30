package pepjebs.mapatlases.integration;

import net.blay09.mods.waystones.api.IWaystone;
import net.blay09.mods.waystones.core.PlayerWaystoneManager;
import net.blay09.mods.waystones.core.WaystoneTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import pepjebs.mapatlases.client.ClientMapMarkers;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class WaystoneMapCompat {

    private WaystoneMapCompat() {
    }

    public static List<ClientMapMarkers.Marker> getActivatedMarkers(Player player) {
        Map<UUID, ClientMapMarkers.Marker> markers = new LinkedHashMap<>();
        for (IWaystone waystone : PlayerWaystoneManager.getWaystones(player)) {
            if (!waystone.isValid() || !PlayerWaystoneManager.isWaystoneActivated(player, waystone)
                    || !WaystoneTypes.WAYSTONE.equals(waystone.getWaystoneType())) {
                continue;
            }
            String name = waystone.getName();
            if (name == null || name.isBlank()) {
                name = Component.translatable("message.map_atlases.waystone.marker").getString();
            }
            markers.putIfAbsent(waystone.getWaystoneUid(), new ClientMapMarkers.Marker(
                    waystone.getDimension(),
                    waystone.getPos().getX() + 0.5D,
                    waystone.getPos().getZ() + 0.5D,
                    ClientMapMarkers.WAYSTONE_TEXTURE,
                    ClientMapMarkers.Kind.WAYSTONE,
                    waystone.getWaystoneUid(),
                    -1,
                    name));
        }
        return new ArrayList<>(markers.values());
    }
}
