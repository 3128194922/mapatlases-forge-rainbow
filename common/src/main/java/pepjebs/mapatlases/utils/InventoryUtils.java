package pepjebs.mapatlases.utils;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.function.Predicate;

public final class InventoryUtils {

    private InventoryUtils() {
    }

    public static ItemStack find(Player player, Predicate<ItemStack> predicate) {
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty() && predicate.test(stack)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    public static boolean consume(Player player, Predicate<ItemStack> predicate) {
        ItemStack stack = find(player, predicate);
        if (stack.isEmpty()) {
            return false;
        }
        stack.shrink(1);
        player.getInventory().setChanged();
        return true;
    }

    public static void refund(Player player, ItemStack original) {
        ItemStack refund = original.copy();
        refund.setCount(1);
        if (!player.getInventory().add(refund)) {
            player.drop(refund, false);
        }
    }
}
