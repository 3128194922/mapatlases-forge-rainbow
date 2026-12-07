package pepjebs.mapatlases.integration;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import pepjebs.mapatlases.item.MapAtlasItem;
import pepjebs.mapatlases.lifecycle.MapAtlasesServerEvents;
import pepjebs.mapatlases.utils.MapAtlasesAccessUtils;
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
            ItemStack active = MapAtlasesAccessUtils.getAtlasFromPlayerByConfig(player);
            if (active != stack && !ItemStack.isSameItemSameTags(active, stack)) {
                return;
            }
            MapAtlasesServerEvents.onAtlasTick(player, stack);
        }
    }
}
