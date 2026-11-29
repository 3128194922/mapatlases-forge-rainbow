package pepjebs.mapatlases.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import pepjebs.mapatlases.config.MapAtlasesClientConfig;

import java.util.ArrayList;
import java.util.List;

/**
 * Collects nearby living entities for the big map / minimap markers.
 */
public final class EntityDotTracker {

    public record Dot(double x, double z, EntityMarkerType type, String name) {
    }

    private static List<Dot> dots = List.of();
    private static int ticks;

    private EntityDotTracker() {
    }

    public static void tick(ClientLevel level, Player player) {
        if (!MapAtlasesClient.isEntityDotsVisible() || !MapAtlasesClientConfig.entityDots.get()) {
            if (!dots.isEmpty()) {
                dots = List.of();
            }
            return;
        }
        if (++ticks % 10 != 0) {
            return;
        }
        int radius = MapAtlasesClientConfig.entityDotsRadius.get();
        List<Dot> found = new ArrayList<>();
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(radius))) {
            if (entity == player || !entity.isAlive()) {
                continue;
            }
            String name = entity.hasCustomName() && entity.getCustomName() != null
                    ? entity.getCustomName().getString()
                    : null;
            found.add(new Dot(entity.getX(), entity.getZ(), EntityMarkerType.of(entity), name));
        }
        dots = found;
    }

    public static List<Dot> dots() {
        return dots;
    }
}
