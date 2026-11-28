package pepjebs.mapatlases.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import pepjebs.mapatlases.utils.WaypointPins;

public final class PinPalette {

    public static final int SIZE = 8;
    public static final int GAP = 2;

    private PinPalette() {
    }

    public static int width() {
        return WaypointPins.Color.values().length * SIZE
                + (WaypointPins.Color.values().length - 1) * GAP;
    }

    public static void draw(GuiGraphics graphics, int x, int y) {
        WaypointPins.Color[] colors = WaypointPins.Color.values();
        for (int i = 0; i < colors.length; i++) {
            int sx = x + i * (SIZE + GAP);
            if (i == WaypointPins.selectedIndex()) {
                graphics.fill(sx - 1, y - 1, sx + SIZE + 1, y, 0xFFFFFFFF);
                graphics.fill(sx - 1, y + SIZE, sx + SIZE + 1, y + SIZE + 1, 0xFFFFFFFF);
                graphics.fill(sx - 1, y, sx, y + SIZE, 0xFFFFFFFF);
                graphics.fill(sx + SIZE, y, sx + SIZE + 1, y + SIZE, 0xFFFFFFFF);
            }
            graphics.blit(colors[i].smallTexture(), sx, y, SIZE, SIZE,
                    0, 0, 8, 8, 8, 8);
        }
    }

    public static boolean mouseClicked(double mouseX, double mouseY, int x, int y) {
        if (mouseY < y - 1 || mouseY >= y + SIZE + 1) {
            return false;
        }
        WaypointPins.Color[] colors = WaypointPins.Color.values();
        for (int i = 0; i < colors.length; i++) {
            int sx = x + i * (SIZE + GAP);
            if (mouseX >= sx - 1 && mouseX < sx + SIZE + 1) {
                WaypointPins.select(i);
                return true;
            }
        }
        return false;
    }
}
