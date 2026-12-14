package com.nightshade.hud;

import com.nightshade.NightshadeClient;
import com.nightshade.gui.GuiDraw;
import com.nightshade.gui.menu.NsMenuScreen;
import com.nightshade.gui.widget.NsButton;
import com.nightshade.module.HudModule;
import com.nightshade.module.interfaces.Notifications;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import java.util.ArrayList;
import java.util.List;
import java.util.Map.Entry;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

public final class HudThemeScreen extends NsMenuScreen {
   static final int[] PANEL_COLORS = new int[]{1313572, 1842214, 0, 728622, 2756640, 990990, 2824709, 3803922};
   static final int[] TEXT_COLORS = new int[]{14870256, 16777215, 12446719, 16766696, 13959088, 16769162, 13220095, 14540253};
   @Nullable
   private final Screen parent;
   private HudTheme.Look look;
   private String message = "";
   private int messageColor = Theme.TEXT_DIM;
   private final List<HudThemeScreen.Hit> hits = new ArrayList<>();
   private final NsButton copy = new NsButton("Copy code", NsButton.Style.SECONDARY, this::copyCode);
   private final NsButton paste = new NsButton("Paste code", NsButton.Style.SECONDARY, this::pasteCode);
   private final NsButton apply = new NsButton("Apply to HUD", NsButton.Style.PRIMARY, this::applyLook);
   private final NsButton back = new NsButton("Back", NsButton.Style.GHOST, this::onClose);

   public HudThemeScreen(@Nullable Screen parent) {
      super(Component.literal("HUD Theme"));
      this.parent = parent;
      this.look = HudTheme.current();
   }

   private void say(String text, int color) {
      this.message = text;
      this.messageColor = color;
   }

   private void copyCode() {
      this.minecraft.keyboardHandler.setClipboard(HudTheme.toCode(this.look));
      this.say("Code copied: " + HudTheme.toCode(this.look), -10754917);
   }

   private void pasteCode() {
      HudTheme.Look parsed = HudTheme.parse(this.minecraft.keyboardHandler.getClipboard());
      if (parsed == null) {
         this.say("No HUD theme code on your clipboard (they start with NSHUD1-)", -14249);
      } else {
         this.look = parsed;
         this.say("Code loaded - press Apply to HUD to use it", Theme.accentLight());
      }
   }

   private void applyLook() {
      HudTheme.apply(this.look);
      String name = HudTheme.presetName(this.look);
      NightshadeClient.client().notifications().success("HUD Theme", (name != null ? name : "Your theme") + " applied to every HUD component");
      this.say("Applied", -10754917);
   }

   public void onClose() {
      this.minecraft.gui.setScreen(this.parent);
   }

   private int x1() {
      return (this.width - Math.min(this.width - 32, 560)) / 2;
   }

   private int x2() {
      return this.x1() + Math.min(this.width - 32, 560);
   }

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      this.hits.clear();
      int x1 = this.x1();
      int x2 = this.x2();
      this.renderPage(ctx, x1, x2);
      Fonts.draw(ctx, "HUD Theme", x1, 11, -1, false);
      Fonts.draw(ctx, "One look for every HUD component. Share it with a code.", x1, 22, Theme.TEXT_DIM, false);
      int colW = Math.min(170, (x2 - x1) / 3);
      int y = 42;
      Fonts.draw(ctx, "Presets", x1, y, Theme.accentLight(), false);
      y += 12;
      String currentName = HudTheme.presetName(this.look);

      for (Entry<String, HudTheme.Look> e : HudTheme.PRESETS.entrySet()) {
         if (y + 18 > this.height - 34) {
            break;
         }

         HudTheme.Look p = e.getValue();
         boolean on = e.getKey().equals(currentName);
         boolean h = RenderUtil.isHovered(mouseX, mouseY, x1, y, x1 + colW, y + 18);
         RenderUtil.roundedRect(ctx, x1, y, x1 + colW, y + 18, 4, on ? Theme.SELECTED : (h ? Theme.PANEL_HOVER : Theme.PANEL));
         RenderUtil.roundedOutline(ctx, x1, y, x1 + colW, y + 18, 4, on ? Theme.accent() : 654311423);
         RenderUtil.roundedRect(ctx, x1 + 5, y + 4, x1 + 15, y + 14, 2, 0xFF000000 | p.background());
         RenderUtil.roundedRect(ctx, x1 + 17, y + 4, x1 + 27, y + 14, 2, p.text());
         Fonts.draw(ctx, e.getKey(), x1 + 33, y + 5, -1906960, false);
         Fonts.draw(ctx, p.style(), x1 + colW - 6 - Fonts.width(p.style()), y + 5, Theme.TEXT_DIM, false);
         this.hits.add(new HudThemeScreen.Hit(x1, y, x1 + colW, y + 18, () -> this.look = p));
         y += 21;
      }

