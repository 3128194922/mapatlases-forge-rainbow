package pepjebs.mapatlases.mixin.forge;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pepjebs.mapatlases.MapAtlasesMod;

@Mixin(FriendlyByteBuf.class)
public abstract  class FriendlyByteBufMixin {


    @Inject(method = "writeItemStack", at = @At(value = "HEAD"), remap = false, cancellable = true)
    public void sendCapsFromCreative(ItemStack stack, boolean useShareTag, CallbackInfoReturnable<FriendlyByteBuf> cir) {
        if (!useShareTag && stack.getItem() == MapAtlasesMod.MAP_ATLAS.get()) {
            // writeItemStack itself is public, so no @Shadow (which the AP cannot map
            // because it is a Forge-added method) is needed.
            cir.setReturnValue(((FriendlyByteBuf) (Object) this).writeItemStack(stack, true));
        }
    }
}
