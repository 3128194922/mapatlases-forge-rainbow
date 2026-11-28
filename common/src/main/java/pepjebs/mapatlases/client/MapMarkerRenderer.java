package pepjebs.mapatlases.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.joml.Matrix4f;

public final class MapMarkerRenderer {

    private MapMarkerRenderer() {
    }

    public static void render(PoseStack poseStack, MultiBufferSource buffers,
                              MapItemSavedData data, int light, float scale, float z) {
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
        }
    }
}
