package pepjebs.mapatlases.client.screen;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ColumnPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import pepjebs.mapatlases.client.AbstractAtlasWidget;
import pepjebs.mapatlases.client.EntityDotsRenderer;
import pepjebs.mapatlases.client.MapMarkerClickHandler;
import pepjebs.mapatlases.client.MapAtlasesClient;
import pepjebs.mapatlases.client.ui.MapAtlasesHUD;
import pepjebs.mapatlases.config.MapAtlasesClientConfig;
import pepjebs.mapatlases.networking.C2SAddWaypointPacket;
import pepjebs.mapatlases.networking.C2SRemoveWaypointPacket;
import pepjebs.mapatlases.networking.MapAtlasesNetworking;
import pepjebs.mapatlases.platform.Platform;
import pepjebs.mapatlases.utils.MapDataHolder;
import pepjebs.mapatlases.utils.WaypointPins;

import static pepjebs.mapatlases.client.MapAtlasesClient.ATLAS_BACKGROUND_TEXTURE;
import static pepjebs.mapatlases.client.MapAtlasesClient.MAP_ICON_TEXTURE;

public class MapWidget extends AbstractAtlasWidget implements Renderable, GuiEventListener, NarratableEntry {

    private static final int PAN_BUCKET = 25;
    private static final int ZOOM_BUCKET = 2;

    private final AtlasOverviewScreen mapScreen;

    private final int x;
    private final int y;
    private final int width;
    private final int height;

    private float cumulativeZoomValue;
    private float cumulativeMouseX = 0;
    private float cumulativeMouseY = 0;

    private double targetXCenter;
    private double targetZCenter;
    private float targetZoomLevel;

    private boolean isHovered;
    private boolean pressed;
    private boolean dragged;
    private double dragDistance;
    private int pressButton;
    private double pressX;
    private double pressY;
    private float animationProgress = 0; //from zero to 1

    private float scaleAlpha = 0;
    @Nullable
    private PinNameBox pinNameBox;
    @Nullable
    private PendingPin pendingPin;

    private record PendingPin(int mapId, int x, int z, int color) {
    }

    public MapWidget(int x, int y, int width, int height, int atlasesCount,
                     AtlasOverviewScreen screen, MapDataHolder originalCenterMap) {
        super(atlasesCount);
        initialize(originalCenterMap);
        this.targetZoomLevel = zoomLevel;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;

        this.mapScreen = screen;
        this.drawBigPlayerMarker = false;

        var player = Minecraft.getInstance().player;
        this.currentXCenter = player.getX();
        this.currentZCenter = player.getZ();
    }

    @Override
    protected void applyScissors(GuiGraphics graphics, int x, int y, int x1, int y1) {
        var v = mapScreen.transformPos(x, y);
        var v2 = mapScreen.transformPos(x1, y1);
        super.applyScissors(graphics, (int) v.x, (int) v.y, (int) v2.x, (int) v2.y);
    }

    @Override
    public void render(GuiGraphics graphics, int pMouseX, int pMouseY, float pPartialTick) {

        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null) return;


        this.isHovered = isMouseOver(pMouseX, pMouseY);

        // Handle zooming markers hack
        MapAtlasesClient.setDecorationsScale(zoomLevel * (float) (double) MapAtlasesClientConfig.worldMapDecorationScale.get());
        MapAtlasesClient.setDecorationsTextScale(zoomLevel * (float) (double) MapAtlasesClientConfig.worldMapDecorationTextScale.get());

        MapItemSavedData hoveredData = null;
        if (mapScreen.isShearing()) {
            ColumnPos pos = getHoveredPos(pMouseX, pMouseY);
            var d = mapScreen.findMapContaining(pos.x(), pos.z());
            hoveredData = d != null ? d.data : null;
        }
        this.drawAtlas(graphics, x, y, width, height, player, zoomLevel,
                MapAtlasesClientConfig.worldMapBorder.get(), mapScreen.getSelectedSlice().type(),
                LightTexture.FULL_BRIGHT, hoveredData);

