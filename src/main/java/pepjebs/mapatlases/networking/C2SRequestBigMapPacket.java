package pepjebs.mapatlases.networking;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import pepjebs.mapatlases.map_collection.AtlasIndexSavedData;
import pepjebs.mapatlases.utils.MapType;
import pepjebs.mapatlases.utils.Slice;

/**
 * Requests all map-cell metadata for one slice. The fullscreen map uses this
 * instead of the small rolling window, so panning can reach every explored area.
 */
public class C2SRequestBigMapPacket implements Message {

    private static final int MAX_KEY_LENGTH = 128;

    private final String indexKey;
    private final Slice slice;

    public C2SRequestBigMapPacket(String indexKey, Slice slice) {
        this.indexKey = indexKey;
        this.slice = slice;
    }

    public C2SRequestBigMapPacket(FriendlyByteBuf buf) {
        this.indexKey = buf.readUtf(MAX_KEY_LENGTH);
        ResourceKey<Level> dimension = buf.readResourceKey(net.minecraft.core.registries.Registries.DIMENSION);
        MapType type = MapType.values()[Math.floorMod(buf.readVarInt(), MapType.values().length)];
        int height = buf.readBoolean() ? Integer.MAX_VALUE : buf.readVarInt();
        this.slice = Slice.of(type, height == Integer.MAX_VALUE ? null : height, dimension);
    }

    @Override
    public void writeToBuffer(FriendlyByteBuf buf) {
        buf.writeUtf(indexKey, MAX_KEY_LENGTH);
        buf.writeResourceKey(slice.dimension());
        buf.writeVarInt(slice.type().ordinal());
        if (slice.height() == null) {
            buf.writeBoolean(true);
        } else {
            buf.writeBoolean(false);
            buf.writeVarInt(slice.height());
        }
    }

    @Override
    public void handle(ChannelHandler.Context context) {
        if (!(context.getSender() instanceof ServerPlayer player)) {
            return;
        }
        AtlasIndexSavedData.AtlasIndex index = AtlasIndexSavedData.get(player.server.overworld())
                .get(indexKey);
        if (index == null) {
            return;
        }
        MapAtlasesNetworking.CHANNEL.sendToClientPlayer(player,
                new S2CBigMapIndexPacket(indexKey, slice, index.scale(), index.entries(slice)));
    }
}
