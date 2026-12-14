package com.nightshade.gui.menu;

import com.nightshade.NightshadeClient;
import com.nightshade.gui.widget.NsButton;
import com.nightshade.hud.HudPresets;
import com.nightshade.manager.ConfigManager;
import com.nightshade.mods.PerformancePack;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleSetting;
import com.nightshade.module.interfaces.MainMenuModule;
import com.nightshade.module.interfaces.Notifications;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.ModeSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.Fx;
import com.nightshade.render.MenuBackground;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

public final class SetupWizardScreen extends NsMenuScreen {
   public static final String FLAG = "setupDone";
   private static final int STEPS = 4;
   private static final SetupWizardScreen.Choice[] PLAYSTYLES = new SetupWizardScreen.Choice[]{
      new SetupWizardScreen.Choice("PvP", "Keystrokes, CPS, target HUD, cooldowns and a clean crosshair"),
      new SetupWizardScreen.Choice("Survival", "Minimap, coordinates, biome, waypoints and light levels"),
      new SetupWizardScreen.Choice("Streamer", "Big readable stats, no coordinates or server address, Discord status"),
      new SetupWizardScreen.Choice("Minimal", "Just FPS, potions and armour - out of the way")
   };
   private static final SetupWizardScreen.Choice[] PERFORMANCE = new SetupWizardScreen.Choice[]{
      new SetupWizardScreen.Choice("Quality", "Everything looks like vanilla; only things you cannot see are skipped"),
      new SetupWizardScreen.Choice("Balanced", "Fewer particles and distant extras - recommended"),
      new SetupWizardScreen.Choice("Max FPS", "Fewest particles, no clouds or rain, slower water animation")
   };
   private static final String[] BACKGROUNDS = new String[]{"Aurora Peaks", "Night Forest", "Deep Space", "Nightshade Sky"};
   private int step;
   private int playstyle = 0;
   private int performance = 1;
   private final int[][] optionRects = new int[8][4];
   private final int[][] swatchRects = new int[16][4];
   private final int[][] backgroundRects = new int[BACKGROUNDS.length][4];
   private final NsButton next = new NsButton("Next", NsButton.Style.PRIMARY, this::next);
   private final NsButton back = new NsButton("Back", NsButton.Style.SECONDARY, () -> this.step = Math.max(0, this.step - 1));
   private final NsButton skip = new NsButton("Skip setup", NsButton.Style.GHOST, this::finishSkipped);

   public SetupWizardScreen() {
      super(Component.literal("Nightshade Setup"));
   }

   private static Module module(String name) {
      for (Module m : NightshadeClient.client().modules().getModules()) {
         if (m.getName().equals(name)) {
            return m;
         }
      }

      return null;
   }

   private static ModuleSetting<?> setting(String moduleName, String settingName) {
      Module m = module(moduleName);
      if (m != null) {
         for (ModuleSetting<?> s : m.getSettings()) {
            if (s.getName().equals(settingName)) {
               return s;
            }
         }
      }

      return null;
   }

   private static void enable(String name, boolean on) {
      Module m = module(name);
      if (m != null && m.isToggleable() && m.isEnabled() != on) {
         NightshadeClient.client().modules().setEnabled(m, on);
      }
   }

   private static String[] themes() {
      return MenuBackground.Palette.labels();
   }

   private static void setTheme(String label) {
      if (setting("ClickGUI", "Theme") instanceof ModeSetting mode) {
         mode.set(label);
      }
   }

   private static String currentTheme() {
      return setting("ClickGUI", "Theme") instanceof ModeSetting mode ? mode.get() : "";
   }

   private static void setBackground(String label) {
      if (setting("Main Menu", "Background") instanceof ModeSetting mode) {
         mode.set(label);
      }
   }

   private static String currentBackground() {
      return setting("Main Menu", "Background") instanceof ModeSetting mode ? mode.get() : "";
   }

   public static void applyPlaystyle(int index) {
      String name = PLAYSTYLES[index].title();
      HudPresets.apply(name);
      switch (name) {
         case "PvP":
            for (String m : new String[]{"Custom Crosshair", "Hit Color", "Toggle Sprint", "Totem Pop Counter", "Shield Status"}) {
               enable(m, true);
            }
            break;
         case "Survival":
            for (String m : new String[]{"Minimap", "Waypoints", "Durability Warning"}) {
               enable(m, true);
            }
            break;
         case "Streamer":
            enable("Discord Rich Presence", true);
      }
   }

