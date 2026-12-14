package com.nightshade.module.hud;

import com.nightshade.event.events.TickEvent;
import com.nightshade.module.HudModule;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.ModeSetting;
import com.nightshade.render.Fonts;
import com.nightshade.render.Theme;
import java.util.Arrays;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class SpeedHud extends HudModule {
   private final ModeSetting unit = this.add(new ModeSetting("Unit", "Blocks per second or kilometres per hour", "Blocks/s", "Blocks/s", "km/h"));
   private final BooleanSetting vertical = this.add(new BooleanSetting("Include Vertical", "Count falling and jumping too", false));
   private final double[] samples = new double[10];
   private int index;
   private double lastX = Double.NaN;
   private double lastY;
   private double lastZ;
   private double speed;
   private String text = "Speed";

   public SpeedHud() {
      super("Speed", "Shows how fast you are moving", ModuleCategory.HUD, 0.0, 0.3);
      this.listen(TickEvent.Post.class, event -> this.tick());
   }

   private void tick() {
      if (mc.player == null) {
         this.lastX = Double.NaN;
      } else {
         double x = mc.player.getX();
         double y = mc.player.getY();
         double z = mc.player.getZ();
         if (!Double.isNaN(this.lastX)) {
            double dx = x - this.lastX;
            double dy = this.vertical.get() ? y - this.lastY : 0.0;
            double dz = z - this.lastZ;
            double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
            this.samples[this.index++ % this.samples.length] = d > 20.0 ? 0.0 : d;
         }

         this.lastX = x;
         this.lastY = y;
         this.lastZ = z;
         double sum = 0.0;

         for (double s : this.samples) {
            sum += s;
         }

         this.speed = sum / this.samples.length * 20.0;
      }
   }

   @Override
   protected void onDisable() {
      this.lastX = Double.NaN;
      Arrays.fill(this.samples, 0.0);
      this.speed = 0.0;
   }

   @Override
   protected void refresh() {
      boolean kmh = this.unit.get().equals("km/h");
      this.text = kmh ? String.format(Locale.ROOT, "%.1f km/h", this.speed * 3.6) : String.format(Locale.ROOT, "%.2f b/s", this.speed);
   }

   @Override
   public int getWidth() {
      return Fonts.width("Speed ") + Fonts.width(this.text) + 8;
   }

   @Override
   public int getHeight() {
      return Fonts.height() + 6;
   }

   @Override
   protected void renderElement(GuiGraphicsExtractor context, float tickDelta, boolean preview) {
      this.drawBackground(context, this.getWidth(), this.getHeight());
      int x = Fonts.draw(context, "Speed ", 4, 4, Theme.accentLight(), this.shadow());
      Fonts.draw(context, this.text, x, 4, this.textColor.argb(), this.shadow());
   }

   public double speedForTest() {
      return this.speed;
   }
}