      int rx = x1 + colW + 14;
      int ry = 42;
      Fonts.draw(ctx, "Preview", rx, ry, Theme.accentLight(), false);
      ry += 12;
      int pw = x2 - rx;
      RenderUtil.roundedRect(ctx, rx, ry, x2, ry + 54, 6, -12887250);
      ctx.fillGradient(rx + 1, ry + 1, x2 - 1, ry + 27, -8804391, -6372378);
      this.drawSample(ctx, rx + 8, ry + 8, "FPS 144");
      this.drawSample(ctx, rx + 8, ry + 30, "CPS 12 | 9");
      this.drawSample(ctx, rx + Math.min(110, pw / 2), ry + 8, "XYZ 120 64 -340");
      ry += 62;
      Fonts.draw(ctx, "Panel style", rx, ry, Theme.TEXT_MUTED, false);
      int sx = rx + 70;

      for (String s : HudTheme.STYLES) {
         int w = GuiDraw.pillWidth(s);
         boolean on = s.equals(this.look.style());
         boolean h = RenderUtil.isHovered(mouseX, mouseY, sx, ry - 3, sx + w, ry + 11);
         GuiDraw.pill(ctx, sx, ry - 3, s, 14, h, on ? -1 : -1906960, on ? ColorUtil.withAlpha(Theme.accent(), 192) : Theme.SWITCH_OFF);
         this.hits.add(new HudThemeScreen.Hit(sx, ry - 3, sx + w, ry + 11, () -> this.look = this.look.withStyle(s)));
         sx += w + 4;
      }

      ry += 18;
      ry = this.swatchRow(ctx, "Panel colour", PANEL_COLORS, rx, ry, mouseX, mouseY, true);
      Fonts.draw(ctx, "Opacity " + Math.round(ColorUtil.alpha(this.look.background()) / 2.55F) + "%", rx, ry, Theme.TEXT_MUTED, false);
      int ox = rx + 70;

      for (String lbl : new String[]{"-", "+"}) {
         int w = GuiDraw.pillWidth(lbl) + 6;
         boolean h = RenderUtil.isHovered(mouseX, mouseY, ox, ry - 3, ox + w, ry + 11);
         GuiDraw.pill(ctx, ox, ry - 3, " " + lbl + " ", 14, h, -1906960, Theme.SWITCH_OFF);
         int step = lbl.equals("-") ? -32 : 32;
         this.hits.add(new HudThemeScreen.Hit(ox, ry - 3, ox + w, ry + 11, () -> {
            int a = Math.max(0, Math.min(255, ColorUtil.alpha(this.look.background()) + step));
            this.look = this.look.withBackground(a << 24 | this.look.background() & 16777215);
         }));
         ox += w + 4;
      }

      ry += 18;
      ry = this.swatchRow(ctx, "Text colour", TEXT_COLORS, rx, ry, mouseX, mouseY, false);
      int tx = rx;

      for (int i = 0; i < 2; i++) {
         boolean val = i == 0 ? this.look.panels() : this.look.shadow();
         String lbl = (i == 0 ? "Panels: " : "Text shadow: ") + (val ? "On" : "Off");
         int w = GuiDraw.pillWidth(lbl);
         boolean h = RenderUtil.isHovered(mouseX, mouseY, tx, ry - 3, tx + w, ry + 11);
         GuiDraw.pill(ctx, tx, ry - 3, lbl, 14, h, -1906960, val ? ColorUtil.withAlpha(Theme.accent(), 144) : Theme.SWITCH_OFF);
         int idx = i;
         this.hits
            .add(
               new HudThemeScreen.Hit(
                  tx,
                  ry - 3,
                  tx + w,
                  ry + 11,
                  () -> this.look = idx == 0 ? this.look.withPanels(!this.look.panels()) : this.look.withShadow(!this.look.shadow())
               )
            );
         tx += w + 6;
      }

