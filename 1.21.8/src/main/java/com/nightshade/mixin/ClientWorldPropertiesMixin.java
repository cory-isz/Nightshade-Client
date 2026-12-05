package com.nightshade.mixin;

import com.nightshade.module.visual.TimeChanger;
import net.minecraft.client.multiplayer.ClientLevel.ClientLevelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({ClientLevelData.class})
public abstract class ClientWorldPropertiesMixin {
   @Inject(
      method = {"method_217"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void nightshade$timeOfDay(CallbackInfoReturnable<Long> cir) {
      long override = TimeChanger.timeOverride();
      if (override >= 0L) {
         cir.setReturnValue(override);
      }
   }
}