   public static void applyPerformance(int level) {
      enable("Entity Culling", true);
      enable("Block Entity Culling", true);
      enable("Shadow Culling", true);
      enable("Particle Optimizer", level >= 1);
      enable("Entity Render Limiter", level >= 1);
      enable("Weather & Clouds", level >= 2);
      enable("Animation Optimizer", level >= 2);
      if (setting("Particle Optimizer", "Keep") instanceof NumberSetting keep) {
         keep.set(level >= 2 ? 25.0 : 60.0);
      }

      if (setting("Particle Optimizer", "Mode") instanceof ModeSetting mode) {
         mode.set("Reduce");
      }

      if (setting("Menu Optimizer", "Skip Blur") instanceof BooleanSetting blur) {
         blur.set(level >= 2);
      }
   }

   private void next() {
      if (this.step < 3) {
         this.step++;
      } else {
         this.finish();
      }
   }

   public void finish() {
      applyPlaystyle(this.playstyle);
      applyPerformance(this.performance);
      this.done();
      NightshadeClient.client().notifications().success("Nightshade", "All set - press Right Shift any time to change things");
      if (this.performance >= 1 && PerformancePack.loadedCount() < PerformancePack.PARTS.size()) {
         this.minecraft.gui.setScreen(new PerformancePackScreen(this.minecraft.gui.screen()));
      }
   }

   private void finishSkipped() {
      this.done();
   }

   private void done() {
      ConfigManager config = NightshadeClient.client().config();
      config.setFlag("setupDone");
      config.setFlag("tourDue");
      config.saveDirty();
      this.minecraft.gui.setScreen(MainMenuModule.createMenu());
   }

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      int w = Math.min(this.width - 24, 600);
      int h = Math.min(this.height - 24, 330);
      int x1 = (this.width - w) / 2;
      int y1 = (this.height - h) / 2;
      int x2 = x1 + w;
      int y2 = y1 + h;
      Fx.shadow(ctx, x1, y1 + 4, x2, y2 + 4, 14, -1610612736);
      RenderUtil.roundedRect(ctx, x1, y1, x2, y2, 10, ColorUtil.withAlpha(Theme.BACKGROUND, 220));
      RenderUtil.roundedOutline(ctx, x1, y1, x2, y2, 10, ColorUtil.withAlpha(Theme.accent(), 144));
      String[] titles = new String[]{"How do you play?", "Pick your look", "Performance", "You're all set"};
      String[] subs = new String[]{
         "We'll turn on the right modules and lay out your HUD. You can change anything later.",
         "Your client colour recolours the menus, HUD and notifications. Click to preview.",
         "Choose how much to trade looks for frames. Entity culling is always on - it only skips what you can't see.",
         "Here's what we set up. Press Right Shift in game for every module and setting."
      };
      Fonts.draw(ctx, "WELCOME TO NIGHTSHADE", x1 + 18, y1 + 14, Theme.accentLight(), false);
      if (this.step == 0) {
         Fonts.draw(ctx, "One mod. Everything you need.", x1 + 18 + Fonts.width("WELCOME TO NIGHTSHADE") + 8, y1 + 14, Theme.TEXT_MUTED, false);
      }

      ctx.pose().pushMatrix();
      ctx.pose().translate(x1 + 18, y1 + 26);
      ctx.pose().scale(1.6F, 1.6F);
      Fonts.draw(ctx, titles[this.step], 0, 0, -1, false);
      ctx.pose().popMatrix();
      int sy = y1 + 46;

      for (FormattedCharSequence line : this.font.split(Fonts.text(subs[this.step]), w - 36)) {
         ctx.text(this.font, line, x1 + 18, sy, Theme.TEXT_MUTED, false);
         sy += Fonts.height() + 2;
      }

      for (int i = 0; i < 4; i++) {
         int dx = x2 - 18 - (4 - i) * 14;
         RenderUtil.roundedRect(ctx, dx, y1 + 16, dx + (i == this.step ? 18 : 8), y1 + 22, 3, i <= this.step ? Theme.accent() : 1090519039);
      }

      int top = y1 + 78;
      int bottom = y2 - 40;
      switch (this.step) {
         case 0:
            this.renderOptions(ctx, PLAYSTYLES, this.playstyle, x1 + 18, top, x2 - 18, bottom, mouseX, mouseY);
            break;
         case 1:
            this.renderLook(ctx, x1 + 18, top, x2 - 18, mouseX, mouseY);
            break;
         case 2:
            this.renderOptions(ctx, PERFORMANCE, this.performance, x1 + 18, top, x2 - 18, bottom, mouseX, mouseY);
            break;
         default:
            this.renderSummary(ctx, x1 + 18, top, x2 - 18);
      }

      int fy = y2 - 30;
      this.skip.render(ctx, x1 + 18, fy, 84, 18, mouseX, mouseY);
      this.next.label(this.step == 3 ? "Let's go" : "Next");
      this.next.render(ctx, x2 - 18 - 90, fy, 90, 18, mouseX, mouseY);
      if (this.step > 0) {
         this.back.render(ctx, x2 - 18 - 90 - 6 - 70, fy, 70, 18, mouseX, mouseY);
      }

