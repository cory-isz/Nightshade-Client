package com.nightshade.gui.menu;

import com.nightshade.gui.widget.NsButton;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.interfaces.Notifications;
import com.nightshade.module.pvp.SessionRecap;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.PixelIcons;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import com.nightshade.util.Screens;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

public final class SessionRecapScreen extends NsMenuScreen {
   @Nullable
   private final Screen parent;
   private final SessionRecap recap;
   private final NsButton done = new NsButton("Done", NsButton.Style.PRIMARY, this::onClose);
   private final NsButton clear = new NsButton("Reset", NsButton.Style.GHOST, this::reset);

   public SessionRecapScreen(@Nullable Screen parent, SessionRecap recap) {
      super(Component.literal("Session Recap"));
      this.parent = parent;
      this.recap = recap;
   }

   private void reset() {
      this.recap.reset();
   }

   public void onClose() {
      Screens.open(this.parent);
   }

   private int x1() {
      return (this.width - Math.min(this.width - 32, 560)) / 2;
   }

   private int x2() {
      return this.x1() + Math.min(this.width - 32, 560);
   }

   private static String time(long millis) {
      long s = millis / 1000L;
      return s >= 3600L ? String.format(Locale.ROOT, "%dh %02dm", s / 3600L, s / 60L % 60L) : String.format(Locale.ROOT, "%dm %02ds", s / 60L, s % 60L);
   }

   private void card(GuiGraphicsExtractor ctx, int x, int y, int w, int h, String label, String value, int color) {
      RenderUtil.roundedRect(ctx, x, y, x + w, y + h, 6, Theme.tint(-1340863450));
      RenderUtil.roundedOutline(ctx, x, y, x + w, y + h, 6, 654311423);
      RenderUtil.rect(ctx, x + 8, y + 6, x + 22, y + 7, ColorUtil.withAlpha(color, 192));
      Fonts.draw(ctx, value, x + 8, y + 11, color, false);
      Fonts.draw(ctx, label, x + 8, y + h - Fonts.height() - 6, Theme.TEXT_DIM, false);
   }

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      int x1 = this.x1();
      int x2 = this.x2();
      this.renderPage(ctx, x1, x2);
      RenderUtil.roundedRect(ctx, x1, 9, x1 + 22, 31, 6, ColorUtil.withAlpha(Theme.accent(), 85));
      PixelIcons.category(ctx, ModuleCategory.PVP, x1 + 7, 16, -1);
      Fonts.draw(ctx, "Session Recap", x1 + 30, 11, -1, false);
      String where = this.recap.sessionName().isEmpty() ? "This session" : this.recap.sessionName();
      Fonts.draw(
         ctx,
         Fonts.trim(
            where + "  ·  " + time(this.recap.sessionMillis()) + " played  ·  " + this.recap.fightsWon() + " of " + this.recap.fights().size() + " fights won",
            (x2 - x1) * 55 / 100
         ),
         x1 + 30,
         22,
         Theme.TEXT_DIM,
         false
      );
      int gap = 6;
      int cw = (x2 - x1 - gap * 3) / 4;
      int ch = 38;
      int y = 46;
      int k = this.recap.kills();
      int d = this.recap.deaths();
      this.card(ctx, x1, y, cw, ch, "Kills", String.valueOf(k), -10754917);
      this.card(ctx, x1 + cw + gap, y, cw, ch, "Deaths", String.valueOf(d), -41862);
      this.card(ctx, x1 + (cw + gap) * 2, y, cw, ch, "K/D", this.recap.kd(), Theme.accentLight());
      this.card(ctx, x1 + (cw + gap) * 3, y, cw, ch, "Accuracy", this.recap.swings() == 0 ? "-" : this.recap.accuracy() + "%", -14249);
      y += ch + gap;
      this.card(ctx, x1, y, cw, ch, "Critical hits", String.valueOf(this.recap.crits()), -24742);
      this.card(ctx, x1 + cw + gap, y, cw, ch, "Best combo", String.valueOf(this.recap.bestCombo()), -8399873);
      this.card(ctx, x1 + (cw + gap) * 2, y, cw, ch, "Hits landed", String.valueOf(this.recap.landed()), -1906960);
      this.card(ctx, x1 + (cw + gap) * 3, y, cw, ch, "Hits taken", String.valueOf(this.recap.taken()), -1906960);
      y += ch + 12;
      Fonts.draw(ctx, "Recent fights", x1, y, Theme.accentLight(), false);
      y += 13;
      List<SessionRecap.Fight> fights = this.recap.fights();
      int rowH = 18;
      int bottom = this.height - 34;
      if (fights.isEmpty()) {
         Fonts.draw(ctx, "No fights yet. Hit another player and your fights show up here.", x1, y + 4, Theme.TEXT_DIM, false);
      }

