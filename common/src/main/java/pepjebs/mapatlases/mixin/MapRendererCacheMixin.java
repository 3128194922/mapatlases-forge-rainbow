package pepjebs.mapatlases.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.MapRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pepjebs.mapatlases.client.MapTextureCache;

@Mixin(MapRenderer.class)
public class MapRendererCacheMixin {

    @Inject(method = "render", at = @At("HEAD"))
    private void mapatlases$recordRender(PoseStack poseStack, MultiBufferSource buffers, int mapId,
                                         MapItemSavedData data, boolean active, int light,
                                         CallbackInfo ci) {
        MapTextureCache.record(mapId);
    }

    @Inject(method = "update", at = @At("HEAD"))
    private void mapatlases$recordUpdate(int mapId, MapItemSavedData data, CallbackInfo ci) {
        MapTextureCache.record(mapId);
    }
}
