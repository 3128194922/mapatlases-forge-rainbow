package pepjebs.mapatlases.integration;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import pepjebs.mapatlases.item.MapAtlasItem;
import pepjebs.mapatlases.lifecycle.MapAtlasesServerEvents;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

/**
 * Curios-only atlas item. It is only constructed when Curios is present, so the common
 * item class does not need a hard dependency on Curios.
 */
public class CuriosAtlasItem extends MapAtlasItem implements ICurioItem {

    public CuriosAtlasItem(Properties properties) {
        super(properties);
    }

    @Override
    public void curioTick(SlotContext slotContext, ItemStack stack) {
        if (slotContext.getWearer() instanceof ServerPlayer player) {
            MapAtlasesServerEvents.onAtlasTick(player, stack);
        }
    }

    @Override
    public void onEquip(SlotContext slotContext, ItemStack newStack, ItemStack previousStack) {
        if (slotContext.getWearer() instanceof net.minecraft.world.entity.player.Player player) {
            CuriosCompat.setAtlasInCurio(player, true);
        }
    }

    @Override
    public void onUnequip(SlotContext slotContext, ItemStack newStack, ItemStack previousStack) {
        if (slotContext.getWearer() instanceof net.minecraft.world.entity.player.Player player) {
            CuriosCompat.setAtlasInCurio(player, false);
        }
    }
}
