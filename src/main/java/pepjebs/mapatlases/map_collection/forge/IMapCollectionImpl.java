package pepjebs.mapatlases.map_collection.forge;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.util.INBTSerializable;
import pepjebs.mapatlases.item.MapAtlasItem;
import pepjebs.mapatlases.map_collection.AtlasIndexSavedData;
import pepjebs.mapatlases.map_collection.IMapCollection;
import pepjebs.mapatlases.map_collection.IndexMapCollection;
import pepjebs.mapatlases.map_collection.MapCollection;
import pepjebs.mapatlases.map_collection.WindowMapCollection;

import java.util.Optional;
import java.util.UUID;

// The porpoise of this object is to save a datastructures with all available maps so we dont have to keep deserializing nbt
public class IMapCollectionImpl extends MapCollection implements  INBTSerializable<CompoundTag> {

    public static IMapCollection get(ItemStack stack, Level level) {
        if (stack.getItem() instanceof MapAtlasItem) {
            UUID atlasId = MapAtlasItem.getAtlasId(stack);
            if (level instanceof ServerLevel serverLevel) {
                if (atlasId == null) {
                    atlasId = migrate(serverLevel, stack);
                }
                String indexKey = MapAtlasItem.getIndexKey(stack);
                if (indexKey.isEmpty()) {
                    indexKey = atlasId.toString();
                }
                return new IndexMapCollection(stack, serverLevel, indexKey);
            }
            if (level.isClientSide && atlasId != null) {
                return new WindowMapCollection(stack, level);
            }
        }
        Optional<IMapCollectionImpl> resolve = stack.getCapability(CapStuff.ATLAS_CAP_TOKEN, null).resolve();
        if (resolve.isEmpty()) {
            throw new AssertionError("Map Atlas capability was empty. How is this possible? Culprit itemstack " + stack);
        }
        IMapCollectionImpl cap = resolve.get();
        if (!cap.isInitialized()) cap.initialize(level);
        return cap;
    }

    private static UUID migrate(ServerLevel level, ItemStack stack) {
        UUID atlasId = UUID.randomUUID();
        AtlasIndexSavedData data = AtlasIndexSavedData.get(level);
        AtlasIndexSavedData.AtlasIndex index = data.getOrCreate(atlasId);
        Optional<IMapCollectionImpl> legacy = stack.getCapability(CapStuff.ATLAS_CAP_TOKEN, null).resolve();
        if (legacy.isPresent()) {
            IMapCollectionImpl old = legacy.get();
            if (!old.isInitialized()) {
                old.initialize(level);
            }
            for (var holder : old.getAll()) {
                index.add(holder.slice, holder.data.scale, holder.data.centerX, holder.data.centerZ, holder.id);
            }
            old.clearAll();
        }
        data.setDirty();
        MapAtlasItem.setAtlasId(stack, atlasId);
        return atlasId;
    }

}
