package com.nightshade.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.nightshade.module.utility.Zoom;
import com.nightshade.module.visual.NoHurtCam;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({GameRenderer.class})
public abstract class GameRendererMixin {
   @Inject(
      method = {"method_3196"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void nightshade$zoom(Camera camera, float tickDelta, boolean changingFov, CallbackInfoReturnable<Float> cir) {
      double multiplier = Zoom.fovMultiplier();
      if (multiplier != 1.0) {
         cir.setReturnValue((float)(cir.getReturnValueF() * multiplier));
      }
   }

   @ModifyExpressionValue(
      method = {"method_3198"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_7172;method_41753()Ljava/lang/Object;"
      )}
   )
   private Object nightshade$scaleHurtTilt(Object original) {
      double multiplier = NoHurtCam.multiplier();
      return multiplier != 1.0 && original instanceof Double strength ? strength * multiplier : original;
   }
}
