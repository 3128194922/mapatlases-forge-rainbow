package pepjebs.mapatlases.networking;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import pepjebs.mapatlases.map_collection.AtlasIndexSavedData;
import pepjebs.mapatlases.utils.MapType;
import pepjebs.mapatlases.utils.Slice;

import java.util.ArrayList;
import java.util.List;

public class S2CBigMapIndexPacket implements Message {

    private static final int MAX_KEY_LENGTH = 128;

    private final String indexKey;
    private final Slice slice;
    private final byte scale;
    private final List<AtlasIndexSavedData.Entry> entries;

    public S2CBigMapIndexPacket(String indexKey, Slice slice, byte scale,
                                List<AtlasIndexSavedData.Entry> entries) {
        this.indexKey = indexKey;
        this.slice = slice;
        this.scale = scale;
        this.entries = List.copyOf(entries);
    }

    public S2CBigMapIndexPacket(FriendlyByteBuf buf) {
        this.indexKey = buf.readUtf(MAX_KEY_LENGTH);
        ResourceKey<Level> dimension = buf.readResourceKey(net.minecraft.core.registries.Registries.DIMENSION);
        MapType type = MapType.values()[Math.floorMod(buf.readVarInt(), MapType.values().length)];
        int height = buf.readBoolean() ? Integer.MAX_VALUE : buf.readVarInt();
        this.slice = Slice.of(type, height == Integer.MAX_VALUE ? null : height, dimension);
        this.scale = buf.readByte();
        int count = buf.readVarInt();
        List<AtlasIndexSavedData.Entry> entries = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            entries.add(new AtlasIndexSavedData.Entry(buf.readVarInt(), buf.readVarInt(),
                    buf.readVarInt(), scale));
        }
        this.entries = entries;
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
        buf.writeByte(scale);
        buf.writeVarInt(entries.size());
        for (AtlasIndexSavedData.Entry entry : entries) {
            buf.writeVarInt(entry.mapId());
            buf.writeVarInt(entry.centerX());
            buf.writeVarInt(entry.centerZ());
        }
    }

    public String indexKey() {
        return indexKey;
    }

    public Slice slice() {
        return slice;
    }

    public byte scale() {
        return scale;
    }

    public List<AtlasIndexSavedData.Entry> entries() {
        return entries;
    }

    @Override
    public void handle(ChannelHandler.Context context) {
        pepjebs.mapatlases.client.MapAtlasesClient.handleBigMapIndex(this);
    }
}
