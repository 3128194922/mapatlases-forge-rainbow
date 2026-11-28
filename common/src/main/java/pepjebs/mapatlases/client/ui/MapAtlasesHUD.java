package pepjebs.mapatlases.client.ui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.datafixers.util.Pair;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import org.jetbrains.annotations.Nullable;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.PlatStuff;
import pepjebs.mapatlases.client.AbstractAtlasWidget;
import pepjebs.mapatlases.client.Anchoring;
import pepjebs.mapatlases.client.EntityDotsRenderer;
import pepjebs.mapatlases.client.MapAtlasesClient;
import pepjebs.mapatlases.config.MapAtlasesClientConfig;
import pepjebs.mapatlases.integration.ImmediatelyFastCompat;
import pepjebs.mapatlases.item.MapAtlasItem;
import pepjebs.mapatlases.map_collection.IMapCollection;
import pepjebs.mapatlases.map_collection.MapKey;
import pepjebs.mapatlases.utils.MapDataHolder;
import pepjebs.mapatlases.utils.Slice;

import java.util.Objects;

import static pepjebs.mapatlases.client.MapAtlasesClient.MAP_HUD_BACKGROUND_TEXTURE;
import static pepjebs.mapatlases.client.MapAtlasesClient.MAP_ICON_TEXTURE;

public class MapAtlasesHUD extends AbstractAtlasWidget {

    private static final int BACKGROUND_SIZE = 128;
    protected final int BG_SIZE = 64;

    private final Minecraft mc;

    //cached stuff
    private boolean needsInit = true;
    private ItemStack currentAtlas = ItemStack.EMPTY;
    private MapKey currentMapKey = null;
    private MapKey lastMapKey = null;
    private IMapCollection currentMaps;


    private float globalScale = 1;
    private boolean displaysY = true;

    public MapAtlasesHUD() {
        super(1);
        this.mc = Minecraft.getInstance();
        this.rotatesWithPlayer = true;
        this.zoomLevel = 1;
    }

    @Nullable
    @Override
    public MapDataHolder getMapWithCenter(int centerX, int centerZ) {
        Slice slice = currentMapKey.slice();
        return currentMaps.select(centerX, centerZ, slice);
    }

    @Override
    protected void initialize(MapDataHolder originalCenterMap) {
        super.initialize(originalCenterMap);

        this.followingPlayer = MapAtlasesClientConfig.miniMapFollowPlayer.get();
        this.rotatesWithPlayer = MapAtlasesClientConfig.miniMapRotate.get();
        this.globalScale = 1;
        this.currentMaps = MapAtlasItem.getMaps(currentAtlas, mc.level);
        this.displaysY = !MapAtlasesClientConfig.yOnlyWithSlice.get() || currentMaps.hasOneSlice();
        // The player arrow is drawn manually below, always at the player's position.
        this.drawBigPlayerMarker = true;

    }

    @Override
    protected void applyScissors(GuiGraphics graphics, int x, int y, int x1, int y1) {
        super.applyScissors(graphics, (int) (x * globalScale), (int) (y * globalScale), (int) (x1 * globalScale), (int) (y1 * globalScale));
    }