      Notifications.renderIfEnabled(ctx);
   }

   private void renderOptions(
      GuiGraphicsExtractor ctx, SetupWizardScreen.Choice[] choices, int selected, int x1, int top, int x2, int bottom, int mouseX, int mouseY
   ) {
      int n = choices.length;
      int gap = 10;
      int cw = (x2 - x1 - gap * (n - 1)) / n;
      int ch = Math.min(bottom - top, 130);
      boolean compact = ch < 140;
      int titleY = compact ? 9 : 22;
      int lineY = compact ? 25 : 42;
      int descY = compact ? 32 : 56;

      for (int i = 0; i < n; i++) {
         int x = x1 + i * (cw + gap);
         this.optionRects[i] = new int[]{x, top, x + cw, top + ch};
         boolean sel = i == selected;
         boolean hov = RenderUtil.isHovered(mouseX, mouseY, x, top, x + cw, top + ch);
         if (sel) {
            Fx.glowRect(ctx, x - 10, top - 8, x + cw + 10, top + ch + 8, ColorUtil.withAlpha(Theme.accent(), 64));
         }

         RenderUtil.roundedRect(ctx, x, top, x + cw, top + ch, 8, sel ? ColorUtil.withAlpha(Theme.accent(), 69) : (hov ? 822083583 : 570425344));
         RenderUtil.roundedOutline(ctx, x, top, x + cw, top + ch, 8, sel ? Theme.accentLight() : (hov ? ColorUtil.withAlpha(Theme.accent(), 144) : 486539263));
         int badge = choices == PERFORMANCE && i == 1 ? 20 : 0;
         int room = ch - descY - 4 - badge;
         float ds = 1.0F;
         List<FormattedCharSequence> lines = this.font.split(Fonts.text(choices[i].description()), cw - 16);
         if (lines.size() * (Fonts.height() + 2) > room) {
            ds = 0.8F;
            lines = this.font.split(Fonts.text(choices[i].description()), (int)((cw - 12) / ds));
         }

         int maxLines = Math.max(1, (int)(room / ((Fonts.height() + 2) * ds)));
         // centre title, rule and description in the card instead of leaving the bottom half empty
         int block = descY - titleY + Math.round(Math.min(lines.size(), maxLines) * (Fonts.height() + 2) * ds);
         int shift = Math.max(0, (ch - badge - block) / 2 - titleY);
         int cTop = top + shift;
         ctx.pose().pushMatrix();
         ctx.pose().translate(x + cw / 2.0F, cTop + titleY);
         ctx.pose().scale(1.5F, 1.5F);
         Fonts.drawCentered(ctx, choices[i].title(), 0, 0, sel ? -1 : -1906960, false);
         ctx.pose().popMatrix();
         RenderUtil.roundedRect(
            ctx, x + cw / 2 - 12, cTop + lineY, x + cw / 2 + 12, cTop + lineY + 2, 1, sel ? Theme.accentLight() : ColorUtil.withAlpha(Theme.accent(), 112)
         );
         ctx.pose().pushMatrix();
         ctx.pose().translate(x + cw / 2.0F, cTop + descY);
         ctx.pose().scale(ds, ds);
         int ly = 0;

         for (int li = 0; li < lines.size() && li < maxLines; li++) {
            FormattedCharSequence line = lines.get(li);
            ctx.text(this.font, line, -this.font.width(line) / 2, ly, Theme.TEXT_MUTED, false);
            ly += Fonts.height() + 2;
         }

         ctx.pose().popMatrix();
         if (choices == PERFORMANCE && i == 1) {
            RenderUtil.roundedRect(ctx, x + cw / 2 - 34, top + ch - 18, x + cw / 2 + 34, top + ch - 6, 4, ColorUtil.withAlpha(-10754917, 64));
            Fonts.drawCentered(ctx, "Recommended", x + cw / 2, top + ch - 16, -10754917, false);
         }
      }
   }

   private void renderLook(GuiGraphicsExtractor ctx, int x1, int top, int x2, int mouseX, int mouseY) {
      Fonts.draw(ctx, "Client colour", x1, top, -1906960, false);
      String[] themes = themes();
      String current = currentTheme();
      int size = 26;
      int gap = 8;
      int y = top + 14;

      for (int i = 0; i < themes.length && i < this.swatchRects.length; i++) {
         int x = x1 + i * (size + gap);
         if (x + size > x2) {
            break;
         }

         int color = MenuBackground.accentOf(MenuBackground.Palette.byLabel(themes[i]));
         this.swatchRects[i] = new int[]{x, y, x + size, y + size};
         boolean sel = themes[i].equals(current);
         if (sel) {
            RenderUtil.roundedRect(ctx, x - 3, y - 3, x + size + 3, y + size + 3, 8, -1);
         }

         RenderUtil.roundedRect(ctx, x, y, x + size, y + size, 7, color);
         if (RenderUtil.isHovered(mouseX, mouseY, x, y, x + size, y + size)) {
            Fonts.drawCentered(ctx, themes[i], x + size / 2, y + size + 5, Theme.TEXT_MUTED, false);
         }
      }

      Fonts.draw(ctx, "Theme: " + current, x1, y + size + 20, Theme.accentLight(), false);
      int by = y + size + 42;
      Fonts.draw(ctx, "Menu background", x1, by, -1906960, false);
      by += 14;
      String bg = currentBackground();
      int bw = (x2 - x1 - 24) / 4;

      for (int i = 0; i < BACKGROUNDS.length; i++) {
         int xx = x1 + i * (bw + 8);
         this.backgroundRects[i] = new int[]{xx, by, xx + bw, by + 26};
         boolean selx = BACKGROUNDS[i].equals(bg);
         boolean hov = RenderUtil.isHovered(mouseX, mouseY, xx, by, xx + bw, by + 26);
         RenderUtil.roundedRect(ctx, xx, by, xx + bw, by + 26, 6, selx ? ColorUtil.withAlpha(Theme.accent(), 85) : (hov ? 822083583 : 570425344));
         RenderUtil.roundedOutline(ctx, xx, by, xx + bw, by + 26, 6, selx ? Theme.accentLight() : 486539263);
         Fonts.drawCentered(ctx, BACKGROUNDS[i], xx + bw / 2, by + 9, selx ? -1 : Theme.TEXT_MUTED, false);
      }
   }

   private void renderSummary(GuiGraphicsExtractor ctx, int x1, int top, int x2) {
      String[][] rows = new String[][]{
         {"Playstyle", PLAYSTYLES[this.playstyle].title() + " - " + PLAYSTYLES[this.playstyle].description()},
         {"Look", currentTheme() + " theme, " + currentBackground() + " background"},
         {"Performance", PERFORMANCE[this.performance].title()},
         {"Right Shift", "Every module and setting"},
         {"M", "Full-screen world map"},
         {"Edit HUD", "Move and resize anything, or pick another layout"}
      };
      int y = top;

      for (String[] row : rows) {
         RenderUtil.roundedRect(ctx, x1, y, x2, y + 20, 5, 570425344);
         Fonts.draw(ctx, row[0], x1 + 8, y + 6, Theme.accentLight(), false);
         Fonts.draw(ctx, Fonts.trim(row[1], x2 - x1 - 110), x1 + 100, y + 6, -1906960, false);
         y += 24;
      }
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      if (!this.next.click(mouseX, mouseY, button) && !this.skip.click(mouseX, mouseY, button) && (this.step <= 0 || !this.back.click(mouseX, mouseY, button))) {
         if (button != 0) {
            return false;
         } else {
            if (this.step != 0 && this.step != 2) {
               if (this.step == 1) {
                  String[] themes = themes();

                  for (int i = 0; i < themes.length && i < this.swatchRects.length; i++) {
                     int[] r = this.swatchRects[i];
                     if (r[2] > r[0] && RenderUtil.isHovered(mouseX, mouseY, r[0], r[1], r[2], r[3])) {
                        setTheme(themes[i]);
                        return true;
                     }
                  }

                  for (int ix = 0; ix < BACKGROUNDS.length; ix++) {
                     int[] r = this.backgroundRects[ix];
                     if (RenderUtil.isHovered(mouseX, mouseY, r[0], r[1], r[2], r[3])) {
                        setBackground(BACKGROUNDS[ix]);
                        return true;
                     }
                  }
               }
            } else {
               int n = this.step == 0 ? PLAYSTYLES.length : PERFORMANCE.length;

               for (int ixx = 0; ixx < n; ixx++) {
                  int[] r = this.optionRects[ixx];
                  if (RenderUtil.isHovered(mouseX, mouseY, r[0], r[1], r[2], r[3])) {
                     if (this.step == 0) {
                        this.playstyle = ixx;
                     } else {
                        this.performance = ixx;
                     }

                     return true;
                  }
               }
            }

            return false;
         }
      } else {
         return true;
      }
   }

   public boolean shouldCloseOnEsc() {
      return false;
   }

   public void chooseForTest(int playstyle, int performance, int step) {
      this.playstyle = playstyle;
      this.performance = performance;
      this.step = step;
   }

   private record Choice(String title, String description) {
   }
}
