package pepjebs.mapatlases.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.joml.Matrix4f;

public final class MapMarkerRenderer {

    private MapMarkerRenderer() {
    }

    public static void render(PoseStack poseStack, MultiBufferSource buffers,
                              MapItemSavedData data, int light, float scale, float z,
                              float labelFactor) {
        if (scale <= 0.0F) {
            return;
        }
        int mapScale = 1 << data.scale;
        float size = 8.0F * scale;
        float half = size / 2.0F;
        Matrix4f matrix = poseStack.last().pose();
        for (ClientMapMarkers.Marker marker : ClientMapMarkers.markersFor(data.dimension)) {
            float px = 64.0F + (float) ((marker.x() - data.centerX) / mapScale);
            float py = 64.0F + (float) ((marker.z() - data.centerZ) / mapScale);
            if (px < -half || py < -half || px > 128.0F + half || py > 128.0F + half) {
                continue;
            }
            float x0 = px - half;
            float y0 = py - half;
            VertexConsumer consumer = buffers.getBuffer(RenderType.text(marker.texture()));
            consumer.vertex(matrix, x0, y0 + size, z).color(255, 255, 255, 255)
                    .uv(0.0F, 1.0F).uv2(light).endVertex();
            consumer.vertex(matrix, x0 + size, y0 + size, z).color(255, 255, 255, 255)
                    .uv(1.0F, 1.0F).uv2(light).endVertex();
            consumer.vertex(matrix, x0 + size, y0, z).color(255, 255, 255, 255)
                    .uv(1.0F, 0.0F).uv2(light).endVertex();
            consumer.vertex(matrix, x0, y0, z).color(255, 255, 255, 255)
                    .uv(0.0F, 0.0F).uv2(light).endVertex();

            String label = marker.kind() == ClientMapMarkers.Kind.DEATH
                    ? Component.translatable("message.map_atlases.death.marker").getString()
                    : marker.name();
            if (label != null && !label.isBlank()) {
                renderLabel(poseStack, buffers, label, px, py + half + 1.0F, z - 0.01F, labelFactor);
            }
        }
    }

    /**
     * Draws a label in the map render space while keeping the text at screen size.
     * The pose stack is expected to already be in the 0..128 map texture space.
     */
    public static void renderLabel(PoseStack poseStack, MultiBufferSource buffers, String text,
                                   float x, float y, float z, float factor) {
        if (factor <= 0.01F) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        Matrix4f matrix = poseStack.last().pose();
        float magnitude = (float) Math.sqrt(matrix.m00() * matrix.m00()
                + matrix.m10() * matrix.m10());
        if (magnitude <= 0.0001F) {
            return;
        }
        float inverse = factor / magnitude;
        poseStack.pushPose();
        poseStack.translate(x, y, z);
        poseStack.scale(inverse, inverse, 1.0F);
        drawNameTag(poseStack, buffers, text, -font.width(text) / 2.0F, 0.0F);
        poseStack.popPose();
    }

    /**
     * Vanilla name-tag styling: white text with the same translucent black background
     * used by entity name tags. Coordinates are the top-left corner of the text.
     */
    public static void drawNameTag(PoseStack poseStack, MultiBufferSource buffers, String text,
                                   float x, float y) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        int background = (int) (mc.options.getBackgroundOpacity(0.25F) * 255.0F) << 24;
        font.drawInBatch(text, x, y, 0xFFFFFFFF, false, poseStack.last().pose(), buffers,
                Font.DisplayMode.NORMAL, background, LightTexture.FULL_BRIGHT);
    }
}
