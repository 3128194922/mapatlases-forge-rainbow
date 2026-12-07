package pepjebs.mapatlases.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.datafixers.util.Pair;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ColumnPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.integration.ImmediatelyFastCompat;
import pepjebs.mapatlases.utils.MapDataHolder;
import pepjebs.mapatlases.utils.MapType;
import pepjebs.mapatlases.utils.WaypointPins;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static pepjebs.mapatlases.client.MapAtlasesClient.MAP_BORDER_TEXTURE;
import static pepjebs.mapatlases.client.MapAtlasesClient.MAP_HOVERED_TEXTURE;

public abstract class AbstractAtlasWidget {

    public static final int MAP_DIMENSION = 128;

    //internally controls how many maps are displayed
    protected final int atlasesCount;
    protected int mapBlocksSize;
    protected MapDataHolder mapWherePlayerIs;

    protected boolean followingPlayer = true;
    protected double currentXCenter;
    protected double currentZCenter;
    protected float zoomLevel = 3;

    protected boolean rotatesWithPlayer = false;
    /**
     * 本帧用于地图旋转的朝向（度）。{@code NaN} 表示回退到 {@code player.getYRot()}。
     * HUD 会写入 partialTick 插值后的朝向，避免地图比玩家箭头/标记慢一 tick。
     */
    protected float renderYaw = Float.NaN;
    protected boolean drawBigPlayerMarker = true;
    protected float markerLabelFactor = 1.0F;

    private final List<Matrix4f> outlineNormal = new ArrayList<>();
    private final List<Matrix4f> outlineSelected = new ArrayList<>();
    private final List<Map.Entry<String, MapDecoration>> scratchRemoved = new ArrayList<>();
    private final List<Map.Entry<String, MapDecoration>> scratchAdded = new ArrayList<>();
    private final List<Map.Entry<String, MapDecoration>> scratchWaypoints = new ArrayList<>();

    protected AbstractAtlasWidget(int atlasesCount) {
        this.atlasesCount = atlasesCount;
    }

    protected void initialize( MapDataHolder newCenter) {
        if (mapWherePlayerIs == null || !mapWherePlayerIs.slice.isSameGroup(newCenter.slice)) {
            this.zoomLevel = atlasesCount * newCenter.type.getDefaultZoomFactor();
        }
        this.mapWherePlayerIs = newCenter;
        this.mapBlocksSize = (1 << mapWherePlayerIs.data.scale) * MAP_DIMENSION;

        this.currentXCenter = mapWherePlayerIs.data.centerX;
        this.currentZCenter = mapWherePlayerIs.data.centerZ;
    }

