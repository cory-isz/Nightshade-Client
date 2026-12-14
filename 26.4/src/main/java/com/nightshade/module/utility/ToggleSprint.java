package com.nightshade.module.utility;

import com.mojang.blaze3d.platform.InputConstants.Type;
import com.nightshade.event.events.KeyEvent;
import com.nightshade.event.events.MouseButtonEvent;
import com.nightshade.event.events.TickEvent;
import com.nightshade.event.events.WorldChangeEvent;
import com.nightshade.input.KeyState;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.util.EffectProbe;

public final class ToggleSprint extends Module {
   private final BooleanSetting sprint = this.add(new BooleanSetting("Toggle Sprint", "Keep sprint held", true));
   private final BooleanSetting sneak = this.add(new BooleanSetting("Toggle Sneak", "Pressing sneak toggles sneaking", false));
   private boolean sneakToggled;

   public ToggleSprint() {
      super("Toggle Sprint", "Toggle sprint and sneak instead of holding the keys", ModuleCategory.UTILITY);
      this.listen(TickEvent.Pre.class, event -> this.onTick());
      this.listen(KeyEvent.class, event -> {
         if (event.action() == 1 && mc.gui.screen() == null && KeyState.isBoundTo(mc.options.keyShift, Type.KEYBOARD, event.key())) {
            this.sneakToggled = !this.sneakToggled;
         }
      });
      this.listen(MouseButtonEvent.class, event -> {
         if (event.action() == 1 && mc.gui.screen() == null && KeyState.isBoundTo(mc.options.keyShift, Type.MOUSE, event.button())) {
            this.sneakToggled = !this.sneakToggled;
         }
      });
      this.listen(WorldChangeEvent.class, event -> this.sneakToggled = false);
   }

   private void onTick() {
      if (mc.player != null) {
         if (this.sprint.get()) {
            mc.options.keySprint.setDown(true);
            EffectProbe.hit("Toggle Sprint");
         }

         if (this.sneak.get()) {
            if (this.sneakToggled && mc.gui.screen() == null) {
               mc.options.keyShift.setDown(true);
            } else if (!this.sneakToggled) {
               KeyState.restore(mc.options.keyShift);
            }
         }
      }
   }

   @Override
   protected void onDisable() {
      this.sneakToggled = false;
      KeyState.restore(mc.options.keySprint);
      KeyState.restore(mc.options.keyShift);
   }

   public boolean isSneakToggled() {
      return this.sneakToggled;
   }
}
