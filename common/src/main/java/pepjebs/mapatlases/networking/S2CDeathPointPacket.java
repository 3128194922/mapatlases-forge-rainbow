package pepjebs.mapatlases.networking;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import pepjebs.mapatlases.client.ClientMapMarkers;
import pepjebs.mapatlases.utils.DeathPoint;

public class S2CDeathPointPacket implements Message {

    private final boolean present;
    @Nullable
    private final DeathPoint point;

    public S2CDeathPointPacket(@Nullable DeathPoint point) {
        this.present = point != null;
        this.point = point;
    }

    public S2CDeathPointPacket(FriendlyByteBuf buf) {
        this.present = buf.readBoolean();
        if (this.present) {
            ResourceKey<Level> dimension = buf.readResourceKey(Registries.DIMENSION);
            this.point = new DeathPoint(dimension, buf.readDouble(), buf.readDouble(), buf.readDouble());
        } else {
            this.point = null;
        }
    }

    @Override
    public void writeToBuffer(FriendlyByteBuf buf) {
        buf.writeBoolean(present);
        if (point != null) {
            buf.writeResourceKey(point.dimension());
            buf.writeDouble(point.x());
            buf.writeDouble(point.y());
            buf.writeDouble(point.z());
        }
    }

    @Override
    public void handle(ChannelHandler.Context context) {
        ClientMapMarkers.setDeathPoint(point);
    }
}
