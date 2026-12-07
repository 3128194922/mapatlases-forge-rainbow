package pepjebs.mapatlases.networking;

import net.minecraft.network.FriendlyByteBuf;

public interface Message {

    void writeToBuffer(FriendlyByteBuf buffer);

    void handle(ChannelHandler.Context context);
}