    public void render(GuiGraphics graphics, float partialTick,
                       int screenWidth, int screenHeight) {
        // Handle early returns
        // Check F3 menu displayed
        if (mc.level == null || mc.player == null || mc.options.renderDebug) {
            return;
        }

        // Minimap is a square whose height is 25% of the screen height; config acts as a multiplier.
        this.globalScale = (screenHeight * 0.25f / BG_SIZE)
                * (float) (double) MapAtlasesClientConfig.miniMapScale.get();
        if (!MapAtlasesClientConfig.drawMiniMapHUD.get()) return;

        if (MapAtlasesClientConfig.hideWhenInventoryOpen.get() && mc.screen != null) {
            return;
        }

        ItemStack atlas = MapAtlasesClient.getCurrentActiveAtlas();
        if (atlas.isEmpty()) return;

        MapDataHolder activeMap = MapAtlasesClient.getActiveMap();
        currentMapKey = MapAtlasesClient.getActiveMapKey();
        if (activeMap == null || currentMapKey == null) return;

        if (MapAtlasesClientConfig.hideWhenInHand.get() && (mc.player.getMainHandItem().is(MapAtlasesMod.MAP_ATLAS.get()) ||
                mc.player.getOffhandItem().is(MapAtlasesMod.MAP_ATLAS.get()))) return;

        if (currentAtlas != atlas) {
            needsInit = true;
        }
        currentAtlas = atlas;

        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;

        if (needsInit) {
            needsInit = false;
            initialize(activeMap);
        }
        mapWherePlayerIs = activeMap;

        PoseStack poseStack = graphics.pose();

        poseStack.pushPose();

        //scaling on 0,0
        poseStack.scale(globalScale, globalScale, 1);

        // play sound
        if (!Objects.equals(lastMapKey, currentMapKey)) {
            lastMapKey = currentMapKey;
            if (mc.screen == null && MapAtlasesClientConfig.mapChangeSound.get()) {
                player.playSound(MapAtlasesMod.ATLAS_PAGE_TURN_SOUND_EVENT.get(),
                        (float) (double) MapAtlasesClientConfig.soundScalar.get(), 1.0F);
            }
        }
        int mapWidgetSize = (int) (BG_SIZE * (108 / 128f));
        // Draw map background
        Anchoring anchorLocation = MapAtlasesClientConfig.miniMapAnchoring.get();
        int off = 5;

        int x = anchorLocation.isLeft ? off : (int) (screenWidth / (globalScale)) - (BG_SIZE + off);
        int y = anchorLocation.isUp ? off : (int) (screenHeight / (globalScale)) - (BG_SIZE + off);
        x += (int) (MapAtlasesClientConfig.miniMapHorizontalOffset.get() / globalScale);
        y += (int) (MapAtlasesClientConfig.miniMapVerticalOffset.get() / globalScale);

        //TODO: fix rounding error when at non integer scales
        if (anchorLocation == Anchoring.UPPER_RIGHT) {
            boolean hasBeneficial = false;
            boolean hasNegative = false;
            for (var e : player.getActiveEffects()) {
                MobEffect effect = e.getEffect();
                if (effect.isBeneficial()) {
                    hasBeneficial = true;
                } else {
                    hasNegative = true;
                }
            }
            int offsetForEffects = MapAtlasesClientConfig.activePotionVerticalOffset.get();
            if (hasNegative && y < 2 * offsetForEffects) {
                y += (2 * offsetForEffects - y);
            } else if (hasBeneficial && y < offsetForEffects) {
                y += (offsetForEffects - y);
            }
        }


        // Draw map data

        poseStack.pushPose();


        //rounds up if following player
        if (!followingPlayer) {
            currentXCenter = Math.floor((player.getX() + 64) / mapBlocksSize) * mapBlocksSize + (mapBlocksSize / 2f - 64);
            currentZCenter = Math.floor((player.getZ() + 64) / mapBlocksSize) * mapBlocksSize + (mapBlocksSize / 2f - 64);
        } else {
            currentXCenter = player.getX();
            currentZCenter = player.getZ();
        }

        // Set zoom-height for map icons
        MapAtlasesClient.setDecorationsScale((float) (2 * zoomLevel * MapAtlasesClientConfig.miniMapDecorationScale.get()));
        MapAtlasesClient.setDecorationsTextScale((float) (2 * zoomLevel * MapAtlasesClientConfig.miniMapDecorationTextScale.get()));
        float yRot = player.getYRot();
        if (rotatesWithPlayer) {
            MapAtlasesClient.setDecorationRotation(yRot - 180);
        }
        int light = !MapAtlasesClientConfig.minimapSkyLight.get() ? LightTexture.FULL_BRIGHT :
                LightTexture.pack(0, level.getBrightness(LightLayer.SKY, player.getOnPos().above()));
        int borderSize = (BG_SIZE - mapWidgetSize) / 2;

        drawAtlas(graphics, x + borderSize, y + borderSize,
                mapWidgetSize, mapWidgetSize, player,
                zoomLevel * (float) (double) MapAtlasesClientConfig.miniMapZoomMultiplier.get(),
                MapAtlasesClientConfig.miniMapBorder.get(), currentMapKey.slice().type(), light, null);


        // Draws background, player icon, cardinal dir, pos and direction

        if (MapAtlasesMod.IMMEDIATELY_FAST) ImmediatelyFastCompat.startBatching();

        drawHudFrame(graphics, x, y, borderSize);


        MapAtlasesClient.setDecorationsScale(1);
        MapAtlasesClient.setDecorationsTextScale(1);

        if (rotatesWithPlayer) {
            MapAtlasesClient.setDecorationRotation(0);
        }

        if (MapAtlasesClientConfig.entityDots.get() && MapAtlasesClientConfig.entityDotsOnMinimap.get()) {
            double zoomDim = zoomLevel * (float) (double) MapAtlasesClientConfig.miniMapZoomMultiplier.get();
            double worldPerPixel = zoomDim * mapBlocksSize / (double) mapWidgetSize;
            poseStack.pushPose();
            poseStack.translate(0, 0, 3);
            EntityDotsRenderer.render(graphics, currentXCenter, currentZCenter, worldPerPixel,
                    x + BG_SIZE / 2f, y + BG_SIZE / 2f, mapWidgetSize / 2f, mapWidgetSize / 2f);
            poseStack.popPose();
        }

        //always render as its better
        float zoomDim = zoomLevel * (float) (double) MapAtlasesClientConfig.miniMapZoomMultiplier.get();
        double worldPerPixel = zoomDim * mapBlocksSize / (double) mapWidgetSize;
        float playerScreenX = (float) (x + BG_SIZE / 2.0 + (player.getX() - currentXCenter) / worldPerPixel);
        float playerScreenY = (float) (y + BG_SIZE / 2.0 + (player.getZ() - currentZCenter) / worldPerPixel);
        float arrowHalf = mapWidgetSize / 2f - 2f;
        float centerX = x + BG_SIZE / 2f;
        float centerY = y + BG_SIZE / 2f;
        playerScreenX = Mth.clamp(playerScreenX, centerX - arrowHalf, centerX + arrowHalf);
        playerScreenY = Mth.clamp(playerScreenY, centerY - arrowHalf, centerY + arrowHalf);
        poseStack.pushPose();
        poseStack.translate(playerScreenX, playerScreenY, 5);
        if (!rotatesWithPlayer) {
            poseStack.mulPose(Axis.ZN.rotationDegrees(180 - yRot));
        }
        if (drawBigPlayerMarker) {
            poseStack.scale(0.5f, 0.5f, 1);
            poseStack.translate(-4.5f, -4f, 0);
            graphics.blit(MAP_ICON_TEXTURE, 0,
                    0,
                    0, 0, 8, 8, 128, 128);
        }
        poseStack.popPose();

        poseStack.popPose();
        //  graphics.blit(MAP_FOREGROUND, x, y, 0, 0, mapBgScaledSize, mapBgScaledSize, mapBgScaledSize, mapBgScaledSize);
        // Draw text data
        float textScaling = (float) (double) MapAtlasesClientConfig.minimapCoordsAndBiomeScale.get();
        int textHeightOffset = 2;
        int actualBgSize = (int) (BG_SIZE * globalScale);

        poseStack.pushPose();
        if (!anchorLocation.isUp) poseStack.translate(0, -BG_SIZE - 20 * textScaling - 2, 0);

        Font font = mc.font;
        boolean global = MapAtlasesClientConfig.drawMinimapCoords.get();
        boolean local = MapAtlasesClientConfig.drawMinimapChunkCoords.get();
        if (global || local) {

            BlockPos pos = new BlockPos(new Vec3i(
                    towardsZero(player.position().x),
                    towardsZero(player.position().y),
                    towardsZero(player.position().z)));
            if (global) {
                drawMapComponentCoords(
                        graphics, font, x, (int) (y + BG_SIZE + (textHeightOffset / globalScale)), actualBgSize,
                        textScaling, pos, false);
                textHeightOffset += (10 * textScaling);
            }
            if (local) {
                drawMapComponentCoords(
                        graphics, font, x, (int) (y + BG_SIZE + (textHeightOffset / globalScale)), actualBgSize,
                        textScaling, pos, true);
                textHeightOffset += (10 * textScaling);
            }
        }

        if (MapAtlasesClientConfig.drawMinimapBiome.get()) {
            drawMapComponentBiome(
                    graphics, font, x, (int) (y + BG_SIZE + (textHeightOffset / globalScale)), actualBgSize,
                    textScaling, player.blockPosition(), level);

        }
        poseStack.popPose();

        if (MapAtlasesClientConfig.drawMinimapCardinals.get()) {
            poseStack.pushPose();
            poseStack.translate(x + BG_SIZE / 2f, y + BG_SIZE / 2f, 5);

            var p = getDirectionPos(BG_SIZE / 2f - 3, rotatesWithPlayer ? yRot : 180);
            float a = p.getFirst();
            float b = p.getSecond();
            drawLetter(graphics, font, a, b, "N");
            if (!MapAtlasesClientConfig.miniMapOnlyNorth.get()) {
                drawLetter(graphics, font, -a, -b, "S");
                drawLetter(graphics, font, -b, a, "E");
                drawLetter(graphics, font, b, -a, "W");
            }

            poseStack.popPose();
        }


        poseStack.popPose();

        if (MapAtlasesMod.IMMEDIATELY_FAST) ImmediatelyFastCompat.endBatching();
    }

