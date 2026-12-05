package com.nightshade.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.nightshade.module.visual.Particles;
import net.minecraft.client.particle.SingleQuadParticle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({SingleQuadParticle.class})
public abstract class SingleQuadParticleMixin {
   @ModifyExpressionValue(
      method = {"extractRotatedQuad(Lnet/minecraft/client/renderer/state/level/QuadParticleRenderState;Lorg/joml/Quaternionf;FFFF)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/particle/SingleQuadParticle;getQuadSize(F)F"
      )}
   )
   private float nightshade$size(float size) {
      return Particles.drawSize(this, size);
   }
}
