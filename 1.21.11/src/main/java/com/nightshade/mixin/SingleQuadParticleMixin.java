package com.nightshade.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.nightshade.module.visual.Particles;
import net.minecraft.client.particle.SingleQuadParticle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({SingleQuadParticle.class})
public abstract class SingleQuadParticleMixin {
   @ModifyExpressionValue(
      method = {"method_60375(Lnet/minecraft/class_11944;Lorg/joml/Quaternionf;FFFF)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_3940;method_18132(F)F"
      )}
   )
   private float nightshade$size(float size) {
      return Particles.drawSize(this, size);
   }
}
