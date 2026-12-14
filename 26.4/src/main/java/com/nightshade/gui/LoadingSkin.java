package com.nightshade.gui;

import com.nightshade.render.BrandLogo;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.Fx;
import com.nightshade.render.MenuBackground;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import java.util.List;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.TabButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;

/**
 * Nightshade look for the vanilla loading, connecting, saving and disconnected screens: the menu sky,
 * a glass card behind whatever the screen shows, and the brand mark. Vanilla still draws its own text,
 * progress and buttons on top, so nothing about how those screens work changes.
 */
public final class LoadingSkin {
   private static final long START = System.currentTimeMillis();

   public static boolean applies(Screen screen) {
      return screen instanceof DisconnectedScreen
         || screen instanceof CreateWorldScreen
         || screen instanceof LevelLoadingScreen
         || screen instanceof GenericMessageScreen
         || screen instanceof ProgressScreen
         || screen instanceof ConnectScreen
         || screen.getClass().getSimpleName().equals("ReceivingLevelScreen");
   }

   public static void draw(GuiGraphicsExtractor ctx, Screen screen, int width, int height) {
      MenuBackground.sky(ctx, width, height);
      MenuBackground.lights(ctx, width, height);
      Fx.vignette(ctx, width, height, Theme.tint(-939195888));
      int x1 = Integer.MAX_VALUE;
      int y1 = Integer.MAX_VALUE;
      int x2 = Integer.MIN_VALUE;
      int y2 = Integer.MIN_VALUE;

      for (GuiEventListener child : screen.children()) {
         if (child instanceof AbstractWidget w && w.isVisible()) {
            x1 = Math.min(x1, w.getX());
            y1 = Math.min(y1, w.getY());
            x2 = Math.max(x2, w.getX() + w.getWidth());
            y2 = Math.max(y2, w.getY() + w.getHeight());
         }
      }

      boolean disconnected = screen instanceof DisconnectedScreen;
      if (screen instanceof CreateWorldScreen) {
         createWorld(ctx, x1, y1, x2, y2, width, height);
         return;
      }

      if (x1 == Integer.MAX_VALUE) {
         // nothing laid out (loading and progress screens draw their own text around the middle)
         x1 = width / 2 - 130;
         x2 = width / 2 + 130;
         y1 = height / 2 - 52;
         y2 = height / 2 + 40;
      }

      int cx1 = Math.max(8, Math.min(x1, width / 2 - 130) - 18);
      int cx2 = Math.min(width - 8, Math.max(x2, width / 2 + 130) + 18);
      int cy1 = Math.max(34, y1 - 16);
      int cy2 = Math.min(height - 8, y2 + 14);
      Fx.shadow(ctx, cx1, cy1, cx2, cy2, 14, 1711276032);
      RenderUtil.roundedRect(ctx, cx1, cy1, cx2, cy2, 10, ColorUtil.withAlpha(Theme.BACKGROUND, 214));
      int edge = disconnected ? -41862 : Theme.accent();
      RenderUtil.roundedOutline(ctx, cx1, cy1, cx2, cy2, 10, ColorUtil.withAlpha(edge, 120));
      RenderUtil.horizontalGradient(ctx, cx1 + 12, cy1 + 1, (cx1 + cx2) / 2, cy1 + 2, 0, ColorUtil.withAlpha(edge, 200));
      RenderUtil.horizontalGradient(ctx, (cx1 + cx2) / 2, cy1 + 1, cx2 - 12, cy1 + 2, ColorUtil.withAlpha(edge, 200), 0);
      int brandW = 18 + Fonts.width("NIGHTSHADE");
      int bx = width / 2 - brandW / 2;
      int by = Math.max(8, cy1 - 26);
      BrandLogo.drawMark(ctx, bx, by, 14, Theme.accentLight());
      Fonts.draw(ctx, "NIGHTSHADE", bx + 18, by + 3, Theme.accentLight(), false);
      if (!disconnected && !(screen instanceof LevelLoadingScreen)) {
         // a slim sweeping bar under the card so long loads never look frozen
         float t = (System.currentTimeMillis() - START) % 1600L / 1600.0F;
         int bw = cx2 - cx1 - 40;
         int seg = Math.max(30, bw / 4);
         int sx = cx1 + 20 + Math.round((bw + seg) * Fx.easeInOutSine(t)) - seg;
         RenderUtil.rect(ctx, cx1 + 20, cy2 - 4, cx2 - 20, cy2 - 3, 352321535);
         RenderUtil.horizontalGradient(ctx, Math.max(cx1 + 20, sx), cy2 - 4, Math.min(cx2 - 20, sx + seg), cy2 - 3, ColorUtil.withAlpha(Theme.accentLight(), 40), Theme.accentLight());
      }
   }

