package com.nightshade.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.nightshade.module.pvp.ShieldStatus;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.special.ShieldSpecialRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin({ShieldSpecialRenderer.class})
public abstract class ShieldSpecialRendererMixin {
   @Redirect(
      method = {"method_65707(Lnet/minecraft/class_9323;Lnet/minecraft/class_811;Lnet/minecraft/class_4587;Lnet/minecraft/class_4597;IIZ)V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_630;method_22698(Lnet/minecraft/class_4587;Lnet/minecraft/class_4588;II)V"
      )
   )
   private void nightshade$tint(ModelPart part, PoseStack pose, VertexConsumer buffer, int light, int overlay) {
      part.render(pose, buffer, light, overlay, ShieldStatus.shouldTint() ? ShieldStatus.tint(-1) : -1);
   }
}
