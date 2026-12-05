package com.nightshade.module.hud;

import com.nightshade.NightshadeClient;
import com.nightshade.event.events.TickEvent;
import com.nightshade.media.MediaInfo;
import com.nightshade.media.NowPlaying;
import com.nightshade.module.HudModule;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import com.nightshade.util.EffectProbe;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;

public final class SpotifyHud extends HudModule {
   private final NumberSetting width = this.add(new NumberSetting("Width", "Width of the panel", 170.0, 120.0, 260.0, 5.0, "px"));
   private final BooleanSetting art = this.add(new BooleanSetting("Show Album Art", "Show the album cover", true));
   private final BooleanSetting progress = this.add(new BooleanSetting("Show Progress", "Progress bar and times", true));
   private final BooleanSetting spotifyOnly = this.add(new BooleanSetting("Spotify Only", "Only show Spotify (off: any music or video player)", false));
   private final BooleanSetting hideIdle = this.add(new BooleanSetting("Hide When Idle", "Hide the panel when nothing is playing", true));
   private final BooleanSetting toast = this.add(new BooleanSetting("Song Toast", "Show a notification when the song changes", true));
   private String lastKey = "";

   public SpotifyHud() {
      super("Spotify", "Shows the song you are listening to, with album art and progress", ModuleCategory.HUD, 0.0, 0.86);
      this.listen(TickEvent.Post.class, event -> this.tick());
   }

   @Override
   protected void onEnable() {
      NowPlaying.acquire();
   }

   @Override
   protected void onDisable() {
      NowPlaying.release();
   }

   private void tick() {
      NowPlaying.setSpotifyOnly(this.spotifyOnly.get());
      MediaInfo info = NowPlaying.current();
      if (info != null) {
         if (!info.key().equals(this.lastKey)) {
            boolean first = this.lastKey.isEmpty();
            this.lastKey = info.key();
            if (!first && this.toast.get() && info.playing()) {
               NightshadeClient.client().notifications().info("Now playing", info.title() + (info.artist().isBlank() ? "" : " - " + info.artist()));
            }
         }
      }
   }

   @Override
   public boolean shouldRender() {
      return mc.player != null && (!this.hideIdle.get() || NowPlaying.current() != null);
   }

   @Override
   public int getWidth() {
      return this.width.intValue();
   }

   @Override
   public int getHeight() {
      return 40;
   }

   private static String time(long ms) {
      long s = Math.max(0L, ms / 1000L);
      return s / 60L + ":" + String.format("%02d", s % 60L);
   }

   @Override
   protected void renderElement(GuiGraphicsExtractor ctx, float tickDelta, boolean preview) {
      int w = this.getWidth();
      int h = this.getHeight();
      this.drawBackground(ctx, w, h);
      MediaInfo info = NowPlaying.current();
      if (info == null && preview) {
         info = new MediaInfo("Song title", "Artist", "Album", true, 72000L, 200000L, System.currentTimeMillis(), null, "Spotify");
      }

      int x = 5;
      int artSide = 30;
      if (this.art.get()) {
         if (info != null && NowPlaying.hasArt() && !preview) {
            ctx.blit(RenderPipelines.GUI_TEXTURED, NowPlaying.ART, 5, 5, 0.0F, 0.0F, artSide, artSide, 64, 64, 64, 64);
         } else {
            RenderUtil.roundedRect(ctx, 5, 5, 5 + artSide, 5 + artSide, 3, ColorUtil.withAlpha(-14829228, 80));
            Fonts.drawCentered(ctx, "♫", 5 + artSide / 2, 5 + artSide / 2 - 4, -14829228, false);
         }

         if (info != null && !info.playing()) {
            RenderUtil.rect(ctx, 5, 5, 5 + artSide, 5 + artSide, Integer.MIN_VALUE);
            RenderUtil.rect(ctx, 5 + artSide / 2 - 4, 5 + artSide / 2 - 5, 5 + artSide / 2 - 1, 5 + artSide / 2 + 5, -1);
            RenderUtil.rect(ctx, 5 + artSide / 2 + 1, 5 + artSide / 2 - 5, 5 + artSide / 2 + 4, 5 + artSide / 2 + 5, -1);
         }

         x = 5 + artSide + 6;
      }

      int textW = w - x - 5;
      if (info == null) {
         Fonts.draw(ctx, "Nothing playing", x, 9, Theme.TEXT_MUTED, this.shadow());
         Fonts.draw(ctx, Fonts.trim(NowPlaying.status(), textW), x, 21, Theme.TEXT_DIM, this.shadow());
      } else {
         Fonts.draw(ctx, Fonts.trim(info.title(), textW), x, 5, this.textColor.argb(), this.shadow());
         Fonts.draw(ctx, Fonts.trim(info.artist().isBlank() ? info.player() : info.artist(), textW), x, 16, Theme.TEXT_MUTED, this.shadow());
         if (this.progress.get() && info.duration() > 0L) {
            long pos = info.positionNow();
            String times = time(pos) + " / " + time(info.duration());
            int tw = Fonts.width(times);
            int barX2 = w - 5 - tw - 5;
            float frac = Math.min(1.0F, (float)pos / (float)info.duration());
            RenderUtil.roundedRect(ctx, x, 30, barX2, 33, 1, 1358954495);
            RenderUtil.roundedRect(ctx, x, 30, x + Math.max(2, Math.round((barX2 - x) * frac)), 33, 1, -14829228);
            Fonts.draw(ctx, times, w - 5 - tw, 27, Theme.TEXT_DIM, this.shadow());
         }

         if (!preview) {
            EffectProbe.hit("Spotify");
         }
      }
   }
}
