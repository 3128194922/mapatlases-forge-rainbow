package pepjebs.mapatlases.platform;

import dev.architectury.injectables.annotations.ExpectPlatform;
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

public final class RegHelper {

    private RegHelper() {
    }

    public interface ItemToTabEvent {
        void addAfter(ResourceKey<CreativeModeTab> tab, Predicate<ItemStack> target, ItemStack... items);
    }

    @ExpectPlatform
    public static <T extends Item> Supplier<T> registerItem(ResourceLocation id, Supplier<T> supplier) {
        throw new AssertionError();
    }

    @ExpectPlatform
    public static <T extends RecipeSerializer<?>> Supplier<T> registerRecipeSerializer(ResourceLocation id,
                                                                                      Supplier<T> supplier) {
        throw new AssertionError();
    }

    @ExpectPlatform
    public static Supplier<SoundEvent> registerSound(ResourceLocation id) {
        throw new AssertionError();
    }

    @ExpectPlatform
    public static void addItemsToTabsRegistration(Consumer<ItemToTabEvent> consumer) {
        throw new AssertionError();
    }
}
