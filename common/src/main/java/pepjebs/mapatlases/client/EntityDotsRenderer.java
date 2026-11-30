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
                              float labelScale, float rotationDegrees, boolean rotate) {
        double cos = 1.0D;
        double sin = 0.0D;
        if (rotate) {
            double radians = Math.toRadians(rotationDegrees);
            cos = Math.cos(radians);
            sin = Math.sin(radians);
        }
        for (EntityDotTracker.Dot dot : EntityDotTracker.dots()) {
            double dx = (dot.x() - centerX) / worldPerPixel;
            double dz = (dot.z() - centerZ) / worldPerPixel;
            // 小地图开启“随玩家旋转”时，地图平面整体旋转；标记必须用同一个角度，
            // 否则会按正北方向摆放，看起来像“小地图偏移”。
            double px = screenCenterX + dx * cos - dz * sin;
            double py = screenCenterY + dx * sin + dz * cos;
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
                MapMarkerRenderer.drawNameTag(pose, graphics.bufferSource(), name,
                        -font.width(name) / 2.0F, -font.lineHeight);
                pose.popPose();
            }
        }
    }
}