      int[] cols = new int[]{x1 + 8, x1 + 60, x1 + (x2 - x1) * 45 / 100, x1 + (x2 - x1) * 60 / 100, x1 + (x2 - x1) * 72 / 100, x1 + (x2 - x1) * 86 / 100};
      if (!fights.isEmpty()) {
         Fonts.draw(ctx, "Opponent", cols[1], y, Theme.TEXT_DIM, false);
         Fonts.draw(ctx, "Hits", cols[2], y, Theme.TEXT_DIM, false);
         Fonts.draw(ctx, "Crits", cols[3], y, Theme.TEXT_DIM, false);
         Fonts.draw(ctx, "Accuracy", cols[4], y, Theme.TEXT_DIM, false);
         Fonts.draw(ctx, "Time", cols[5], y, Theme.TEXT_DIM, false);
         y += 11;
      }

      int shown = 0;

      for (int i = 0; i < fights.size() && y + rowH <= bottom - (i < fights.size() - 1 ? 11 : 0); i++) {
         shown++;
         SessionRecap.Fight f = fights.get(i);
         RenderUtil.roundedRect(ctx, x1, y, x2, y + rowH - 2, 4, i % 2 == 0 ? Theme.tint(-2146169818) : Theme.tint(1343491110));

         int c = switch (f.result) {
            case WON -> -10754917;
            case LOST -> -41862;
            case ENDED -> Theme.TEXT_DIM;
         };

         String label = switch (f.result) {
            case WON -> "WON";
            case LOST -> "LOST";
            case ENDED -> "DRAW";
         };
         RenderUtil.roundedRect(ctx, cols[0] - 4, y + 3, cols[0] + 38, y + rowH - 5, 3, ColorUtil.withAlpha(c, 64));
         Fonts.drawCentered(ctx, label, cols[0] + 17, y + 4, c, false);
         int ty = y + 4;
         Fonts.draw(ctx, Fonts.trim(f.opponent, cols[2] - cols[1] - 6), cols[1], ty, -1, false);
         Fonts.draw(ctx, f.landed + " : " + f.taken, cols[2], ty, -1906960, false);
         Fonts.draw(ctx, String.valueOf(f.crits), cols[3], ty, -1906960, false);
         Fonts.draw(ctx, f.swings == 0 ? "-" : f.accuracy() + "%", cols[4], ty, -1906960, false);
         Fonts.draw(ctx, f.seconds() + "s", cols[5], ty, -1906960, false);
         y += rowH;
      }

      if (shown < fights.size()) {
         int more = fights.size() - shown;
         Fonts.draw(ctx, "and " + more + " more fight" + (more == 1 ? "" : "s"), x1 + 8, y + 1, Theme.TEXT_DIM, false);
      }

      int fy = this.height - 26;
      this.clear.render(ctx, x1, fy, 70, 18, mouseX, mouseY);
      this.done.render(ctx, x2 - 90, fy, 90, 18, mouseX, mouseY);
      Notifications.renderIfEnabled(ctx);
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      return this.done.click(mouseX, mouseY, button) || this.clear.click(mouseX, mouseY, button);
   }
}