   /** Create World: one glass card round the tab's options and the buttons, under vanilla's tab bar. */
   private static void createWorld(GuiGraphicsExtractor ctx, int x1, int y1, int x2, int y2, int width, int height) {
      // a centred card for the tab's options; the footer buttons sit under it, below vanilla's separator line
      int half = Math.min(width / 2 - 8, 220);
      int cx1 = width / 2 - half;
      int cx2 = width / 2 + half;
      int cy1 = 30;
      int cy2 = Math.max(cy1 + 40, height - 40);
      Fx.shadow(ctx, cx1, cy1, cx2, cy2, 14, 1711276032);
      RenderUtil.roundedRect(ctx, cx1, cy1, cx2, cy2, 10, ColorUtil.withAlpha(Theme.BACKGROUND, 206));
      RenderUtil.roundedOutline(ctx, cx1, cy1, cx2, cy2, 10, ColorUtil.withAlpha(Theme.accent(), 110));
      RenderUtil.horizontalGradient(ctx, cx1 + 12, cy1 + 1, (cx1 + cx2) / 2, cy1 + 2, 0, ColorUtil.withAlpha(Theme.accent(), 200));
      RenderUtil.horizontalGradient(ctx, (cx1 + cx2) / 2, cy1 + 1, cx2 - 12, cy1 + 2, ColorUtil.withAlpha(Theme.accent(), 200), 0);
      if (width >= 520) {
         // the tab bar is centred, so the corners are free for the brand and a title
         BrandLogo.drawMark(ctx, 10, 6, 14, Theme.accentLight());
         Fonts.draw(ctx, "NIGHTSHADE", 28, 9, Theme.accentLight(), false);
         String t = "New World";
         Fonts.draw(ctx, t, width - 10 - Fonts.width(t), 9, Theme.TEXT_MUTED, false);
      }
   }

   /** World loading: a title, the percentage and a smooth bar in place of vanilla's chunk map. */
   public static void levelLoading(GuiGraphicsExtractor ctx, Screen screen, int width, int height, float progress) {
      draw(ctx, screen, width, height);
      progress = Math.max(0.0F, Math.min(1.0F, progress));
      int cx = width / 2;
      int y = height / 2 - 36;
      String title = progress >= 1.0F ? "Ready to play" : "Preparing your world";
      Fonts.drawCentered(ctx, title, cx, y, -1, false);
      ctx.pose().pushMatrix();
      ctx.pose().translate(cx, y + 18);
      ctx.pose().scale(2.0F, 2.0F);
      Fonts.drawCentered(ctx, Math.round(progress * 100.0F) + "%", 0, 0, Theme.accentLight(), false);
      ctx.pose().popMatrix();
      int bx1 = cx - 110;
      int bx2 = cx + 110;
      int by = y + 46;
      RenderUtil.roundedRect(ctx, bx1, by, bx2, by + 6, 3, 587202559);
      int fill = Math.round((bx2 - bx1) * progress);
      if (fill > 4) {
         RenderUtil.roundedRect(ctx, bx1, by, bx1 + fill, by + 6, 3, Theme.accent());
         RenderUtil.horizontalGradient(ctx, bx1 + 3, by + 1, bx1 + fill - 1, by + 3, 16777215, ColorUtil.withAlpha(-1, 70));
      }

      String sub = progress < 0.3F ? "Generating terrain" : (progress < 0.85F ? "Loading chunks" : "Almost there");
      Fonts.drawCentered(ctx, progress >= 1.0F ? "" : sub, cx, by + 14, Theme.TEXT_DIM, false);
   }

   /** Vanilla tab bars (Create World, Edit World...) as a pill switcher, like the menu's own tabs. */
   public static void tabs(GuiGraphicsExtractor ctx, List<? extends GuiEventListener> children) {
      int x1 = Integer.MAX_VALUE;
      int x2 = Integer.MIN_VALUE;
      int y1 = 0;
      int y2 = 0;

      for (GuiEventListener c : children) {
         if (c instanceof TabButton b) {
            x1 = Math.min(x1, b.getX());
            x2 = Math.max(x2, b.getX() + b.getWidth());
            y1 = b.getY();
            y2 = b.getY() + b.getHeight();
         }
      }

      if (x1 == Integer.MAX_VALUE) {
         return;
      }

      int py1 = y1 + 3;
      int py2 = y2 - 3;
      RenderUtil.roundedRect(ctx, x1 - 3, py1 - 2, x2 + 3, py2 + 2, 7, ColorUtil.withAlpha(Theme.BACKGROUND, 214));
      RenderUtil.roundedOutline(ctx, x1 - 3, py1 - 2, x2 + 3, py2 + 2, 7, 486539263);

      for (GuiEventListener c : children) {
         if (c instanceof TabButton b) {
            boolean sel = b.isSelected();
            int bx1 = b.getX() + 1;
            int bx2 = b.getX() + b.getWidth() - 1;
            if (sel) {
               RenderUtil.roundedRect(ctx, bx1, py1, bx2, py2, 5, Theme.accent());
            } else if (b.isHovered() && b.active) {
               RenderUtil.roundedRect(ctx, bx1, py1, bx2, py2, 5, 587202559);
            }

            int color = sel ? -1 : (b.active ? -1906960 : Theme.TEXT_DIM);
            Fonts.drawCentered(ctx, Fonts.trim(b.getMessage().getString(), bx2 - bx1 - 6), (bx1 + bx2) / 2, (py1 + py2) / 2 - 4, color, false);
         }
      }
   }

   private LoadingSkin() {
   }
}
