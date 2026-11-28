package pepjebs.mapatlases.networking;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import pepjebs.mapatlases.integration.WaystoneTeleportHandler;
import pepjebs.mapatlases.platform.Platform;

import java.util.UUID;

public class C2SWaystoneTeleportPacket implements Message {

    private final UUID waystoneId;

    public C2SWaystoneTeleportPacket(UUID waystoneId) {
        this.waystoneId = waystoneId;
    }

    public C2SWaystoneTeleportPacket(FriendlyByteBuf buf) {
        this.waystoneId = buf.readUUID();
    }

    @Override
    public void writeToBuffer(FriendlyByteBuf buf) {
        buf.writeUUID(waystoneId);
    }

    @Override
    public void handle(ChannelHandler.Context context) {
        if (context.getSender() instanceof ServerPlayer player && Platform.isModLoaded("waystones")) {
            WaystoneTeleportHandler.handle(player, waystoneId);
        }
    }
}
