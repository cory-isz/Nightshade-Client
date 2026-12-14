package com.nightshade.gui.menu;

import com.nightshade.gui.NsScreen;
import com.nightshade.module.HudModule;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import com.nightshade.replay.ReplayPlayer;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

public final class ReplayControlsScreen extends NsScreen {
   private int barX1;
   private int barX2;
   private int barY;
   private final Set<Integer> held = new HashSet<>();

   public ReplayControlsScreen() {
      super(Component.literal("Replay"));
   }

   public boolean isPauseScreen() {
      return false;
   }

   public void extractBackground(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
   }

   @Override
   public void tick() {
      ReplayPlayer cur = ReplayPlayer.current();
      if (cur != null && cur.camera() == ReplayPlayer.CameraMode.FREE) {
         double step = this.held.contains(224) ? 1.2 : 0.45;
         double f = (this.held.contains(26) ? 1 : 0) - (this.held.contains(22) ? 1 : 0);
         double s = (this.held.contains(7) ? 1 : 0) - (this.held.contains(4) ? 1 : 0);
         double u = (this.held.contains(8) ? 1 : 0) - (this.held.contains(20) ? 1 : 0);
         cur.moveFree(f * step, s * step, u * step);
      }

      ReplayPlayer.tickPlayback();
      if (!ReplayPlayer.active()) {
         this.minecraft.gui.setScreen(null);
      }
   }

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      ReplayPlayer p = ReplayPlayer.current();
      if (p != null) {
         int w = Math.min(this.width - 40, 420);
         int x1 = (this.width - w) / 2;
         int y1 = this.height - 46;
         HudModule.panel(ctx, x1, y1, x1 + w, y1 + 36, -1072690658);
         String state = p.paused() ? "Paused" : "Playing";
         String time = String.format(
            Locale.ROOT,
            "%s   %.1fs / %.1fs   %sx   %d players",
            state,
            p.seconds(),
            p.length(),
            p.speed() == (int)p.speed() ? Integer.toString((int)p.speed()) : Float.toString(p.speed()),
            p.players()
         );
         Fonts.draw(ctx, time, x1 + 10, y1 + 6, -1906960, false);
         String keys = "Space pause  ·  ← → 5s  ·  ↑ ↓ speed  ·  C camera  ·  Esc stop";
         Fonts.draw(ctx, keys, x1 + w - 10 - Fonts.width(keys), y1 + 6, Theme.TEXT_DIM, false);
         String camLine = "Camera: "
            + p.camera().label
            + (p.camera() == ReplayPlayer.CameraMode.FREE ? "   WASD move  ·  Q E down/up  ·  Ctrl faster  ·  right-drag to look" : "");
         Fonts.draw(ctx, camLine, x1 + w - 10 - Fonts.width(camLine), y1 - 12, Theme.TEXT_DIM, true);
         this.barX1 = x1 + 10;
         this.barX2 = x1 + w - 10;
         this.barY = y1 + 22;
         RenderUtil.roundedRect(ctx, this.barX1, this.barY, this.barX2, this.barY + 5, 2, 1610612736);
         int fill = this.barX1 + (int)Math.round((this.barX2 - this.barX1) * p.progress());
         RenderUtil.roundedRect(ctx, this.barX1, this.barY, Math.max(this.barX1 + 3, fill), this.barY + 5, 2, Theme.accent());
         RenderUtil.roundedRect(ctx, fill - 3, this.barY - 2, fill + 3, this.barY + 7, 3, ColorUtil.lerp(Theme.accentLight(), -1, 0.4F));
         String title = "FIGHT REPLAY";
         Fonts.draw(ctx, title, x1 + 10, y1 - 12, ColorUtil.withAlpha(Theme.accentLight(), 224), true);
      }
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      ReplayPlayer p = ReplayPlayer.current();
      if (p != null && button == 0 && mouseY >= this.barY - 4 && mouseY <= this.barY + 9 && mouseX >= this.barX1 && mouseX <= this.barX2) {
         p.seekTo((mouseX - this.barX1) / (this.barX2 - this.barX1) * p.length() * 20.0);
         return true;
      } else {
         return false;
      }
   }

   @Override
   protected boolean onMouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
      ReplayPlayer p = ReplayPlayer.current();
      if (p != null && button == 1) {
         p.lookFree((float)deltaX * 0.6F, (float)deltaY * 0.6F);
         return true;
      } else {
         return false;
      }
   }

   @Override
   protected boolean onKeyReleased(int keyCode, int scanCode, int modifiers) {
      this.held.remove(keyCode);
      return false;
   }

   @Override
   protected boolean onKeyPressed(int keyCode, int scanCode, int modifiers) {
      ReplayPlayer p = ReplayPlayer.current();
      if (p == null) {
         return false;
      } else {
         this.held.add(keyCode);
         switch (keyCode) {
            case 4:
            case 7:
            case 8:
            case 20:
            case 22:
            case 26:
            case 224:
               return p.camera() == ReplayPlayer.CameraMode.FREE;
            case 6:
               p.cycleCamera();
               break;
            case 41:
               this.onClose();
               break;
            case 44:
               p.togglePause();
               break;
            case 79:
               p.seek(5.0);
               break;
            case 80:
               p.seek(-5.0);
               break;
            case 81:
               p.slower();
               break;
            case 82:
               p.faster();
               break;
            default:
               return false;
         }

         return true;
      }
   }

   public void onClose() {
      ReplayPlayer.stop();
      this.minecraft.gui.setScreen(null);
   }
}
