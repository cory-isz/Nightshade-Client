package com.nightshade.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.nightshade.module.performance.BlockEntityCulling;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({BlockEntityRenderDispatcher.class})
public abstract class BlockEntityRenderManagerMixin {
   @Shadow
   public Camera field_4344;

   @Inject(
      method = {"method_3555"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private <E extends BlockEntity> void nightshade$cull(E blockEntity, float tickProgress, PoseStack poseStack, MultiBufferSource buffers, CallbackInfo ci) {
      if (this.field_4344 != null && BlockEntityCulling.shouldSkip(blockEntity, this.field_4344.getPosition())) {
         ci.cancel();
      }
   }
}
