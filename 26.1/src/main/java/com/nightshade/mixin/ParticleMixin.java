package com.nightshade.mixin;

import com.nightshade.module.performance.ParticleOptimizer;
import com.nightshade.render.ParticleScaled;
import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Particle.class})
public abstract class ParticleMixin implements ParticleScaled {
   @Unique
   private float nightshade$scale = 1.0F;
   @Shadow
   protected double x;
   @Shadow
   protected double y;
   @Shadow
   protected double z;
   @Shadow
   protected boolean hasPhysics;

   @Override
   public float nightshade$scale() {
      return this.nightshade$scale;
   }

   @Override
   public void nightshade$setScale(float scale) {
      this.nightshade$scale = scale;
   }

   @Inject(
      method = {"move"},
      at = {@At("HEAD")}
   )
   private void nightshade$farPhysics(double dx, double dy, double dz, CallbackInfo ci) {
      if (this.hasPhysics && ParticleOptimizer.skipPhysics(this.x, this.y, this.z)) {
         this.hasPhysics = false;
      }
   }
}
