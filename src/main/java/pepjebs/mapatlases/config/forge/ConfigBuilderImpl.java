package pepjebs.mapatlases.config.forge;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import pepjebs.mapatlases.config.ConfigBuilder;
import pepjebs.mapatlases.config.ConfigSpec;
import pepjebs.mapatlases.config.ConfigType;

import java.util.function.Supplier;

public final class ConfigBuilderImpl implements ConfigBuilder.Backend {

    private final String modId;
    private final ConfigType type;
    private final ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

    private ConfigBuilderImpl(String modId, ConfigType type) {
        this.modId = modId;
        this.type = type;
    }

    public static ConfigBuilder.Backend createBackend(String modId, ConfigType type) {
        return new ConfigBuilderImpl(modId, type);
    }

    @Override
    public ConfigBuilder.Backend comment(String comment) {
        builder.comment(comment);
        return this;
    }

    @Override
    public ConfigBuilder.Backend push(String category) {
        builder.push(category);
        return this;
    }

    @Override
    public ConfigBuilder.Backend pop() {
        builder.pop();
        return this;
    }

    @Override
    public ConfigBuilder.Backend setSynced() {
        // Forge common configs are not synced automatically. Values read on the client are
        // kept in the client config where possible.
        return this;
    }

    @Override
    public Supplier<Boolean> defineBool(String path, boolean defaultValue) {
        ForgeConfigSpec.BooleanValue value = builder.define(path, defaultValue);
        return value::get;
    }

    @Override
    public Supplier<Integer> defineInt(String path, int defaultValue, int min, int max) {
        ForgeConfigSpec.IntValue value = builder.defineInRange(path, defaultValue, min, max);
        return value::get;
    }

    @Override
    public Supplier<Double> defineDouble(String path, double defaultValue, double min, double max) {
        ForgeConfigSpec.DoubleValue value = builder.defineInRange(path, defaultValue, min, max);
        return value::get;
    }

    @Override
    public Supplier<String> defineString(String path, String defaultValue) {
        ForgeConfigSpec.ConfigValue<String> value = builder.define(path, defaultValue);
        return value::get;
    }

    @Override
    public <T extends Enum<T>> Supplier<T> defineEnum(String path, T defaultValue) {
        ForgeConfigSpec.EnumValue<T> value = builder.defineEnum(path, defaultValue);
        return value::get;
    }

    @Override
    public ConfigSpec buildAndRegister() {
        ForgeConfigSpec spec = builder.build();
        ModConfig.Type forgeType = type == ConfigType.CLIENT ? ModConfig.Type.CLIENT : ModConfig.Type.COMMON;
        ModLoadingContext.get().registerConfig(forgeType, spec);
        return new ConfigSpec(spec);
    }
}
