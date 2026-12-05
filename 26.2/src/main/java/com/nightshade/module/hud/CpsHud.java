package com.nightshade.module.hud;

import com.nightshade.NightshadeClient;
import com.nightshade.module.HudModule;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.ColorSetting;
import com.nightshade.module.setting.ModeSetting;
import com.nightshade.render.Fonts;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class CpsHud extends HudModule {
   private final BooleanSetting showLeft = this.add(new BooleanSetting("Show Left", "Show left-click CPS", true));
   private final BooleanSetting showRight = this.add(new BooleanSetting("Show Right", "Show right-click CPS", true));
   private final ModeSetting format = this.add(new ModeSetting("Format", "Display format", "Labeled", "Labeled", "Compact"));
   private final ColorSetting labelColor = this.add(new ColorSetting("Label Color", "Colour of the CPS label", -4745985));
   private int left = -1;
   private int right = -1;
   private String label = "CPS ";
   private String value = "";
   private int width = 40;
   private String lastKey = "";

   public CpsHud() {
      super("CPS Counter", "Shows left and right clicks per second", ModuleCategory.HUD, 0.0, 0.145);
      this.enabledByDefault();
   }

   @Override
   protected void refresh() {
      int newLeft = NightshadeClient.client().cps().leftCps();
      int newRight = NightshadeClient.client().cps().rightCps();
      String key = this.format.get() + this.showLeft.get() + this.showRight.get();
      if (newLeft != this.left || newRight != this.right || !key.equals(this.lastKey)) {
         this.left = newLeft;
         this.right = newRight;
         this.lastKey = key;
         StringBuilder builder = new StringBuilder();
         if (this.showLeft.get()) {
            builder.append(this.left);
         }

         if (this.showLeft.get() && this.showRight.get()) {
            builder.append(" | ");
         }

         if (this.showRight.get()) {
            builder.append(this.right);
         }

         if (this.format.is("Compact")) {
            this.label = "";
            builder.append(" CPS");
         } else {
            this.label = "CPS ";
         }

         this.value = builder.toString();
         this.width = Fonts.width(this.label) + Fonts.width(this.value) + 8;
      }
   }

   @Override
   public int getWidth() {
      return this.width;
   }

   @Override
   public int getHeight() {
      return Fonts.height() + 6;
   }

   @Override
   protected void renderElement(GuiGraphicsExtractor context, float tickDelta, boolean preview) {
      this.drawBackground(context, this.getWidth(), this.getHeight());
      int x = 4;
      if (!this.label.isEmpty()) {
         x = Fonts.draw(context, this.label, x, 4, this.labelColor.argb(), this.shadow()) - 1;
      }

      Fonts.draw(context, this.value, x, 4, this.textColor.argb(), this.shadow());
   }
}
