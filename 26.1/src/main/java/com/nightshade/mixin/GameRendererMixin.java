package com.nightshade.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.nightshade.module.visual.NoHurtCam;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({GameRenderer.class})
public abstract class GameRendererMixin {
   @ModifyExpressionValue(
      method = {"bobHurt"},
      at = {@At(
         value = "FIELD",
         target = "Lnet/minecraft/client/renderer/state/OptionsRenderState;damageTiltStrength:D"
      )}
   )
   private double nightshade$scaleHurtTilt(double original) {
      return original * NoHurtCam.multiplier();
   }
}
