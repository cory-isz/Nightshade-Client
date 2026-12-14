package com.nightshade.gui.settings;

import com.nightshade.module.ModuleSetting;
import com.nightshade.module.setting.ActionSetting;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.ColorSetting;
import com.nightshade.module.setting.ModeSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.module.setting.TextSetting;

public final class SettingComponents {
   private SettingComponents() {
   }

   public static SettingComponent<?> create(ModuleSetting<?> setting) {
      if (setting instanceof BooleanSetting s) {
         return new BooleanComponent(s);
      } else if (setting instanceof NumberSetting s) {
         return new NumberComponent(s);
      } else if (setting instanceof ModeSetting s) {
         return new ModeComponent(s);
      } else if (setting instanceof ColorSetting s) {
         return new ColorComponent(s);
      } else if (setting instanceof TextSetting s) {
         return new TextComponent(s);
      } else if (setting instanceof ActionSetting s) {
         return new ActionComponent(s);
      } else {
         throw new IllegalArgumentException("No GUI component for setting type " + setting.getClass().getName());
      }
   }
}
