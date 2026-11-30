package pepjebs.mapatlases.client.screen;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.server.level.ColumnPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import org.jetbrains.annotations.Nullable;
import pepjebs.mapatlases.client.AbstractAtlasWidget;
import pepjebs.mapatlases.client.EntityDotsRenderer;
import pepjebs.mapatlases.client.MapMarkerClickHandler;
import pepjebs.mapatlases.client.MapAtlasesClient;
import pepjebs.mapatlases.config.MapAtlasesClientConfig;
import pepjebs.mapatlases.map_collection.IMapCollection;
import pepjebs.mapatlases.map_collection.MapKey;
import pepjebs.mapatlases.networking.C2SAddWaypointPacket;
import pepjebs.mapatlases.networking.C2SRemoveWaypointPacket;
import pepjebs.mapatlases.networking.MapAtlasesNetworking;
import pepjebs.mapatlases.utils.MapDataHolder;
import pepjebs.mapatlases.utils.Slice;
import pepjebs.mapatlases.utils.WaypointPins;

/**
 * Fullscreen, freely pannable/zoomable map. Left click adds a vanilla treasure-map X waypoint,
 * right click removes the closest one.
 */
public class BigMapWidget extends AbstractAtlasWidget implements Renderable, GuiEventListener, NarratableEntry {

    private static final int ZOOM_BUCKET = 2;
    private static final float MAX_ZOOM = 48.0F;

    private IMapCollection maps;
    private final Slice slice;
    private final int x;
    private final int y;
    private final int width;
    private final int height;

    private float cumulativeZoomValue;
    private float cumulativeMouseX;
    private float cumulativeMouseY;

    private double targetXCenter;
    private double targetZCenter;
    private float targetZoomLevel;

    private boolean pressed;
    private boolean dragged;
    private double dragDistance;
    private int pressButton;
    private double pressX;
    private double pressY;

    private boolean isHovered;
    private boolean userMoved;
    @Nullable
    private PinNameBox pinNameBox;
    @Nullable
    private PendingPin pendingPin;

    private record PendingPin(int mapId, int x, int z, int color) {
    }

    public BigMapWidget(int x, int y, int width, int height, IMapCollection maps, Slice slice,
                        MapDataHolder centerMap) {
        super(3);
        this.maps = maps;
        this.slice = slice;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        initialize(centerMap);

        Player player = Minecraft.getInstance().player;
        float fitZoom = computeFitZoom();
        if (fitZoom > 0) {
            this.zoomLevel = fitZoom;
        } else if (player != null) {
            this.currentXCenter = player.getX();
            this.currentZCenter = player.getZ();
        }
        this.targetXCenter = this.currentXCenter;
        this.targetZCenter = this.currentZCenter;
        this.targetZoomLevel = zoomLevel;
        this.followingPlayer = false;
        this.drawBigPlayerMarker = false;
    }

    public void setMaps(IMapCollection maps) {
        this.maps = maps;
    }

    /**
     * Recompute the fit zoom after the full slice index arrives. Does not override
     * a view the player has already panned or zoomed manually.
     */
    public void fitToContent() {
        if (userMoved) {
            return;
        }
        float fit = computeFitZoom();
        if (fit > 0) {
            this.zoomLevel = fit;
            this.targetZoomLevel = fit;
        }
        this.targetXCenter = this.currentXCenter;
        this.targetZCenter = this.currentZCenter;
    }

    public double getCurrentXCenter() {
        return currentXCenter;
    }

    public double getCurrentZCenter() {
        return currentZCenter;
    }

    public float getZoomLevel() {
        return zoomLevel;
    }

    public int getMapBlocksSize() {
        return mapBlocksSize;
    }

