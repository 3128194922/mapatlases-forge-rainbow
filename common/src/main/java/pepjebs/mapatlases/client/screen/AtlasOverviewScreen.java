package pepjebs.mapatlases.client.screen;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ColumnPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4d;
import org.joml.Vector4d;
import org.lwjgl.glfw.GLFW;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.client.MapAtlasesClient;
import pepjebs.mapatlases.config.MapAtlasesClientConfig;
import pepjebs.mapatlases.config.MapAtlasesConfig;
import pepjebs.mapatlases.item.MapAtlasItem;
import pepjebs.mapatlases.map_collection.IMapCollection;
import pepjebs.mapatlases.map_collection.MapKey;
import pepjebs.mapatlases.networking.C2SRemoveMapPacket;
import pepjebs.mapatlases.networking.C2SSelectSlicePacket;
import pepjebs.mapatlases.networking.C2SRequestAtlasWindowPacket;
import pepjebs.mapatlases.networking.C2STakeAtlasPacket;
import pepjebs.mapatlases.networking.MapAtlasesNetworking;
import pepjebs.mapatlases.utils.*;

import java.util.*;

import static pepjebs.mapatlases.client.MapAtlasesClient.*;

//in retrospective, we should have kept the menu
public class AtlasOverviewScreen extends Screen {

    private final boolean bigTexture = MapAtlasesClientConfig.worldMapBigTexture.get();
    private final ResourceLocation texture = bigTexture ? ATLAS_BACKGROUND_TEXTURE_BIG : ATLAS_BACKGROUND_TEXTURE;

    private final int BOOK_WIDTH = bigTexture ? 290 : 162;
    private final int BOOK_HEIGHT = bigTexture ? 231 : 167;
    private final int H_BOOK_WIDTH = BOOK_WIDTH / 2;
    private final int H_BOOK_HEIGHT = BOOK_HEIGHT / 2;
    private final int MAP_WIDGET_WIDTH = bigTexture ? 256 : 128;
    private final int MAP_WIDGET_HEIGHT = bigTexture ? 192 : 128;
    private final int TEXTURE_W = bigTexture ? 512 : 256;
    private final int OVERLAY_UR = bigTexture ? 304 : 189;
    private final int OVERLAY_UL = bigTexture ? 309 : 194;

    private final ItemStack atlas;
    private final Player player;
    private final Level level;
    @Nullable
    private final LecternBlockEntity lectern;

    private static final int MARKER_SEPARATION = 17;
    private static final int PALETTE_X = 8;

    private MapWidget mapWidget;
    private SliceBookmarkButton sliceButton;
    private SliceArrowButton sliceUp;
    private SliceArrowButton sliceDown;
    private MarkerArrowButton decorationArrowUp;
    private MarkerArrowButton decorationArrowDown;
    private int decorationScrollOffset = 0;
    private final List<DecorationBookmarkButton> decorationBookmarks = new ArrayList<>();
    private final List<DecorationBookmarkButton> sortedDecorations = new ArrayList<>();
    private final List<DimensionBookmarkButton> dimensionBookmarks = new ArrayList<>();
    public float globalScale;
    private Slice selectedSlice;
    @Nullable
    private Slice pendingWindowSlice;
    private double lastWindowRequestX = Double.NaN;
    private double lastWindowRequestZ = Double.NaN;
    private boolean initialized = false;
    private long lastDecorationSignature = Long.MIN_VALUE;
    private CursorAction cursorAction;

    @NotNull
    private IMapCollection currentMaps;

    // for fancy menu or something
    public AtlasOverviewScreen() {
        this(MapAtlasesAccessUtils.getAtlasFromPlayerByConfig(Minecraft.getInstance().player), null);
    }

