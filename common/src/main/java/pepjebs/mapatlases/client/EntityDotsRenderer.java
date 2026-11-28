package pepjebs.mapatlases.client;

import net.minecraft.client.gui.GuiGraphics;

public final class EntityDotsRenderer {

    private EntityDotsRenderer() {
    }

    public static void render(GuiGraphics graphics, double centerX, double centerZ,
                              double worldPerPixel, float screenCenterX, float screenCenterY,
                              float halfWidth, float halfHeight, int iconSize) {
        for (EntityDotTracker.Dot dot : EntityDotTracker.dots()) {
            double px = screenCenterX + (dot.x() - centerX) / worldPerPixel;
            double py = screenCenterY + (dot.z() - centerZ) / worldPerPixel;
            if (px < screenCenterX - halfWidth || px > screenCenterX + halfWidth
                    || py < screenCenterY - halfHeight || py > screenCenterY + halfHeight) {
                continue;
            }
            int x = (int) Math.floor(px) - iconSize / 2;
            int y = (int) Math.floor(py) - iconSize / 2;
            graphics.blit(dot.type().texture(), x, y, iconSize, iconSize, 0, 0, 8, 8, 8, 8);
        }
    }
}