    /**
     * Draws the beige art frame as four textured strips on top of the map (no scissor, so it
     * is always visible). The center of the texture is never drawn over the map.
     */
    private static void drawHudFrame(GuiGraphics graphics, int x, int y, int ring) {
        if (ring <= 0) return;
        int src = Math.max(1, ring * BACKGROUND_SIZE / 64);
        RenderSystem.disableDepthTest();

        // Solid fallback frame (always visible).
        int beige = 0xFFD6BE96;
        int dark = 0xFF99876C;
        graphics.fill(x, y, x + 64, y + 1, dark);
        graphics.fill(x, y + 63, x + 64, y + 64, dark);
        graphics.fill(x, y, x + 1, y + 64, dark);
        graphics.fill(x + 63, y, x + 64, y + 64, dark);
        graphics.fill(x + 1, y + 1, x + 63, y + ring, beige);
        graphics.fill(x + 1, y + 64 - ring, x + 63, y + 63, beige);
        graphics.fill(x + 1, y + ring, x + ring, y + 64 - ring, beige);
        graphics.fill(x + 64 - ring, y + ring, x + 63, y + 64 - ring, beige);

        // Textured art frame on top of the fallback.
        graphics.blit(MAP_HUD_BACKGROUND_TEXTURE, x, y, 64, ring, 0, 0, 128, src, 128, 128);
        graphics.blit(MAP_HUD_BACKGROUND_TEXTURE, x, y + 64 - ring, 64, ring,
                0, 128 - src, 128, src, 128, 128);
        graphics.blit(MAP_HUD_BACKGROUND_TEXTURE, x, y, ring, 64, 0, 0, src, 128, 128, 128);
        graphics.blit(MAP_HUD_BACKGROUND_TEXTURE, x + 64 - ring, y, ring, 64,
                128 - src, 0, src, 128, 128, 128);

        // Dark outline + drop shadow outside the art frame, matching the book/in-hand map look.
        int outline = 0xFF3A2A1A;
        int edge = 2;
        graphics.fill(x - edge, y - edge, x + 64 + edge, y, outline);
        graphics.fill(x - edge, y + 64, x + 64 + edge, y + 64 + edge, outline);
        graphics.fill(x - edge, y, x, y + 64, outline);
        graphics.fill(x + 64, y, x + 64 + edge, y + 64, outline);
        graphics.fill(x - edge + 1, y + 64 + edge, x + 64 + edge + 1, y + 64 + edge + 1, 0x66000000);
    }

