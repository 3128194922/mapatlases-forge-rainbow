package pepjebs.mapatlases.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import pepjebs.mapatlases.client.MapAtlasesClient;
import pepjebs.mapatlases.item.MapAtlasItem;
import pepjebs.mapatlases.map_collection.IMapCollection;
import pepjebs.mapatlases.networking.C2STakeAtlasPacket;
import pepjebs.mapatlases.networking.MapAtlasesNetworking;
import pepjebs.mapatlases.utils.MapDataHolder;
import pepjebs.mapatlases.utils.Slice;

public class BigMapScreen extends Screen {

    private final ItemStack atlas;
    private final Level level;
    private final Player player;
    private final IMapCollection maps;
    private final Slice slice;
    @Nullable
    private final LecternBlockEntity lectern;

    @Nullable
    private BigMapWidget mapWidget;

    public BigMapScreen(ItemStack atlas) {
        this(atlas, null);
    }

    public BigMapScreen(ItemStack atlas, @Nullable LecternBlockEntity lectern) {
        super(Component.translatable("screen.map_atlases.big_map"));
        this.atlas = atlas;
        this.lectern = lectern;
        this.level = Minecraft.getInstance().level;
        this.player = Minecraft.getInstance().player;
        this.maps = MapAtlasItem.getMaps(atlas, level);
        this.maps.addNotSynced(level);
        this.slice = MapAtlasItem.getSelectedSlice(atlas, level.dimension());
    }

    @Override
    protected void init() {
        super.init();
        MapDataHolder center = maps.getClosest(player, slice);
        if (center == null) {
            this.onClose();
            return;
        }
        int mapHeight = lectern != null ? height - 36 : height;
        this.mapWidget = new BigMapWidget(0, 0, width, mapHeight, maps, slice, center);
        this.addRenderableWidget(mapWidget);
        this.setFocused(mapWidget);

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
        graphics.drawString(this.font,
                Component.translatable("message.map_atlases.big_map.hint"),
                8, lectern != null ? this.height - 46 : this.height - 14, 0xFFB0B0B0);
    }

    @Override
    public void tick() {
        super.tick();
        if (mapWidget != null) {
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
        if (keyCode == GLFW.GLFW_KEY_ESCAPE
                || MapAtlasesClient.OPEN_ATLAS_KEYBIND.matches(keyCode, scanCode)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
