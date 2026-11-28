package pepjebs.mapatlases.client;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import pepjebs.mapatlases.networking.C2SDeathTeleportPacket;
import pepjebs.mapatlases.networking.C2SWaystoneTeleportPacket;
import pepjebs.mapatlases.networking.MapAtlasesNetworking;

public final class MapMarkerClickHandler {

    private static final double CLICK_DISTANCE_SQR = 6.0D * 6.0D;

    private MapMarkerClickHandler() {
    }

    @Nullable
    public static ClientMapMarkers.Marker findMarker(ResourceKey<Level> dimension,
                                                    double mouseX, double mouseY,
                                                    double centerX, double centerZ,
                                                    double worldPerPixel,
                                                    double screenCenterX, double screenCenterY) {
        ClientMapMarkers.Marker best = null;
        double bestDistance = CLICK_DISTANCE_SQR;
        for (ClientMapMarkers.Marker marker : ClientMapMarkers.markersFor(dimension)) {
            double px = screenCenterX + (marker.x() - centerX) / worldPerPixel;
            double py = screenCenterY + (marker.z() - centerZ) / worldPerPixel;
            double distance = (px - mouseX) * (px - mouseX) + (py - mouseY) * (py - mouseY);
            if (distance <= bestDistance) {
                bestDistance = distance;
                best = marker;
            }
        }
        return best;
    }

    public static boolean tryClick(Player player, ResourceKey<Level> dimension,
                                   double mouseX, double mouseY,
                                   double centerX, double centerZ,
                                   double worldPerPixel,
                                   double screenCenterX, double screenCenterY) {
        ClientMapMarkers.Marker best = findMarker(dimension, mouseX, mouseY, centerX, centerZ,
                worldPerPixel, screenCenterX, screenCenterY);
        if (best == null) {
            return false;
        }
        if (best.kind() == ClientMapMarkers.Kind.DEATH) {
            MapAtlasesNetworking.CHANNEL.sendToServer(new C2SDeathTeleportPacket(best.deathIndex()));
        } else if (best.waystoneId() != null) {
            MapAtlasesNetworking.CHANNEL.sendToServer(
                    new C2SWaystoneTeleportPacket(best.waystoneId()));
        }
        return true;
    }
}
