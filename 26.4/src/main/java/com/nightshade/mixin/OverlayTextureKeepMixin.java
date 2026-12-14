package com.nightshade.mixin;

import com.mojang.renderpearl.api.textures.GpuTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** 26.4 closes the overlay texture right after its first upload; Hit Color needs to write to it again. */
@Mixin({OverlayTexture.class})
public class OverlayTextureKeepMixin {
   @Redirect(method = "<init>", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/textures/GpuTexture;close()V"))
   private void nightshade$keepTexture(GpuTexture texture) {
   }
}
