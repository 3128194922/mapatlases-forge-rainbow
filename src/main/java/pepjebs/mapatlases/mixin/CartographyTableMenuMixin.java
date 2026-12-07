/**
 * This class was forked from:
 * https://github.com/AntiqueAtlasTeam/AntiqueAtlas/blob/37038a399ecac1d58bcc7164ef3d309e8636a2cb/src/main/java
 * /hunternif/mc/impl/atlas/mixin/MixinCartographyTableAbstractContainerMenu.java
 * Under the GPL-3 license.
 */
package pepjebs.mapatlases.mixin;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.PlatStuff;
import pepjebs.mapatlases.client.MapAtlasesClient;
import pepjebs.mapatlases.config.MapAtlasesConfig;
import pepjebs.mapatlases.item.MapAtlasItem;
import pepjebs.mapatlases.map_collection.IMapCollection;
import pepjebs.mapatlases.utils.AtlasCartographyTable;
import pepjebs.mapatlases.utils.MapAtlasesAccessUtils;
import pepjebs.mapatlases.utils.MapDataHolder;
import pepjebs.mapatlases.utils.Slice;

import java.util.concurrent.atomic.AtomicReference;


@Mixin(CartographyTableMenu.class)
public abstract class CartographyTableMenuMixin extends AbstractContainerMenu implements AtlasCartographyTable {

    @Shadow
    public abstract void slotsChanged(Container pInventory);

    @Unique
    private int mapatlases$selectedMapIndex;
    @Nullable
    @Unique
    private Slice mapatlases$selectedSlice;

    @Unique
    private CartographyTableMenu mapatlases$self() {
        return (CartographyTableMenu) (Object) this;
    }

    protected CartographyTableMenuMixin(@Nullable MenuType<?> arg, int i) {
        super(arg, i);
    }
    //TODO: TF maps cant go here


    @Inject(method = "setupResultSlot", at = @At("HEAD"), cancellable = true)
    void mapAtlas$UpdateResult(ItemStack topItem, ItemStack bottomItem, ItemStack oldResult, CallbackInfo info) {
        if (!topItem.is(MapAtlasesMod.MAP_ATLAS.get())) return;
        // cut map
        if (PlatStuff.isShear(bottomItem)) {
            mapatlases$self().access.execute((world, blockPos) -> {
                var maps = MapAtlasItem.getMaps(topItem, world);
                if (maps.isEmpty() || maps.getCount() <= 0) {
                    mapatlases$self().resultContainer.setItem(CartographyTableMenu.RESULT_SLOT, ItemStack.EMPTY);
                    this.broadcastChanges();
                    info.cancel();
                    return;
                }
                if (mapatlases$selectedMapIndex >= maps.getCount()) {
                    mapatlases$selectedMapIndex = 0;
                }
                MapDataHolder map = maps.getByIndex(mapatlases$selectedMapIndex);
                if (map == null) {
                    mapatlases$self().resultContainer.setItem(CartographyTableMenu.RESULT_SLOT, ItemStack.EMPTY);
                    this.broadcastChanges();
                    info.cancel();
                    return;
                }
                ItemStack result = map.createExistingMapItem();
                this.mapatlases$selectedSlice = map.slice;
                mapatlases$self().resultContainer.setItem(CartographyTableMenu.RESULT_SLOT, result);
                this.broadcastChanges();
                info.cancel();
            });
        }
        // merge atlases
        else if (bottomItem.is(MapAtlasesMod.MAP_ATLAS.get())) {
            mapatlases$self().access.execute((world, blockPos) -> {
                ItemStack result = topItem.copy();
                IMapCollection resultMaps = MapAtlasItem.getMaps(result, world);
                IMapCollection bottomMaps = MapAtlasItem.getMaps(bottomItem, world);
                if (resultMaps.getScale() != bottomMaps.getScale()) return;
                int max = MapAtlasItem.getMaxMapCount();
                if (max != -1 && resultMaps.getCount() + bottomMaps.getCount() > max) return;
                int[] idsToADd = bottomMaps.getAllIds();
                for (var i : idsToADd) {
                    resultMaps.add(i, world);
                }
                MapAtlasItem.setEmptyMaps(result, (int) Math.ceil((MapAtlasItem.getEmptyMaps(result) + MapAtlasItem.getEmptyMaps(bottomItem)) / 2f));

                result.grow(1);
                mapatlases$self().resultContainer.setItem(CartographyTableMenu.RESULT_SLOT, result);
                this.broadcastChanges();
                info.cancel();
            });

        }
        // add empty
        else if (bottomItem.getItem() == Items.MAP
                || (MapAtlasesConfig.acceptPaperForEmptyMaps.get() && bottomItem.getItem() == Items.PAPER)) {
            mapatlases$self().access.execute((world, blockPos) -> {
                ItemStack result = topItem.copy();
                int amountToAdd = MapAtlasesAccessUtils.getMapCountToAdd(topItem, bottomItem, world);
                if (amountToAdd > 0) {
                    MapAtlasItem.increaseEmptyMaps(result, amountToAdd);
                    mapatlases$self().resultContainer.setItem(CartographyTableMenu.RESULT_SLOT, result);
                } else {
                    mapatlases$self().resultContainer.setItem(CartographyTableMenu.RESULT_SLOT, ItemStack.EMPTY);
                }
                this.broadcastChanges();
                info.cancel();
            });
        }
        // add a filled map
        else if (bottomItem.getItem() == Items.FILLED_MAP) {
            mapatlases$self().access.execute((world, blockPos) -> {
                ItemStack result = topItem.copy();
                Integer mapId = MapItem.getMapId(bottomItem);
                IMapCollection maps = MapAtlasItem.getMaps(result, world);
                int max = MapAtlasItem.getMaxMapCount();
                if (mapId != null && max != -1 && maps.getCount() >= max && !maps.hasId(mapId)) return;
                if (mapId != null && maps.add(mapId, world)) {
                    mapatlases$self().resultContainer.setItem(CartographyTableMenu.RESULT_SLOT, result);
                    this.broadcastChanges();
                    info.cancel();
                }
            });
        }
    }

    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    void mapAtlas$TransferSlot(Player player, int index, CallbackInfoReturnable<ItemStack> info) {
        if (index >= 0 && index <= 2) return;

        Slot slot = this.slots.get(index);

        if (slot.hasItem()) {
            ItemStack stack = slot.getItem();

            if (PlatStuff.isShear(stack)) {
                if (!this.moveItemStackTo(stack, 1, 1, false)) {
                    info.setReturnValue(ItemStack.EMPTY);
                    return;
                }
            }
            if (stack.getItem() != MapAtlasesMod.MAP_ATLAS.get()) return;

            boolean result = this.moveItemStackTo(stack, 0, 2, false);

            if (!result) {
                info.setReturnValue(ItemStack.EMPTY);
            }
        }
    }

