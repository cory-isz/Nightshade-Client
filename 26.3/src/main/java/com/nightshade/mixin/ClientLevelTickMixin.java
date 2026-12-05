package com.nightshade.mixin;

import com.nightshade.module.performance.EntityCulling;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ClientLevel.class})
public abstract class ClientLevelTickMixin {
   @Inject(
      method = {"tickNonPassenger"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void nightshade$tickCulling(Entity entity, CallbackInfo ci) {
      if (EntityCulling.skipTick(entity)) {
         entity.setOldPosAndRot();
         entity.tickCount++;
         ci.cancel();
      }
   }
}
