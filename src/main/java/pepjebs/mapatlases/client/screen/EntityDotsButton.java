package pepjebs.mapatlases.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import pepjebs.mapatlases.client.MapAtlasesClient;

/**
 * 生物雷达开关：16x16 指南针图标，位于剪刀按钮正下方。
 * 关闭时压暗显示，悬停时描边，点击立即切换。
 */
public class EntityDotsButton extends BookmarkButton {

    private static final int SIZE = 16;
    private static final ItemStack COMPASS = new ItemStack(Items.COMPASS);

    protected EntityDotsButton(int pX, int pY, AtlasOverviewScreen screen) {
        super(pX, pY, SIZE, SIZE, 47, 152, screen);
        this.setTooltip(createTooltip());
    }

    @Override
    public void onClick(double mouseX, double mouseY) {
        MapAtlasesClient.toggleEntityDots();
        this.setTooltip(createTooltip());
    }

    @Override
    public Tooltip createTooltip() {
        return Tooltip.create(Component.translatable(MapAtlasesClient.isEntityDotsVisible()
                ? "screen.map_atlases.entity_dots_on"
                : "screen.map_atlases.entity_dots_off"));
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (!visible || !active) return;

        boolean on = MapAtlasesClient.isEntityDotsVisible();
        // 1.20.1 没有 compass.png（只有 compass_XX 动画帧），直接渲染指南针物品最稳。
        graphics.renderItem(COMPASS, this.getX(), this.getY());

        // 物品渲染带 z 偏移，覆盖层要再往前推，否则会被指南针挡住。
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(0, 0, 200);
        if (!on) {
            graphics.fill(this.getX(), this.getY(), this.getX() + SIZE, this.getY() + SIZE, 0x99000000);
        }

        if (this.isHovered) {
            graphics.fill(this.getX() - 1, this.getY() - 1, this.getX() + SIZE + 1, this.getY(), 0xFFFFFFFF);
            graphics.fill(this.getX() - 1, this.getY() + SIZE, this.getX() + SIZE + 1, this.getY() + SIZE + 1, 0xFFFFFFFF);
            graphics.fill(this.getX() - 1, this.getY(), this.getX(), this.getY() + SIZE, 0xFFFFFFFF);
            graphics.fill(this.getX() + SIZE, this.getY(), this.getX() + SIZE + 1, this.getY() + SIZE, 0xFFFFFFFF);
        }
        pose.popPose();

        if (parentScreen.isEditingText()) isHovered = false;
    }
}
