package com.nightshade.mixin;

import com.nightshade.module.performance.BlockEntityCulling;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({BlockEntityRenderDispatcher.class})
public abstract class BlockEntityRenderManagerMixin {
   @Shadow
   private Vec3 cameraPos;

   @Inject(
      method = {"tryExtractRenderState"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private <E extends BlockEntity, S extends BlockEntityRenderState> void nightshade$cull(
      E blockEntity, float tickProgress, CrumblingOverlay crumbling, boolean flag, CallbackInfoReturnable<S> cir
   ) {
      if (crumbling == null && this.cameraPos != null && BlockEntityCulling.shouldSkip(blockEntity, this.cameraPos)) {
         cir.setReturnValue(null);
      }
   }
}
