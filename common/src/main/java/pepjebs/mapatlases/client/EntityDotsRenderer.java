package pepjebs.mapatlases.client;

import net.minecraft.client.gui.GuiGraphics;

public final class EntityDotsRenderer {

    private static final int DOT_COLOR = 0xFFE04040;

    private EntityDotsRenderer() {
    }

    public static void render(GuiGraphics graphics, double centerX, double centerZ,
                              double worldPerPixel, float screenCenterX, float screenCenterY,
                              float halfWidth, float halfHeight) {
        for (EntityDotTracker.Dot dot : EntityDotTracker.dots()) {
            double px = screenCenterX + (dot.x() - centerX) / worldPerPixel;
            double py = screenCenterY + (dot.z() - centerZ) / worldPerPixel;
            if (px < screenCenterX - halfWidth || px > screenCenterX + halfWidth
                    || py < screenCenterY - halfHeight || py > screenCenterY + halfHeight) {
                continue;
            }
            int x = (int) Math.floor(px);
            int y = (int) Math.floor(py);
            graphics.fill(x - 1, y - 1, x + 1, y + 1, DOT_COLOR);
        }
    }
}
