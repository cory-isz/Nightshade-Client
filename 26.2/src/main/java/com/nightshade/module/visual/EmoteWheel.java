package com.nightshade.module.visual;

import com.nightshade.NightshadeClient;
import com.nightshade.cosmetic.Emotes;
import com.nightshade.gui.menu.EmoteWheelScreen;
import com.nightshade.input.Keybind;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.util.EffectProbe;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;

public final class EmoteWheel extends Module {
   private static EmoteWheel instance;
   private boolean clashWarned;
   private final BooleanSetting thirdPerson = this.add(
      new BooleanSetting("Show From The Front", "Switch to the front view while an emote plays, then switch back", true)
   );

   public EmoteWheel() {
      super("Emote Wheel", "Press to pick an emote: wave, clap, cheer, dab and more (only you see them)", ModuleCategory.VISUAL);
      this.defaultKeybind(Keybind.key(66));
      instance = this;
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> {
         Emotes.thirdPerson = this.thirdPerson.get();
         Emotes.tick();
      });
   }

   public static EmoteWheel instance() {
      return instance;
   }

   @Override
   public boolean isToggleable() {
      return false;
   }

   @Override
   public void onAction() {
      if (mc.level != null && mc.player != null && mc.gui.screen() == null) {
         String clash = NightshadeClient.client().keybinds().gameConflict(this.getKeybind());
         if (clash != null) {
            // the other control fires on the same press, so the wheel would open on top of it
            if (!this.clashWarned) {
               this.clashWarned = true;
               NightshadeClient.client().notifications().warn("Emote Wheel", this.getKeybind().displayName() + " is also " + clash + " - pick another key for the Emote Wheel");
            }

            return;
         }

         mc.gui.setScreen(new EmoteWheelScreen());
         EffectProbe.hit("Emote Wheel");
      }
   }
}
