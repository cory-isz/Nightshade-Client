package com.nightshade.module.pvp;

import com.nightshade.event.events.AttackEntityEvent;
import com.nightshade.event.events.HitLandedEvent;
import com.nightshade.event.events.WorldChangeEvent;
import com.nightshade.module.HudModule;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.Fx;
import com.nightshade.render.Theme;
import com.nightshade.util.EffectProbe;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public final class HitFeedback extends HudModule {
   private final BooleanSetting normalHits = this.add(new BooleanSetting("Show Normal Hits", "Also flash \"HIT\" for plain hits", false));
   private final BooleanSetting stats = this.add(new BooleanSetting("Show Stats", "Show your sprint-hit and crit rate", true));
   private Entity pendingTarget;
   private boolean pendingCrit;
   private boolean pendingSprint;
   private long pendingAt;
   private String label = "";
   private int labelColor;
   private long shownAt;
   private int hits;
   private int sprintHits;
   private int crits;
   private final long[] hitTimes = new long[6];
   private int hitTimeCount;

   public HitFeedback() {
      super("Hit Feedback", "Shows CRIT or SPRINT when your hit lands, your sprint-hit rate and hit delay", ModuleCategory.PVP, 0.5, 0.6, false);
      this.listen(
         AttackEntityEvent.class,
         event -> {
            if (mc.player != null && event.target() instanceof LivingEntity) {
               LocalPlayer p = mc.player;
               boolean charged = p.getAttackStrengthScale(0.5F) > 0.9F;
               this.pendingCrit = charged
                  && p.fallDistance > 0.0
                  && !p.onGround()
                  && !p.onClimbable()
                  && !p.isInWater()
                  && !p.hasEffect(MobEffects.BLINDNESS)
                  && !p.isPassenger()
                  && !p.isSprinting();
               this.pendingSprint = charged && p.isSprinting();
               this.pendingTarget = event.target();
               this.pendingAt = System.currentTimeMillis();
            }
         }
      );
      this.listen(HitLandedEvent.class, event -> {
         if (event.target() == this.pendingTarget && System.currentTimeMillis() - this.pendingAt <= 800L) {
            this.pendingTarget = null;
            this.hits++;
            System.arraycopy(this.hitTimes, 0, this.hitTimes, 1, this.hitTimes.length - 1);
            this.hitTimes[0] = System.currentTimeMillis();
            this.hitTimeCount = Math.min(this.hitTimes.length, this.hitTimeCount + 1);
            if (this.pendingCrit) {
               this.crits++;
               this.show("CRIT", -14249);
            } else if (this.pendingSprint) {
               this.sprintHits++;
               this.show("SPRINT", -9444353);
            } else if (this.normalHits.get()) {
               this.show("HIT", -1);
            }

            EffectProbe.hit("Hit Feedback");
         }
      });
      this.listen(WorldChangeEvent.class, event -> this.resetStats());
   }

   private void show(String text, int color) {
      this.label = text;
      this.labelColor = color;
      this.shownAt = System.currentTimeMillis();
   }

   public void resetStats() {
      this.hits = 0;
      this.sprintHits = 0;
      this.crits = 0;
      this.hitTimeCount = 0;
   }

   public String lastLabelForTest() {
      return this.label;
   }

   public int hitsForTest() {
      return this.hits;
   }

   public int hitDelayMs() {
      long total = 0L;
      int n = 0;

      for (int i = 0; i + 1 < this.hitTimeCount; i++) {
         long gap = this.hitTimes[i] - this.hitTimes[i + 1];
         if (gap > 2000L) {
            break;
         }

         total += gap;
         n++;
      }

      return n == 0 ? -1 : (int)(total / n);
   }

   @Override
   public int getWidth() {
      return 130;
   }

   @Override
   public int getHeight() {
      return this.stats.get() ? 26 : 14;
   }

   @Override
   public boolean shouldRender() {
      return mc.player != null && (this.stats.get() && this.hits > 0 || System.currentTimeMillis() - this.shownAt < 900L);
   }

   @Override
   protected void renderElement(GuiGraphicsExtractor context, float tickDelta, boolean preview) {
      int w = this.getWidth();
      this.drawBackground(context, w, this.getHeight());
      long age = System.currentTimeMillis() - this.shownAt;
      String text = preview && this.label.isEmpty() ? "SPRINT" : this.label;
      if (preview || age < 900L) {
         float t = preview ? 0.3F : (float)age / 900.0F;
         float alpha = t < 0.7F ? 1.0F : 1.0F - (t - 0.7F) / 0.3F;
         float pop = 1.0F + 0.35F * (1.0F - Fx.easeOutCubic(Math.min(1.0F, t * 4.0F)));
         int color = ColorUtil.withAlpha(preview && this.label.isEmpty() ? -9444353 : this.labelColor, Math.round(255.0F * alpha));
         context.pose().pushMatrix();
         context.pose().translate(w / 2.0F, 7.0F);
         context.pose().scale(pop, pop);
         Fonts.drawCentered(context, text, 0, -4, color, true);
         context.pose().popMatrix();
      }

      if (this.stats.get()) {
         String line = this.hits == 0
            ? "Sprint --  ·  Crit --"
            : String.format(
               Locale.ROOT, "Sprint %d%%  ·  Crit %d%%", Math.round(100.0F * this.sprintHits / this.hits), Math.round(100.0F * this.crits / this.hits)
            );
         Fonts.drawCentered(context, line, w / 2, 16, Theme.TEXT_MUTED, this.shadow());
      }
   }
}
