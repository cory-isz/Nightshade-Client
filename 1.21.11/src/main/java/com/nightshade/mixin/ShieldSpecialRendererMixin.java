package com.nightshade.mixin;

import com.nightshade.module.pvp.ShieldStatus;
import net.minecraft.client.renderer.special.ShieldSpecialRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin({ShieldSpecialRenderer.class})
public abstract class ShieldSpecialRendererMixin {
   @ModifyArg(
      method = {"method_65707(Lnet/minecraft/class_9323;Lnet/minecraft/class_811;Lnet/minecraft/class_4587;Lnet/minecraft/class_11659;IIZI)V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_11659;method_73494(Lnet/minecraft/class_630;Lnet/minecraft/class_4587;Lnet/minecraft/class_1921;IILnet/minecraft/class_1058;ZZILnet/minecraft/class_11683$class_11792;I)V"
      ),
      index = 8
   )
   private int nightshade$tint(int color) {
      return ShieldStatus.shouldTint() ? ShieldStatus.tint(color) : color;
   }
}
