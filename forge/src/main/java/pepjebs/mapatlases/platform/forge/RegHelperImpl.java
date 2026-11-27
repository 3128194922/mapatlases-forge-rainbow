package pepjebs.mapatlases.platform.forge;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import pepjebs.mapatlases.MapAtlasesMod;
import pepjebs.mapatlases.platform.RegHelper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

public final class RegHelperImpl {

    private static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(Registries.ITEM, MapAtlasesMod.MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, MapAtlasesMod.MOD_ID);
    private static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, MapAtlasesMod.MOD_ID);

    private static final List<Consumer<RegHelper.ItemToTabEvent>> TAB_LISTENERS = new ArrayList<>();

    static {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        SOUNDS.register(bus);
        RECIPE_SERIALIZERS.register(bus);
        bus.addListener(RegHelperImpl::onBuildTabContents);
    }

    public static <T extends Item> Supplier<T> registerItem(ResourceLocation id, Supplier<T> supplier) {
        return ITEMS.register(id.getPath(), supplier);
    }

    public static <T extends RecipeSerializer<?>> Supplier<T> registerRecipeSerializer(ResourceLocation id,
                                                                                       Supplier<T> supplier) {
        return RECIPE_SERIALIZERS.register(id.getPath(), supplier);
    }

    public static Supplier<SoundEvent> registerSound(ResourceLocation id) {
        return SOUNDS.register(id.getPath(), () -> SoundEvent.createVariableRangeEvent(id));
    }

    public static void addItemsToTabsRegistration(Consumer<RegHelper.ItemToTabEvent> consumer) {
        TAB_LISTENERS.add(consumer);
    }

    private static void onBuildTabContents(BuildCreativeModeTabContentsEvent event) {
        if (TAB_LISTENERS.isEmpty()) {
            return;
        }
        RegHelper.ItemToTabEvent wrapped = new TabEvent(event);
        for (var listener : TAB_LISTENERS) {
            listener.accept(wrapped);
        }
    }

    private record TabEvent(BuildCreativeModeTabContentsEvent event) implements RegHelper.ItemToTabEvent {

        @Override
        public void addAfter(ResourceKey<CreativeModeTab> tab, Predicate<ItemStack> target, ItemStack... items) {
            if (!event.getTabKey().equals(tab)) {
                return;
            }
            var entries = event.getEntries();
            ItemStack anchor = null;
            for (var entry : entries) {
                if (target.test(entry.getKey())) {
                    anchor = entry.getKey();
                    break;
                }
            }
            if (anchor == null) {
                for (ItemStack stack : items) {
                    entries.put(stack, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
                }
                return;
            }
            ItemStack previous = anchor;
            for (ItemStack stack : items) {
                entries.putAfter(previous, stack, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
                previous = stack;
            }
        }
    }
}
