package pepjebs.mapatlases.utils;

import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import pepjebs.mapatlases.PlatStuff;

public record DeathPoint(ResourceKey<Level> dimension, double x, double y, double z) {

    private static final String TAG = "map_atlases_death_point";

    public static void save(Player player, DeathPoint point) {
        CompoundTag tag = new CompoundTag();
        tag.putString("dimension", point.dimension().location().toString());
        tag.putDouble("x", point.x());
        tag.putDouble("y", point.y());
        tag.putDouble("z", point.z());
        PlatStuff.getPersistentData(player).put(TAG, tag);
    }

    @Nullable
    public static DeathPoint load(Player player) {
        CompoundTag data = PlatStuff.getPersistentData(player);
        if (!data.contains(TAG, Tag.TAG_COMPOUND)) {
            return null;
        }
        CompoundTag tag = data.getCompound(TAG);
        try {
            ResourceLocation dimension = new ResourceLocation(tag.getString("dimension"));
            return new DeathPoint(ResourceKey.create(Registries.DIMENSION, dimension),
                    tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z"));
        } catch (RuntimeException ignored) {
            clear(player);
            return null;
        }
    }

    public static void clear(Player player) {
        PlatStuff.getPersistentData(player).remove(TAG);
    }

    public static void copy(Player from, Player to) {
        CompoundTag data = PlatStuff.getPersistentData(from);
        if (data.contains(TAG, Tag.TAG_COMPOUND)) {
            PlatStuff.getPersistentData(to).put(TAG, data.getCompound(TAG).copy());
        }
    }
}
