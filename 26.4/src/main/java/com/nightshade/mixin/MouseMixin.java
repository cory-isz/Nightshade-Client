package com.nightshade.mixin;

import com.nightshade.NightshadeClient;
import com.nightshade.event.events.MouseButtonEvent;
import com.nightshade.event.events.MouseScrollEvent;
import com.nightshade.input.MouseState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({MouseHandler.class})
public abstract class MouseMixin {
   @Inject(
      method = {"onButton"},
      at = {@At("HEAD")}
   )
   private void nightshade$onMouseButton(long window, MouseButtonInfo input, int action, CallbackInfo ci) {
      int button = input.button();
      int mods = input.modifiers();
      MouseState.update(button, action);
      Minecraft mc = Minecraft.getInstance();
      if (window == mc.getWindow().handle() && NightshadeClient.client().isInitialized()) {
         if (action == 1 && mc.gui.screen() == null && mc.gui.overlay() == null) {
            if (button == 1) {
               NightshadeClient.client().cps().recordLeft();
            } else if (button == 3) {
               NightshadeClient.client().cps().recordRight();
            }
         }

         NightshadeClient.client().events().post(new MouseButtonEvent(button, action, mods));
      }
   }

   @Inject(
      method = {"onScroll"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void nightshade$onMouseScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
      Minecraft mc = Minecraft.getInstance();
      if (window == mc.getWindow().handle() && mc.gui.screen() == null && NightshadeClient.client().isInitialized()) {
         if (NightshadeClient.client().events().post(new MouseScrollEvent(horizontal, vertical)).isCancelled()) {
            ci.cancel();
         }
      }
   }
}