    public AtlasOverviewScreen(ItemStack atlas, @Nullable LecternBlockEntity lectern) {
        super(Component.translatable(MapAtlasesMod.MAP_ATLAS.get().getDescriptionId()));
        this.atlas = atlas;
        this.level = Objects.requireNonNull(Minecraft.getInstance().level);
        this.player = Objects.requireNonNull(Minecraft.getInstance().player);
        this.lectern = lectern;
        this.globalScale = lectern == null ?
                (float) (double) MapAtlasesClientConfig.worldMapScale.get() :
                (float) (double) MapAtlasesClientConfig.lecternWorldMapScale.get();

        this.currentMaps = MapAtlasItem.getMaps(atlas, level);
        MapDataHolder closest = getMapClosestToPlayer();
        //improve for wrong dimension atlas
        if (closest != null) {
            this.selectedSlice = closest.slice;
        }

        this.cursorAction = CursorAction.NONE;
        // Play open sound
        this.player.playSound(MapAtlasesMod.ATLAS_OPEN_SOUND_EVENT.get(),
                (float) (double) MapAtlasesClientConfig.soundScalar.get(), 1.0F);
    }

    @NotNull
    private MapDataHolder getMapClosestToPlayer() {
        this.selectedSlice = MapAtlasItem.getSelectedSlice(atlas, player.level().dimension());
        MapDataHolder closest = currentMaps.getClosest(player, selectedSlice);
        if (closest == null) {
            //if it has no maps here, grab a random one
            closest = currentMaps.getAll().stream().findFirst().orElse(null);
        }
        return closest;
    }

    public ItemStack getAtlas() {
        return atlas;
    }

    public Slice getSelectedSlice() {
        return selectedSlice;
    }