    /**
     * Fit all maps of the current slice into the screen and center on their bounding box.
     * Returns -1 when the slice has no maps (caller falls back to the player position).
     */
    private float computeFitZoom() {
        int minX;
        int maxX;
        int minZ;
        int maxZ;
        int[] bounds = maps.getContentBounds(slice);
        if (bounds != null) {
            minX = bounds[0];
            minZ = bounds[1];
            maxX = bounds[2];
            maxZ = bounds[3];
        } else {
            java.util.List<MapDataHolder> all = maps.selectSection(slice);
            if (all.isEmpty()) {
                return -1;
            }
            minX = Integer.MAX_VALUE;
            maxX = Integer.MIN_VALUE;
            minZ = Integer.MAX_VALUE;
            maxZ = Integer.MIN_VALUE;
            for (MapDataHolder holder : all) {
                minX = Math.min(minX, holder.data.centerX);
                maxX = Math.max(maxX, holder.data.centerX);
                minZ = Math.min(minZ, holder.data.centerZ);
                maxZ = Math.max(maxZ, holder.data.centerZ);
            }
        }
        double spanX = (maxX - minX) / (double) mapBlocksSize + 1.0;
        double spanZ = (maxZ - minZ) / (double) mapBlocksSize + 1.0;
        double fit = Math.max(spanX, spanZ * width / (double) height);
        this.currentXCenter = (minX + maxX) / 2.0;
        this.currentZCenter = (minZ + maxZ) / 2.0;
        return (float) Mth.clamp(fit, 1.0, MAX_ZOOM);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        Player player = Minecraft.getInstance().player;
        if (player == null) return;

        this.isHovered = true;

        // Compensate for the fullscreen widget scale so icons stay a constant size on screen.
        double screenScale = zoomLevel * MAP_DIMENSION / (double) width;
        MapAtlasesClient.setDecorationsScale((float) (screenScale *
                (double) MapAtlasesClientConfig.worldMapDecorationScale.get()));
        MapAtlasesClient.setDecorationsTextScale((float) (screenScale *
                (double) MapAtlasesClientConfig.worldMapDecorationTextScale.get()));

        drawAtlas(graphics, x, y, width, height, player, zoomLevel,
                MapAtlasesClientConfig.worldMapBorder.get(), slice.type(),
                LightTexture.FULL_BRIGHT, null);

        MapAtlasesClient.setDecorationsScale(1);
        MapAtlasesClient.setDecorationsTextScale(1);

        if (MapAtlasesClientConfig.entityDots.get()) {
            PoseStack poseStack = graphics.pose();
            poseStack.pushPose();
            poseStack.translate(0, 0, 3);
            double worldPerPixel = zoomLevel * mapBlocksSize / (double) width;
            EntityDotsRenderer.render(graphics, currentXCenter, currentZCenter, worldPerPixel,
                    x + width / 2f, y + height / 2f, width / 2f, height / 2f, 8, 0.85F, 0.0F, false);
            poseStack.popPose();
        }

        if (isHovered && !dragged) {
            ColumnPos pos = getHoveredPos(mouseX, mouseY);
            String coords = pos.x() + ", " + pos.z();
            graphics.drawString(Minecraft.getInstance().font, coords, mouseX + 10, mouseY + 8,
                    0xFFFFFFFF);
            if (MapMarkerClickHandler.findMarker(slice.dimension(), mouseX, mouseY,
                    currentXCenter, currentZCenter, worldPerPixel(),
                    x + width / 2.0, y + height / 2.0) != null) {
                graphics.renderTooltip(Minecraft.getInstance().font,
                        Component.translatable("tooltip.map_atlases.click_to_teleport"),
                        mouseX, mouseY);
            }
        }
        if (pinNameBox != null) {
            pinNameBox.render(graphics, mouseX, mouseY, partialTick);
        }
    }

    @Override
    public MapDataHolder getMapWithCenter(int centerX, int centerZ) {
        return maps.select(centerX, centerZ, slice);
    }

    private double worldPerPixel() {
        return zoomLevel * mapBlocksSize / (double) width;
    }

