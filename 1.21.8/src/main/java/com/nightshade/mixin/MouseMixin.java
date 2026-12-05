package com.nightshade.mixin;

import com.nightshade.NightshadeClient;
import com.nightshade.event.events.MouseButtonEvent;
import com.nightshade.event.events.MouseScrollEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({MouseHandler.class})
public abstract class MouseMixin {
   @Inject(
      method = {"method_1601"},
      at = {@At("HEAD")}
   )
   private void nightshade$onMouseButton(long window, int button, int action, int mods, CallbackInfo ci) {
      Minecraft mc = Minecraft.getInstance();
      if (window == mc.getWindow().getWindow() && NightshadeClient.client().isInitialized()) {
         if (action == 1 && mc.screen == null && mc.getOverlay() == null) {
            if (button == 0) {
               NightshadeClient.client().cps().recordLeft();
            } else if (button == 1) {
               NightshadeClient.client().cps().recordRight();
            }
         }

         NightshadeClient.client().events().post(new MouseButtonEvent(button, action, mods));
      }
   }

   @Inject(
      method = {"method_1598"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void nightshade$onMouseScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
      Minecraft mc = Minecraft.getInstance();
      if (window == mc.getWindow().getWindow() && mc.screen == null && NightshadeClient.client().isInitialized()) {
         if (NightshadeClient.client().events().post(new MouseScrollEvent(horizontal, vertical)).isCancelled()) {
            ci.cancel();
         }
      }
   }
}
