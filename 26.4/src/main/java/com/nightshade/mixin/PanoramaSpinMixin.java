package com.nightshade.mixin;

import com.nightshade.module.interfaces.MainMenuModule;
import net.minecraft.client.renderer.Panorama;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Panorama.class})
public abstract class PanoramaSpinMixin {
   @Shadow
   private boolean shouldSpin;

   @Inject(
      method = {"extractRenderState"},
      at = {@At("HEAD")}
   )
   private void nightshade$still(CallbackInfo ci) {
      if (!MainMenuModule.animateBackground()) {
         this.shouldSpin = false;
      }
   }
}
