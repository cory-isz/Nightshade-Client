package com.nightshade.mixin;

import com.nightshade.module.performance.WeatherOptimizer;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({WeatherEffectRenderer.class})
public abstract class WeatherEffectMixin {
   @Inject(
      method = {"method_62316(Lnet/minecraft/class_1937;Lnet/minecraft/class_4597;IFLnet/minecraft/class_243;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void nightshade$weather(CallbackInfo ci) {
      if (WeatherOptimizer.hideWeather()) {
         ci.cancel();
      }
   }

   @Inject(
      method = {"method_62319"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void nightshade$splashes(CallbackInfo ci) {
      if (WeatherOptimizer.hideSplashes()) {
         ci.cancel();
      }
   }
}
