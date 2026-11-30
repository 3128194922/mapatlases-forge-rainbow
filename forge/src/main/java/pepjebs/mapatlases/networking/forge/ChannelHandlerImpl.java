package pepjebs.mapatlases.networking.forge;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.networking.ChannelHandler;
import pepjebs.mapatlases.networking.Message;
import pepjebs.mapatlases.networking.NetworkDir;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

public final class ChannelHandlerImpl extends ChannelHandler {

    private final SimpleChannel channel;
    private final Map<Integer, Function<FriendlyByteBuf, Message>> decoders = new HashMap<>();
    private final Map<Class<?>, Integer> messageIds = new HashMap<>();
    private int nextId = 0;
    private boolean finished = false;
    private int protocolVersion = 8;

    private ChannelHandlerImpl(String name) {
        this.channel = NetworkRegistry.ChannelBuilder
                .named(new ResourceLocation(MapAtlasesMod.MOD_ID, name))
                .networkProtocolVersion(() -> Integer.toString(protocolVersion))
                .clientAcceptedVersions(version -> version.equals(Integer.toString(protocolVersion)))
                .serverAcceptedVersions(version -> version.equals(Integer.toString(protocolVersion)))
                .simpleChannel();
    }

    public static ChannelHandler createChannel(String name) {
        return new ChannelHandlerImpl(name);
    }

    @Override
    protected void setProtocolVersion(int version) {
        this.protocolVersion = version;
    }

    @Override
    protected <T extends Message> void registerMessage(NetworkDir direction, Class<T> type,
                                                       Function<FriendlyByteBuf, T> decoder) {
        int id = nextId++;
        messageIds.put(type, id);
        decoders.put(id, buffer -> decoder.apply(buffer));
    }

    @Override
    protected void finish() {
        if (finished) {
            return;
        }
        finished = true;

        channel.messageBuilder(ClientBoundWrapper.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ClientBoundWrapper::encode)
                .decoder(ClientBoundWrapper::new)
                .consumerMainThread((wrapper, contextSupplier) -> {
                    var context = contextSupplier.get();
                    wrapper.message.handle(new ContextImpl(NetworkDir.PLAY_TO_CLIENT, context.getSender()));
                    context.setPacketHandled(true);
                })
                .add();

        channel.messageBuilder(ServerBoundWrapper.class, 1, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ServerBoundWrapper::encode)
                .decoder(ServerBoundWrapper::new)
                .consumerMainThread((wrapper, contextSupplier) -> {
                    var context = contextSupplier.get();
                    wrapper.message.handle(new ContextImpl(NetworkDir.PLAY_TO_SERVER, context.getSender()));
                    context.setPacketHandled(true);
                })
                .add();
    }

    @Override
    public void sendToServer(Message message) {
        requireRegistered(message);
        channel.sendToServer(new ServerBoundWrapper(message));
    }

    @Override
    public void sendToClientPlayer(ServerPlayer player, Message message) {
        requireRegistered(message);
        channel.send(PacketDistributor.PLAYER.with(() -> player), new ClientBoundWrapper(message));
    }

    private void requireRegistered(Message message) {
        if (!messageIds.containsKey(message.getClass())) {
            throw new IllegalArgumentException("Unregistered message " + message.getClass().getName());
        }
    }

    private int idOf(Message message) {
        Integer id = messageIds.get(message.getClass());
        if (id == null) {
            throw new IllegalArgumentException("Unregistered message " + message.getClass().getName());
        }
        return id;
    }

    private Message decode(FriendlyByteBuf buffer) {
        int id = buffer.readVarInt();
        Function<FriendlyByteBuf, Message> decoder = decoders.get(id);
        if (decoder == null) {
            throw new IllegalArgumentException("Unknown message id " + id);
        }
        return decoder.apply(buffer);
    }

    private final class ClientBoundWrapper {
        private final Message message;

        private ClientBoundWrapper(Message message) {
            this.message = message;
        }

        private ClientBoundWrapper(FriendlyByteBuf buffer) {
            this.message = ChannelHandlerImpl.this.decode(buffer);
        }

        private void encode(FriendlyByteBuf buffer) {
            buffer.writeVarInt(idOf(message));
            message.writeToBuffer(buffer);
        }
    }

    private final class ServerBoundWrapper {
        private final Message message;

        private ServerBoundWrapper(Message message) {
            this.message = message;
        }

        private ServerBoundWrapper(FriendlyByteBuf buffer) {
            this.message = ChannelHandlerImpl.this.decode(buffer);
        }

        private void encode(FriendlyByteBuf buffer) {
            buffer.writeVarInt(idOf(message));
            message.writeToBuffer(buffer);
        }
    }

    private record ContextImpl(NetworkDir direction, Entity sender) implements Context {
        @Override
        public NetworkDir getDirection() {
            return direction;
        }

        @Override
        public Entity getSender() {
            return sender;
        }
    }
}
