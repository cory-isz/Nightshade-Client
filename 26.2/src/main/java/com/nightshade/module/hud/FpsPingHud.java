package com.nightshade.module.hud;

import com.nightshade.module.HudModule;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.ColorSetting;
import com.nightshade.module.setting.ModeSetting;
import com.nightshade.render.Fonts;
import com.nightshade.render.Theme;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;

public final class FpsPingHud extends HudModule {
   private static final long PING_POLL_NANOS = 500000000L;
   private final BooleanSetting showFps = this.add(new BooleanSetting("Show FPS", "Display frames per second", true));
   private final BooleanSetting showPing = this.add(new BooleanSetting("Show Ping", "Display server latency", true));
   private final ModeSetting format = this.add(new ModeSetting("Format", "Display format", "Labeled", "Labeled", "Suffix", "Compact"));
   private final BooleanSetting colorQuality = this.add(new BooleanSetting("Color By Quality", "Colour values green/yellow/red by quality", true));
   private final ColorSetting labelColor = this.add(new ColorSetting("Label Color", "Colour of labels", -4745985));
   private final BooleanSetting frameGraph = this.add(new BooleanSetting("Frame Graph", "Graph of recent frame times, so you can see stutters", false));
   private static final int GRAPH_SAMPLES = 90;
   private static final int GRAPH_H = 16;
   private final float[] frameMs = new float[90];
   private int frameIndex;
   private long lastFrameNanos;
   private int fps = -1;
   private int ping = Integer.MIN_VALUE;
   private long lastPingPoll;
   private String fpsLabel = "";
   private String fpsValue = "";
   private String pingLabel = "";
   private String pingValue = "";
   private String separator = "";
   private int width = 40;
   private String lastFormat = "";
   private boolean lastShowFps;
   private boolean lastShowPing;

   public FpsPingHud() {
      super("FPS & Ping", "Shows real-time FPS and server latency", ModuleCategory.HUD, 0.0, 0.075);
      this.enabledByDefault();
   }

   @Override
   protected void refresh() {
      int newFps = mc.getFps();
      long now = System.nanoTime();
      int newPing = this.ping;
      if (now - this.lastPingPoll >= 500000000L || this.ping == Integer.MIN_VALUE) {
         this.lastPingPoll = now;
         newPing = this.readPing();
      }

      boolean layoutChanged = !this.format.get().equals(this.lastFormat) || this.showFps.get() != this.lastShowFps || this.showPing.get() != this.lastShowPing;
      if (newFps != this.fps || newPing != this.ping || layoutChanged) {
         this.fps = newFps;
         this.ping = newPing;
         this.lastFormat = this.format.get();
         this.lastShowFps = this.showFps.get();
         this.lastShowPing = this.showPing.get();
         this.rebuild();
      }
   }

   private int readPing() {
      if (mc.isLocalServer()) {
         return -1;
      } else {
         ClientPacketListener handler = mc.getConnection();
         if (handler != null && mc.player != null) {
            PlayerInfo entry = handler.getPlayerInfo(mc.player.getUUID());
            return entry == null ? -2 : Math.max(0, entry.getLatency());
         } else {
            return -2;
         }
      }
   }

   private void rebuild() {
      String pingText = this.ping == -1 ? "SP" : (this.ping == -2 ? "?" : Integer.toString(this.ping));
      String w = this.format.get();
      switch (w) {
         case "Labeled":
            this.fpsLabel = "FPS ";
            this.fpsValue = Integer.toString(this.fps);
            this.pingLabel = "Ping ";
            this.pingValue = this.ping >= 0 ? pingText + "ms" : pingText;
            this.separator = "  ";
            break;
         case "Suffix":
            this.fpsLabel = "";
            this.fpsValue = this.fps + " fps";
            this.pingLabel = "";
            this.pingValue = this.ping >= 0 ? pingText + " ms" : pingText;
            this.separator = "  ";
            break;
         default:
            this.fpsLabel = "";
            this.fpsValue = Integer.toString(this.fps);
            this.pingLabel = "";
            this.pingValue = pingText;
            this.separator = " | ";
      }

      int w2 = 0;
      if (this.showFps.get()) {
         w2 += Fonts.width(this.fpsLabel) + Fonts.width(this.fpsValue);
      }

      if (this.showFps.get() && this.showPing.get()) {
         w2 += Fonts.width(this.separator);
      }

      if (this.showPing.get()) {
         w2 += Fonts.width(this.pingLabel) + Fonts.width(this.pingValue);
      }

      this.width = Math.max(20, w2 + 8);
   }