    @Override
    public void mapatlases$setSelectedMapIndex(int index) {
        mapatlases$selectedMapIndex = index;
    }

    @Override
    public int mapatlases$getSelectedMapIndex() {
        return mapatlases$selectedMapIndex;
    }

    @Nullable
    @Override
    public Slice mapatlases$getSelectedSlice() {
        return mapatlases$selectedSlice;
    }

    @Override
    public void mapatlases$removeSelectedMap(ItemStack atlas) {
        mapatlases$self().access.execute((level, pos) -> {
            var maps = MapAtlasItem.getMaps(atlas, level);
            MapDataHolder m = maps.getByIndex(mapatlases$selectedMapIndex);
            if (m != null) {
                maps.remove(m);
            }
        });
    }

    @Override
    public boolean clickMenuButton(Player pPlayer, int pId) {
        ItemStack atlas = this.slots.get(0).getItem();
        if (pId == 4 || pId == 5) {
            AtomicReference<Level> l = new AtomicReference<>();
            mapatlases$self().access.execute((level, pos) -> {
                l.set(level);
            });
            if (l.get() == null) {
                try {
                    MapAtlasesClient.getClientAccess().execute((level, pos) -> l.set(level));
                } catch (Exception ignored) {
                }
            }
            if (l.get() != null) {
                if (atlas.getItem() == MapAtlasesMod.MAP_ATLAS.get()) {
                    var maps = MapAtlasItem.getMaps(atlas, l.get());
                    int count = maps.getCount();
                    if (count <= 0) {
                        mapatlases$selectedMapIndex = 0;
                        this.slotsChanged(mapatlases$self().container);
                        return true;
                    }
                    mapatlases$selectedMapIndex = (mapatlases$selectedMapIndex
                            + (pId == 4 ? count - 1 : 1)) % count;
                    try {
                        MapDataHolder map = maps.getByIndex(mapatlases$selectedMapIndex);
                        if (map != null) {
                            this.mapatlases$selectedSlice = map.slice;
                        } else {
                            this.mapatlases$selectedSlice = null;
                        }
                    } catch (Exception ignored) {
                    }
                }
            }
            this.slotsChanged(mapatlases$self().container);
            return true;
        }
        return super.clickMenuButton(pPlayer, pId);
    }
}
