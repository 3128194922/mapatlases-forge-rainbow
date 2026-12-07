package pepjebs.mapatlases.forge;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.common.Tags;
import net.minecraftforge.common.util.RecipeMatcher;

import java.util.List;

public class PlatStuffImpl {
    public static boolean isShear(ItemStack bottomItem) {
        return bottomItem.is(Tags.Items.SHEARS);
    }

    public static boolean isBoss(EntityType<?> type) {
        return type.is(Tags.EntityTypes.BOSSES);
    }

    public static CompoundTag getPersistentData(Player player) {
        return player.getPersistentData();
    }

    public static void drawString(GuiGraphics g, Font font, String text, float x, float y, int i, boolean b) {
        g.drawString(font, text, x, y, i, b);
    }

    public static boolean isSimple(NonNullList<Ingredient> ingredients) {
        return ingredients.stream().allMatch(Ingredient::isSimple);
    }

    public static boolean findMatches(List<ItemStack> inputs, NonNullList<Ingredient> ingredients) {
        return RecipeMatcher.findMatches(inputs, ingredients) != null;
    }

}