      ry += 18;
      Fonts.draw(ctx, Fonts.trim("Code: " + HudTheme.toCode(this.look), pw), rx, ry, Theme.TEXT_DIM, false);
      int fy = this.height - 26;
      this.back.render(ctx, x1, fy, 60, 18, mouseX, mouseY);
      int bw = 86;
      this.apply.render(ctx, x2 - bw, fy, bw, 18, mouseX, mouseY);
      this.paste.render(ctx, x2 - bw * 2 - 6, fy, bw, 18, mouseX, mouseY);
      this.copy.render(ctx, x2 - bw * 3 - 12, fy, bw, 18, mouseX, mouseY);
      if (!this.message.isEmpty()) {
         Fonts.draw(ctx, Fonts.trim(this.message, x2 - x1 - bw * 3 - 90), x1 + 68, fy + 5, this.messageColor, false);
      }

      Notifications.renderIfEnabled(ctx);
   }

   private int swatchRow(GuiGraphicsExtractor ctx, String label, int[] colors, int x, int y, int mouseX, int mouseY, boolean panel) {
      Fonts.draw(ctx, label, x, y, Theme.TEXT_MUTED, false);
      int sx = x + 70;
      int current = (panel ? this.look.background() : this.look.text()) & 16777215;

      for (int c : colors) {
         boolean on = c == current;
         boolean h = RenderUtil.isHovered(mouseX, mouseY, sx, y - 3, sx + 14, y + 11);
         RenderUtil.roundedRect(ctx, sx, y - 3, sx + 14, y + 11, 3, 0xFF000000 | c);
         RenderUtil.roundedOutline(ctx, sx, y - 3, sx + 14, y + 11, 3, on ? -1 : (h ? 1090519039 : 654311423));
         this.hits
            .add(
               new HudThemeScreen.Hit(
                  sx,
                  y - 3,
                  sx + 14,
                  y + 11,
                  () -> this.look = panel ? this.look.withBackground(this.look.background() & 0xFF000000 | c) : this.look.withText(0xFF000000 | c)
               )
            );
         sx += 18;
      }

      return y + 18;
   }

   private void drawSample(GuiGraphicsExtractor ctx, int x, int y, String text) {
      String saved = Theme.hudStyle();
      Theme.setHudStyle(this.look.style());

      try {
         int w = Fonts.width(text) + 10;
         if (this.look.panels()) {
            HudModule.panel(ctx, x, y, x + w, y + 16, this.look.background());
         }

         Fonts.draw(
            ctx,
            text,
            x + 5,
            y + 5,
            this.look.text(),
            this.look.shadow() && (!this.look.panels() || "Minimal".equals(this.look.style()) || "Classic".equals(this.look.style()))
         );
      } finally {
         Theme.setHudStyle(saved);
      }
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      if (!this.back.click(mouseX, mouseY, button)
         && !this.copy.click(mouseX, mouseY, button)
         && !this.paste.click(mouseX, mouseY, button)
         && !this.apply.click(mouseX, mouseY, button)) {
         if (button != 0) {
            return false;
         } else {
            for (HudThemeScreen.Hit h : List.copyOf(this.hits)) {
               if (mouseX >= h.x1() && mouseX < h.x2() && mouseY >= h.y1() && mouseY < h.y2()) {
                  h.action().run();
                  this.message = "";
                  return true;
               }
            }

            return false;
         }
      } else {
         return true;
      }
   }

   public HudTheme.Look lookForTest() {
      return this.look;
   }

   public void setLookForTest(HudTheme.Look l) {
      this.look = l;
   }

   public void applyForTest() {
      this.applyLook();
   }

   public void copyForTest() {
      this.copyCode();
   }

   public void pasteForTest() {
      this.pasteCode();
   }

   private record Hit(int x1, int y1, int x2, int y2, Runnable action) {
   }
}
