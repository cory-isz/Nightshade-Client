package com.nightshade.mixin;

import com.nightshade.module.visual.TimeChanger;
import net.minecraft.client.ClientClockManager.ClientClockInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({ClientClockInstance.class})
public abstract class ClientWorldPropertiesMixin {
   @Inject(
      method = {"totalTicks"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void nightshade$timeOfDay(CallbackInfoReturnable<Long> cir) {
      long override = TimeChanger.timeOverride();
      if (override >= 0L) {
         cir.setReturnValue(override);
      }
   }

   @Inject(
      method = {"partialTick"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void nightshade$partial(CallbackInfoReturnable<Float> cir) {
      if (TimeChanger.timeOverride() >= 0L) {
         cir.setReturnValue(0.0F);
      }
   }
}
