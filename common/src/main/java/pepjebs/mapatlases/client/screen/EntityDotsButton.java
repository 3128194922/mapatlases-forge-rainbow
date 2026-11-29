package pepjebs.mapatlases.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import pepjebs.mapatlases.client.MapAtlasesClient;

/**
 * 生物雷达开关：16x16 指南针图标，位于剪刀按钮正下方。
 * 关闭时压暗显示，悬停时描边，点击立即切换。
 */
public class EntityDotsButton extends BookmarkButton {

    private static final ResourceLocation COMPASS =
            new ResourceLocation("minecraft", "textures/item/compass.png");
    private static final int SIZE = 16;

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
        RenderSystem.enableBlend();
        if (!on) {
            RenderSystem.setShaderColor(0.35F, 0.35F, 0.35F, 1.0F);
        }
        graphics.blit(COMPASS, this.getX(), this.getY(), 0, 0, SIZE, SIZE, SIZE, SIZE);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

        if (this.isHovered) {
            graphics.fill(this.getX() - 1, this.getY() - 1, this.getX() + SIZE + 1, this.getY(), 0xFFFFFFFF);
            graphics.fill(this.getX() - 1, this.getY() + SIZE, this.getX() + SIZE + 1, this.getY() + SIZE + 1, 0xFFFFFFFF);
            graphics.fill(this.getX() - 1, this.getY(), this.getX(), this.getY() + SIZE, 0xFFFFFFFF);
            graphics.fill(this.getX() + SIZE, this.getY(), this.getX() + SIZE + 1, this.getY() + SIZE, 0xFFFFFFFF);
        }
        RenderSystem.disableBlend();

        if (parentScreen.isEditingText()) isHovered = false;
    }
}
