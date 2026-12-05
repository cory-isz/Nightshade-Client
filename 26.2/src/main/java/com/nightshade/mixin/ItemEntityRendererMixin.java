package com.nightshade.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.nightshade.module.visual.ItemPhysics;
import com.nightshade.render.ItemPhysicsState;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import org.joml.Quaternionfc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ItemEntityRenderer.class})
public abstract class ItemEntityRendererMixin {
   @Inject(
      method = {"extractRenderState(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;F)V"},
      at = {@At("TAIL")}
   )
   private void nightshade$extract(ItemEntity entity, ItemEntityRenderState state, float partialTick, CallbackInfo ci) {
      ((ItemPhysicsState)state).nightshade$setOnGround(entity.onGround());
   }

   @WrapOperation(
      method = {"submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V",
         ordinal = 0
      )}
   )
   private void nightshade$bob(PoseStack poseStack, float x, float y, float z, Operation<Void> original, @Local(argsOnly = true) ItemEntityRenderState state) {
      if (ItemPhysics.active() && ((ItemPhysicsState)state).nightshade$onGround()) {
         AABB box = state.item.getModelBoundingBox();
         if (ItemPhysics.isFlat(box)) {
            original.call(new Object[]{poseStack, 0.0F, (float)box.maxZ + 0.005F, 0.0F});
         } else {
            original.call(new Object[]{poseStack, 0.0F, (float)(-box.minY) + 0.001F, 0.0F});
         }

         ItemPhysics.applied();
      } else {
         original.call(new Object[]{poseStack, x, y, z});
      }
   }

   @WrapOperation(
      method = {"submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lorg/joml/Quaternionfc;)V",
         ordinal = 0
      )}
   )
   private void nightshade$spin(PoseStack poseStack, Quaternionfc rotation, Operation<Void> original, @Local(argsOnly = true) ItemEntityRenderState state) {
      if (!ItemPhysics.active()) {
         original.call(new Object[]{poseStack, rotation});
      } else {
         float yaw = state.bobOffset * 57.2958F;
         boolean onGround = ((ItemPhysicsState)state).nightshade$onGround();
         AABB box = state.item.getModelBoundingBox();
         if (onGround) {
            original.call(new Object[]{poseStack, Axis.YP.rotationDegrees(yaw)});
            if (ItemPhysics.isFlat(box)) {
               poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            }
         } else if (ItemPhysics.tumble()) {
            float t = state.ageInTicks * 12.0F * ItemPhysics.tumbleSpeed();
            original.call(new Object[]{poseStack, Axis.YP.rotationDegrees(yaw + t * 0.5F)});
            poseStack.mulPose(Axis.XP.rotationDegrees(t));
            ItemPhysics.applied();
         } else {
            original.call(new Object[]{poseStack, Axis.YP.rotationDegrees(yaw)});
         }
      }
   }
}
