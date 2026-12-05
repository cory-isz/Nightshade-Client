package com.nightshade.mixin;

import com.nightshade.NightshadeClient;
import com.nightshade.event.events.WorldChangeEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen.Reason;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Minecraft.class})
public abstract class MinecraftClientMixin {
   @Inject(
      method = {"method_1481"},
      at = {@At("TAIL")}
   )
   private void nightshade$onJoinWorld(ClientLevel world, Reason reason, CallbackInfo ci) {
      if (NightshadeClient.client().isInitialized()) {
         NightshadeClient.client().cps().reset();
         NightshadeClient.client().events().post(new WorldChangeEvent(world));
      }
   }
}
