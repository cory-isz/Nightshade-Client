package com.nightshade.module.interfaces;

import com.nightshade.gui.ClickGuiScreen;
import com.nightshade.input.Keybind;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.ColorSetting;
import com.nightshade.module.setting.ModeSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.MenuBackground;
import com.nightshade.render.Theme;
import java.util.Arrays;

public final class ClickGuiModule extends Module {
   private final ModeSetting theme = this.add(
         new ModeSetting(
            "Theme",
            "Client colour: recolours everything - menus, background, GUI, HUD, notifications (Custom uses Accent Color)",
            "Nightshade",
            themeChoices()
         )
      )
      .onChange(this::applyTheme);
   private final ColorSetting accent = this.add(new ColorSetting("Accent Color", "Accent colour used by the Custom theme", -8622849))
      .onChange(this::applyTheme);
   private final NumberSetting guiScale = this.add(
      new NumberSetting("GUI Scale", "Size of the client GUI, independent of Minecraft's GUI scale", 1.0, 0.6, 1.5, 0.05, "x")
   );
   private final ModeSetting font = this.add(
         new ModeSetting(
            "Font",
            "Typeface for the client GUI and HUD: Minecraft (pixel), Inter or Poppins (clean modern sans, like OneConfig/OneClient), Rounded (Rubik)",
            "Poppins",
            Fonts.CHOICES
         )
      )
      .onChange(this::applyTheme);
   private final BooleanSetting universalFont = this.add(
         new BooleanSetting("Universal Font", "Use the client font for all of Minecraft: chat, menus, tooltips, signs and name tags", true)
      )
      .onChange(this::applyTheme);
   private final ModeSetting hudStyle = this.add(
         new ModeSetting(
            "HUD Style",
            "Look of every HUD panel: Accent (glass with a client-colour edge), Glass (soft frosted panel), Minimal (text only), Classic (the old flat box)",
            "Accent",
            "Accent",
            "Glass",
            "Minimal",
            "Classic"
         )
      )
      .onChange(this::applyTheme);
   private final NumberSetting animationSpeed = this.add(
         new NumberSetting("Animation Speed", "Speed multiplier for interface animations", 1.0, 0.25, 3.0, 0.25, "x")
      )
      .onChange(this::applyTheme);
   private final NumberSetting backgroundDim = this.add(
      new NumberSetting("Background Dim", "How much the game is darkened behind the GUI", 55.0, 0.0, 90.0, 5.0, "%")
   );
   private final BooleanSetting showDescriptions = this.add(new BooleanSetting("Show Descriptions", "Show module descriptions on cards", true));
   private final BooleanSetting settingHelp = this.add(new BooleanSetting("Setting Explanations", "Show a short line under every setting that says what it does", true))
      .onChange(this::applyTheme);
   private final ModeSetting textSize = this.add(
      new ModeSetting("Text Size", "Makes the Modules menu and its text bigger and easier to read", "Normal", "Normal", "Large", "Larger")
   );
   private final BooleanSetting reduceMotion = this.add(
         new BooleanSetting("Reduce Motion", "Menus appear without sliding, fading or moving with the mouse", false)
      )
      .onChange(this::applyTheme);
   private final BooleanSetting colorBlind = this.add(
         new BooleanSetting("Colour-blind Colours", "Show good and bad (like ping and FPS) in blue and orange instead of green and red", false)
      )
      .onChange(this::applyTheme);
   private final BooleanSetting replaceBinds = this.add(
      new BooleanSetting("Replace Conflicting Binds", "Assigning a used key removes it from the other module", false)
   );

   public ClickGuiModule() {
      super("ClickGUI", "Opens the client interface", ModuleCategory.INTERFACE);
      this.defaultKeybind(Keybind.key(344));
      this.accent.visibleWhen(() -> this.theme.is("Custom"));
      this.applyTheme();
   }

   private static String[] themeChoices() {
      String[] palettes = MenuBackground.Palette.labels();
      String[] out = Arrays.copyOf(palettes, palettes.length + 1);
      out[palettes.length] = "Custom";
      return out;
   }

   public void setHudStyle(String style) {
      this.hudStyle.set(style);
      this.applyTheme();
   }

   private void applyTheme() {
      Theme.setHudStyle(this.hudStyle == null ? "Accent" : this.hudStyle.get());
      Theme.setUniversalFont(this.universalFont == null || this.universalFont.get());
      if (this.theme.is("Custom")) {
         Theme.applyPalette(nearestPalette(this.accent.argb()), this.accent.argb());
      } else {
         MenuBackground.Palette p = MenuBackground.Palette.byLabel(this.theme.get());
         Theme.applyPalette(p, MenuBackground.accentOf(p));
      }

      Theme.setFont(this.font.get());
      Theme.setAnimationSpeed(this.animationSpeed.floatValue());
      if (this.reduceMotion != null) {
         Theme.setReduceMotion(this.reduceMotion.get());
         Theme.setColorBlind(this.colorBlind.get());
         com.nightshade.gui.settings.SettingComponent.explain = this.settingHelp.get();
      }
   }

   private static MenuBackground.Palette nearestPalette(int argb) {
      float[] want = ColorUtil.rgbToHsb(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, null);
      MenuBackground.Palette best = MenuBackground.Palette.NIGHTSHADE;
      float bestD = Float.MAX_VALUE;

      for (MenuBackground.Palette p : MenuBackground.Palette.values()) {
         int c = MenuBackground.accentOf(p);
         float[] hsb = ColorUtil.rgbToHsb(c >> 16 & 0xFF, c >> 8 & 0xFF, c & 0xFF, null);
         float dh = Math.abs(hsb[0] - want[0]);
         dh = Math.min(dh, 1.0F - dh) + Math.abs(hsb[1] - want[1]) * 0.3F;
         if (dh < bestD) {
            bestD = dh;
            best = p;
         }
      }

      return best;
   }

   public void setClientColor(String name) {
      this.theme.set(name);
   }

   @Override
   public boolean isToggleable() {
      return false;
   }

   @Override
   public void onAction() {
      if (mc.gui.screen() == null) {
         mc.gui.setScreen(new ClickGuiScreen());
      }
   }

   public float guiScale() {
      float text = this.textSize.is("Larger") ? 1.3F : (this.textSize.is("Large") ? 1.15F : 1.0F);
      return this.guiScale.floatValue() * text;
   }

   public int backgroundDimAlpha() {
      return (int)Math.round(this.backgroundDim.get() / 100.0 * 255.0);
   }

   public boolean showDescriptions() {
      return this.showDescriptions.get();
   }

   public boolean replaceConflictingBinds() {
      return this.replaceBinds.get();
   }
}
