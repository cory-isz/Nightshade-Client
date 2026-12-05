package com.nightshade.module.hud;

import com.nightshade.event.events.HitLandedEvent;
import com.nightshade.event.events.HurtByEvent;
import com.nightshade.event.events.TickEvent;
import com.nightshade.event.events.WorldChangeEvent;
import com.nightshade.module.HudModule;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.Theme;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class ComboTrainerHud extends HudModule {
   private static final int HISTORY = 10;
   private final NumberSetting timeout = this.add(new NumberSetting("Combo Ends After", "Seconds without a hit before a combo ends", 2.5, 1.0, 6.0, 0.5, "s"));
   private final BooleanSetting chart = this.add(new BooleanSetting("Combo Chart", "A bar for each of your last ten combos", true));
   private int combo;
   private int best;
   private int ended;
   private int totalInEnded;
   private int landed;
   private int taken;
   private long lastHit;
   private int lastHurtTime;
   private final int[] recent = new int[10];
   private int recentCount;
   private long flashUntil;

   public ComboTrainerHud() {
      super("Combo Trainer", "Live combo, best and average combo, hit trade and a chart of recent combos", ModuleCategory.PVP, 0.5, 0.74);
      this.listen(HitLandedEvent.class, e -> {
         this.combo++;
         this.landed++;
         this.lastHit = System.currentTimeMillis();
         if (this.combo > this.best) {
            this.best = this.combo;
            if (this.best >= 3) {
               this.flashUntil = this.lastHit + 800L;
            }
         }
      });
      this.listen(HurtByEvent.class, e -> {
         if (e.attacker() != null) {
            this.taken++;
            this.endCombo();
         }
      });
      this.listen(TickEvent.Post.class, e -> this.tick());
      this.listen(WorldChangeEvent.class, e -> this.reset());
   }

   private void tick() {
      if (mc.player != null) {
         int hurt = mc.player.hurtTime;
         if (hurt > this.lastHurtTime && hurt > 0) {
            this.endCombo();
         }

         this.lastHurtTime = hurt;
         if (this.combo > 0 && System.currentTimeMillis() - this.lastHit > this.timeout.get() * 1000.0) {
            this.endCombo();
         }
      }
   }

   private void endCombo() {
      if (this.combo != 0) {
         System.arraycopy(this.recent, 0, this.recent, 1, 9);
         this.recent[0] = this.combo;
         this.recentCount = Math.min(10, this.recentCount + 1);
         this.ended++;
         this.totalInEnded = this.totalInEnded + this.combo;
         this.combo = 0;
      }
   }

   public void reset() {
      this.combo = this.best = this.ended = this.totalInEnded = this.landed = this.taken = this.recentCount = 0;
   }

   @Override
   protected void onDisable() {
      this.reset();
   }

   public int comboForTest() {
      return this.combo;
   }

   public int bestForTest() {
      return this.best;
   }

   public void endForTest() {
      this.endCombo();
   }

   private String line1() {
      return this.combo > 0 ? this.combo + " Combo" : "No combo";
   }

   private String line2() {
      String avg = this.ended == 0 ? "-" : String.format(Locale.ROOT, "%.1f", (double)this.totalInEnded / this.ended);
      return "Best " + this.best + "  ·  Avg " + avg + "  ·  " + this.landed + ":" + this.taken;
   }

   @Override
   public int getWidth() {
      return Math.max(96, Math.max(Fonts.width(this.line1()), Fonts.width(this.line2())) + 8);
   }

   @Override
   public int getHeight() {
      return (Fonts.height() + 2) * 2 + 6 + (this.chart.get() ? 14 : 0);
   }

   @Override
   protected void renderElement(GuiGraphicsExtractor ctx, float tickDelta, boolean preview) {
      int w = this.getWidth();
      this.drawBackground(ctx, w, this.getHeight());
      boolean flash = System.currentTimeMillis() < this.flashUntil;
      int c1 = flash ? -14249 : (this.combo >= 3 ? Theme.accentLight() : this.textColor.argb());
      Fonts.draw(ctx, this.line1(), 4, 4, c1, this.shadow());
      if (flash) {
         Fonts.draw(ctx, "new best!", w - 4 - Fonts.width("new best!"), 4, -14249, this.shadow());
      }

      int tradeColor = this.landed > this.taken ? -10754917 : (this.landed < this.taken ? -41862 : Theme.TEXT_MUTED);
      Fonts.draw(ctx, this.line2(), 4, 6 + Fonts.height(), ColorUtil.lerp(Theme.TEXT_MUTED, tradeColor, 0.5F), this.shadow());
      if (this.chart.get()) {
         int y0 = this.getHeight() - 4;
         int bw = (w - 8 - 18) / 10;
         int top = Math.max(1, this.best);

         for (int i = 0; i < 10; i++) {
            int idx = 9 - i;
            int v = preview && this.recentCount == 0 ? i * 7 % 5 + 1 : (idx < this.recentCount ? this.recent[idx] : 0);
            int h = v == 0 ? 1 : Math.max(2, Math.round(10.0F * v / Math.max(top, 5)));
            int x = 4 + i * (bw + 2);
            ctx.fill(x, y0 - h, x + bw, y0, v == 0 ? 822083583 : (v >= 3 ? Theme.accentLight() : -1061704490));
         }
      }
   }
}