    public void drawAtlas(GuiGraphics graphics, int x, int y, int width, int height,
                          Player player, float zoomLevelDim, boolean showBorders, MapType type, int light,
                          @Nullable MapItemSavedData selectedKey) {

        MapAtlasesClient.setIsDrawingAtlas(true);
        this.markerLabelFactor = width >= 160 ? 1.0F : 0.8F;

        PoseStack poseStack = graphics.pose();
        poseStack.pushPose();

        float widgetScale = width / (float) (atlasesCount * MAP_DIMENSION);
        float zoomScale = atlasesCount / zoomLevelDim;

        int intXCenter = (int) (currentXCenter);
        int intZCenter = (int) (currentZCenter);
        int scaleIndex = mapBlocksSize / MAP_DIMENSION;

        ColumnPos c = type.getCenter(intXCenter, intZCenter, mapBlocksSize);
        int centerMapX = c.x();
        int centerMapZ = c.z();

        //translate to center
        poseStack.translate(x + width / 2f, y + height / 2f, 0);
        //widget scale + zoom

        poseStack.scale(widgetScale * zoomScale, widgetScale * zoomScale, -1);

        // Draw maps, putting active map in middle of grid

        MultiBufferSource.BufferSource vcp = graphics.bufferSource();

        outlineNormal.clear();
        outlineSelected.clear();
        Pair<List<Matrix4f>,List<Matrix4f>> outlineHack = Pair.of(outlineNormal, outlineSelected);

        applyScissors(graphics, x, y, (x + width), (y + height));

        double mapCenterOffsetX = currentXCenter - centerMapX;
        double mapCenterOffsetZ = currentZCenter - centerMapZ;

        //zoom leve is essentially maps on screen
        //dont ask me why all this stuff is like that

        if (rotatesWithPlayer) {
            float yaw = Float.isNaN(renderYaw) ? player.getYRot() : renderYaw;
            poseStack.mulPose(Axis.ZP.rotationDegrees(180 - yaw));
        }
        poseStack.translate(-mapCenterOffsetX / scaleIndex, -mapCenterOffsetZ / scaleIndex, 0);

        //grid side len
        double sideLength = mapBlocksSize * zoomScale;
        //radius of widget
        int radius = (int) (mapBlocksSize * atlasesCount * 0.71f); // radius using hyp

        // Calculate the distance from the circle's center to the center of each grid square
        int o = Mth.ceil(zoomLevelDim);
        double maxDist = rotatesWithPlayer ?
                Mth.square(radius + (sideLength * 0.71)) :
                (o + 1) * sideLength * 0.5;

        for (int i = o; i >= -o; i--) {
            for (int j = o; j >= -o; j--) {
                double gridCenterI = i * sideLength;
                double gridCenterJ = j * sideLength;

                boolean shouldDraw;
                // Calculate the distance between the grid square center and the circle's center
                if (rotatesWithPlayer) {
                    double distance = Mth.lengthSquared(
                            gridCenterI - mapCenterOffsetZ * zoomScale,
                            gridCenterJ - mapCenterOffsetX * zoomScale);
                    //circle dist
                    shouldDraw = (distance <= maxDist);
                } else {
                    //square dist
                    shouldDraw = Math.abs(gridCenterI - mapCenterOffsetZ * zoomScale) < maxDist &&
                            Math.abs(gridCenterJ - mapCenterOffsetX * zoomScale) < maxDist;
                }
                if (shouldDraw) {
                    getAndDrawMap(player, poseStack, centerMapX, centerMapZ, vcp, outlineHack, i, j, light, selectedKey);
                }
            }
        }
        vcp.endBatch();

        if (showBorders) {

            if (MapAtlasesMod.IMMEDIATELY_FAST) ImmediatelyFastCompat.startBatching();

            VertexConsumer outlineVC = MAP_BORDER_TEXTURE.buffer(vcp, RenderType::text); //its already on block atlas
            //using this so we use mipmap
            for (var matrix4f : outlineHack.getFirst()) {
                drawOutline(matrix4f, outlineVC, 50);
            }
            VertexConsumer outlineVC2 = MAP_HOVERED_TEXTURE.buffer(vcp, RenderType::text); //its already on block atlas
            for (var matrix4f : outlineHack.getSecond()) {
                drawOutline(matrix4f, outlineVC2, 200);
            }
            vcp.endBatch();

            if (MapAtlasesMod.IMMEDIATELY_FAST) ImmediatelyFastCompat.endBatching();
        }

        poseStack.popPose();
        graphics.disableScissor();

        MapAtlasesClient.setIsDrawingAtlas(false);

    }

    private static void drawOutline(Matrix4f matrix4f, VertexConsumer outlineVC, int a) {
        //cause of vertex consumer chaining bug...
        float zOffset = -0.01F;
        outlineVC.vertex(matrix4f, 0.0F, 128.0F, zOffset).color(255, 255, 255, a);
        outlineVC.uv(0.0F, 1.0F)
                .uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
        outlineVC.vertex(matrix4f, 128.0F, 128.0F, zOffset).color(255, 255, 255, a);
        outlineVC.uv(1.0F, 1.0F)
                .uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
        outlineVC.vertex(matrix4f, 128.0F, 0.0F, zOffset).color(255, 255, 255, a);
        outlineVC.uv(1.0F, 0.0F)
                .uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
        outlineVC.vertex(matrix4f, 0.0F, 0.0F, zOffset).color(255, 255, 255, a);
        outlineVC.uv(0.0F, 0.0F)
                .uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
    }

