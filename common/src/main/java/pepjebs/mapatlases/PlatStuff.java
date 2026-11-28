package pepjebs.mapatlases;

import dev.architectury.injectables.annotations.ExpectPlatform;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.List;

public class PlatStuff {
    @ExpectPlatform
    public static boolean isShear(ItemStack bottomItem) {
        throw new AssertionError();
    }

    @ExpectPlatform
    public static boolean isBoss(EntityType<?> type) {
        throw new AssertionError();
    }

    @ExpectPlatform
    public static CompoundTag getPersistentData(Player player) {
        throw new AssertionError();
    }

    @ExpectPlatform
    public static void drawString(GuiGraphics g, Font font, String text, float x, float y, int i, boolean b) {

        throw new AssertionError();
    }

    @ExpectPlatform
    public static boolean isSimple(NonNullList<Ingredient> ingredients) {
        throw new AssertionError();
    }

    @ExpectPlatform
    public static boolean findMatches(List<ItemStack> inputs, NonNullList<Ingredient> ingredients) {
        throw new AssertionError();
    }

}
