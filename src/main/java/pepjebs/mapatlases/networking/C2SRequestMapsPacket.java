package pepjebs.mapatlases.networking;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import pepjebs.mapatlases.item.MapAtlasItem;
import pepjebs.mapatlases.map_collection.AtlasIndexSavedData;
import pepjebs.mapatlases.utils.MapAtlasesAccessUtils;
import pepjebs.mapatlases.utils.MapDataHolder;
import pepjebs.mapatlases.utils.MapType;
import pepjebs.mapatlases.utils.Slice;

import java.util.ArrayList;
import java.util.List;

/**
 * Asks the server to resend full colors for maps the client no longer has cached.
 * The windowed atlas drops map data outside the viewport, while vanilla map packets
 * only carry dirty patches, so re-entering an explored area needs an explicit full sync.
 */
public class C2SRequestMapsPacket implements Message {

    public static final int MAX_IDS = 128;
    private static final int MAX_KEY_LENGTH = 128;

    private final String indexKey;
    private final Slice slice;
    private final List<Integer> mapIds;

    public C2SRequestMapsPacket(String indexKey, Slice slice, List<Integer> mapIds) {
        this.indexKey = indexKey;
        this.slice = slice;
        this.mapIds = List.copyOf(mapIds);
    }

    public C2SRequestMapsPacket(FriendlyByteBuf buf) {
        this.indexKey = buf.readUtf(MAX_KEY_LENGTH);
        ResourceKey<Level> dimension = buf.readResourceKey(net.minecraft.core.registries.Registries.DIMENSION);
        MapType type = MapType.values()[Math.floorMod(buf.readVarInt(), MapType.values().length)];
        int height = buf.readBoolean() ? Integer.MAX_VALUE : buf.readVarInt();
        this.slice = Slice.of(type, height == Integer.MAX_VALUE ? null : height, dimension);
        int size = Math.min(buf.readVarInt(), MAX_IDS);
        List<Integer> ids = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            ids.add(buf.readVarInt());
        }
        this.mapIds = ids;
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
        buf.writeVarInt(mapIds.size());
        for (int id : mapIds) {
            buf.writeVarInt(id);
        }
    }

    @Override
    public void handle(ChannelHandler.Context context) {
        if (!(context.getSender() instanceof ServerPlayer player) || mapIds.isEmpty()) {
            return;
        }
        AtlasIndexSavedData.AtlasIndex index = AtlasIndexSavedData.get(player.server.overworld())
                .get(indexKey);
        if (index == null) {
            return;
        }
        ItemStack atlas = MapAtlasesAccessUtils.getAtlasFromPlayerByConfig(player);
        if (atlas.isEmpty() || !indexKey.equals(MapAtlasItem.getIndexKey(atlas))) {
            atlas = ItemStack.EMPTY;
        }
        for (int id : mapIds) {
            Slice actual = index.sliceOf(id);
            if (actual == null || !actual.equals(slice)) {
                continue;
            }
            ServerLevel mapLevel = player.server.getLevel(actual.dimension());
            if (mapLevel == null) {
                continue;
            }
            MapDataHolder holder = MapDataHolder.findFromId(mapLevel, id, actual.height());
            if (holder != null) {
                MapAtlasesAccessUtils.sendFullMapData(holder, player, atlas);
            }
        }
    }
}
