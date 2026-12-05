package com.nightshade.mixin.accessor;

import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({OverlayTexture.class})
public interface OverlayTextureAccessor {
   @Accessor("field_21013")
   DynamicTexture nightshade$getTexture();
}
