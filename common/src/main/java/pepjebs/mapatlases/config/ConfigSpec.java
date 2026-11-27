package pepjebs.mapatlases.config;

/**
 * Opaque handle to a platform config spec. Kept so callers can keep a reference without
 * depending on loader specific classes.
 */
public final class ConfigSpec {

    private final Object handle;

    public ConfigSpec(Object handle) {
        this.handle = handle;
    }

    public Object handle() {
        return handle;
    }
}
