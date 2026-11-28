package pepjebs.mapatlases.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.client.MapAtlasesClient;
import pepjebs.mapatlases.item.MapAtlasItem;
import pepjebs.mapatlases.map_collection.IMapCollection;
import pepjebs.mapatlases.utils.MapDataHolder;
import pepjebs.mapatlases.utils.Slice;

public class BigMapScreen extends Screen {

    private final ItemStack atlas;
    private final Level level;
    private final Player player;
    private final IMapCollection maps;
    private final Slice slice;

    @Nullable
    private BigMapWidget mapWidget;

    public BigMapScreen(ItemStack atlas) {
        super(Component.translatable("screen.map_atlases.big_map"));
        this.atlas = atlas;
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
        this.mapWidget = new BigMapWidget(0, 0, width, height, maps, slice, center);
        this.addRenderableWidget(mapWidget);
        this.setFocused(mapWidget);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        this.renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, delta);

        graphics.drawString(this.font, this.title, 8, 8, 0xFFFFFFFF);
        graphics.drawString(this.font,
                Component.translatable("message.map_atlases.big_map.hint"),
                8, this.height - 14, 0xFFB0B0B0);
    }

    @Override
    public void tick() {
        super.tick();
        if (mapWidget != null) {
            mapWidget.tick();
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
