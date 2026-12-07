package pepjebs.mapatlases.platform;

import net.minecraft.client.KeyMapping;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.PreparableReloadListener;

import java.util.function.Consumer;
import java.util.function.Supplier;

import pepjebs.mapatlases.platform.forge.ClientHelperImpl;

public final class ClientHelper {

    private ClientHelper() {
    }

    public interface KeyBindEvent {
        void register(KeyMapping keyMapping);
    }

    public static void addKeyBindRegistration(Consumer<KeyBindEvent> consumer) {
        ClientHelperImpl.addKeyBindRegistration(consumer);
    }

    public static void addClientSetup(Runnable runnable) {
        ClientHelperImpl.addClientSetup(runnable);
    }

    public static void addClientReloadListener(Supplier<PreparableReloadListener> listener, ResourceLocation id) {
        ClientHelperImpl.addClientReloadListener(listener, id);
    }
}
