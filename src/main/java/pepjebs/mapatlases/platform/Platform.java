package pepjebs.mapatlases.platform;

import pepjebs.mapatlases.platform.forge.PlatformImpl;

import java.nio.file.Path;

public final class Platform {

    private Platform() {
    }

    public static boolean isModLoaded(String modId) {
        return PlatformImpl.isModLoaded(modId);
    }

    public static boolean isClient() {
        return PlatformImpl.isClient();
    }

    public static boolean isDev() {
        return PlatformImpl.isDev();
    }

    public static Path getGameDir() {
        return PlatformImpl.getGameDir();
    }
}
