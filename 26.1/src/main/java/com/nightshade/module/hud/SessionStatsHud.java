package com.nightshade.module.hud;

import com.nightshade.event.events.HitLandedEvent;
import com.nightshade.event.events.TickEvent;
import com.nightshade.event.events.WorldChangeEvent;
import com.nightshade.module.HudModule;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.render.Fonts;
import com.nightshade.render.Theme;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

public final class SessionStatsHud extends HudModule {
   private final BooleanSetting playersOnly = this.add(new BooleanSetting("Players Only", "Only count kills on players", false));
   private final BooleanSetting showTime = this.add(new BooleanSetting("Play Time", "Show the session time", true));
   private final Map<LivingEntity, Integer> recentHits = new IdentityHashMap<>();
   private long sessionStart = System.currentTimeMillis();
   private int kills;
   private int deaths;
   private boolean wasDead;
   private final List<String> lines = new ArrayList<>();
   private String sessionKey;

   public SessionStatsHud() {
      super("Session Stats", "Play time, kills, deaths and K/D for this session", ModuleCategory.HUD, 0.0, 0.52);
      this.listen(HitLandedEvent.class, event -> {
         LivingEntity target = event.target();
         if (!this.playersOnly.get() || target instanceof Player) {
            this.recentHits.put(target, 60);
         }
      });
      this.listen(TickEvent.Post.class, event -> this.tick());
      this.listen(WorldChangeEvent.class, event -> {
         if (event.world() != null) {
            if (mc.getCurrentServer() != null || mc.getSingleplayerServer() != null) {
               if (!this.sameSession()) {
                  this.reset();
               }
            }
         }
      });
   }

   private boolean sameSession() {
      String key = mc.getCurrentServer() != null
         ? "server:" + mc.getCurrentServer().ip
         : (mc.getSingleplayerServer() != null ? "world:" + mc.getSingleplayerServer().getWorldData().getLevelName() : "");
      boolean same = key.equals(this.sessionKey);
      this.sessionKey = key;
      return same;
   }

   private void reset() {
      this.sessionStart = System.currentTimeMillis();
      this.kills = 0;
      this.deaths = 0;
      this.recentHits.clear();
   }

   private void tick() {
      if (mc.player != null) {
         this.recentHits.entrySet().removeIf(e -> {
            LivingEntity entity = e.getKey();
            if (entity.isDeadOrDying()) {
               this.kills++;
               return true;
            } else {
               int left = e.getValue() - 1;
               if (left > 0 && !entity.isRemoved()) {
                  e.setValue(left);
                  return false;
               } else {
                  return true;
               }
            }
         });
         boolean dead = mc.player.isDeadOrDying();
         if (dead && !this.wasDead) {
            this.deaths++;
         }

         this.wasDead = dead;
      }
   }

   @Override
   protected void refresh() {
      this.lines.clear();
      if (this.showTime.get()) {
         long s = (System.currentTimeMillis() - this.sessionStart) / 1000L;
         this.lines
            .add(
               s >= 3600L
                  ? String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600L, s / 60L % 60L, s % 60L)
                  : String.format(Locale.ROOT, "%d:%02d", s / 60L, s % 60L)
            );
      }

      this.lines.add(this.kills + " K  " + this.deaths + " D");
      this.lines.add("K/D " + String.format(Locale.ROOT, "%.2f", this.deaths == 0 ? this.kills : (double)this.kills / this.deaths));
   }

   @Override
   public int getWidth() {
      int w = Fonts.width("Session");

      for (String line : this.lines) {
         w = Math.max(w, Fonts.width(line));
      }

      return w + 8;
   }

   @Override
   public int getHeight() {
      return (this.lines.size() + 1) * (Fonts.height() + 2) + 5;
   }

   @Override
   protected void renderElement(GuiGraphicsExtractor context, float tickDelta, boolean preview) {
      this.drawBackground(context, this.getWidth(), this.getHeight());
      Fonts.draw(context, "Session", 4, 4, Theme.accentLight(), this.shadow());
      int y = 4 + Fonts.height() + 2;

      for (String line : this.lines) {
         Fonts.draw(context, line, 4, y, this.textColor.argb(), this.shadow());
         y += Fonts.height() + 2;
      }
   }

   public int killsForTest() {
      return this.kills;
   }

   public int deathsForTest() {
      return this.deaths;
   }
}
