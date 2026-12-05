package com.nightshade.mixin;

import com.nightshade.cosmetic.OwnerCommands;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ClientPacketListener.class})
public abstract class ChatOwnerCommandMixin {
   @Inject(
      method = {"method_45729"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void nightshade$ownerCommands(String message, CallbackInfo ci) {
      if (OwnerCommands.handle(message)) {
         ci.cancel();
      }
   }
}
