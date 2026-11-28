package pepjebs.mapatlases.networking;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import pepjebs.mapatlases.lifecycle.MapAtlasesServerEvents;

public class C2SDeathTeleportPacket implements Message {

    public C2SDeathTeleportPacket() {
    }

    public C2SDeathTeleportPacket(FriendlyByteBuf buf) {
    }

    @Override
    public void writeToBuffer(FriendlyByteBuf buf) {
    }

    @Override
    public void handle(ChannelHandler.Context context) {
        if (context.getSender() instanceof ServerPlayer player) {
            MapAtlasesServerEvents.handleDeathTeleport(player);
        }
    }
}
