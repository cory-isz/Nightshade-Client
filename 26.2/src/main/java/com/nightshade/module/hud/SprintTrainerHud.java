package com.nightshade.module.hud;

import com.nightshade.event.events.AttackEntityEvent;
import com.nightshade.event.events.TickEvent;
import com.nightshade.event.events.WorldChangeEvent;
import com.nightshade.module.HudModule;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.render.Fonts;
import com.nightshade.render.Theme;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.LivingEntity;

public final class SprintTrainerHud extends HudModule {
   public static final int MIN_TAP = 40;
   public static final int MAX_TAP = 300;
   private static final long CHAIN_MS = 1500L;
   private static final int HISTORY = 10;
   private final BooleanSetting chart = this.add(new BooleanSetting("Hit Chart", "A dot for each of your last ten graded hits", true));
   private boolean wasDown = true;
   private long releasedAt;
   private long releaseLength = -1L;
   private boolean releasedSinceHit;
   private long lastHit;
   private SprintTrainerHud.Grade last;
   private long lastLength;
   private int graded;
   private int good;
   private long goodTotalMs;
   private final SprintTrainerHud.Grade[] recent = new SprintTrainerHud.Grade[10];
   private int recentCount;

   public SprintTrainerHud() {
      super("Sprint Trainer", "Shows whether you W-tapped on time between hits (display only)", ModuleCategory.PVP, 0.5, 0.66);
      this.listen(TickEvent.Post.class, e -> {
         if (mc.player != null) {
            this.input(mc.options.keyUp.isDown(), System.currentTimeMillis());
         }
      });
      this.listen(AttackEntityEvent.class, e -> {
         if (e.target() instanceof LivingEntity && mc.player != null) {
            this.hit(mc.options.keyUp.isDown(), mc.player.isSprinting(), System.currentTimeMillis());
         }
      });
      this.listen(WorldChangeEvent.class, e -> this.reset());
   }

   private void input(boolean down, long now) {
      if (this.wasDown && !down) {
         this.releasedAt = now;
      } else if (!this.wasDown && down && this.lastHit > 0L && this.releasedAt >= this.lastHit) {
         this.releaseLength = now - this.releasedAt;
         this.releasedSinceHit = true;
      }

      this.wasDown = down;
   }

   private void hit(boolean down, boolean sprinting, long now) {
      this.input(down, now);
      boolean chained = this.lastHit > 0L && now - this.lastHit <= 1500L;
      if (chained) {
         SprintTrainerHud.Grade g;
         if (!this.releasedSinceHit) {
            g = down ? SprintTrainerHud.Grade.MISSED : SprintTrainerHud.Grade.NOT_SPRINTING;
         } else if (!sprinting) {
            g = SprintTrainerHud.Grade.NOT_SPRINTING;
         } else if (this.releaseLength < 40L) {
            g = SprintTrainerHud.Grade.SHORT;
         } else if (this.releaseLength > 300L) {
            g = SprintTrainerHud.Grade.LONG;
         } else {
            g = SprintTrainerHud.Grade.GOOD;
         }

         this.grade(g, this.releasedSinceHit ? this.releaseLength : 0L);
      }

      this.lastHit = now;
      this.releasedSinceHit = false;
      this.releaseLength = -1L;
   }

   private void grade(SprintTrainerHud.Grade g, long length) {
      this.last = g;
      this.lastLength = length;
      this.graded++;
      if (g == SprintTrainerHud.Grade.GOOD) {
         this.good++;
         this.goodTotalMs += length;
      }

      System.arraycopy(this.recent, 0, this.recent, 1, 9);
      this.recent[0] = g;
      this.recentCount = Math.min(10, this.recentCount + 1);
   }

   public void reset() {
      this.lastHit = 0L;
      this.last = null;
      this.graded = this.good = this.recentCount = 0;
      this.goodTotalMs = 0L;
      this.releasedSinceHit = false;
      this.releaseLength = -1L;
   }

   @Override
   protected void onDisable() {
      this.reset();
   }

   public void inputForTest(boolean forwardDown, long now) {
      this.input(forwardDown, now);
   }

   public void hitForTest(boolean forwardDown, boolean sprinting, long now) {
      this.hit(forwardDown, sprinting, now);
   }

   public SprintTrainerHud.Grade lastForTest() {
      return this.last;
   }

   public int gradedForTest() {
      return this.graded;
   }

   public int goodForTest() {
      return this.good;
   }

   private String line1() {
      if (this.last == null) {
         return "W-tap between hits";
      } else {
         return this.last != SprintTrainerHud.Grade.GOOD && this.last != SprintTrainerHud.Grade.LONG && this.last != SprintTrainerHud.Grade.SHORT
            ? this.last.label
            : this.last.label + "  " + this.lastLength + "ms";
      }
   }

   private String line2() {
      if (this.graded == 0) {
         return "On time: -";
      } else {
         String avg = this.good == 0 ? "" : String.format(Locale.ROOT, "  ·  avg %dms", this.goodTotalMs / this.good);
         return "On time " + this.good + "/" + this.graded + " (" + Math.round(this.good * 100.0F / this.graded) + "%)" + avg;
      }
   }

   @Override
   public int getWidth() {
      return Math.max(104, Math.max(Fonts.width(this.line1()), Fonts.width(this.line2())) + 8);
   }

   @Override
   public int getHeight() {
      return (Fonts.height() + 2) * 2 + 6 + (this.chart.get() ? 10 : 0);
   }

   @Override
   protected void renderElement(GuiGraphicsExtractor ctx, float tickDelta, boolean preview) {
      int w = this.getWidth();
      this.drawBackground(ctx, w, this.getHeight());
      Fonts.draw(ctx, this.line1(), 4, 4, this.last == null ? this.textColor.argb() : this.last.color, this.shadow());
      Fonts.draw(ctx, this.line2(), 4, 6 + Fonts.height(), Theme.TEXT_MUTED, this.shadow());
      if (this.chart.get()) {
         int y = this.getHeight() - 8;

         for (int i = 0; i < 10; i++) {
            int idx = 9 - i;
            SprintTrainerHud.Grade g = idx < this.recentCount
               ? this.recent[idx]
               : (preview && this.recentCount == 0 ? (i % 3 == 2 ? SprintTrainerHud.Grade.LONG : SprintTrainerHud.Grade.GOOD) : null);
            int x = 4 + i * 9;
            ctx.fill(x, y, x + 6, y + 5, g == null ? 822083583 : g.color);
         }
      }
   }

   public static enum Grade {
      GOOD("On time", -10754917),
      LONG("Too long", -14249),
      SHORT("Too short", -14249),
      NOT_SPRINTING("Not sprinting", -41862),
      MISSED("No W-tap", -41862);

      public final String label;
      public final int color;

      private Grade(String label, int color) {
         this.label = label;
         this.color = color;
      }
   }
}
