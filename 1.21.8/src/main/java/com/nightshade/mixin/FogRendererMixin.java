package com.nightshade.mixin;

import com.nightshade.module.visual.NoFog;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin({FogRenderer.class})
public abstract class FogRendererMixin {
   @ModifyArgs(
      method = {"method_3211"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_758;method_71110(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V"
      )
   )
   private void nightshade$distanceFog(Args args) {
      if (NoFog.active()) {
         float start = (Float)args.get(5);
         float end = (Float)args.get(6);
         float[] adjusted = NoFog.adjust(start, end);
         args.set(5, adjusted[0]);
         args.set(6, adjusted[1]);
      }
   }
}