    @Override
    protected void init() {
        super.init();

        // Clamp the configured book scale so the left bookmark column and the book itself fit
        // on screen (2.5x on small GUI scales would otherwise clip the left/bottom side).
        float configured = lectern == null
                ? (float) (double) MapAtlasesClientConfig.worldMapScale.get()
                : (float) (double) MapAtlasesClientConfig.lecternWorldMapScale.get();
        float maxWidthScale = (width - 90f) / BOOK_WIDTH;
        float maxHeightScale = (height - 30f) / BOOK_HEIGHT;
        this.globalScale = Math.max(0.6f, Math.min(configured, Math.min(maxWidthScale, maxHeightScale)));

        this.sliceButton = new SliceBookmarkButton(
                (width + BOOK_WIDTH) / 2 - 13,
                (height - BOOK_HEIGHT) / 2 + (BOOK_HEIGHT - 36),
                selectedSlice, this);
        this.addRenderableWidget(sliceButton);
        sliceUp = new SliceArrowButton(false, sliceButton, this);
        this.addRenderableWidget(sliceUp);
        sliceDown = new SliceArrowButton(true, sliceButton, this);
        this.addRenderableWidget(sliceDown);

        // Decoration marker scroll arrows (left bookmark column)
        int maxVisDecos = getMaxVisibleDecorations();
        // Center on the 24-wide bookmark button: left edge = (width-BOOK_WIDTH)/2-14, center = (width-BOOK_WIDTH)/2-2
        int dArrowX = (width - BOOK_WIDTH) / 2 - 8;
        int decoListStartY = (height - BOOK_HEIGHT) / 2 + 15;
        // Up arrow sits 2 px above the first decoration row
        decorationArrowUp = new MarkerArrowButton(false, dArrowX, decoListStartY - 9, this);
        this.addRenderableWidget(decorationArrowUp);
        // Down arrow sits 2 px below the last visible decoration row (each row is 14px tall)
        decorationArrowDown = new MarkerArrowButton(true, dArrowX, decoListStartY + maxVisDecos * MARKER_SEPARATION + 2, this);
        this.addRenderableWidget(decorationArrowDown);

        int i = 0;
        Collection<ResourceKey<Level>> dimensions = currentMaps.getAvailableDimensions();
        int separation = (int) Math.min(22, (BOOK_HEIGHT - 50f) / Math.max(1, dimensions.size()));
        for (var d : dimensions.stream().sorted(Comparator.comparingInt(e -> {
                    var s = e.location().toString();
                    if (MapAtlasesClient.DIMENSION_TEXTURE_ORDER.contains(s)) {
                        return MapAtlasesClient.DIMENSION_TEXTURE_ORDER.indexOf(s);
                    }
                    return 999;
                }
        )).toList()) {
            DimensionBookmarkButton pWidget = new DimensionBookmarkButton(
                    (width + BOOK_WIDTH) / 2 - 10,
                    (height - BOOK_HEIGHT) / 2 + 15 + i * separation, d, this);
            this.addRenderableWidget(pWidget);
            this.dimensionBookmarks.add(pWidget);
            i++;
        }

        MapDataHolder center = getMapClosestToPlayer();
        if (center == null) {
            this.onClose();
            return;
        }
        this.mapWidget = this.addRenderableWidget(new MapWidget(
                (width - MAP_WIDGET_WIDTH) / 2,
                (height - MAP_WIDGET_HEIGHT) / 2 + (bigTexture ? 2 : 5),
                MAP_WIDGET_WIDTH, MAP_WIDGET_HEIGHT, 3,
                this, center));

        this.setFocused(mapWidget);

        if (MapAtlasesConfig.shearButton.get()) {
            ShearButton shearButton = new ShearButton((width + BOOK_WIDTH) / 2 + 20,
                    (height - BOOK_HEIGHT) / 2 + 16, this);
            this.addRenderableWidget(shearButton);
        }

        // 生物雷达开关：指南针贴图，固定在剪刀按钮正下方。
        this.addRenderableWidget(new EntityDotsButton((width + BOOK_WIDTH) / 2 + 20,
                (height - BOOK_HEIGHT) / 2 + 36, this));

        this.selectDimension(level.dimension());

        if (lectern != null) {
            int pY = (height + BOOK_HEIGHT + 4) / 2;
            if (player.mayBuild()) {
                this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, (button) -> {
                    this.onClose();
                }).bounds(this.width / 2 - 100, pY, 98, 20).build());
                this.addRenderableWidget(Button.builder(Component.translatable("lectern.take_book"), (button) -> {
                    MapAtlasesNetworking.CHANNEL.sendToServer(new C2STakeAtlasPacket(lectern.getBlockPos()));
                    this.onClose();
                }).bounds(this.width / 2 + 2, pY, 98, 20).build());
            } else {
                this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, (button) -> {
                    this.onClose();
                }).bounds(this.width / 2 - 100, pY, 200, 20).build());
            }
        }

        this.initialized = true;
    }


    protected boolean isValid() {
        return this.minecraft != null && this.minecraft.player != null &&
                (this.lectern == null || (
                        !this.lectern.isRemoved() && this.lectern.getBook().is(MapAtlasesMod.MAP_ATLAS.get())
                                && !playerIsTooFarAwayToEdit(this.minecraft.player, this.lectern)));
    }

    protected static boolean playerIsTooFarAwayToEdit(Player player, LecternBlockEntity tile) {
        return player.distanceToSqr(tile.getBlockPos().getX(), tile.getBlockPos().getY(),
                tile.getBlockPos().getZ()) > 64.0D;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        this.currentMaps = MapAtlasItem.getMaps(atlas, level);

        if (pendingWindowSlice != null && pendingWindowSlice.dimension().equals(selectedSlice.dimension())) {
            MapDataHolder closest = currentMaps.getClosest(player, selectedSlice);
            if (closest != null) {
                boolean isWherePlayerIs = level.dimension().equals(selectedSlice.dimension());
                mapWidget.resetAndCenter(closest.data.centerX, closest.data.centerZ, isWherePlayerIs, true);
                for (var v : dimensionBookmarks) {
                    v.setSelected(v.getDimension().equals(selectedSlice.dimension()));
                }
                pendingWindowSlice = null;
                recalculateDecorationWidgets();
            }
        }
        if (mapWidget != null && pendingWindowSlice == null
                && selectedSlice.dimension().equals(level.dimension())) {
            double centerX = mapWidget.getCurrentXCenter();
            double centerZ = mapWidget.getCurrentZCenter();
            if (Double.isNaN(lastWindowRequestX)
                    || Math.abs(centerX - lastWindowRequestX) > 256
                    || Math.abs(centerZ - lastWindowRequestZ) > 256) {
                java.util.UUID atlasId = MapAtlasItem.getAtlasId(atlas);
                if (atlasId != null) {
                    lastWindowRequestX = centerX;
                    lastWindowRequestZ = centerZ;
                    MapAtlasesNetworking.CHANNEL.sendToServer(new C2SRequestAtlasWindowPacket(
                            atlasId, selectedSlice, (int) centerX, (int) centerZ, 6,
                            lectern == null ? null : lectern.getBlockPos()));
                }
            }
        }

        if (mapWidget != null) {
            mapWidget.tick();
        }
        if ((level.getGameTime() + 3) % 10 == 0) {
            long signature = computeDecorationSignature();
            if (signature != lastDecorationSignature) {
                lastDecorationSignature = signature;
                recalculateDecorationWidgets();
            }
        }
        //TODO: update widgets
        //recalculate parameters
        if (!isValid()) {
            this.minecraft.setScreen(null);
        }
        //add lectern marker
        if (false && lectern != null && selectedSlice.dimension().equals(lectern.getLevel().dimension())) {
            var data = currentMaps.getClosest(
                    lectern.getBlockPos().getX(), lectern.getBlockPos().getZ(),
                    selectedSlice).data;
        }
    }

    private long computeDecorationSignature() {
        long signature = 1L;
        for (MapDataHolder holder : currentMaps.selectSection(selectedSlice)) {
            for (var entry : holder.data.decorations.entrySet()) {
                MapDecoration decoration = entry.getValue();
                if (!decoration.renderOnFrame()) continue;
                signature = signature * 31L + decoration.hashCode();
                signature = signature * 31L + entry.getKey().hashCode();
            }
        }
        return signature;
    }

    @Override
    public boolean mouseReleased(double pMouseX, double pMouseY, int pButton) {
        // Mouse coordinates must be transformed like mouseClicked so MapWidget receives the
        // release event and can place the waypoint at the pressed position.
        var v = transformMousePos(pMouseX, pMouseY);
        return super.mouseReleased(v.x, v.y, pButton);
    }

    @Override
    public boolean keyPressed(int pKeyCode, int pScanCode, int pModifiers) {
        if (isEditingText()) {
            return super.keyPressed(pKeyCode, pScanCode, pModifiers);
        }
        if (selectPinColor(pKeyCode)) {
            return true;
        }
        if (super.keyPressed(pKeyCode, pScanCode, pModifiers)) {
            return true;
        }
        if (MapAtlasesClient.OPEN_ATLAS_KEYBIND.matches(pKeyCode, pScanCode)) {
            this.onClose();
            return true;
        }
        for (var v : decorationBookmarks) {
            if (v.keyPressed(pKeyCode, pScanCode, pModifiers)) return true;
        }
        return false;
    }

    @Override
    public boolean keyReleased(int pKeyCode, int pScanCode, int pModifiers) {
        for (var v : decorationBookmarks) {
            v.keyReleased(pKeyCode, pScanCode, pModifiers);
        }
        return super.keyReleased(pKeyCode, pScanCode, pModifiers);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        // Darken/blur the world behind the book *before* drawing the book, otherwise the
        // background blur pass also blurs the already-rendered book/map.
        this.renderBackground(graphics);
        PoseStack poseStack = graphics.pose();

        poseStack.pushPose();

        poseStack.translate(width / 2f, height / 2f, 0);
        poseStack.scale(globalScale, globalScale, 1);


        poseStack.pushPose();

        RenderSystem.enableDepthTest();
        //background
        graphics.blit(
                    texture,
                    -H_BOOK_WIDTH,
                    -H_BOOK_HEIGHT,
                    0,
                    0,
                    BOOK_WIDTH,
                    BOOK_HEIGHT,
                    TEXTURE_W,
                    256
            );
        // Draw foreground
        graphics.blit(
                    ATLAS_OVERLAY_TEXTURE,
                    -H_BOOK_WIDTH,
                    -H_BOOK_HEIGHT,
                    0,
                    0,
                    BOOK_WIDTH,
                    BOOK_HEIGHT,
                    TEXTURE_W,
                    256
            );

        poseStack.translate(0, 0, 1);
        //background overlay
        graphics.blit(
                    texture,
                    H_BOOK_WIDTH - 10,
                    -H_BOOK_HEIGHT,
                    OVERLAY_UR,
                    0,
                    5,
                    BOOK_HEIGHT,
                    TEXTURE_W,
                    256
            );
        graphics.blit(
                    texture,
                    -H_BOOK_WIDTH + 5,
                    -H_BOOK_HEIGHT,
                    OVERLAY_UL,
                    0,
                    5,
                    BOOK_HEIGHT,
                    TEXTURE_W,
                    256
            );
        poseStack.popPose();

        //render widgets
        poseStack.pushPose();
        RenderSystem.enableDepthTest();

        poseStack.translate(-width / 2f, -height / 2f, 0.2);
        var v = transformMousePos(mouseX, mouseY);
        super.render(graphics, (int) v.x, (int) v.y, delta);
        poseStack.popPose();

        poseStack.popPose();
        if (MapAtlasesClientConfig.worldMapCrossair.get()) {
            poseStack.pushPose();
            poseStack.translate(0, 0, 5);
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.ONE_MINUS_DST_COLOR,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
            graphics.blit(GUI_ICONS_TEXTURE, (width - 15) / 2, (height - 15) / 2,
                    0, 0, 15, 15);
            RenderSystem.defaultBlendFunc();

            poseStack.popPose();
        }
        PinPalette.draw(graphics, PALETTE_X, height - 16);
        graphics.drawString(font,
                Component.translatable("message.map_atlases.pin_color", WaypointPins.selected().displayName()),
                PALETTE_X + PinPalette.width() + 4, height - 15, 0xFFE0E0E0);
    }

    // ================== Mouse Functions ==================

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        var v = transformMousePos(mouseX, mouseY);
        return super.mouseScrolled(v.x, v.y, amount);
    }

    @Override
    public void mouseMoved(double pMouseX, double pMouseY) {
        var v = transformMousePos(pMouseX, pMouseY);
        super.mouseMoved(v.x, v.y);
    }

    @Override
    public boolean mouseClicked(double pMouseX, double pMouseY, int pButton) {
        if (pButton == 0 && PinPalette.mouseClicked(pMouseX, pMouseY, PALETTE_X, height - 16)) {
            Minecraft.getInstance().getSoundManager().play(
                    SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.4F));
            return true;
        }
        var v = transformMousePos(pMouseX, pMouseY);
        return super.mouseClicked(v.x, v.y, pButton);
    }

    private static boolean selectPinColor(int keyCode) {
        if (keyCode >= GLFW.GLFW_KEY_1 && keyCode <= GLFW.GLFW_KEY_8) {
            WaypointPins.select(keyCode - GLFW.GLFW_KEY_1);
            Minecraft.getInstance().getSoundManager().play(
                    SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.4F));
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double pMouseX, double pMouseY, int pButton, double pDragX, double pDragY) {
        var v = transformMousePos(pMouseX, pMouseY);
        return super.mouseDragged(v.x, v.y, pButton, pDragX, pDragY);
    }

    public Vector4d transformMousePos(double mouseX, double mouseZ) {
        return scaleVector(mouseX, mouseZ, 1 / globalScale, width, height);
    }

    public Vector4d transformPos(double mouseX, double mouseZ) {
        return scaleVector(mouseX, mouseZ, globalScale, width, height);
    }

    // ================== Other Util Fns ==================

    private int getMaxVisibleDecorations() {
        return  (BOOK_HEIGHT - 36) / MARKER_SEPARATION;
    }

    public MapItemSavedData getCenterMapForSelectedDim() {
        if (selectedSlice.dimension().equals(level.dimension())) {
            MapDataHolder closest = getMapClosestToPlayer();
            return closest == null ? null : closest.data;
        } else {
            MapItemSavedData best = null;
            float averageX = 0;
            float averageZ = 0;
            int count = 0;
            for (MapDataHolder holder : currentMaps.selectSection(selectedSlice)) {
                MapItemSavedData d = holder.data;
                averageX += d.centerX;
                averageZ += d.centerZ;
                count++;
                if (d.decorations.values().stream().anyMatch(e -> e.getType().isRenderedOnFrame())) {
                    if (best != null) {
                        if (Mth.lengthSquared(best.centerX - player.getX(), best.centerZ - player.getZ())
                                > Mth.lengthSquared(d.centerX - player.getX(), d.centerZ - player.getZ())) {
                            best = d;
                        }
                    } else best = d;
                }
            }
            if (best != null) return best;
            if (count == 0) {
                return null;
            }
            averageX /= count;
            averageZ /= count;
            MapDataHolder closest = currentMaps.getClosest(averageX, averageZ, selectedSlice);
            return closest == null ? null : closest.data;
            //centers to any map that has decoration
        }
    }

    @Nullable
    protected MapDataHolder findMapWithCenter(int reqXCenter, int reqZCenter) {
        return currentMaps.select(reqXCenter, reqZCenter, selectedSlice);
    }

    @Nullable
    protected MapDataHolder findMapContaining(int x, int z) {
        return currentMaps.select(MapKey.at(currentMaps.getScale(), x, z, selectedSlice));
    }

    public static String getReadableName(ResourceLocation id) {
        return getReadableName(id.getPath());
    }

    @NotNull
    public static String getReadableName(String s) {
        s = s.replace(".", " ").replace("_", " ");
        char[] array = s.toCharArray();
        array[0] = Character.toUpperCase(array[0]);
        for (int j = 1; j < array.length; j++) {
            if (Character.isWhitespace(array[j - 1])) {
                array[j] = Character.toUpperCase(array[j]);
            }
        }
        return new String(array);
    }

    public void selectDimension(ResourceKey<Level> dimension) {
        boolean sameDimension = selectedSlice.dimension().equals(dimension);
        if (!sameDimension) {
            this.selectedSlice = Slice.of(selectedSlice.type(), selectedSlice.height(), dimension);
        }
        //we dont change slice when calling this from init as we want to use the atlas initial slice
        updateSlice(!initialized ? selectedSlice : MapAtlasItem.getSelectedSlice(atlas, dimension));
        boolean isWherePlayerIs = level.dimension().equals(dimension);

        if (!isWherePlayerIs) {
            java.util.UUID atlasId = MapAtlasItem.getAtlasId(atlas);
            if (atlasId != null) {
                pendingWindowSlice = selectedSlice;
                MapAtlasesNetworking.CHANNEL.sendToServer(new C2SRequestAtlasWindowPacket(
                        atlasId, selectedSlice, (int) player.getX(), (int) player.getZ(),
                        pepjebs.mapatlases.config.MapAtlasesConfig.atlasWindowCells.get() + 2,
                        lectern == null ? null : lectern.getBlockPos()));
            }
        }

        MapDataHolder playerMap = isWherePlayerIs ? getMapClosestToPlayer() : null;
        MapItemSavedData center = isWherePlayerIs
                ? (playerMap == null ? null : playerMap.data)
                : this.getCenterMapForSelectedDim();
        if (center == null) {
            return;
        }
        this.mapWidget.resetAndCenter(center.centerX, center.centerZ, isWherePlayerIs, !sameDimension);
        for (var v : dimensionBookmarks) {
            v.setSelected(v.getDimension().equals(dimension));
        }
        recalculateDecorationWidgets();
    }

    protected void recalculateDecorationWidgets() {
        for (var v : decorationBookmarks) {
            this.removeWidget(v);
        }
        decorationBookmarks.clear();
        decorationScrollOffset = 0;

        if (!selectedSlice.hasMarkers()) {
            updateDecorationArrows();
            return;
        }
        List<DecorationHolder> mapIcons = new ArrayList<>();

        for (MapDataHolder holder : currentMaps.selectSection(selectedSlice)) {
            MapItemSavedData data = holder.data;
            for (var d : data.decorations.entrySet()) {
                MapDecoration deco = d.getValue();
                if (deco.renderOnFrame()) {
                    mapIcons.add(new DecorationHolder(deco, d.getKey(), holder));
                }
            }
        }

        int maxVisible = getMaxVisibleDecorations();
        int startY = (height - BOOK_HEIGHT) / 2 + 15;
        List<DecorationBookmarkButton> widgets = new ArrayList<>();
        for (int i = 0; i < mapIcons.size(); i++) {
            boolean vis = i < maxVisible; // scrollOffset is 0 after reset
            DecorationBookmarkButton pWidget = DecorationBookmarkButton.of(
                    (width - BOOK_WIDTH) / 2 + 10,
                    startY + i * MARKER_SEPARATION, mapIcons.get(i), this);
            pWidget.setIndex(i);
            pWidget.visible = vis;
            pWidget.active = vis;
            widgets.add(pWidget);
            this.decorationBookmarks.add(pWidget);
        }
        //add widget in order so they render optimized without unneded texture swaps
        widgets.sort(Comparator.comparingInt(DecorationBookmarkButton::getBatchGroup));
        widgets.forEach(this::addRenderableWidget);
        updateDecorationArrows();
    }

    private void updateDecorationArrows() {
        if (decorationArrowUp == null || decorationArrowDown == null) return;
        int total = decorationBookmarks.size();
        int maxVisible = getMaxVisibleDecorations();
        decorationArrowUp.setActive(decorationScrollOffset > 0);
        decorationArrowDown.setActive(decorationScrollOffset + maxVisible < total);
    }

    public void scrollDecorationUp() {
        if (decorationScrollOffset > 0) {
            decorationScrollOffset--;
            refreshDecorationVisibility();
        }
    }

    public void scrollDecorationDown() {
        if (decorationScrollOffset + getMaxVisibleDecorations() < decorationBookmarks.size()) {
            decorationScrollOffset++;
            refreshDecorationVisibility();
        }
    }

    private void refreshDecorationVisibility() {
        int maxVisible = getMaxVisibleDecorations();
        int startY = (height - BOOK_HEIGHT) / 2 + 15;
        for (int i = 0; i < decorationBookmarks.size(); i++) {
            DecorationBookmarkButton btn = decorationBookmarks.get(i);
            boolean vis = i >= decorationScrollOffset && i < decorationScrollOffset + maxVisible;
            btn.visible = vis;
            btn.active = vis;
            if (vis) {
                btn.setY(startY + (i - decorationScrollOffset) * MARKER_SEPARATION);
                btn.setIndex(i - decorationScrollOffset);
            }
        }
        updateDecorationArrows();
    }

    public void updateVisibleDecoration(int currentXCenter, int currentZCenter, float radius, boolean followingPlayer) {
        if (decorationBookmarks.isEmpty()) return;
        float minX = currentXCenter - radius;
        float maxX = currentXCenter + radius;
        float minZ = currentZCenter - radius;
        float maxZ = currentZCenter + radius;
        for (var bookmark : decorationBookmarks) {
            double x = bookmark.getWorldX();
            double z = bookmark.getWorldZ();
            if (x >= minX && x <= maxX && z >= minZ && z <= maxZ) bookmark.setSelected(true);
        }
        if (followingPlayer) {
            sortedDecorations.clear();
            sortedDecorations.addAll(decorationBookmarks);
            sortedDecorations.sort(Comparator.comparingDouble(bookmark ->
                    Mth.square(bookmark.getWorldX() - currentXCenter)
                            + Mth.square(bookmark.getWorldZ() - currentZCenter)));
            int maxVisible = getMaxVisibleDecorations();
            int startY = (height - BOOK_HEIGHT) / 2 + 15;
            for (int i = 0; i < sortedDecorations.size(); i++) {
                DecorationBookmarkButton d = sortedDecorations.get(i);
                boolean vis = i >= decorationScrollOffset && i < decorationScrollOffset + maxVisible;
                d.visible = vis;
                d.active = vis;
                if (vis) {
                    d.setY(startY + (i - decorationScrollOffset) * MARKER_SEPARATION);
                    d.setIndex(i - decorationScrollOffset);
                }
            }
            updateDecorationArrows();
        }
    }

    public void centerOnDecoration(DecorationBookmarkButton button) {
        int x = (int) button.getWorldX();
        int z = (int) button.getWorldZ();
        this.mapWidget.resetAndCenter(x, z, false, true);
    }

    public boolean decreaseSlice() {
        int current = selectedSlice.heightOrTop();
        MapType type = selectedSlice.type();
        ResourceKey<Level> dim = selectedSlice.dimension();
        Integer newHeight = currentMaps.getHeightTree(dim, type).floor(current - 1);
        return updateSlice(Slice.of(type, newHeight, dim));
    }

    //TODO: make static
    public boolean increaseSlice() {
        int current = selectedSlice.heightOrTop();
        MapType type = selectedSlice.type();
        ResourceKey<Level> dim = selectedSlice.dimension();
        Integer newHeight = currentMaps.getHeightTree(dim, type).ceiling(current + 1);
        return updateSlice(Slice.of(type, newHeight, dim));
    }

    public void cycleSliceType() {
        ResourceKey<Level> dim = selectedSlice.dimension();
        var slices = new ArrayList<>(currentMaps.getAvailableTypes(dim));
        if (!slices.isEmpty()) {
            int index = slices.indexOf(selectedSlice.type());
            index = (index + 1) % slices.size();
            MapType type = slices.get(index);
            TreeSet<Integer> heightTree = currentMaps.getHeightTree(dim, type);
            Integer ceiling = heightTree.floor(selectedSlice.heightOrTop());
            if (ceiling == null) ceiling = heightTree.first();
            updateSlice(Slice.of(type, ceiling, dim));
        }
    }

    private boolean updateSlice(Slice newSlice) {
        boolean changed = false;
        if (!Objects.equals(selectedSlice, newSlice)) {
            selectedSlice = newSlice;
            sliceButton.setSlice(selectedSlice);
            //notify server
            MapAtlasesNetworking.CHANNEL.sendToServer(new C2SSelectSlicePacket(selectedSlice,
                    lectern == null ? null : lectern.getBlockPos()));
            //update the client immediately
            MapAtlasItem.setSelectedSlice(atlas, selectedSlice);
            recalculateDecorationWidgets();
            changed = true;
        }
        //update button regardless
        var dim = selectedSlice.dimension();
        boolean manySlices = currentMaps.getHeightTree(dim, selectedSlice.type()).size() > 1;
        boolean manyTypes = currentMaps.getAvailableTypes(dim).size() != 1;
        sliceButton.refreshState(manySlices, manyTypes);
        sliceDown.setActive(manySlices);
        sliceUp.setActive(manySlices);
        mapWidget.resetZoom();
        return changed;
    }

    public boolean isEditingText() {
        return mapWidget != null && mapWidget.isEditingText();
    }

    public void clearCursorAction() {
        this.cursorAction = CursorAction.NONE;
    }

    public void toggleCursorAction(CursorAction targetAction) {
        if (this.cursorAction == targetAction) {
            this.cursorAction = CursorAction.NONE;
        } else {
            this.cursorAction = targetAction;
        }
    }

    public boolean isShearing() {
      return this.cursorAction == CursorAction.SHEARING;
    }

    public void shearMapAt(ColumnPos pos) {
        MapDataHolder selected = findMapContaining(pos.x(), pos.z());
        if (selected != null) {
            MapAtlasesNetworking.CHANNEL.sendToServer(new C2SRemoveMapPacket(selected.id));
            //also remove immediately
            currentMaps.remove(selected);
            recalculateDecorationWidgets();
        }
        this.clearCursorAction();
    }

    public static Vector4d scaleVector(double mouseX, double mouseZ, float scale, int w, int h) {
        Matrix4d matrix4d = new Matrix4d();

        // Calculate the translation and scaling factors
        double translateX = w / 2.0;
        double translateY = h / 2.0;
        double scaleFactor = scale - 1.0;

        // Apply translation to the matrix (combined)
        matrix4d.translate(translateX, translateY, 0);

        // Apply scaling to the matrix
        matrix4d.scale(1.0 + scaleFactor);

        // Apply translation back to the original position (combined)
        matrix4d.translate(-translateX, -translateY, 0);

        // Create a vector with the input coordinates
        Vector4d v = new Vector4d(mouseX, mouseZ, 0, 1.0F);

        // Apply the transformation matrix to the vector
        matrix4d.transform(v);
        return v;
    }

    public Minecraft getMinecraft() {
        return minecraft;
    }

}
