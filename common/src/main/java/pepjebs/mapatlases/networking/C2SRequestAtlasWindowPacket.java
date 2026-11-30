package pepjebs.mapatlases.networking;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import pepjebs.mapatlases.config.MapAtlasesConfig;
import pepjebs.mapatlases.item.MapAtlasItem;
import pepjebs.mapatlases.map_collection.IMapCollection;
import pepjebs.mapatlases.utils.MapAtlasesAccessUtils;
import pepjebs.mapatlases.utils.MapType;
import pepjebs.mapatlases.utils.Slice;

import java.util.UUID;

public class C2SRequestAtlasWindowPacket implements Message {

    private final UUID atlasId;
    private final Slice slice;
    private final int centerX;
    private final int centerZ;
    private final int radius;
    @Nullable
    private final BlockPos lecternPos;

    public C2SRequestAtlasWindowPacket(UUID atlasId, Slice slice, int centerX, int centerZ, int radius) {
        this(atlasId, slice, centerX, centerZ, radius, null);
    }

    public C2SRequestAtlasWindowPacket(UUID atlasId, Slice slice, int centerX, int centerZ, int radius,
                                       @Nullable BlockPos lecternPos) {
        this.atlasId = atlasId;
        this.slice = slice;
        this.centerX = centerX;
        this.centerZ = centerZ;
        this.radius = radius;
        this.lecternPos = lecternPos;
    }

    public C2SRequestAtlasWindowPacket(FriendlyByteBuf buf) {
        this.atlasId = buf.readUUID();
        ResourceKey<Level> dimension = buf.readResourceKey(net.minecraft.core.registries.Registries.DIMENSION);
        MapType type = MapType.values()[Math.floorMod(buf.readVarInt(), MapType.values().length)];
        int height = buf.readBoolean() ? Integer.MAX_VALUE : buf.readVarInt();
        this.slice = Slice.of(type, height == Integer.MAX_VALUE ? null : height, dimension);
        this.centerX = buf.readVarInt();
        this.centerZ = buf.readVarInt();
        this.radius = buf.readVarInt();
        this.lecternPos = buf.readOptional(FriendlyByteBuf::readBlockPos).orElse(null);
    }

    @Override
    public void writeToBuffer(FriendlyByteBuf buf) {
        buf.writeUUID(atlasId);
        buf.writeResourceKey(slice.dimension());
        buf.writeVarInt(slice.type().ordinal());
        if (slice.height() == null) {
            buf.writeBoolean(true);
        } else {
            buf.writeBoolean(false);
            buf.writeVarInt(slice.height());
        }
        buf.writeVarInt(centerX);
        buf.writeVarInt(centerZ);
        buf.writeVarInt(radius);
        buf.writeOptional(java.util.Optional.ofNullable(lecternPos), FriendlyByteBuf::writeBlockPos);
    }

    @Override
    public void handle(ChannelHandler.Context context) {
        if (!(context.getSender() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack atlas = lecternPos == null
                ? MapAtlasesAccessUtils.getAtlasFromPlayerByConfig(player)
                : MapAtlasesAccessUtils.getAtlasFromLectern(player, lecternPos);
        if (atlas.isEmpty() || !atlasId.equals(MapAtlasItem.getAtlasId(atlas))) {
            return;
        }
        if (player.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            MapAtlasItem.updateIndexKey(atlas, serverLevel, player);
        }
        IMapCollection maps = MapAtlasItem.getMaps(atlas, player.level());
        maps.refreshWindowAt(player, slice, centerX, centerZ, Math.max(1, Math.min(radius, 16)), true);
    }
}
