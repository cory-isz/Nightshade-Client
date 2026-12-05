package com.nightshade.hud;

import com.nightshade.NightshadeClient;
import com.nightshade.module.HudModule;
import com.nightshade.module.interfaces.ClickGuiModule;
import com.nightshade.render.PanelCache;
import com.nightshade.render.Theme;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import org.jetbrains.annotations.Nullable;

public final class HudTheme {
   public static final List<String> STYLES = List.of("Accent", "Glass", "Minimal", "Classic");
   static final String PREFIX = "NSHUD1";
   public static final Map<String, HudTheme.Look> PRESETS = new LinkedHashMap<>();

   private HudTheme() {
   }

   public static HudTheme.Look current() {
      List<HudModule> mods = NightshadeClient.client().modules().getHudModules();
      if (mods.isEmpty()) {
         return PRESETS.get("Nightshade");
      } else {
         HudModule m = mods.get(0);
         return new HudTheme.Look(
            Theme.hudStyle(), m.backgroundColorSetting().get(), m.textColorSetting().get(), m.textShadowSetting().get(), m.backgroundSetting().get()
         );
      }
   }

   public static void apply(HudTheme.Look look) {
      ClickGuiModule gui = NightshadeClient.client().modules().get(ClickGuiModule.class);
      if (gui != null) {
         gui.setHudStyle(look.style());
      } else {
         Theme.setHudStyle(look.style());
      }

      for (HudModule m : NightshadeClient.client().modules().getHudModules()) {
         m.backgroundSetting().set(look.panels());
         m.backgroundColorSetting().set(look.background());
         m.textColorSetting().set(look.text());
         m.textShadowSetting().set(look.shadow());
      }

      PanelCache.clear();
      NightshadeClient.client().config().saveDirty();
   }

   public static String toCode(HudTheme.Look look) {
      int flags = (look.shadow() ? 1 : 0) | (look.panels() ? 2 : 0);
      return "NSHUD1-"
         + STYLES.indexOf(look.style())
         + "-"
         + String.format(Locale.ROOT, "%08X", look.background())
         + "-"
         + String.format(Locale.ROOT, "%08X", look.text())
         + "-"
         + flags;
   }

   @Nullable
   public static HudTheme.Look parse(String text) {
      if (text == null) {
         return null;
      } else {
         String[] p = text.trim().split("-");
         if (p.length == 5
            && p[0].equalsIgnoreCase("NSHUD1")
            && p[1].matches("[0-3]")
            && p[2].matches("[0-9a-fA-F]{8}")
            && p[3].matches("[0-9a-fA-F]{8}")
            && p[4].matches("[0-3]")) {
            int flags = Integer.parseInt(p[4]);
            return new HudTheme.Look(
               STYLES.get(Integer.parseInt(p[1])), (int)Long.parseLong(p[2], 16), (int)Long.parseLong(p[3], 16), (flags & 1) != 0, (flags & 2) != 0
            );
         } else {
            return null;
         }
      }
   }

   @Nullable
   public static String presetName(HudTheme.Look look) {
      for (Entry<String, HudTheme.Look> e : PRESETS.entrySet()) {
         if (e.getValue().equals(look)) {
            return e.getKey();
         }
      }

      return null;
   }

   static {
      PRESETS.put("Nightshade", new HudTheme.Look("Accent", -1709962460, -1906960, true, true));
      PRESETS.put("Glass", new HudTheme.Look("Glass", 2048662566, -1, true, true));
      PRESETS.put("Minimal", new HudTheme.Look("Minimal", 0, -1, true, false));
      PRESETS.put("Classic", new HudTheme.Look("Classic", -1879048192, -1, true, true));
      PRESETS.put("Ocean", new HudTheme.Look("Accent", -1609884114, -4330497, true, true));
      PRESETS.put("Sakura", new HudTheme.Look("Glass", -1708519392, -10520, true, true));
      PRESETS.put("Lime", new HudTheme.Look("Accent", -1710285042, -2818128, true, true));
      PRESETS.put("Mono", new HudTheme.Look("Classic", -1072689136, -2236963, false, true));
   }

   public record Look(String style, int background, int text, boolean shadow, boolean panels) {
      public Look(String style, int background, int text, boolean shadow, boolean panels) {
         if (!HudTheme.STYLES.contains(style)) {
            style = "Accent";
         }

         this.style = style;
         this.background = background;
         this.text = text;
         this.shadow = shadow;
         this.panels = panels;
      }

      public HudTheme.Look withStyle(String s) {
         return new HudTheme.Look(s, this.background, this.text, this.shadow, this.panels);
      }

      public HudTheme.Look withBackground(int c) {
         return new HudTheme.Look(this.style, c, this.text, this.shadow, this.panels);
      }

      public HudTheme.Look withText(int c) {
         return new HudTheme.Look(this.style, this.background, c, this.shadow, this.panels);
      }

      public HudTheme.Look withShadow(boolean b) {
         return new HudTheme.Look(this.style, this.background, this.text, b, this.panels);
      }

      public HudTheme.Look withPanels(boolean b) {
         return new HudTheme.Look(this.style, this.background, this.text, this.shadow, b);
      }
   }
}
