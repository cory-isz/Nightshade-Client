package com.nightshade.mixin.accessor;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({Minecraft.class})
public interface MinecraftClientAccessor {
   @Accessor("field_1752")
   int nightshade$getItemUseCooldown();

   @Accessor("field_1752")
   void nightshade$setItemUseCooldown(int var1);
}
