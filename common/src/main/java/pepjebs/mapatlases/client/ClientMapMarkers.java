package pepjebs.mapatlases.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.integration.WaystoneMapCompat;
import pepjebs.mapatlases.platform.Platform;
import pepjebs.mapatlases.utils.DeathPoint;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class ClientMapMarkers {

    public static final ResourceLocation DEATH_TEXTURE =
            MapAtlasesMod.res("textures/map_marker/pin.png");
    public static final ResourceLocation WAYSTONE_TEXTURE =
            MapAtlasesMod.res("textures/map_marker/waystones.png");

    public enum Kind {
        DEATH,
        WAYSTONE
    }

    public record Marker(ResourceKey<Level> dimension, double x, double z,
                         ResourceLocation texture, Kind kind, @Nullable UUID waystoneId,
                         @Nullable String name) {
    }

    private static List<Marker> waystones = List.of();
    @Nullable
    private static Marker death;
    private static int ticks;

    private ClientMapMarkers() {
    }

    public static void tick(ClientLevel level, Player player) {
        if (++ticks % 20 != 0) {
            return;
        }
        if (!Platform.isModLoaded("waystones")) {
            waystones = List.of();
            return;
        }
        try {
            waystones = WaystoneMapCompat.getActivatedMarkers(player);
        } catch (Throwable ignored) {
            waystones = List.of();
        }
    }

    public static void setDeathPoint(@Nullable DeathPoint point) {
        death = point == null ? null : new Marker(point.dimension(), point.x(), point.z(),
                DEATH_TEXTURE, Kind.DEATH, null, null);
    }

    public static void clear() {
        waystones = List.of();
        death = null;
    }

    public static List<Marker> markersFor(ResourceKey<Level> dimension) {
        List<Marker> result = new ArrayList<>();
        if (death != null && death.dimension().equals(dimension)) {
            result.add(death);
        }
        for (Marker marker : waystones) {
            if (marker.dimension().equals(dimension)) {
                result.add(marker);
            }
        }
        return result;
    }
}
