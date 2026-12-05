package com.nightshade.module.visual;

import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.util.EffectProbe;

public final class ScoreboardTweaks extends Module {
   private static volatile ScoreboardTweaks active;
   private final BooleanSetting hide = this.add(new BooleanSetting("Hide Scoreboard", "Do not draw the sidebar at all", false));
   private final BooleanSetting hideNumbers = this.add(new BooleanSetting("Hide Numbers", "Remove the red score numbers", true));
   private final NumberSetting scale = this.add(new NumberSetting("Scale", "Size of the sidebar", 1.0, 0.5, 1.5, 0.05, "x"));
   private final NumberSetting background = this.add(new NumberSetting("Background", "Background opacity", 30.0, 0.0, 100.0, 5.0, "%"));
   private final BooleanSetting lowerRight = this.add(new BooleanSetting("Move Lower", "Place the sidebar lower on the screen, away from the HUD", false));

   public ScoreboardTweaks() {
      super("Scoreboard", "Hide score numbers, scale or hide the sidebar scoreboard", ModuleCategory.VISUAL);
   }

   @Override
   protected void onEnable() {
      active = this;
   }

   @Override
   protected void onDisable() {
      active = null;
   }

   public static boolean hideSidebar() {
      ScoreboardTweaks m = active;
      if (m != null && m.hide.get()) {
         EffectProbe.hit("Scoreboard");
         return true;
      } else {
         return false;
      }
   }

   public static boolean hideNumbers() {
      ScoreboardTweaks m = active;
      if (m != null && m.hideNumbers.get()) {
         EffectProbe.hit("Scoreboard");
         return true;
      } else {
         return false;
      }
   }

   public static float scale() {
      ScoreboardTweaks m = active;
      return m == null ? 1.0F : m.scale.floatValue();
   }

   public static float lower() {
      ScoreboardTweaks m = active;
      return m != null && m.lowerRight.get() ? 0.18F : 0.0F;
   }

   public static int background(int vanilla) {
      ScoreboardTweaks m = active;
      if (m == null) {
         return vanilla;
      } else {
         EffectProbe.hit("Scoreboard");
         int alpha = Math.round(m.background.floatValue() / 100.0F * 255.0F);
         return alpha << 24 | vanilla & 16777215;
      }
   }

   public static boolean active() {
      return active != null;
   }
}
