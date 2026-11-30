package pepjebs.mapatlases.networking;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundMapItemDataPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import pepjebs.mapatlases.mixin.MapItemSavedDataAccessor;
import pepjebs.mapatlases.utils.WaypointPins;

public class C2SAddWaypointPacket implements Message {

    private final int mapId;
    private final int x;
    private final int z;
    private final int color;
    private final String name;

    public C2SAddWaypointPacket(FriendlyByteBuf buf) {
        this.mapId = buf.readVarInt();
        this.x = buf.readVarInt();
        this.z = buf.readVarInt();
        this.color = buf.readVarInt();
        this.name = buf.readUtf(32);
    }

    public C2SAddWaypointPacket(int mapId, int x, int z, int color) {
        this(mapId, x, z, color, "");
    }

    public C2SAddWaypointPacket(int mapId, int x, int z, int color, String name) {
        this.mapId = mapId;
        this.x = x;
        this.z = z;
        this.color = color;
        this.name = name == null ? "" : name;
    }

    @Override
    public void writeToBuffer(FriendlyByteBuf buf) {
        buf.writeVarInt(mapId);
        buf.writeVarInt(x);
        buf.writeVarInt(z);
        buf.writeVarInt(color);
        buf.writeUtf(name, 32);
    }

    @Override
    public void handle(ChannelHandler.Context context) {
        if (!(context.getSender() instanceof ServerPlayer player)) return;

        ItemStack atlas = pepjebs.mapatlases.utils.MapAtlasesAccessUtils.getAtlasFromPlayerByConfig(player);
        if (atlas.isEmpty() || !pepjebs.mapatlases.item.MapAtlasItem.getMaps(atlas, player.level()).hasId(mapId)) {
            return;
        }
        MapItemSavedData data = player.level().getMapData("map_" + mapId);
        if (data == null) return;

        WaypointPins.Color pinColor = WaypointPins.Color.values()[
                Math.floorMod(color, WaypointPins.Color.values().length)];
        String customName = name.trim();
        Component displayName = WaypointPins.displayName(pinColor, customName);
        ((MapItemSavedDataAccessor) data).invokeAddDecoration(
                MapDecoration.Type.TARGET_X,
                player.level(),
                WaypointPins.key(pinColor, x, z),
                x + 0.5D,
                z + 0.5D,
                180.0D,
                displayName);
        syncMap(data, player, mapId);
    }

    static void syncMap(MapItemSavedData data, ServerPlayer player, int mapId) {
        migrateWaypointColors(data);
        if (data.getUpdatePacket(mapId, player) instanceof ClientboundMapItemDataPacket packet) {
            MapAtlasesNetworking.CHANNEL.sendToClientPlayer(player, new S2CMapPacketWrapper(data, packet));
        }
    }

    private static void migrateWaypointColors(MapItemSavedData data) {
        for (var entry : data.decorations.entrySet()) {
            String key = entry.getKey();
            if (!WaypointPins.isWaypoint(key)) {
                continue;
            }
            MapDecoration decoration = entry.getValue();
            if (decoration.getType() != MapDecoration.Type.TARGET_X) {
                continue;
            }
            WaypointPins.Color color = WaypointPins.colorForKey(key);
            Component name = decoration.getName();
            if (name == null || !WaypointPins.withColor(name, color).equals(name)) {
                Component migrated = name == null
                        ? WaypointPins.displayName(color, "")
                        : WaypointPins.withColor(name, color);
                entry.setValue(new MapDecoration(decoration.getType(), decoration.getX(),
                        decoration.getY(), decoration.getRot(), migrated));
            }
        }
    }
}
