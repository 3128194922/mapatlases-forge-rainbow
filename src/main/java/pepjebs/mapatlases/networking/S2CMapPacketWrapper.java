package pepjebs.mapatlases.networking;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundMapItemDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import pepjebs.mapatlases.client.MapAtlasesClient;


public class S2CMapPacketWrapper implements Message {
    public final ClientboundMapItemDataPacket packet;
    public final ResourceLocation dimension;
    public final int centerX;
    public final int centerZ;
    public final boolean full;

    public S2CMapPacketWrapper(MapItemSavedData data, ClientboundMapItemDataPacket packet) {
        this(data, packet, false);
    }

    public S2CMapPacketWrapper(MapItemSavedData data, ClientboundMapItemDataPacket packet, boolean full) {
        this.packet = packet;
        this.centerX = data.centerX;
        this.centerZ = data.centerZ;
        this.dimension = data.dimension.location();
        this.full = full;
    }

    public S2CMapPacketWrapper(FriendlyByteBuf buf) {
        this.dimension = buf.readResourceLocation();
        this.centerX = buf.readVarInt();
        this.centerZ = buf.readVarInt();
        this.full = buf.readBoolean();
        this.packet = new ClientboundMapItemDataPacket(buf);

    }

    @Override
    public void writeToBuffer(FriendlyByteBuf buf) {
        buf.writeResourceLocation(dimension);
        buf.writeVarInt(centerX);
        buf.writeVarInt(centerZ);
        buf.writeBoolean(full);
        packet.write(buf);
    }

    @Override
    public void handle(ChannelHandler.Context context) {
        MapAtlasesClient.handleMapPacketWrapperPacket(this);
    }
}