    private void drawLetter(GuiGraphics graphics, Font font, float a, float b, String letter) {
        PoseStack pose = graphics.pose();
        pose.pushPose();
        float scale = (float) (double) MapAtlasesClientConfig.miniMapCardinalsScale.get() / globalScale;
        pose.scale(scale, scale, 1);
        drawStringWithLighterShadow(graphics, font, letter, a / scale - font.width(letter) / 2f,
                b / scale - font.lineHeight / 2f);

        pose.popPose();
    }

    private static int towardsZero(double d) {
        if (d < 0.0)
            return -1 * (int) Math.floor(-1 * d);
        else
            return (int) Math.floor(d);
    }

    public void drawMapComponentCoords(
            GuiGraphics context,
            Font font,
            int x, int y,
            int targetWidth,
            float textScaling,
            BlockPos pos,
            boolean chunk
    ) {

        String coordsToDisplay;
        if (chunk) {
            coordsToDisplay = Component.translatable("message.map_atlases.chunk_coordinates",
                    pos.getX() / 16, pos.getZ() / 16, pos.getX() % 16, pos.getZ() % 16).getString();
        } else {
            coordsToDisplay = displaysY ?
                    Component.translatable("message.map_atlases.coordinates_full",
                            pos.getX(), pos.getY(), pos.getZ()).getString()
                    : Component.translatable("message.map_atlases.coordinates",
                    pos.getX(), pos.getZ()).getString();
        }
        drawScaledComponent(context, font, x, y, coordsToDisplay, textScaling / globalScale, targetWidth, (int) (targetWidth / globalScale));
    }