        MapAtlasesClient.setDecorationsScale(1);
        MapAtlasesClient.setDecorationsTextScale(1);

        if (MapAtlasesClientConfig.entityDots.get()) {
            PoseStack poseStack = graphics.pose();
            poseStack.pushPose();
            poseStack.translate(0, 0, 3);
            double worldPerPixel = zoomLevel * mapBlocksSize / (double) width;
            EntityDotsRenderer.render(graphics, currentXCenter, currentZCenter, worldPerPixel,
                    x + width / 2f, y + height / 2f, width / 2f, height / 2f, 4,
                    0.85F / mapScreen.globalScale, 0.0F, false);
            poseStack.popPose();
        }


        mapScreen.updateVisibleDecoration((int) currentXCenter, (int) currentZCenter,
                (zoomLevel / 2) * mapBlocksSize, followingPlayer);

        if (isHovered && mapScreen.isShearing()) {
            PoseStack poseStack = graphics.pose();
            poseStack.pushPose();
            poseStack.translate(pMouseX - 2.5f, pMouseY - 2.5f, 10);
            graphics.blit(ATLAS_BACKGROUND_TEXTURE, 0, 0,
                    63, 172, 8, 8);
            poseStack.popPose();
        }

        if (this.isHovered && !mapScreen.isEditingText()) {
            this.renderPositionText(graphics, mc.font, pMouseX, pMouseY);

            double worldPerPixel = zoomLevel * mapBlocksSize / (double) width;
            if (MapMarkerClickHandler.findMarker(mapScreen.getSelectedSlice().dimension(),
                    pMouseX, pMouseY, currentXCenter, currentZCenter, worldPerPixel,
                    x + width / 2.0, y + height / 2.0) != null) {
                graphics.renderTooltip(mc.font,
                        Component.translatable("tooltip.map_atlases.click_to_teleport"),
                        pMouseX, pMouseY);
            }
            if (Platform.isDev()) {
                ColumnPos pos = getHoveredPos(pMouseX, pMouseY);
                var d = mapScreen.findMapContaining(pos.x(), pos.z());
                if (d != null) {
                    MapAtlasesHUD.drawScaledComponent(
                            graphics, mc.font, x, y + height + 8 + 10, "Map: " + d.id, 1, width, width);
                }
            }
        }
        renderScaleText(graphics, mc);
        if (pinNameBox != null) {
            float inverse = mapScreen.globalScale > 0.001F ? 1.0F / mapScreen.globalScale : 1.0F;
            pinNameBox.render(graphics, pMouseX, pMouseY, pPartialTick, inverse);
        }
    }

    private void renderScaleText(GuiGraphics graphics, Minecraft mc) {
        boolean animation = zoomLevel != targetZoomLevel;
        if (animation || scaleAlpha != 0) {
            if (animation) scaleAlpha = 1;
            else {
                scaleAlpha = Math.max(0, scaleAlpha - 0.03f);
            }
            int a = (int) (scaleAlpha * 255);
            if (a > 10) {
                PoseStack poseStack = graphics.pose();
                poseStack.pushPose();
                poseStack.translate(0, 0, 4);
                graphics.drawString(mc.font,
                        Component.translatable("message.map_atlases.map_scale", String.format("%.1f", targetZoomLevel)),
                        x, y + height - 8, FastColor.ABGR32.color(a, 255, 255, 255));
                poseStack.popPose();
            }
        }
    }

    @Override
    public MapDataHolder getMapWithCenter(int centerX, int centerZ) {
        return mapScreen.findMapWithCenter(centerX, centerZ);
    }

    private void renderPositionText(GuiGraphics graphics, Font font, int mouseX, int mouseY) {
        if (!MapAtlasesClientConfig.drawWorldMapCoords.get()) return;
        ColumnPos pos = getHoveredPos(mouseX, mouseY);
        float textScaling = (float) (double) MapAtlasesClientConfig.worldMapCoordsScale.get();
        String coordsToDisplay = Component.translatable("message.map_atlases.coordinates", pos.x(), pos.z()).getString();
        MapAtlasesHUD.drawScaledComponent(
                graphics, font, x, y + height + 8, coordsToDisplay, textScaling, width, width);
    }


    @Override
    public boolean isMouseOver(double pMouseX, double pMouseY) {
        return pMouseX >= this.x && pMouseY >= this.y && pMouseX < (this.x + this.width) && pMouseY < (this.y + this.height);
    }

    @Override
    public boolean mouseDragged(double pMouseX, double pMouseY, int pButton, double deltaX, double deltaY) {
        if (pButton == 0) {
            dragDistance += Math.abs(deltaX) + Math.abs(deltaY);
            if (dragDistance < 3) {
                return true;
            }
            dragged = true;
            cumulativeMouseX += deltaX;
            cumulativeMouseY += deltaY;
            double newXCenter;
            double newZCenter;
            boolean discrete = !MapAtlasesClientConfig.worldMapSmoothPanning.get();
            if (discrete) {
                //discrete mode
                newXCenter = (int) (currentXCenter - (round((int) cumulativeMouseX, PAN_BUCKET) / PAN_BUCKET * mapBlocksSize));
                newZCenter = (int) (currentZCenter - (round((int) cumulativeMouseY, PAN_BUCKET) / PAN_BUCKET * mapBlocksSize));
            } else {
                newXCenter = (currentXCenter - cumulativeMouseX * zoomLevel * ((float) mapBlocksSize / (width * mapScreen.globalScale)));
                newZCenter = (currentZCenter - cumulativeMouseY * zoomLevel * ((float) mapBlocksSize / (width * mapScreen.globalScale)));
            }
            if (newXCenter != currentXCenter) {
                targetXCenter = newXCenter;
                if (!discrete) {
                    currentXCenter = targetXCenter;
                }
                cumulativeMouseX = 0;
            }
            if (newZCenter != currentZCenter) {
                targetZCenter = newZCenter;
                if (!discrete) {
                    currentZCenter = targetZCenter;
                }
                cumulativeMouseY = 0;
            }
            followingPlayer = false;
            return true;
        }
        return GuiEventListener.super.mouseDragged(pMouseX, pMouseY, pButton, deltaX, deltaY);
    }

    @Override
    public boolean mouseScrolled(double pMouseX, double pMouseY, double pDelta) {
        float minZoom = 0.5f;
        float maxZoom = 20;
        if ((pDelta < 0 && targetZoomLevel >= maxZoom) || (pDelta > 0 && targetZoomLevel <= minZoom)) {
            cumulativeZoomValue = 0;
            return false;
        }

        float zl;
        if (MapAtlasesClientConfig.worldMapSmoothZooming.get()) {
            float c = (float) (pDelta);
            double v = -c / 25d * MapAtlasesClientConfig.worldMapZoomScrollSpeed.get();
            if (Screen.hasShiftDown() || Screen.hasControlDown()) v *= 3;
            targetZoomLevel = Mth.clamp(targetZoomLevel + targetZoomLevel * (float) v, minZoom, maxZoom);
            zoomLevel = targetZoomLevel - 0.001f;
        } else {
            cumulativeZoomValue -= (float) pDelta;
            cumulativeZoomValue = Math.max(cumulativeZoomValue, 0);
            zl = round((int) cumulativeZoomValue, ZOOM_BUCKET) / ZOOM_BUCKET;
            zl = Math.max(zl, 0);
            float startZoom = 1;
            targetZoomLevel = Mth.clamp(startZoom + (2 * zl) + 1f, minZoom, maxZoom);
        }

        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int pButton) {
        if (pinNameBox != null) {
            if (pinNameBox.mouseClicked(mouseX, mouseY, pButton)) {
                return true;
            }
            if (pinNameBox.isActive()) {
                return true;
            }
        }
        if (isHovered) {
            if (mapScreen.isShearing()) {
                ColumnPos pos = getHoveredPos(mouseX, mouseY);
                mapScreen.shearMapAt(pos);
                mapScreen.getMinecraft().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.SHEEP_SHEAR, 1.7F, 2f));
            } else if (pButton == 0 || pButton == 1) {
                this.pressed = true;
                this.dragged = false;
                this.dragDistance = 0;
                this.pressButton = pButton;
                this.pressX = mouseX;
                this.pressY = mouseY;
            }
            return !mapScreen.isEditingText();
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (pressed && button == pressButton) {
            pressed = false;
            if (!dragged && button == 0) {
                double scale = zoomLevel * mapBlocksSize / (double) width;
                if (MapMarkerClickHandler.tryClick(mapScreen.getMinecraft().player,
                        mapScreen.getSelectedSlice().dimension(),
                        pressX, pressY, currentXCenter, currentZCenter, scale,
                        x + width / 2.0, y + height / 2.0)) {
                    return true;
                }
            }
            if (!dragged && MapAtlasesClientConfig.bigMapWaypoints.get()) {
                if (button == 0) {
                    addWaypoint(pressX, pressY);
                } else if (button == 1) {
                    removeWaypoint(pressX, pressY);
                }
            }
            return true;
        }
        return false;
    }

    private void addWaypoint(double mouseX, double mouseY) {
        ColumnPos pos = getHoveredPosExact(mouseX, mouseY);
        MapDataHolder holder = mapScreen.findMapContaining(pos.x(), pos.z());
        if (holder == null) return;
        if (pinNameBox == null) {
            pinNameBox = new PinNameBox(Minecraft.getInstance().font,
                    x + width / 2 - 60, y + height / 2 - 9, 120, 18,
                    this::sendPin, () -> pendingPin = null);
        }
        pendingPin = new PendingPin(holder.id, pos.x(), pos.z(), WaypointPins.selectedIndex());
        pinNameBox.begin();
    }

    private void sendPin(String name) {
        PendingPin pin = pendingPin;
        pendingPin = null;
        if (pin == null) return;
        MapAtlasesNetworking.CHANNEL.sendToServer(new C2SAddWaypointPacket(
                pin.mapId(), pin.x(), pin.z(), pin.color(), name));
        mapScreen.getMinecraft().getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvents.ITEM_FRAME_ADD_ITEM, 1.7F, 2f));
    }

    private void removeWaypoint(double mouseX, double mouseY) {
        ColumnPos pos = getHoveredPosExact(mouseX, mouseY);
        MapDataHolder holder = mapScreen.findMapContaining(pos.x(), pos.z());
        if (holder == null) return;

        int mapScale = 1 << holder.data.scale;
        double threshold = Math.max(12.0, mapBlocksSize / 16.0);
        double bestDistance = threshold * threshold;
        MapDecoration best = null;
        for (MapDecoration decoration : holder.data.decorations.values()) {
            if (decoration.getType() != MapDecoration.Type.TARGET_X) continue;
            double worldX = holder.data.centerX + decoration.getX() * mapScale / 2.0;
            double worldZ = holder.data.centerZ + decoration.getY() * mapScale / 2.0;
            double distance = Mth.square(worldX - pos.x()) + Mth.square(worldZ - pos.z());
            if (distance <= bestDistance) {
                bestDistance = distance;
                best = decoration;
            }
        }
        if (best != null) {
            MapAtlasesNetworking.CHANNEL.sendToServer(
                    new C2SRemoveWaypointPacket(holder.id, best.getX(), best.getY()));
            mapScreen.getMinecraft().getSoundManager().play(
                    SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.2F));
        }
    }

    @NotNull
    private ColumnPos getHoveredPos(double mouseX, double mouseY) {
        double wSize = zoomLevel;
        double hSize = zoomLevel * height / width;
        double atlasMapsRelativeMouseX = Mth.map(
                mouseX, x, x + width, -wSize, wSize);
        double atlasMapsRelativeMouseZ = Mth.map(
                mouseY, y, y + height, -hSize, hSize);
        int hackOffset = +3;
        return new ColumnPos(
                (int) (Math.floor(atlasMapsRelativeMouseX * (mapBlocksSize / 2.0)) + currentXCenter) + hackOffset,
                (int) (Math.floor(atlasMapsRelativeMouseZ * (mapBlocksSize / 2.0)) + currentZCenter) + hackOffset);
    }

    @NotNull
    private ColumnPos getHoveredPosExact(double mouseX, double mouseY) {
        double wSize = zoomLevel;
        double hSize = zoomLevel * height / width;
        double atlasMapsRelativeMouseX = Mth.map(mouseX, x, x + width, -wSize, wSize);
        double atlasMapsRelativeMouseZ = Mth.map(mouseY, y, y + height, -hSize, hSize);
        return new ColumnPos(
                (int) (Math.floor(atlasMapsRelativeMouseX * (mapBlocksSize / 2.0)) + currentXCenter),
                (int) (Math.floor(atlasMapsRelativeMouseZ * (mapBlocksSize / 2.0)) + currentZCenter));
    }

    @Override
    public void setFocused(boolean pFocused) {

    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (pinNameBox != null && pinNameBox.isActive()) {
            pinNameBox.keyPressed(keyCode, scanCode, modifiers);
            return true;
        }
        return false;
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        return pinNameBox != null && pinNameBox.charTyped(codePoint, modifiers);
    }

    public boolean isEditingText() {
        return pinNameBox != null && pinNameBox.isActive();
    }

    @Override
    public boolean isFocused() {
        return true;
    }

    @Override
    public NarrationPriority narrationPriority() {
        return NarrationPriority.NONE;
    }

    @Override
    public void updateNarration(NarrationElementOutput pNarrationElementOutput) {

    }

    public void resetAndCenter(int centerX, int centerZ, boolean followPlayer, boolean animation) {
        if (followPlayer) {
            centerX = Minecraft.getInstance().player.getBlockX();
            centerZ = Minecraft.getInstance().player.getBlockZ();
        }
        this.targetXCenter = centerX;
        this.targetZCenter = centerZ;
        if (!animation) {
            this.currentXCenter = centerX;
            this.currentZCenter = centerZ;
        }
        // Reset offset & zoom
        this.cumulativeMouseX = 0;
        this.cumulativeMouseY = 0;
        this.cumulativeZoomValue = 0;
        this.followingPlayer = followPlayer;
        resetZoom();
    }

    public void resetZoom() {
        this.targetZoomLevel = atlasesCount * mapScreen.getSelectedSlice().type().getDefaultZoomFactor();
    }

    public double getCurrentXCenter() {
        return currentXCenter;
    }

    public double getCurrentZCenter() {
        return currentZCenter;
    }

    public void tick() {
        float animationSpeed = 0.4f;
        if (animationProgress != 0) {
            animationProgress -= animationProgress * animationSpeed - 0.01;
            animationProgress = Math.max(0, animationProgress);
        }
        if (this.zoomLevel != targetZoomLevel) {
            zoomLevel = (float) interpolate(targetZoomLevel, zoomLevel, animationSpeed);
        }
        if (this.currentXCenter != targetXCenter) {
            currentXCenter = interpolate(targetXCenter, currentXCenter, animationSpeed);
        }
        if (this.currentZCenter != targetZCenter) {
            currentZCenter = interpolate(targetZCenter, currentZCenter, animationSpeed);
        }

        //TODO:: better player snap
        //follow player
        if (followingPlayer) {

            var player = Minecraft.getInstance().player;
            targetXCenter = (int) player.getX();
            targetZCenter = (int) player.getZ();
        }
    }

    private double interpolate(double targetZCenter, double currentZCenter, double animationSpeed) {
        double diff = targetZCenter - currentZCenter;
        if (diff < 0) {
            return Math.max(targetZCenter, currentZCenter + (diff * animationSpeed) - 0.001);
        } else {
            return Math.min(targetZCenter, currentZCenter + (diff * animationSpeed) + 0.001);
        }
    }
}
