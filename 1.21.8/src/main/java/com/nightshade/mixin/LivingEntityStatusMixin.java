package com.nightshade.mixin;

import com.nightshade.NightshadeClient;
import com.nightshade.event.events.TotemPopEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({LivingEntity.class})
public abstract class LivingEntityStatusMixin {
   @Inject(
      method = {"method_5711"},
      at = {@At("HEAD")}
   )
   private void nightshade$onStatus(byte status, CallbackInfo ci) {
      if (status == 35 && (Object)(Object)(Object)(Object)(Object)(Object)(Object)this instanceof Player player && player.level().isClientSide() && NightshadeClient.client().isInitialized()) {
         NightshadeClient.client().events().post(new TotemPopEvent(player));
      }
   }
}
