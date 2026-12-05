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
   protected double field_3874;
   @Shadow
   protected double field_3854;
   @Shadow
   protected double field_3871;
   @Shadow
   protected boolean field_3862;

   @Override
   public float nightshade$scale() {
      return this.nightshade$scale;
   }

   @Override
   public void nightshade$setScale(float scale) {
      this.nightshade$scale = scale;
   }

   @Inject(
      method = {"method_3069"},
      at = {@At("HEAD")}
   )
   private void nightshade$farPhysics(double dx, double dy, double dz, CallbackInfo ci) {
      if (this.field_3862 && ParticleOptimizer.skipPhysics(this.field_3874, this.field_3854, this.field_3871)) {
         this.field_3862 = false;
      }
   }
}
