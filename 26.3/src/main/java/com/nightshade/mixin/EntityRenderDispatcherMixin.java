package com.nightshade.mixin;

import com.nightshade.module.performance.EntityCulling;
import com.nightshade.module.performance.EntityRenderLimiter;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({EntityRenderDispatcher.class})
public abstract class EntityRenderDispatcherMixin {
   @Inject(
      method = {"shouldRender"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void nightshade$limitEntities(Entity entity, Frustum frustum, double x, double y, double z, float partialTick, CallbackInfoReturnable<Boolean> cir) {
      if (EntityRenderLimiter.shouldCull(entity, x, y, z) || EntityCulling.shouldCull(entity, x, y, z)) {
         cir.setReturnValue(false);
      }
   }
}