    protected void applyScissors(GuiGraphics graphics, int x, int y, int x1, int y1) {
        graphics.enableScissor(x, y, x1, y1);
    }

    //TODO: in 1.21 refactor and render all at same time since its all a sprite
    private void getAndDrawMap(Player player, PoseStack poseStack, int centerMapX, int centerMapZ,
                               MultiBufferSource.BufferSource vcp,
                              Pair<List<Matrix4f>, List<Matrix4f>> outlineHack, int i, int j, int light,
                               @Nullable MapItemSavedData selectedData) {
        int reqXCenter = centerMapX + (j * mapBlocksSize);
        int reqZCenter = centerMapZ + (i * mapBlocksSize);
        MapDataHolder state = getMapWithCenter(reqXCenter, reqZCenter);
        if (state != null) {
            MapItemSavedData data = state.data;
            boolean drawPlayerIcons = !this.drawBigPlayerMarker && data.dimension.equals(player.level().dimension());
            // drawPlayerIcons = drawPlayerIcons && originalCenterMap == state.getSecond();
            this.drawMap(player, poseStack, vcp, outlineHack, i, j, state, drawPlayerIcons, light, selectedData);
        }
    }

    @Nullable
    public abstract MapDataHolder getMapWithCenter(int centerX, int centerZ);

    public void setFollowingPlayer(boolean followingPlayer) {
        this.followingPlayer = followingPlayer;
    }

    private void drawMap(
            Player player,
            PoseStack poseStack,
            MultiBufferSource.BufferSource vcp,
            Pair<List<Matrix4f>,List<Matrix4f>> outlineHack,
            int ix, int iy,
            MapDataHolder state,
            boolean drawPlayerIcons,
            int light,
            @Nullable MapItemSavedData selectedData
    ) {
        // Draw the map
        int curMapComponentX = (MAP_DIMENSION * iy) - MAP_DIMENSION / 2;
        int curMapComponentY = (MAP_DIMENSION * ix) - MAP_DIMENSION / 2;
        poseStack.pushPose();
        poseStack.translate(curMapComponentX, curMapComponentY, 0.0);

        // Remove the off-map player icons temporarily during render
        MapItemSavedData data = state.data;
        List<Map.Entry<String, MapDecoration>> removed = scratchRemoved;
        List<Map.Entry<String, MapDecoration>> added = scratchAdded;
        List<Map.Entry<String, MapDecoration>> waypoints = scratchWaypoints;
        removed.clear();
        added.clear();
        waypoints.clear();
        // Only remove the off-map icon if it's not the active map, or it's not the active dimension
        for (var e : data.decorations.entrySet()) {
            MapDecoration dec = e.getValue();
            MapDecoration.Type type = dec.getType();
            if (WaypointPins.isWaypoint(e.getKey(), dec)) {
                waypoints.add(e);
                removed.add(e);
                continue;
            }
            if (type == MapDecoration.Type.PLAYER_OFF_MAP || type == MapDecoration.Type.PLAYER_OFF_LIMITS) {
                if (data == mapWherePlayerIs.data && drawPlayerIcons) {
                    removed.add(e);
                    added.add(new AbstractMap.SimpleEntry<>(e.getKey(), new MapDecoration(MapDecoration.Type.PLAYER,
                            dec.getX(), dec.getY(), getPlayerMarkerRot(player), dec.getName())));
                } else removed.add(e);

            } else if (type == MapDecoration.Type.PLAYER) {
                if (!drawPlayerIcons || data != mapWherePlayerIs.data) {
                    removed.add(e);
                } else {
                    int i = 1 << data.scale;
                    float f = (float) (player.getX() - data.centerX) / i;
                    float f1 = (float) (player.getZ() - data.centerZ) / i;
                    byte b0 = (byte) ((int) ((f * 2.0F) + 0.5D));
                    byte b1 = (byte) ((int) ((f1 * 2.0F) + 0.5D));
                    added.add(new AbstractMap.SimpleEntry<>(e.getKey(), new MapDecoration(MapDecoration.Type.PLAYER,
                            b0, b1, getPlayerMarkerRot(player), dec.getName())));
                    //add accurate player
                }
            }
        }

        removed.forEach(d -> data.decorations.remove(d.getKey()));
        added.forEach(d -> data.decorations.put(d.getKey(), d.getValue()));

        try {
            light = MapAtlasesClient.debugIsMapUpdated(light, state.stringId);

            Minecraft.getInstance().gameRenderer.getMapRenderer()
                    .render(
                            poseStack,
                            vcp,
                            state.id,
                            data,
                            false,//(1+ix+iy)*50
                            light //
                    );

            MapMarkerRenderer.render(poseStack, vcp, data, light,
                    MapAtlasesClient.getDecorationScale(), -0.025F, markerLabelFactor);
            for (var waypoint : waypoints) {
                drawWaypointPin(poseStack, vcp, waypoint.getKey(), waypoint.getValue(), markerLabelFactor);
            }

            if (state.data == selectedData) {
                outlineHack.getSecond().add(new Matrix4f(poseStack.last().pose()));
            } else {
                outlineHack.getFirst().add(new Matrix4f(poseStack.last().pose()));
            }
        } finally {
            // Never leave the shared MapItemSavedData without its decorations if a
            // renderer throws: the client would otherwise lose the markers for good.
            for (Map.Entry<String, MapDecoration> e : removed) {
                data.decorations.put(e.getKey(), e.getValue());
            }
        }

        poseStack.popPose();
    }

