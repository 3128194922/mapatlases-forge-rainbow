package pepjebs.mapatlases.client;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.MapRenderer;
import pepjebs.mapatlases.config.MapAtlasesClientConfig;
import pepjebs.mapatlases.mixin.MapRendererAccessor;

import java.util.LinkedHashMap;

/**
 * Keeps the number of live map textures bounded. Vanilla {@link MapRenderer} keeps a
 * 128x128 texture for every map it has ever drawn, which grows with the atlas size while
 * exploring. Trimming runs only when no atlas screen is open, so visible maps are never
 * evicted in the middle of a frame.
 */
public final class MapTextureCache {

    private static final LinkedHashMap<Integer, Boolean> ACCESS = new LinkedHashMap<>(64, 0.75F, true);

    private MapTextureCache() {
    }

    public static void record(int mapId) {
        ACCESS.put(mapId, Boolean.TRUE);
    }

    public static void trimIfNeeded() {
        Minecraft minecraft = Minecraft.getInstance();
        int max = MapAtlasesClientConfig.mapTextureCacheSize.get();
        if (max <= 0 || minecraft.level == null || minecraft.gameRenderer == null) {
            return;
        }
        MapRenderer renderer = minecraft.gameRenderer.getMapRenderer();
        Int2ObjectMap<Object> instances = ((MapRendererAccessor) renderer).mapatlases$getInstances();
        ACCESS.keySet().removeIf(id -> !instances.containsKey(id));
        if (instances.size() <= max) {
            return;
        }
        var iterator = ACCESS.entrySet().iterator();
        while (instances.size() > max && iterator.hasNext()) {
            int id = iterator.next().getKey();
            Object instance = instances.remove(id);
            if (instance instanceof AutoCloseable closeable) {
                try {
                    closeable.close();
                } catch (Exception ignored) {
                }
            }
            iterator.remove();
        }
    }

    public static void clear() {
        ACCESS.clear();
    }
}
