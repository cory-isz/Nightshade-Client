package com.nightshade.module.hud;

import com.nightshade.event.events.HitLandedEvent;
import com.nightshade.event.events.TickEvent;
import com.nightshade.module.HudModule;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.render.Fonts;
import com.nightshade.render.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class ComboCounterHud extends HudModule {
   private final NumberSetting timeout = this.add(new NumberSetting("Reset After", "Seconds without a hit before the combo resets", 3.0, 1.0, 10.0, 0.5, "s"));
   private int combo;
   private long lastHitMillis;
   private int lastHurtTime;

   public ComboCounterHud() {
      super("Combo Counter", "Counts consecutive hits without taking damage", ModuleCategory.HUD, 0.5, 0.62);
      this.listen(HitLandedEvent.class, event -> {
         this.combo++;
         this.lastHitMillis = System.currentTimeMillis();
      });
      this.listen(TickEvent.Post.class, event -> this.tick());
   }

   private void tick() {
      if (mc.player == null) {
         this.combo = 0;
      } else {
         int hurt = mc.player.hurtTime;
         if (hurt > this.lastHurtTime && hurt > 0) {
            this.combo = 0;
         }

         this.lastHurtTime = hurt;
         if (this.combo > 0 && System.currentTimeMillis() - this.lastHitMillis > this.timeout.get() * 1000.0) {
            this.combo = 0;
         }
      }
   }

   @Override
   protected void onDisable() {
      this.combo = 0;
   }

   public int combo() {
      return this.combo;
   }

   @Override
   public int getWidth() {
      return Fonts.width(this.text()) + 8;
   }

   private String text() {
      return this.combo == 0 ? "No combo" : this.combo + " Combo";
   }

   @Override
   public int getHeight() {
      return Fonts.height() + 6;
   }

   @Override
   protected void renderElement(GuiGraphicsExtractor context, float tickDelta, boolean preview) {
      this.drawBackground(context, this.getWidth(), this.getHeight());
      Fonts.draw(context, this.text(), 4, 4, this.combo >= 3 ? Theme.accentLight() : this.textColor.argb(), this.shadow());
   }
}
