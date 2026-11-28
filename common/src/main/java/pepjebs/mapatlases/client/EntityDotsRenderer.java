package pepjebs.mapatlases.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

public final class EntityDotsRenderer {

    private EntityDotsRenderer() {
    }

    public static void render(GuiGraphics graphics, double centerX, double centerZ,
                              double worldPerPixel, float screenCenterX, float screenCenterY,
                              float halfWidth, float halfHeight, int iconSize,
                              float labelScale) {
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
            String name = dot.name();
            if (name != null && !name.isBlank()) {
                Font font = Minecraft.getInstance().font;
                PoseStack pose = graphics.pose();
                pose.pushPose();
                pose.translate(px, py - iconSize / 2.0, 6);
                pose.scale(labelScale, labelScale, 1);
                graphics.drawString(font, name, -font.width(name) / 2, -font.lineHeight,
                        0xFFFFFFFF, true);
                pose.popPose();
            }
        }
    }
}
