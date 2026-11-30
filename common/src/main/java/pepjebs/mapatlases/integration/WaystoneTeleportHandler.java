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
        boolean free = player.isCreative();
        ItemStack scroll = free ? ItemStack.EMPTY
                : InventoryUtils.find(player, WaystoneTeleportHandler::isWarpScroll);
        if (!free && scroll.isEmpty()) {
            player.sendSystemMessage(Component.translatable("message.map_atlases.waystone.no_scroll"));
            return;
        }

        ItemStack original = free ? ItemStack.EMPTY : scroll.copy();
        if (!free) {
            scroll.shrink(1);
            player.getInventory().setChanged();
        }
        try {
            var result = WaystonesAPI.forceTeleportToWaystone(player, waystone);
            if (result.left().isEmpty()) {
                if (!free) {
                    InventoryUtils.refund(player, original);
                }
                player.sendSystemMessage(Component.translatable("message.map_atlases.waystone.failed"));
            } else {
                player.sendSystemMessage(Component.translatable(free
                        ? "message.map_atlases.waystone.success_creative"
                        : "message.map_atlases.waystone.success"));
            }
        } catch (RuntimeException exception) {
            if (!free) {
                InventoryUtils.refund(player, original);
            }
            player.sendSystemMessage(Component.translatable("message.map_atlases.waystone.failed"));
        }
    }

    private static boolean isWarpScroll(ItemStack stack) {
        Item item = BuiltInRegistries.ITEM.get(WARP_SCROLL_ID);
        return item != null && stack.is(item);
    }
}
