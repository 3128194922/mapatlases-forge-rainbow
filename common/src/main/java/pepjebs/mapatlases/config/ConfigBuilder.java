package pepjebs.mapatlases.config;

import dev.architectury.injectables.annotations.ExpectPlatform;

import java.util.function.Supplier;

public final class ConfigBuilder {

    public interface Backend {
        Backend comment(String comment);

        Backend push(String category);

        Backend pop();

        Backend setSynced();

        Supplier<Boolean> defineBool(String path, boolean defaultValue);

        Supplier<Integer> defineInt(String path, int defaultValue, int min, int max);

        Supplier<Double> defineDouble(String path, double defaultValue, double min, double max);

        Supplier<String> defineString(String path, String defaultValue);

        <T extends Enum<T>> Supplier<T> defineEnum(String path, T defaultValue);

        ConfigSpec buildAndRegister();
    }

    private final Backend backend;

    private ConfigBuilder(Backend backend) {
        this.backend = backend;
    }

    @ExpectPlatform
    private static Backend createBackend(String modId, ConfigType type) {
        throw new AssertionError();
    }

    public static ConfigBuilder create(String modId, ConfigType type) {
        return new ConfigBuilder(createBackend(modId, type));
    }

    public ConfigBuilder comment(String comment) {
        backend.comment(comment);
        return this;
    }

    public ConfigBuilder push(String category) {
        backend.push(category);
        return this;
    }

    public ConfigBuilder pop() {
        backend.pop();
        return this;
    }

    public ConfigBuilder setSynced() {
        backend.setSynced();
        return this;
    }

    public Supplier<Boolean> define(String path, boolean defaultValue) {
        return backend.defineBool(path, defaultValue);
    }

    public Supplier<Integer> define(String path, int defaultValue, int min, int max) {
        return backend.defineInt(path, defaultValue, min, max);
    }

    public Supplier<Double> define(String path, double defaultValue, double min, double max) {
        return backend.defineDouble(path, defaultValue, min, max);
    }

    public Supplier<String> define(String path, String defaultValue) {
        return backend.defineString(path, defaultValue);
    }

    public <T extends Enum<T>> Supplier<T> define(String path, T defaultValue) {
        return backend.defineEnum(path, defaultValue);
    }

    public ConfigSpec buildAndRegister() {
        return backend.buildAndRegister();
    }
}
