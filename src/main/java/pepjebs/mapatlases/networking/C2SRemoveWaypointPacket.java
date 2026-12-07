package pepjebs.mapatlases.networking;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import pepjebs.mapatlases.mixin.MapItemSavedDataAccessor;

public class C2SRemoveWaypointPacket implements Message {

    private final int mapId;
    private final int decoX;
    private final int decoY;

    public C2SRemoveWaypointPacket(FriendlyByteBuf buf) {
        this.mapId = buf.readVarInt();
        this.decoX = buf.readByte();
        this.decoY = buf.readByte();
    }

    public C2SRemoveWaypointPacket(int mapId, int decoX, int decoY) {
        this.mapId = mapId;
        this.decoX = decoX;
        this.decoY = decoY;
    }

    @Override
    public void writeToBuffer(FriendlyByteBuf buf) {
        buf.writeVarInt(mapId);
        buf.writeByte(decoX);
        buf.writeByte(decoY);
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

        String foundKey = null;
        for (var entry : data.decorations.entrySet()) {
            MapDecoration decoration = entry.getValue();
            if (decoration.getType() == MapDecoration.Type.TARGET_X
                    && entry.getKey().startsWith("waypoint_")
                    && decoration.getX() == decoX
                    && decoration.getY() == decoY) {
                foundKey = entry.getKey();
                break;
            }
        }
        if (foundKey != null) {
            ((MapItemSavedDataAccessor) data).invokeRemoveDecoration(foundKey);
            C2SAddWaypointPacket.syncMap(data, player, mapId);
        }
    }
}
