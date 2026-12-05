package com.nightshade.mixin;

import com.nightshade.cosmetic.CosmeticLayer;
import com.nightshade.mixin.accessor.LivingEntityRendererAccess;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({PlayerRenderer.class})
public abstract class AvatarRendererLayerMixin {
   @Inject(
      method = {"<init>"},
      at = {@At("TAIL")}
   )
   private void nightshade$cosmeticLayer(Context context, boolean slim, CallbackInfo ci) {
      ((LivingEntityRendererAccess)(Object)(Object)(Object)(Object)(Object)(Object)(Object)this).nightshade$addLayer(new CosmeticLayer((PlayerRenderer)(Object)(Object)(Object)(Object)(Object)(Object)(Object)this));
   }
}
