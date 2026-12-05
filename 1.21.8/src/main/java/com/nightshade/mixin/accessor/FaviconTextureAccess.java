package com.nightshade.mixin.accessor;

import net.minecraft.client.gui.screens.FaviconTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({FaviconTexture.class})
public interface FaviconTextureAccess {
   @Accessor("field_44939")
   boolean nightshade$closed();
}
