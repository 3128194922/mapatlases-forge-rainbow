package pepjebs.mapatlases.platform;

import dev.architectury.injectables.annotations.ExpectPlatform;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.PreparableReloadListener;

import java.util.function.Consumer;
import java.util.function.Supplier;

public final class ClientHelper {

    private ClientHelper() {
    }

    public interface KeyBindEvent {
        void register(KeyMapping keyMapping);
    }

    @ExpectPlatform
    public static void addKeyBindRegistration(Consumer<KeyBindEvent> consumer) {
        throw new AssertionError();
    }

    @ExpectPlatform
    public static void addClientSetup(Runnable runnable) {
        throw new AssertionError();
    }

    @ExpectPlatform
    public static void addClientReloadListener(Supplier<PreparableReloadListener> listener, ResourceLocation id) {
        throw new AssertionError();
    }
}
