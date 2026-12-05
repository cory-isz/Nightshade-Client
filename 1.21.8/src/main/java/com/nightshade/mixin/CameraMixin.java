package com.nightshade.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nightshade.module.utility.Freelook;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({Camera.class})
public abstract class CameraMixin {
   @WrapOperation(
      method = {"method_19321"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_4184;method_19325(FF)V"
      )}
   )
   private void nightshade$freelookRotation(Camera camera, float yaw, float pitch, Operation<Void> original) {
      if (Freelook.isActive()) {
         original.call(new Object[]{camera, Freelook.yaw(), Freelook.pitch()});
      } else {
         original.call(new Object[]{camera, yaw, pitch});
      }
   }
}
