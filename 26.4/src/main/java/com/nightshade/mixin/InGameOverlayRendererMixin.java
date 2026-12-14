package com.nightshade.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.nightshade.module.visual.LowFire;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ScreenEffectRenderer.class})
public abstract class InGameOverlayRendererMixin {
   @Unique
   private static boolean nightshade$pushed;

   @Inject(
      method = {"submitFire"},
      at = {@At("HEAD")}
   )
   private static void nightshade$lowerFire(PoseStack matrices, SubmitNodeCollector collector, TextureAtlasSprite sprite, CallbackInfo ci) {
      float offset = LowFire.offset();
      nightshade$pushed = offset > 0.0F;
      if (nightshade$pushed) {
         matrices.pushPose();
         matrices.translate(0.0F, -offset, 0.0F);
      }
   }

   @Inject(
      method = {"submitFire"},
      at = {@At("RETURN")}
   )
   private static void nightshade$restoreFire(PoseStack matrices, SubmitNodeCollector collector, TextureAtlasSprite sprite, CallbackInfo ci) {
      if (nightshade$pushed) {
         matrices.popPose();
         nightshade$pushed = false;
      }
   }
}
