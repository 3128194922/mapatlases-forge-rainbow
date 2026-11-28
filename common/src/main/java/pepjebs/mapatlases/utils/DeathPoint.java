package pepjebs.mapatlases.utils;

import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import pepjebs.mapatlases.PlatStuff;

import java.util.ArrayList;
import java.util.List;

public record DeathPoint(ResourceKey<Level> dimension, double x, double y, double z) {

    private static final String TAG = "map_atlases_death_points";
    private static final String LEGACY_TAG = "map_atlases_death_point";
    public static final int MAX_POINTS = 1;

    public static void add(Player player, DeathPoint point) {
        List<DeathPoint> points = loadAll(player);
        points.add(0, point);
        while (points.size() > MAX_POINTS) {
            points.remove(points.size() - 1);
        }
        saveAll(player, points);
    }

    public static List<DeathPoint> loadAll(Player player) {
        CompoundTag data = PlatStuff.getPersistentData(player);
        List<DeathPoint> points = new ArrayList<>();
        if (data.contains(TAG, Tag.TAG_LIST)) {
            ListTag list = data.getList(TAG, Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                DeathPoint point = read(list.getCompound(i));
                if (point != null) {
                    points.add(point);
                }
            }
        }
        if (points.isEmpty() && data.contains(LEGACY_TAG, Tag.TAG_COMPOUND)) {
            DeathPoint legacy = read(data.getCompound(LEGACY_TAG));
            if (legacy != null) {
                points.add(legacy);
            }
        }
        while (points.size() > MAX_POINTS) {
            points.remove(points.size() - 1);
        }
        return points;
    }

    @Nullable
    private static DeathPoint read(CompoundTag tag) {
        try {
            ResourceLocation dimension = new ResourceLocation(tag.getString("dimension"));
            return new DeathPoint(ResourceKey.create(Registries.DIMENSION, dimension),
                    tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z"));
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static void saveAll(Player player, List<DeathPoint> points) {
        CompoundTag data = PlatStuff.getPersistentData(player);
        data.remove(LEGACY_TAG);
        ListTag list = new ListTag();
        for (DeathPoint point : points) {
            CompoundTag tag = new CompoundTag();
            tag.putString("dimension", point.dimension().location().toString());
            tag.putDouble("x", point.x());
            tag.putDouble("y", point.y());
            tag.putDouble("z", point.z());
            list.add(tag);
        }
        data.put(TAG, list);
    }

    public static void remove(Player player, int index) {
        List<DeathPoint> points = loadAll(player);
        if (index >= 0 && index < points.size()) {
            points.remove(index);
            saveAll(player, points);
        }
    }

    public static void clear(Player player) {
        CompoundTag data = PlatStuff.getPersistentData(player);
        data.remove(TAG);
        data.remove(LEGACY_TAG);
    }

    public static void copy(Player from, Player to) {
        CompoundTag data = PlatStuff.getPersistentData(from);
        CompoundTag target = PlatStuff.getPersistentData(to);
        if (data.contains(TAG, Tag.TAG_LIST)) {
            target.put(TAG, data.getList(TAG, Tag.TAG_COMPOUND).copy());
        }
        if (data.contains(LEGACY_TAG, Tag.TAG_COMPOUND)) {
            target.put(LEGACY_TAG, data.getCompound(LEGACY_TAG).copy());
        }
    }
}
