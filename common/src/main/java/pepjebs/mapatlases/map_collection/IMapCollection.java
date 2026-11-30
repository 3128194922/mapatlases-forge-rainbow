package pepjebs.mapatlases.map_collection;

import dev.architectury.injectables.annotations.ExpectPlatform;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.jetbrains.annotations.Nullable;
import pepjebs.mapatlases.utils.MapDataHolder;
import pepjebs.mapatlases.utils.MapType;
import pepjebs.mapatlases.utils.Slice;

import java.util.Collection;
import java.util.List;
import java.util.TreeSet;
import java.util.function.Predicate;

public interface IMapCollection {

    @ExpectPlatform
    static IMapCollection get(ItemStack stack, Level level) {
        throw new AssertionError();
    }

    boolean add(int mapId, Level level);

    boolean add(int mapId, Level level, @Nullable Integer height);

    boolean remove(MapDataHolder obj);

    int getCount();

    boolean isEmpty();

    byte getScale();

    int[] getAllIds();

    boolean hasId(int id);

    Collection<ResourceKey<Level>> getAvailableDimensions();

    Collection<MapType> getAvailableTypes(ResourceKey<Level> dimension);

    TreeSet<Integer> getHeightTree(ResourceKey<Level> dimension, MapType type);

    List<MapDataHolder> selectSection(Slice slice);

    List<MapDataHolder> filterSection(Slice slice, Predicate<MapItemSavedData> predicate);

    @Nullable
    default MapDataHolder select(int x, int z, Slice slice) {
        return select(new MapKey(x, z, slice));
    }

    @Nullable
    MapDataHolder select(MapKey key);

    @Nullable
    default Slice sliceOf(int mapId) {
        return null;
    }

    /**
     * Bounds of all known map cells for a slice: {@code {minX, minZ, maxX, maxZ}}.
     * Collections that only know a viewport can return null.
     */
    default int[] getContentBounds(Slice slice) {
        return null;
    }


    @Nullable
    MapDataHolder getClosest(double x, double z, Slice slice);

    @Nullable
    default MapDataHolder getClosest(Player player, Slice slice) {
        return getClosest(player.getX(), player.getZ(), slice);
    }

    List<MapDataHolder> getAll();

    @Nullable
    default MapDataHolder getByIndex(int index) {
        List<MapDataHolder> all = getAll();
        return index < 0 || index >= all.size() ? null : all.get(index);
    }

    @Nullable
    default MapDataHolder getById(int id) {
        for (MapDataHolder holder : getAll()) {
            if (holder.id == id) {
                return holder;
            }
        }
        return null;
    }

    default List<MapDataHolder> selectCells(Slice slice, Collection<Long> cells) {
        return selectSection(slice).stream()
                .filter(h -> cells.contains(MapKey.pack(h.data.centerX, h.data.centerZ)))
                .toList();
    }

    default void refreshWindow(ServerPlayer player, Slice slice, boolean force) {
    }

    default void refreshWindowAt(ServerPlayer player, Slice slice, int centerX, int centerZ,
                                 int radiusCells, boolean force) {
        refreshWindow(player, slice, force);
    }


    void addNotSynced(Level level);

    boolean hasOneSlice();
}
