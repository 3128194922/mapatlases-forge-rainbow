package pepjebs.mapatlases.utils;

import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundMapItemDataPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.jetbrains.annotations.NotNull;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.config.MapAtlasesConfig;
import pepjebs.mapatlases.integration.CuriosCompat;
import pepjebs.mapatlases.item.MapAtlasItem;
import pepjebs.mapatlases.mixin.MapItemSavedDataAccessor;
import pepjebs.mapatlases.networking.MapAtlasesNetworking;
import pepjebs.mapatlases.networking.S2CMapPacketWrapper;

import java.util.ArrayList;
import java.util.List;

public class MapAtlasesAccessUtils {


    public static boolean isValidFilledMap(ItemStack item) {
        return MapType.fromItem(item.getItem()) != null && MapItem.getMapId(item) != null;
    }

    public static boolean isValidEmptyMap(ItemStack item) {
        return MapType.isEmptyMap(item.getItem());
    }


    public static MapDataHolder findMapFromItemStack(Level level, ItemStack item) {
        return MapDataHolder.findFromId(level, MapItem.getMapId(item));
    }

    public static int findMapIntFromString(String id) {
        return Integer.parseInt(id.split("_")[1]);
    }

    public static boolean isWithinLecternReach(ServerPlayer player, BlockPos pos) {
        return player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) <= 64.0D;
    }

    @NotNull
    public static ItemStack getAtlasFromLectern(ServerPlayer player, BlockPos pos) {
        if (!isWithinLecternReach(player, pos)
                || !(player.level().getBlockEntity(pos) instanceof LecternBlockEntity lectern)) {
            return ItemStack.EMPTY;
        }
        return lectern.getBook();
    }


    @NotNull
    private static ItemStack getAtlasFromInventory(Inventory inventory, boolean onlyHotbar) {
        int max = onlyHotbar ? 9 : inventory.getContainerSize();
        for (int i = 0; i < max; ++i) {
            ItemStack itemstack = inventory.getItem(i);
            if (itemstack.is(MapAtlasesMod.MAP_ATLAS.get())) {
                return itemstack;
            }
        }
        return ItemStack.EMPTY;
    }

    @NotNull
    public static ItemStack getAtlasFromPlayerByConfig(Player player) {
        Inventory inventory = player.getInventory();
        var loc = MapAtlasesConfig.activationLocation.get();
        // first scan hand
        ItemStack atlasFromMainHand = player.getMainHandItem();
        if (atlasFromMainHand.is(MapAtlasesMod.MAP_ATLAS.get())) {
            return atlasFromMainHand;
        }
        // then offhand
        if (loc.hasOffhand()) {
            ItemStack atlasFromOffHand = player.getOffhandItem();
            if (atlasFromOffHand.is(MapAtlasesMod.MAP_ATLAS.get())) {
                return atlasFromOffHand;
            }
        }
        //then curios
        ItemStack atlasFromCurio = getAtlasFromCurioOrTrinket(player);
        if (!atlasFromCurio.isEmpty()) {
            return atlasFromCurio;
        }
        if (loc.scanAll()) {
            return getAtlasFromInventory(inventory, false);
        } else if (loc.hasHotbar()) {
            return getAtlasFromInventory(inventory, true);
        }
        return ItemStack.EMPTY;
    }

    public static ItemStack getAtlasFromCurioOrTrinket(Player player) {
        if (MapAtlasesMod.CURIOS) {
            ItemStack itemStack = CuriosCompat.getAtlasInCurio(player);
            if (!itemStack.isEmpty()) return itemStack;
        }
        return ItemStack.EMPTY;
    }

    /**
     * Atlas used to drive the minimap HUD. When Curios is installed only the Curios
     * slot (head) counts; without Curios the regular config-based scan is used.
     */
    public static ItemStack getAtlasForHud(Player player) {
        if (MapAtlasesMod.CURIOS) {
            return CuriosCompat.getAtlasInCurio(player);
        }
        return getAtlasFromPlayerByConfig(player);
    }

    /**
     * Atlas that can open the big map with the M key: Curios slot, main hand or off-hand only.
     */
    public static ItemStack getAtlasFromCurioOrHands(Player player) {
        ItemStack mainHand = player.getMainHandItem();
        if (mainHand.is(MapAtlasesMod.MAP_ATLAS.get())) {
            return mainHand;
        }
        ItemStack offHand = player.getOffhandItem();
        if (offHand.is(MapAtlasesMod.MAP_ATLAS.get())) {
            return offHand;
        }
        if (MapAtlasesMod.CURIOS) {
            ItemStack curio = CuriosCompat.getAtlasInCurio(player);
            if (!curio.isEmpty()) {
                return curio;
            }
        }
        return ItemStack.EMPTY;
    }

    public static int getMapCountToAdd(ItemStack atlas, ItemStack bottomItem, Level level) {
        int existingMapCount = MapAtlasItem.getMaps(atlas, level).getCount() + MapAtlasItem.getEmptyMaps(atlas);
        int amountToAdd = bottomItem.getCount() * MapAtlasesConfig.mapEntryValueMultiplier.get();
        int max = MapAtlasItem.getMaxMapCount();
        if (max != -1) {
            int room = Math.max(0, max - existingMapCount);
            amountToAdd = Math.min(amountToAdd, room);
        }
        return Math.max(0, amountToAdd);
    }

    public static void updateMapDataAndSync(
            MapDataHolder holder,
            ServerPlayer player,
            ItemStack atlas,
            TriState forceBeingCarried
    ) {
        MapItemSavedDataAccessor accessor = (MapItemSavedDataAccessor) holder.data;
        boolean wasCarried = accessor.getCarriedByPlayers().containsKey(player);
        MapAtlasesMod.setMapInInventoryHack(forceBeingCarried);
        try {
            holder.data.tickCarriedBy(player, atlas);
            syncMapDataToClient(holder, player);
        } finally {
            MapAtlasesMod.setMapInInventoryHack(TriState.PASS);
            if (forceBeingCarried == TriState.SET_TRUE && !wasCarried) {
                removeCarriedBy(holder.data, player);
            }
        }
    }

    private static void removeCarriedBy(MapItemSavedData data, Player player) {
        MapItemSavedDataAccessor accessor = (MapItemSavedDataAccessor) data;
        MapItemSavedData.HoldingPlayer holding = accessor.getCarriedByPlayers().remove(player);
        if (holding != null) {
            accessor.getCarriedBy().remove(holding);
            accessor.invokeRemoveDecoration(player.getName().getString());
        }
    }


    // will fail if tickCarriedBy isnt sent
    private static void syncMapDataToClient(MapDataHolder holder, ServerPlayer player) {
        // We use a wrapper packet because the vanilla update packet does not carry the map
        // center/dimension, which the atlas needs for maps that are not the vanilla held map.
        Packet<?> p = holder.data.getUpdatePacket(holder.id, player);
        if (p != null) {
            if (p instanceof ClientboundMapItemDataPacket pp) {
                MapAtlasesNetworking.CHANNEL.sendToClientPlayer(player, new S2CMapPacketWrapper(holder.data, pp));
            } else {
                player.connection.send(p);
            }
        }
    }

    /**
     * Sends the complete color array even when the map has no dirty region. Windowed
     * atlases drop client map data when it leaves the viewport, and vanilla only sends
     * changed patches, so re-entering players would otherwise see a blank map.
     */
    public static void sendFullMapData(MapDataHolder holder, ServerPlayer player, ItemStack atlas) {
        MapItemSavedDataAccessor accessor = (MapItemSavedDataAccessor) holder.data;
        boolean wasCarried = accessor.getCarriedByPlayers().containsKey(player);
        MapAtlasesMod.setMapInInventoryHack(TriState.SET_TRUE);
        try {
            holder.data.tickCarriedBy(player, atlas);
            List<MapDecoration> decorations = new ArrayList<>(
                    ((MapItemSavedDataAccessor) holder.data).mapatlases$getDecorations().values());
            byte[] colors = holder.data.colors.clone();
            ClientboundMapItemDataPacket packet = new ClientboundMapItemDataPacket(
                    holder.id, holder.data.scale, holder.data.locked, decorations,
                    new MapItemSavedData.MapPatch(0, 0, 128, 128, colors));
            MapAtlasesNetworking.CHANNEL.sendToClientPlayer(player,
                    new S2CMapPacketWrapper(holder.data, packet, true));
        } finally {
            MapAtlasesMod.setMapInInventoryHack(TriState.PASS);
            if (!wasCarried) {
                removeCarriedBy(holder.data, player);
            }
        }
    }

}
