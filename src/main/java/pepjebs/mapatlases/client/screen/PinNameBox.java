package pepjebs.mapatlases.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

public final class PinNameBox {

    private final EditBox editBox;
    private final Font font;
    private final Consumer<String> onDone;
    private final Runnable onCancel;
    private boolean active;

    public PinNameBox(Font font, int x, int y, int width, int height,
                      Consumer<String> onDone, Runnable onCancel) {
        this.editBox = new EditBox(font, x, y, width, height,
                Component.translatable("message.map_atlases.marker_name"));
        this.font = font;
        this.editBox.setMaxLength(32);
        this.editBox.setVisible(false);
        this.editBox.setCanLoseFocus(false);
        this.onDone = onDone;
        this.onCancel = onCancel;
    }

    public void begin() {
        active = true;
        editBox.setValue("");
        editBox.setVisible(true);
        editBox.setFocused(true);
    }

    private void finish() {
        active = false;
        editBox.setFocused(false);
        editBox.setVisible(false);
    }

    public boolean isActive() {
        return active;
    }

    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        render(graphics, mouseX, mouseY, partialTick, 1.0F);
    }

    /**
     * @param inverseScale screen-space scale compensation, used inside scaled parents
     */
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick,
                       float inverseScale) {
        if (!active) {
            return;
        }
        var pose = graphics.pose();
        if (inverseScale != 1.0F) {
            float centerX = editBox.getX() + editBox.getWidth() / 2.0F;
            float centerY = editBox.getY() + editBox.getHeight() / 2.0F;
            pose.pushPose();
            pose.translate(centerX, centerY, 30);
            pose.scale(inverseScale, inverseScale, 1);
            pose.translate(-centerX, -centerY, 0);
        }
        graphics.drawString(font, Component.translatable("message.map_atlases.marker_name"),
                editBox.getX(), editBox.getY() - 11, 0xFFFFFFFF, true);
        editBox.render(graphics, mouseX, mouseY, partialTick);
        if (inverseScale != 1.0F) {
            pose.popPose();
        }
    }

    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!active) {
            return false;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            String name = editBox.getValue().trim();
            finish();
            onDone.accept(name);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            finish();
            onCancel.run();
            return true;
        }
        return editBox.keyPressed(keyCode, scanCode, modifiers);
    }

    public boolean charTyped(char codePoint, int modifiers) {
        return active && editBox.charTyped(codePoint, modifiers);
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return active && editBox.mouseClicked(mouseX, mouseY, button);
    }
}
