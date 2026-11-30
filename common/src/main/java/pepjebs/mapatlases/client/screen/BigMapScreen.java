package pepjebs.mapatlases.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import pepjebs.mapatlases.client.MapAtlasesClient;
import pepjebs.mapatlases.item.MapAtlasItem;
import pepjebs.mapatlases.map_collection.FullSliceMapCollection;
import pepjebs.mapatlases.map_collection.IMapCollection;
import pepjebs.mapatlases.networking.C2STakeAtlasPacket;
import pepjebs.mapatlases.networking.C2SRequestBigMapPacket;
import pepjebs.mapatlases.networking.MapAtlasesNetworking;
import pepjebs.mapatlases.networking.S2CBigMapIndexPacket;
import pepjebs.mapatlases.utils.MapDataHolder;
import pepjebs.mapatlases.utils.Slice;
import pepjebs.mapatlases.utils.WaypointPins;

public class BigMapScreen extends Screen {

    private static final int PALETTE_X = 8;
    private static final int PALETTE_Y = 20;

    private final Level level;
    private final Player player;
    private final Slice slice;
    private final String indexKey;
    private final IMapCollection windowMaps;
    private final FullSliceMapCollection fullMaps;
    @Nullable
    private final LecternBlockEntity lectern;

    @Nullable
    private BigMapWidget mapWidget;
    private boolean indexRequested;

    public BigMapScreen(ItemStack atlas) {
        this(atlas, null);
    }

    public BigMapScreen(ItemStack atlas, @Nullable LecternBlockEntity lectern) {
        super(Component.translatable("screen.map_atlases.big_map"));
        this.lectern = lectern;
        this.level = Minecraft.getInstance().level;
        this.player = Minecraft.getInstance().player;
        this.slice = MapAtlasItem.getSelectedSlice(atlas, level.dimension());
        this.windowMaps = MapAtlasItem.getMaps(atlas, level);
        this.windowMaps.addNotSynced(level);
        this.indexKey = MapAtlasItem.getIndexKey(atlas);
        this.fullMaps = new FullSliceMapCollection(indexKey, slice, windowMaps.getScale());
    }

    @Override
    protected void init() {
        super.init();
        MapDataHolder center = windowMaps.getClosest(player, slice);
        if (center == null) {
            center = fullMaps.getClosest(player.getX(), player.getZ(), slice);
        }
        if (center == null) {
            this.onClose();
            return;
        }
        int mapHeight = lectern != null ? height - 36 : height;
        this.mapWidget = new BigMapWidget(0, 0, width, mapHeight, fullMaps, slice, center);
        this.addRenderableWidget(mapWidget);
        this.setFocused(mapWidget);
        if (!indexRequested) {
            indexRequested = true;
            MapAtlasesNetworking.CHANNEL.sendToServer(new C2SRequestBigMapPacket(indexKey, slice));
        }

        if (lectern != null) {
            int buttonY = this.height - 30;
            this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose())
                    .bounds(this.width / 2 - 102, buttonY, 98, 20).build());
            if (player.mayBuild()) {
                this.addRenderableWidget(Button.builder(Component.translatable("lectern.take_book"), button -> {
                    MapAtlasesNetworking.CHANNEL.sendToServer(new C2STakeAtlasPacket(lectern.getBlockPos()));
                    this.onClose();
                }).bounds(this.width / 2 + 4, buttonY, 98, 20).build());
            }
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        this.renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, delta);

        graphics.drawString(this.font, this.title, 8, 8, 0xFFFFFFFF);
        Integer layerHeight = slice.height();
        Component layerName = layerHeight == null
                ? Component.translatable("message.map_atlases.layer.surface")
                : Component.translatable("message.map_atlases.layer.cave", layerHeight);
        graphics.drawString(this.font, layerName,
                this.width - this.font.width(layerName) - 8, 8, 0xFFE0E0E0);
        PinPalette.draw(graphics, PALETTE_X, PALETTE_Y);
        graphics.drawString(this.font,
                Component.translatable("message.map_atlases.pin_color", WaypointPins.selected().displayName()),
                PALETTE_X + PinPalette.width() + 6, PALETTE_Y + 1, 0xFFE0E0E0);
        graphics.drawString(this.font,
                Component.translatable("message.map_atlases.big_map.hint"),
                8, lectern != null ? this.height - 46 : this.height - 14, 0xFFB0B0B0);
    }

    @Override
    public void tick() {
        super.tick();
        if (mapWidget != null) {
            fullMaps.setView(mapWidget.getCurrentXCenter(), mapWidget.getCurrentZCenter(),
                    (mapWidget.getZoomLevel() * 0.75 + 2.0) * mapWidget.getMapBlocksSize());
            fullMaps.addNotSynced(level);
            mapWidget.tick();
        }
        if (lectern != null) {
            boolean tooFar = player.distanceToSqr(lectern.getBlockPos().getX(), lectern.getBlockPos().getY(),
                    lectern.getBlockPos().getZ()) > 64.0D;
            if (lectern.isRemoved() || tooFar || !(lectern.getBook().getItem() instanceof MapAtlasItem)) {
                this.onClose();
            }
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (mapWidget != null && mapWidget.isEditingText()) {
            return mapWidget.keyPressed(keyCode, scanCode, modifiers);
        }
        if (selectPinColor(keyCode)) {
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE
                || MapAtlasesClient.OPEN_ATLAS_KEYBIND.matches(keyCode, scanCode)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && PinPalette.mouseClicked(mouseX, mouseY, PALETTE_X, PALETTE_Y)) {
            Minecraft.getInstance().getSoundManager().play(
                    SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.4F));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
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
    public boolean isPauseScreen() {
        return false;
    }

    public void acceptIndex(S2CBigMapIndexPacket packet) {
        if (!packet.indexKey().equals(indexKey) || !packet.slice().equals(slice)) {
            return;
        }
        fullMaps.applyIndex(packet.scale(), packet.entries());
        if (mapWidget != null) {
            mapWidget.setMaps(fullMaps);
            mapWidget.fitToContent();
        }
    }

    @Override
    public void onClose() {
        fullMaps.close(level);
        super.onClose();
    }
}