    private static void drawWaypointPin(PoseStack poseStack, MultiBufferSource.BufferSource buffers,
                                        String key, MapDecoration decoration, float labelFactor) {
        WaypointPins.Color color = WaypointPins.colorForDecoration(key, decoration);
        float size = 8.0F * MapAtlasesClient.getDecorationScale();
        float half = size / 2.0F;
        float x = 64.0F + decoration.getX() / 2.0F - half;
        float y = 64.0F + decoration.getY() / 2.0F - half;
        float z = -0.03F;
        Matrix4f matrix = poseStack.last().pose();
        VertexConsumer consumer = buffers.getBuffer(RenderType.text(color.texture()));
        consumer.vertex(matrix, x, y + size, z).color(255, 255, 255, 255)
                .uv(0.0F, 1.0F).uv2(LightTexture.FULL_BRIGHT).endVertex();
        consumer.vertex(matrix, x + size, y + size, z).color(255, 255, 255, 255)
                .uv(1.0F, 1.0F).uv2(LightTexture.FULL_BRIGHT).endVertex();
        consumer.vertex(matrix, x + size, y, z).color(255, 255, 255, 255)
                .uv(1.0F, 0.0F).uv2(LightTexture.FULL_BRIGHT).endVertex();
        consumer.vertex(matrix, x, y, z).color(255, 255, 255, 255)
                .uv(0.0F, 0.0F).uv2(LightTexture.FULL_BRIGHT).endVertex();

        String label = customPinName(decoration);
        if (label != null) {
            MapMarkerRenderer.renderLabel(poseStack, buffers, label,
                    x + half, y + size + 1.0F, z - 0.01F, labelFactor);
        }
    }

    @Nullable
    private static String customPinName(MapDecoration decoration) {
        Component name = decoration.getName();
        if (name == null) {
            return null;
        }
        if (name.getContents() instanceof TranslatableContents translatable
                && translatable.getKey().startsWith("message.map_atlases.pin.")) {
            return null;
        }
        String text = name.getString().trim();
        return text.isEmpty() ? null : text;
    }

    private static byte getPlayerMarkerRot(Player p) {
        float pRotation = p.getYRot();
        pRotation += pRotation < 0.0D ? -8.0D : 8.0D;
        return (byte) ((int) (pRotation * 16.0D / 360.0D));
    }

    public static int round(int num, int mod) {
        //return Math.round((float) num / mod) * mod
        int t = num % mod;
        if (t < (int) Math.floor(mod / 2.0))
            return num - t;
        else
            return num + mod - t;
    }
}
