package com.nightshade.render;

import java.util.concurrent.ConcurrentHashMap;

public final class Theme {
   private static final int BASE_BACKGROUND = -435288038;
   private static final int BASE_SIDEBAR = -267121884;
   private static final int BASE_PANEL = -937816018;
   private static final int BASE_PANEL_HOVER = -668788928;
   private static final int BASE_SELECTED = -13229472;
   private static final int BASE_SELECTED_HOVER = -12966296;
   private static final int BASE_TEXT_MUTED = -5990460;
   private static final int BASE_TEXT_DIM = -9545058;
   private static final int BASE_SWITCH_OFF = -14016955;
   private static final int BASE_SCREEN_DIM = -2012937712;
   public static int BACKGROUND = -435288038;
   public static int SIDEBAR = -267121884;
   public static int PANEL = -937816018;
   public static int PANEL_HOVER = -668788928;
   public static int SELECTED = -13229472;
   public static int SELECTED_HOVER = -12966296;
   public static final int BORDER = 654311423;
   public static final int BORDER_STRONG = 1090519039;
   public static final int TEXT = -1906960;
   public static int TEXT_MUTED = -5990460;
   public static int TEXT_DIM = -9545058;
   public static int SUCCESS = -10754917;
   public static final int WARNING = -14249;
   public static int DANGER = -41862;
   public static int SWITCH_OFF = -14016955;
   public static int SCREEN_DIM = -2012937712;
   private static final float BASE_HUE = 0.69F;
   private static volatile float targetHue = 0.69F;
   private static volatile float saturationScale = 1.0F;
   private static volatile boolean identity = true;
   private static final ConcurrentHashMap<Integer, Integer> TINT_CACHE = new ConcurrentHashMap<>();
   private static volatile MenuBackground.Palette palette = MenuBackground.Palette.NIGHTSHADE;
   private static volatile int accent = -8622849;
   private static volatile int accentLight = -4745985;
   private static volatile String font = "Poppins";
   private static volatile float animationSpeed = 1.0F;
   private static volatile String hudStyle = "Accent";
   private static volatile boolean universalFont = true;

   private Theme() {
   }

   public static int accent() {
      return accent;
   }

   public static int accentLight() {
      return accentLight;
   }

   public static void setAccent(int argb) {
      accent = argb | 0xFF000000;
      accentLight = ColorUtil.lerp(accent, -1, 0.35F);
   }

   public static MenuBackground.Palette palette() {
      return palette;
   }

   public static void applyPalette(MenuBackground.Palette newPalette, int accentArgb) {
      palette = newPalette;
      setAccent(accentArgb);
      float[] hsb = ColorUtil.rgbToHsb(ColorUtil.red(accent), ColorUtil.green(accent), ColorUtil.blue(accent), null);
      targetHue = hsb[0];
      saturationScale = Math.min(1.6F, hsb[1] / 0.58F);
      identity = Math.abs(targetHue - 0.69F) < 0.004F && Math.abs(saturationScale - 1.0F) < 0.02F;
      TINT_CACHE.clear();
      BACKGROUND = tint(-435288038);
      SIDEBAR = tint(-267121884);
      PANEL = tint(-937816018);
      PANEL_HOVER = tint(-668788928);
      SELECTED = tint(-13229472);
      SELECTED_HOVER = tint(-12966296);
      TEXT_MUTED = tint(-5990460);
      TEXT_DIM = tint(-9545058);
      SWITCH_OFF = tint(-14016955);
      SCREEN_DIM = tint(-2012937712);
   }

   public static int tint(int argb) {
      if (identity) {
         return argb;
      } else {
         Integer cached = TINT_CACHE.get(argb);
         if (cached != null) {
            return cached;
         } else {
            float[] hsb = ColorUtil.rgbToHsb(ColorUtil.red(argb), ColorUtil.green(argb), ColorUtil.blue(argb), null);
            int out = argb;
            if (hsb[1] > 0.06F && hsb[0] >= 0.58F && hsb[0] <= 0.88F) {
               float hue = targetHue + (hsb[0] - 0.69F);
               hue -= (float)Math.floor(hue);
               float sat = Math.min(1.0F, hsb[1] * saturationScale);
               out = argb & 0xFF000000 | ColorUtil.hsbToRgb(hue, sat, hsb[2]) & 16777215;
            }

            if (TINT_CACHE.size() < 4096) {
               TINT_CACHE.put(argb, out);
            }

            return out;
         }
      }
   }

   public static boolean universalFont() {
      return universalFont;
   }

   public static void setUniversalFont(boolean value) {
      universalFont = value;
   }

   public static String hudStyle() {
      return hudStyle;
   }

   public static void setHudStyle(String value) {
      hudStyle = value == null ? "Accent" : value;
   }

   public static String font() {
      return font;
   }

   public static void setFont(String value) {
      if (!font.equals(value)) {
         font = value;
         Fonts.clearCache();
      }
   }

   private static boolean reduceMotion;
   private static boolean colorBlind;

   /** Accessibility (2.0): no sliding, fading or parallax; menus just appear. */
   public static boolean reduceMotion() {
      return reduceMotion;
   }

   public static void setReduceMotion(boolean value) {
      reduceMotion = value;
   }

   public static boolean colorBlind() {
      return colorBlind;
   }

   /** Accessibility (2.0): good/bad shown as blue/orange instead of green/red, which most colour-blind players can tell apart. */
   public static void setColorBlind(boolean value) {
      colorBlind = value;
      SUCCESS = value ? -11622145 : -10754917; // #4EA8FF : #5DE59B
      DANGER = value ? -24806 : -41862;        // #FF9F1A : #FF5C7A
   }

   public static float animationSpeed() {
      return animationSpeed;
   }

   public static void setAnimationSpeed(float speed) {
      animationSpeed = Math.max(0.1F, speed);
   }
}
