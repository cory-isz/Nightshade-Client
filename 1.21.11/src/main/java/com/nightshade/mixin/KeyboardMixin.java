package com.nightshade.mixin;

import com.nightshade.NightshadeClient;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({KeyboardHandler.class})
public abstract class KeyboardMixin {
   @Inject(
      method = {"method_1466"},
      at = {@At("HEAD")}
   )
   private void nightshade$onKey(long window, int action, KeyEvent input, CallbackInfo ci) {
      if (window == Minecraft.getInstance().getWindow().handle() && NightshadeClient.client().isInitialized()) {
         NightshadeClient.client().events().post(new com.nightshade.event.events.KeyEvent(input.key(), input.scancode(), action, input.modifiers()));
      }
   }
}
