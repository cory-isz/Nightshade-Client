package com.nightshade.mixin;

import com.mojang.blaze3d.platform.FramerateLimitTracker;
import com.nightshade.module.performance.DynamicFps;
import com.nightshade.module.performance.MenuFpsCap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({FramerateLimitTracker.class})
public abstract class InactivityFpsLimiterMixin {
   @Inject(
      method = {"getFramerateLimit"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void nightshade$limit(CallbackInfoReturnable<Integer> cir) {
      int limit = MenuFpsCap.limit(DynamicFps.limit(cir.getReturnValueI()));
      if (limit != cir.getReturnValueI()) {
         cir.setReturnValue(limit);
      }
   }
}
