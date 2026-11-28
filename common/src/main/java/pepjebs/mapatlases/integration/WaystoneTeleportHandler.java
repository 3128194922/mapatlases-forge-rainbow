package pepjebs.mapatlases.integration;

import net.blay09.mods.waystones.api.IWaystone;
import net.blay09.mods.waystones.api.WaystonesAPI;
import net.blay09.mods.waystones.core.PlayerWaystoneManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import pepjebs.mapatlases.utils.InventoryUtils;

import java.util.Optional;
import java.util.UUID;

public final class WaystoneTeleportHandler {

    private static final ResourceLocation WARP_SCROLL_ID =
            new ResourceLocation("waystones", "warp_scroll");

    private WaystoneTeleportHandler() {
    }

    public static void handle(ServerPlayer player, UUID waystoneId) {
        Optional<IWaystone> optional = Optional.empty();
        for (var level : player.server.getAllLevels()) {
            optional = WaystonesAPI.getWaystone(level, waystoneId);
            if (optional.isPresent()) {
                break;
            }
        }
        if (optional.isEmpty() || !optional.get().isValid()) {
            player.sendSystemMessage(Component.translatable("message.map_atlases.waystone.invalid"));
            return;
        }
        IWaystone waystone = optional.get();
        if (!PlayerWaystoneManager.isWaystoneActivated(player, waystone)) {
            player.sendSystemMessage(Component.translatable("message.map_atlases.waystone.not_activated"));
            return;
        }
        ItemStack scroll = InventoryUtils.find(player, WaystoneTeleportHandler::isWarpScroll);
        if (scroll.isEmpty()) {
            player.sendSystemMessage(Component.translatable("message.map_atlases.waystone.no_scroll"));
            return;
        }

        ItemStack original = scroll.copy();
        scroll.shrink(1);
        player.getInventory().setChanged();
        try {
            var result = WaystonesAPI.forceTeleportToWaystone(player, waystone);
            if (result.left().isEmpty()) {
                InventoryUtils.refund(player, original);
                player.sendSystemMessage(Component.translatable("message.map_atlases.waystone.failed"));
            } else {
                player.sendSystemMessage(Component.translatable("message.map_atlases.waystone.success"));
            }
        } catch (RuntimeException exception) {
            InventoryUtils.refund(player, original);
            player.sendSystemMessage(Component.translatable("message.map_atlases.waystone.failed"));
        }
    }

    private static boolean isWarpScroll(ItemStack stack) {
        Item item = BuiltInRegistries.ITEM.get(WARP_SCROLL_ID);
        return item != null && stack.is(item);
    }
}
