package pepjebs.mapatlases.networking;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import pepjebs.mapatlases.lifecycle.MapAtlasesServerEvents;

public class C2SDeathTeleportPacket implements Message {

    private final int index;

    public C2SDeathTeleportPacket(int index) {
        this.index = index;
    }

    public C2SDeathTeleportPacket(FriendlyByteBuf buf) {
        this.index = buf.readVarInt();
    }

    @Override
    public void writeToBuffer(FriendlyByteBuf buf) {
        buf.writeVarInt(index);
    }

    @Override
    public void handle(ChannelHandler.Context context) {
        if (context.getSender() instanceof ServerPlayer player) {
            MapAtlasesServerEvents.handleDeathTeleport(player, index);
        }
    }
}
