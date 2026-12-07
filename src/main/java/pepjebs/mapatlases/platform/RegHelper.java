package pepjebs.mapatlases.platform;

import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;

import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

import pepjebs.mapatlases.platform.forge.RegHelperImpl;

public final class RegHelper {

    private RegHelper() {
    }

    public interface ItemToTabEvent {
        void addAfter(ResourceKey<CreativeModeTab> tab, Predicate<ItemStack> target, ItemStack... items);
    }

    public static <T extends Item> Supplier<T> registerItem(ResourceLocation id, Supplier<T> supplier) {
        return RegHelperImpl.registerItem(id, supplier);
    }

    public static <T extends RecipeSerializer<?>> Supplier<T> registerRecipeSerializer(ResourceLocation id,
                                                                                      Supplier<T> supplier) {
        return RegHelperImpl.registerRecipeSerializer(id, supplier);
    }

    public static Supplier<SoundEvent> registerSound(ResourceLocation id) {
        return RegHelperImpl.registerSound(id);
    }

    public static void addItemsToTabsRegistration(Consumer<ItemToTabEvent> consumer) {
        RegHelperImpl.addItemsToTabsRegistration(consumer);
    }
}