    public void drawMapComponentBiome(
            GuiGraphics context,
            Font font,
            int x, int y,
            int targetWidth,
            float textScaling,
            BlockPos blockPos,
            Level level
    ) {
        String biomeToDisplay = "";
        var key = level.getBiome(blockPos).unwrapKey();
        if (key.isPresent()) {
            ResourceKey<Biome> biomeKey = key.get();
            biomeToDisplay = Component.translatable(Util.makeDescriptionId("biome", biomeKey.location())).getString();
        }
        drawScaledComponent(context, font, x, y, biomeToDisplay, textScaling / globalScale, targetWidth, (int) (targetWidth / globalScale));
    }

    public static void drawScaledComponent(
            GuiGraphics context,
            Font font,
            int x, int y,
            String text,
            float textScaling,
            int maxWidth,
            int targetWidth
    ) {
        PoseStack pose = context.pose();
        float textWidth = font.width(text);

        float scale = Math.min(1, maxWidth * textScaling / textWidth);
        scale *= textScaling;

        float centerX = x + targetWidth / 2f;

        pose.pushPose();
        pose.translate(centerX, y + 4, 5);
        pose.scale(scale, scale, 1);
        pose.translate(-(textWidth) / 2f, -4, 0);
        // uses slightly lighter drop shadow
        drawStringWithLighterShadow(context, font, text, 0, 0);
        pose.popPose();
    }

    private static void drawStringWithLighterShadow(GuiGraphics context, Font font, String text, float x, float y) {
        PlatStuff.drawString(context, font, text, x + 1, y + 1, 0x595959, false);
        PlatStuff.drawString(context, font, text, x, y, 0xE0E0E0, false);
    }

    public static Pair<Float, Float> getDirectionPos(float radius, float angleDegrees) {

        angleDegrees = Mth.wrapDegrees(90 - angleDegrees);

        // Convert angle from degrees to radians
        float angleRadians = (float) Math.toRadians(angleDegrees);

        // Calculate the coordinates of the point on the square
        float x, y;

        if (angleDegrees >= -45 && angleDegrees < 45) {
            x = radius;
            y = radius * (float) Math.tan(angleRadians);
        } else if (angleDegrees >= 45 && angleDegrees < 135) {
            x = radius / (float) Math.tan(angleRadians);
            y = radius;
        } else if (angleDegrees >= 135 || angleDegrees < -135) {
            x = -radius;
            y = -radius * (float) Math.tan(angleRadians);
        } else {
            x = -radius / (float) Math.tan(angleRadians);
            y = -radius;
        }
        return Pair.of(x, y);
    }

    public void increaseZoom() {
        zoomLevel = Math.max(1, zoomLevel - 0.5f);
    }

    public void decreaseZoom() {
        zoomLevel = Math.min(10, zoomLevel + 0.5f);

    }

}
