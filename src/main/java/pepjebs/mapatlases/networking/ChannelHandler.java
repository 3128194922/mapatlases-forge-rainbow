package pepjebs.mapatlases.networking;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.Function;

import pepjebs.mapatlases.networking.forge.ChannelHandlerImpl;

public abstract class ChannelHandler {

    public interface Context {
        NetworkDir getDirection();

        Entity getSender();
    }

    public static Builder builder(String channelName) {
        return new Builder(createChannel(channelName));
    }

    private static ChannelHandler createChannel(String channelName) {
        return ChannelHandlerImpl.createChannel(channelName);
    }

    public static final class Builder {
        private final ChannelHandler channel;
        private int version = 9;

        private Builder(ChannelHandler channel) {
            this.channel = channel;
        }

        public Builder version(int version) {
            this.version = version;
            return this;
        }

        public <T extends Message> Builder register(NetworkDir direction, Class<T> type,
                                                    Function<FriendlyByteBuf, T> decoder) {
            channel.registerMessage(direction, type, decoder);
            return this;
        }

        public ChannelHandler build() {
            channel.setProtocolVersion(version);
            channel.finish();
            return channel;
        }
    }

    protected abstract <T extends Message> void registerMessage(NetworkDir direction, Class<T> type,
                                                                Function<FriendlyByteBuf, T> decoder);

    protected abstract void finish();

    protected abstract void setProtocolVersion(int version);

    public abstract void sendToServer(Message message);

    public abstract void sendToClientPlayer(ServerPlayer player, Message message);
}
