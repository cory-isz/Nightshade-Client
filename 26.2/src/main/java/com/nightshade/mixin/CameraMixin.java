package com.nightshade.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nightshade.module.utility.Freelook;
import com.nightshade.module.utility.Zoom;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({Camera.class})
public abstract class CameraMixin {
   @WrapOperation(
      method = {"alignWithEntity"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/Camera;setRotation(FF)V"
      )}
   )
   private void nightshade$freelookRotation(Camera camera, float yaw, float pitch, Operation<Void> original) {
      if (Freelook.isActive()) {
         original.call(new Object[]{camera, Freelook.yaw(), Freelook.pitch()});
      } else {
         original.call(new Object[]{camera, yaw, pitch});
      }
   }

   @Inject(
      method = {"calculateFov"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void nightshade$zoom(float partialTick, CallbackInfoReturnable<Float> cir) {
      double multiplier = Zoom.fovMultiplier();
      if (multiplier != 1.0) {
         cir.setReturnValue((float)(cir.getReturnValueF() * multiplier));
      }
   }
}
