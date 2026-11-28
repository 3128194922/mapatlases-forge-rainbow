package pepjebs.mapatlases.networking;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundMapItemDataPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import pepjebs.mapatlases.mixin.MapItemSavedDataAccessor;
import pepjebs.mapatlases.utils.WaypointPins;

public class C2SAddWaypointPacket implements Message {

    private final int mapId;
    private final int x;
    private final int z;
    private final int color;

    public C2SAddWaypointPacket(FriendlyByteBuf buf) {
        this.mapId = buf.readVarInt();
        this.x = buf.readVarInt();
        this.z = buf.readVarInt();
        this.color = buf.readVarInt();
    }

    public C2SAddWaypointPacket(int mapId, int x, int z, int color) {
        this.mapId = mapId;
        this.x = x;
        this.z = z;
        this.color = color;
    }

    @Override
    public void writeToBuffer(FriendlyByteBuf buf) {
        buf.writeVarInt(mapId);
        buf.writeVarInt(x);
        buf.writeVarInt(z);
        buf.writeVarInt(color);
    }

    @Override
    public void handle(ChannelHandler.Context context) {
        if (!(context.getSender() instanceof ServerPlayer player)) return;

        MapItemSavedData data = player.level().getMapData("map_" + mapId);
        if (data == null) return;

        WaypointPins.Color pinColor = WaypointPins.Color.values()[
                Math.floorMod(color, WaypointPins.Color.values().length)];
        ((MapItemSavedDataAccessor) data).invokeAddDecoration(
                MapDecoration.Type.TARGET_X,
                player.level(),
                WaypointPins.key(pinColor, x, z),
                x + 0.5D,
                z + 0.5D,
                180.0D,
                Component.translatable("message.map_atlases.pin." + pinColor.id()));
        syncMap(data, player, mapId);
    }

    static void syncMap(MapItemSavedData data, ServerPlayer player, int mapId) {
        if (data.getUpdatePacket(mapId, player) instanceof ClientboundMapItemDataPacket packet) {
            MapAtlasesNetworking.CHANNEL.sendToClientPlayer(player, new S2CMapPacketWrapper(data, packet));
        }
    }
}
