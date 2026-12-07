package pepjebs.mapatlases;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.List;

import pepjebs.mapatlases.forge.PlatStuffImpl;

public class PlatStuff {
    public static boolean isShear(ItemStack bottomItem) {
        return PlatStuffImpl.isShear(bottomItem);
    }

    public static boolean isBoss(EntityType<?> type) {
        return PlatStuffImpl.isBoss(type);
    }

    public static CompoundTag getPersistentData(Player player) {
        return PlatStuffImpl.getPersistentData(player);
    }

    public static void drawString(GuiGraphics g, Font font, String text, float x, float y, int i, boolean b) {
        PlatStuffImpl.drawString(g, font, text, x, y, i, b);
    }

    public static boolean isSimple(NonNullList<Ingredient> ingredients) {
        return PlatStuffImpl.isSimple(ingredients);
    }

    public static boolean findMatches(List<ItemStack> inputs, NonNullList<Ingredient> ingredients) {
        return PlatStuffImpl.findMatches(inputs, ingredients);
    }

}
