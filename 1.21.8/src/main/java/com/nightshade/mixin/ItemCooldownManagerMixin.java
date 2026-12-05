package com.nightshade.mixin;

import com.nightshade.module.pvp.CooldownHud;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemCooldowns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ItemCooldowns.class})
public abstract class ItemCooldownManagerMixin {
   @Inject(
      method = {"method_7906(Lnet/minecraft/class_2960;I)V"},
      at = {@At("HEAD")}
   )
   private void nightshade$onSet(ResourceLocation group, int duration, CallbackInfo ci) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.player.getCooldowns() == (Object)(Object)(Object)(Object)(Object)(Object)(Object)this) {
         CooldownHud.record(group, duration);
      }
   }
}