    private ColumnPos getHoveredPos(double mouseX, double mouseY) {
        double scale = worldPerPixel();
        double worldX = currentXCenter + (mouseX - (x + width / 2.0)) * scale;
        double worldZ = currentZCenter + (mouseY - (y + height / 2.0)) * scale;
        return new ColumnPos(Mth.floor(worldX), Mth.floor(worldZ));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        float minZoom = 0.5f;
        userMoved = true;
        if ((delta < 0 && targetZoomLevel >= MAX_ZOOM) || (delta > 0 && targetZoomLevel <= minZoom)) {
            cumulativeZoomValue = 0;
            return false;
        }

        if (MapAtlasesClientConfig.worldMapSmoothZooming.get()) {
            double value = -delta / 25d * MapAtlasesClientConfig.worldMapZoomScrollSpeed.get();
            if (net.minecraft.client.gui.screens.Screen.hasShiftDown()
                    || net.minecraft.client.gui.screens.Screen.hasControlDown()) {
                value *= 3;
            }
            targetZoomLevel = Mth.clamp(targetZoomLevel + targetZoomLevel * (float) value, minZoom, MAX_ZOOM);
            zoomLevel = targetZoomLevel - 0.001f;
        } else {
            cumulativeZoomValue -= (float) delta;
            cumulativeZoomValue = Math.max(cumulativeZoomValue, 0);
            float zl = round((int) cumulativeZoomValue, ZOOM_BUCKET) / ZOOM_BUCKET;
            zl = Math.max(zl, 0);
            targetZoomLevel = Mth.clamp(1 + (2 * zl) + 1f, minZoom, MAX_ZOOM);
        }
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (pinNameBox != null) {
            if (pinNameBox.mouseClicked(mouseX, mouseY, button)) {
                return true;
            }
            if (pinNameBox.isActive()) {
                return true;
            }
        }
        if (button == 0 || button == 1) {
            this.pressed = true;
            this.dragged = false;
            this.dragDistance = 0;
            this.pressButton = button;
            this.pressX = mouseX;
            this.pressY = mouseY;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button != 0) {
            return false;
        }
        this.dragDistance += Math.abs(dragX) + Math.abs(dragY);
        if (dragDistance < 3) {
            return true;
        }
        this.dragged = true;
        this.userMoved = true;
        double scale = worldPerPixel();
        this.currentXCenter -= dragX * scale;
        this.currentZCenter -= dragY * scale;
        this.targetXCenter = this.currentXCenter;
        this.targetZCenter = this.currentZCenter;
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (!pressed || button != pressButton) {
            return false;
        }
        pressed = false;
        if (!dragged && button == 0) {
            double scale = zoomLevel * mapBlocksSize / (double) width;
            if (MapMarkerClickHandler.tryClick(Minecraft.getInstance().player,
                    slice.dimension(), pressX, pressY, currentXCenter, currentZCenter, scale,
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

    private void addWaypoint(double mouseX, double mouseY) {
        ColumnPos pos = getHoveredPos(mouseX, mouseY);
        MapDataHolder holder = maps.select(MapKey.at(maps.getScale(), pos.x(), pos.z(), slice));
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
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvents.ITEM_FRAME_ADD_ITEM, 1.7F, 2f));
    }

    private void removeWaypoint(double mouseX, double mouseY) {
        ColumnPos pos = getHoveredPos(mouseX, mouseY);
        MapDataHolder holder = maps.select(MapKey.at(maps.getScale(), pos.x(), pos.z(), slice));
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
            Minecraft.getInstance().getSoundManager().play(
                    SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.2F));
        }
    }

    public void tick() {
        float animationSpeed = 0.4f;
        if (this.zoomLevel != targetZoomLevel) {
            zoomLevel = (float) interpolate(targetZoomLevel, zoomLevel, animationSpeed);
        }
        if (this.currentXCenter != targetXCenter) {
            currentXCenter = interpolate(targetXCenter, currentXCenter, animationSpeed);
        }
        if (this.currentZCenter != targetZCenter) {
            currentZCenter = interpolate(targetZCenter, currentZCenter, animationSpeed);
        }
    }

    private double interpolate(double target, double current, double speed) {
        double diff = target - current;
        if (diff < 0) {
            return Math.max(target, current + (diff * speed) - 0.001);
        }
        return Math.min(target, current + (diff * speed) + 0.001);
    }

    @Override
    public void setFocused(boolean focused) {
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
    }

    @Override
    public boolean isFocused() {
        return true;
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
    public NarrationPriority narrationPriority() {
        return NarrationPriority.NONE;
    }

    @Override
    public void updateNarration(NarrationElementOutput output) {
    }
}
