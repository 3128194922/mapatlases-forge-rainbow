package pepjebs.mapatlases.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.joml.Matrix4f;
import pepjebs.mapatlases.client.screen.AtlasOverviewScreen;
import pepjebs.mapatlases.config.MapAtlasesClientConfig;
import pepjebs.mapatlases.item.MapAtlasItem;
import pepjebs.mapatlases.map_collection.IMapCollection;
import pepjebs.mapatlases.utils.MapDataHolder;
import pepjebs.mapatlases.utils.Slice;
import pepjebs.mapatlases.utils.WaypointPins;

import java.util.ArrayList;
import java.util.List;

public class AtlasInHandRenderer {

    private static final RenderType MAP_BACKGROUND = RenderType.text(new ResourceLocation("textures/map/map_background.png"));
    private static final RenderType MAP_BACKGROUND_CHECKERBOARD = RenderType.text(new ResourceLocation("textures/map/map_background_checkerboard.png"));
    private static final float MAP_PRE_ROT_SCALE = 0.38F;
    private static final float MAP_GLOBAL_X_POS = -0.5F;
    private static final float MAP_GLOBAL_Y_POS = -0.5F;
    private static final float MAP_GLOBAL_Z_POS = 0.0F;
    private static final float MAP_FINAL_SCALE = 0.0078125F;
    private static final int MAP_BORDER = 7;
    private static final int MAP_HEIGHT = 128;
    private static final int MAP_WIDTH = 128;

    public static void render(PoseStack pPoseStack, MultiBufferSource pBuffer, int pCombinedLight, ItemStack pStack, Minecraft mc) {
        if (mc.screen instanceof AtlasOverviewScreen) return;
        if (mc.player == null || mc.level == null) return;

        Player player = mc.player;
        IMapCollection maps = MapAtlasItem.getMaps(pStack, mc.level);
        maps.addNotSynced(mc.level);
        Slice slice = MapAtlasItem.getSelectedSlice(pStack, mc.level.dimension());
        MapDataHolder state = maps.getClosest(player, slice);
        if (state == null) return;

        MapAtlasesClient.setIsDrawingAtlas(true);
        pPoseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        pPoseStack.mulPose(Axis.ZP.rotationDegrees(180.0F));
        pPoseStack.scale(MAP_PRE_ROT_SCALE, MAP_PRE_ROT_SCALE, MAP_PRE_ROT_SCALE);
        pPoseStack.translate(MAP_GLOBAL_X_POS, MAP_GLOBAL_Y_POS, MAP_GLOBAL_Z_POS);
        pPoseStack.scale(MAP_FINAL_SCALE, MAP_FINAL_SCALE, MAP_FINAL_SCALE);

        MapItemSavedData data = state.data;
        int light = pCombinedLight;
        VertexConsumer vertexconsumer = pBuffer.getBuffer(data == null ? MAP_BACKGROUND : MAP_BACKGROUND_CHECKERBOARD);
        Matrix4f matrix4f = pPoseStack.last().pose();
        vertexconsumer.vertex(matrix4f, -MAP_BORDER, MAP_HEIGHT + MAP_BORDER, 0.0F).color(255, 255, 255, 255).uv(0.0F, 1.0F).uv2(light).endVertex();
        vertexconsumer.vertex(matrix4f, MAP_WIDTH + MAP_BORDER, MAP_HEIGHT + MAP_BORDER, 0.0F).color(255, 255, 255, 255).uv(1.0F, 1.0F).uv2(light).endVertex();
        vertexconsumer.vertex(matrix4f, MAP_WIDTH + MAP_BORDER, -MAP_BORDER, 0.0F).color(255, 255, 255, 255).uv(1.0F, 0.0F).uv2(light).endVertex();
        vertexconsumer.vertex(matrix4f, -MAP_BORDER, -MAP_BORDER, 0.0F).color(255, 255, 255, 255).uv(0.0F, 0.0F).uv2(light).endVertex();
        if (data != null) {
            List<java.util.Map.Entry<String, MapDecoration>> waypoints = new ArrayList<>();
            for (var entry : data.decorations.entrySet()) {
                if (WaypointPins.isWaypoint(entry.getKey(), entry.getValue())) {
                    waypoints.add(entry);
                }
            }
            waypoints.forEach(entry -> data.decorations.remove(entry.getKey()));
            try {
                mc.gameRenderer.getMapRenderer().render(pPoseStack, pBuffer, state.id, data, false, light);
                MapMarkerRenderer.render(pPoseStack, pBuffer, data, light, 1.0F, -0.03F, 0.0F);
                renderWaypointPins(pPoseStack, pBuffer, waypoints);
                renderEntityDots(pPoseStack, pBuffer, data);
                renderWasd(pPoseStack, pBuffer, light, mc);
            } finally {
                waypoints.forEach(entry -> data.decorations.put(entry.getKey(), entry.getValue()));
            }
        }

        MapAtlasesClient.setIsDrawingAtlas(false);
    }