   @Override
   public int getWidth() {
      return this.frameGraph.get() ? Math.max(this.width, 98) : this.width;
   }

   @Override
   public int getHeight() {
      return Fonts.height() + 6 + (this.frameGraph.get() ? 28 : 0);
   }

   private void renderGraph(GuiGraphicsExtractor context, int top) {
      long now = System.nanoTime();
      if (this.lastFrameNanos != 0L) {
         this.frameMs[this.frameIndex] = (float)(now - this.lastFrameNanos) / 1000000.0F;
         this.frameIndex = (this.frameIndex + 1) % 90;
      }

      this.lastFrameNanos = now;
      int x0 = (this.getWidth() - 90) / 2;
      context.fill(x0, top, x0 + 90, top + 16, 805306368);
      int ref = top + 16 - Math.round(5.3440003F);
      context.fill(x0, ref, x0 + 90, ref + 1, 822083583);
      float worst = 0.0F;

      for (int i = 0; i < 90; i++) {
         float ms = this.frameMs[(this.frameIndex + i) % 90];
         worst = Math.max(worst, ms);
         if (!(ms <= 0.0F)) {
            int h = Math.max(1, Math.min(16, Math.round(16.0F * ms / 50.0F)));
            int c = ms <= 16.7F ? -1067719525 : (ms <= 33.4F ? -1056978857 : -788571014);
            context.fill(x0 + i, top + 16 - h, x0 + i + 1, top + 16, c);
         }
      }

      String label = String.format(Locale.ROOT, "worst %.0f ms", worst);
      Fonts.draw(context, label, x0, top + 16 + 2, Theme.TEXT_DIM, this.shadow());
   }

   @Override
   protected void renderElement(GuiGraphicsExtractor context, float tickDelta, boolean preview) {
      if (!this.showFps.get() && !this.showPing.get()) {
         if (preview) {
            this.drawBackground(context, this.getWidth(), this.getHeight());
            Fonts.draw(context, "-", 4, 4, this.textColor.argb(), this.shadow());
         }
      } else {
         this.drawBackground(context, this.getWidth(), this.getHeight());
         int fpsColor = this.colorQuality.get() ? (this.fps >= 60 ? Theme.SUCCESS : (this.fps >= 30 ? -14249 : Theme.DANGER)) : this.textColor.argb();
         int pingColor = this.colorQuality.get() && this.ping >= 0
            ? (this.ping <= 80 ? Theme.SUCCESS : (this.ping <= 180 ? -14249 : Theme.DANGER))
            : this.textColor.argb();
         boolean shadow = this.shadow();
         int x = 4;
         int y = 4;
         if (this.showFps.get()) {
            x = Fonts.draw(context, this.fpsLabel, x, y, this.labelColor.argb(), shadow) - (this.fpsLabel.isEmpty() ? 0 : 1);
            x = Fonts.draw(context, this.fpsValue, x, y, fpsColor, shadow) - 1;
         }

         if (this.showFps.get() && this.showPing.get()) {
            x = Fonts.draw(context, this.separator, x, y, Theme.TEXT_DIM, shadow) - 1;
         }

         if (this.showPing.get()) {
            x = Fonts.draw(context, this.pingLabel, x, y, this.labelColor.argb(), shadow) - (this.pingLabel.isEmpty() ? 0 : 1);
            Fonts.draw(context, this.pingValue, x, y, pingColor, shadow);
         }

         if (this.frameGraph.get()) {
            this.renderGraph(context, Fonts.height() + 6);
         }
      }
   }
}
