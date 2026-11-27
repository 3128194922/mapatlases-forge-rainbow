package pepjebs.mapatlases.platform.forge;

import net.minecraft.client.KeyMapping;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import pepjebs.mapatlases.platform.ClientHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class ClientHelperImpl {

    private static final List<Consumer<ClientHelper.KeyBindEvent>> KEY_BIND_LISTENERS = new ArrayList<>();
    private static final List<Runnable> CLIENT_SETUP = new ArrayList<>();
    private static final List<Supplier<PreparableReloadListener>> RELOAD_LISTENERS = new ArrayList<>();

    private static boolean initialized = false;

    public static void addKeyBindRegistration(Consumer<ClientHelper.KeyBindEvent> consumer) {
        KEY_BIND_LISTENERS.add(consumer);
    }

    public static void addClientSetup(Runnable runnable) {
        CLIENT_SETUP.add(runnable);
    }

    public static void addClientReloadListener(Supplier<PreparableReloadListener> listener,
                                               net.minecraft.resources.ResourceLocation id) {
        RELOAD_LISTENERS.add(listener);
    }

    public static void init(IEventBus modBus) {
        if (initialized) {
            return;
        }
        initialized = true;
        modBus.addListener((RegisterKeyMappingsEvent event) -> {
            for (var listener : KEY_BIND_LISTENERS) {
                listener.accept(event::register);
            }
        });
        modBus.addListener((FMLClientSetupEvent event) ->
                event.enqueueWork(() -> CLIENT_SETUP.forEach(Runnable::run)));
        modBus.addListener((RegisterClientReloadListenersEvent event) -> {
            for (var listener : RELOAD_LISTENERS) {
                event.registerReloadListener(listener.get());
            }
        });
    }

    private ClientHelperImpl() {
    }
}
