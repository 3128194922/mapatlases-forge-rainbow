package pepjebs.mapatlases.networking;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import pepjebs.mapatlases.client.ClientMapMarkers;
import pepjebs.mapatlases.utils.DeathPoint;

import java.util.ArrayList;
import java.util.List;

public class S2CDeathPointPacket implements Message {

    private final List<DeathPoint> points;

    public S2CDeathPointPacket(List<DeathPoint> points) {
        this.points = points;
    }

    public S2CDeathPointPacket(FriendlyByteBuf buf) {
        int size = buf.readVarInt();
        this.points = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            ResourceKey<Level> dimension = buf.readResourceKey(Registries.DIMENSION);
            this.points.add(new DeathPoint(dimension, buf.readDouble(), buf.readDouble(), buf.readDouble()));
        }
    }

    @Override
    public void writeToBuffer(FriendlyByteBuf buf) {
        buf.writeVarInt(points.size());
        for (DeathPoint point : points) {
            buf.writeResourceKey(point.dimension());
            buf.writeDouble(point.x());
            buf.writeDouble(point.y());
            buf.writeDouble(point.z());
        }
    }

    @Override
    public void handle(ChannelHandler.Context context) {
        ClientMapMarkers.setDeathPoints(points);
    }
}
