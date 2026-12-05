package com.nightshade.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.nightshade.module.visual.Fullbright;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin({LightTexture.class})
public abstract class LightmapTextureManagerMixin {
   @ModifyExpressionValue(
      method = {"method_3313"},
      slice = {@Slice(
         from = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/class_315;method_42473()Lnet/minecraft/class_7172;"
         )
      )},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_7172;method_41753()Ljava/lang/Object;",
         ordinal = 0
      )}
   )
   private Object nightshade$fullbright(Object original) {
      double gamma = Fullbright.gammaOverride();
      return Double.isNaN(gamma) ? original : gamma;
   }
}
