package com.nightshade.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nightshade.module.performance.ShadowCulling;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({EntityRenderDispatcher.class})
public abstract class EntityShadowMixin {
   @WrapOperation(
      method = {"method_68834(Lnet/minecraft/class_10017;DDDLnet/minecraft/class_4587;Lnet/minecraft/class_4597;ILnet/minecraft/class_897;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_897;method_55831(Lnet/minecraft/class_10017;)F"
      )}
   )
   private float nightshade$cullShadow(EntityRenderer<?, ?> renderer, EntityRenderState state, Operation<Float> original) {
      float radius = (Float)original.call(new Object[]{renderer, state});
      return radius > 0.0F && ShadowCulling.cull(state.distanceToCameraSq) ? 0.0F : radius;
   }
}
