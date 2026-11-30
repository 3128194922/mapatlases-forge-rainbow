package pepjebs.mapatlases.recipe;

import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.config.MapAtlasesConfig;
import pepjebs.mapatlases.item.MapAtlasItem;
import pepjebs.mapatlases.map_collection.IMapCollection;
import pepjebs.mapatlases.utils.MapDataHolder;
import pepjebs.mapatlases.utils.Slice;

import java.lang.ref.WeakReference;
import java.util.Optional;

public class MapAtlasesCutExistingRecipe extends CustomRecipe {

    private WeakReference<Level> levelRef = new WeakReference<>(null);

    public MapAtlasesCutExistingRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    @Override
    public boolean matches(CraftingContainer inv, Level level) {
        ItemStack atlas = ItemStack.EMPTY;
        ItemStack shears = ItemStack.EMPTY;
        for (ItemStack i : inv.getItems()) {
            if (!i.isEmpty()) {
                if (i.is(MapAtlasesMod.MAP_ATLAS.get()) &&
                        (MapAtlasItem.getEmptyMaps(i) > 0 || MapAtlasItem.getMaps(i, level).getCount() > 1)) {
                    if (!atlas.isEmpty()) return false;
                    atlas = i;
                } else if (i.is(Items.SHEARS) && i.getDamageValue() < i.getMaxDamage() - 1) {
                    if (!shears.isEmpty()) return false;
                    shears = i;
                } else return false;
            }
        }
        boolean b = !shears.isEmpty() && !atlas.isEmpty();
        if (b) {
            levelRef = new WeakReference<>(level);
        }
        return b;
    }

    @Override
    public ItemStack assemble(CraftingContainer inv, RegistryAccess registryManager) {
        ItemStack atlas = ItemStack.EMPTY;
        for (ItemStack i : inv.getItems()) {
            if (i.is(MapAtlasesMod.MAP_ATLAS.get())) {
                atlas = i;
                break;
            }
        }
        Level level = levelRef.get();
        if (level == null || atlas.isEmpty()) {
            return ItemStack.EMPTY;
        }
        IMapCollection maps = MapAtlasItem.getMaps(atlas, level);
        //not using count. we want actual maps
        if (maps.getCount() > 1) {
            var slice = MapAtlasItem.getSelectedSlice(atlas, level.dimension());
            //TODO: very ugly and wont work in many cases
            MapDataHolder toRemove = getMapToRemove(inv, maps, slice);
            if (toRemove == null) {
                return ItemStack.EMPTY;
            }
            return toRemove.createExistingMapItem();
        }
        if (MapAtlasItem.getEmptyMaps(atlas) > 0) {
            return new ItemStack(Items.MAP);
        }
        //should never run
        return ItemStack.EMPTY;
    }

    private static MapDataHolder getMapToRemove(CraftingContainer inv, IMapCollection maps, Slice slice) {
        if (inv instanceof TransientCraftingContainer tc) {
            try {
                if (tc.menu instanceof CraftingMenu cm) {
                    MapDataHolder c = maps.getClosest(cm.player, slice);
                    if (c != null) {
                        return c;
                    }
                } else if (tc.menu instanceof InventoryMenu im) {
                    MapDataHolder c = maps.getClosest(im.owner, slice);
                    if (c != null) {
                        return c;
                    }
                }
            } catch (Exception ignored) {
            }
        }
        MapDataHolder first = maps.getByIndex(0);
        return first != null ? first : maps.getClosest(0, 0, slice);
    }


    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingContainer inv) {
        NonNullList<ItemStack> list = NonNullList.create();
        Level level = levelRef.get();
        for (ItemStack i : inv.getItems()) {
            ItemStack stack = i.copy();

            if (stack.getItem() == Items.SHEARS) {
                stack.hurt(1, RandomSource.create(), null);
            } else if (stack.is(MapAtlasesMod.MAP_ATLAS.get())) {
                boolean didRemoveFilled = false;
                IMapCollection maps = level == null ? null : MapAtlasItem.getMaps(stack, level);
                if (maps != null && maps.getCount() > 1) {
                    var slice = MapAtlasItem.getSelectedSlice(stack, level.dimension());
                    MapDataHolder toRemove = getMapToRemove(inv, maps, slice);
                    if (toRemove == null) {
                        list.add(stack);
                        continue;
                    }
                    maps.remove(toRemove);
                    var tree = maps.getHeightTree(slice.dimension(), slice.type());
                    if (!tree.contains(slice.heightOrTop())) {
                        Optional<Integer> first = tree.stream().findFirst();
                        if (first.isPresent()) {
                            Integer newH = first.get();
                            MapAtlasItem.setSelectedSlice(stack, Slice.of(slice.type(),
                                    newH, slice.dimension()));
                        }
                    }
                    didRemoveFilled = true;
                }
                int emptyMaps = MapAtlasItem.getEmptyMaps(stack);
                if (emptyMaps > 0 && !didRemoveFilled) {
                    int multiplier = Math.max(1, MapAtlasesConfig.mapEntryValueMultiplier.get());
                    int amountToSet = Math.max(emptyMaps - multiplier, 0);
                    MapAtlasItem.setEmptyMaps(stack, amountToSet);
                }
            }
            list.add(stack);
        }
        return list;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width + height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return MapAtlasesMod.MAP_ATLAS_CUT_RECIPE.get();
    }
}