    private static void renderEntityDots(PoseStack poseStack, MultiBufferSource buffer, MapItemSavedData data) {
        if (!MapAtlasesClientConfig.entityDots.get() || EntityDotTracker.dots().isEmpty()) {
            return;
        }
        Matrix4f matrix = poseStack.last().pose();
        double blocksPerPixel = 1 << data.scale;
        for (EntityDotTracker.Dot dot : EntityDotTracker.dots()) {
            double px = 64.0 + (dot.x() - data.centerX) / blocksPerPixel;
            double py = 64.0 + (dot.z() - data.centerZ) / blocksPerPixel;
            if (px < 0 || px > MAP_WIDTH || py < 0 || py > MAP_HEIGHT) {
                continue;
            }
            float x0 = (float) (px - 4.0);
            float y0 = (float) (py - 4.0);
            float x1 = x0 + 8.0F;
            float y1 = y0 + 8.0F;
            VertexConsumer vertexConsumer = buffer.getBuffer(RenderType.text(dot.type().texture()));
            vertexConsumer.vertex(matrix, x0, y1, -1.0F).color(255, 255, 255, 255)
                    .uv(0.0F, 1.0F).uv2(LightTexture.FULL_BRIGHT).endVertex();
            vertexConsumer.vertex(matrix, x1, y1, -1.0F).color(255, 255, 255, 255)
                    .uv(1.0F, 1.0F).uv2(LightTexture.FULL_BRIGHT).endVertex();
            vertexConsumer.vertex(matrix, x1, y0, -1.0F).color(255, 255, 255, 255)
                    .uv(1.0F, 0.0F).uv2(LightTexture.FULL_BRIGHT).endVertex();
            vertexConsumer.vertex(matrix, x0, y0, -1.0F).color(255, 255, 255, 255)
                    .uv(0.0F, 0.0F).uv2(LightTexture.FULL_BRIGHT).endVertex();
        }
    }

    private static void renderWaypointPins(PoseStack poseStack, MultiBufferSource buffer,
                                           List<java.util.Map.Entry<String, MapDecoration>> waypoints) {
        Matrix4f matrix = poseStack.last().pose();
        for (var entry : waypoints) {
            MapDecoration decoration = entry.getValue();
            float x = 64.0F + decoration.getX() / 2.0F - 4.0F;
            float y = 64.0F + decoration.getY() / 2.0F - 4.0F;
            VertexConsumer consumer = buffer.getBuffer(RenderType.text(
                    WaypointPins.colorForDecoration(entry.getKey(), decoration).texture()));
            consumer.vertex(matrix, x, y + 8.0F, -1.0F).color(255, 255, 255, 255)
                    .uv(0.0F, 1.0F).uv2(LightTexture.FULL_BRIGHT).endVertex();
            consumer.vertex(matrix, x + 8.0F, y + 8.0F, -1.0F).color(255, 255, 255, 255)
                    .uv(1.0F, 1.0F).uv2(LightTexture.FULL_BRIGHT).endVertex();
            consumer.vertex(matrix, x + 8.0F, y, -1.0F).color(255, 255, 255, 255)
                    .uv(1.0F, 0.0F).uv2(LightTexture.FULL_BRIGHT).endVertex();
            consumer.vertex(matrix, x, y, -1.0F).color(255, 255, 255, 255)
                    .uv(0.0F, 0.0F).uv2(LightTexture.FULL_BRIGHT).endVertex();
        }
    }

    private static void renderWasd(PoseStack poseStack, MultiBufferSource buffer, int light, Minecraft mc) {
        Font font = mc.font;
        float scale = 2.0f;
        float margin = 5.0f;
        float glyphHeight = font.lineHeight * scale;
        drawWasd(poseStack, buffer, light, font, "W", 64.0f, margin, scale, true);
        drawWasd(poseStack, buffer, light, font, "S", 64.0f, MAP_HEIGHT - margin - glyphHeight, scale, true);
        drawWasd(poseStack, buffer, light, font, "A", margin, 64.0f - glyphHeight / 2.0f, scale, false);
        drawWasd(poseStack, buffer, light, font, "D",
                MAP_WIDTH - margin - font.width("D") * scale, 64.0f - glyphHeight / 2.0f, scale, false);
    }

    private static void drawWasd(PoseStack poseStack, MultiBufferSource buffer, int light, Font font,
                                 String text, float x, float y, float scale, boolean centered) {
        poseStack.pushPose();
        poseStack.translate(x, y, -2.0F);
        poseStack.scale(scale, scale, 1.0F);
        font.drawInBatch(text, centered ? -font.width(text) / 2.0f : 0.0F, 0.0F, 0xFFFFFFFF,
                true, poseStack.last().pose(), buffer, Font.DisplayMode.NORMAL, 0, light);
        poseStack.popPose();
    }
}
