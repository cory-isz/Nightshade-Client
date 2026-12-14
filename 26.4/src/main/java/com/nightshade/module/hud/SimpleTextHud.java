package com.nightshade.module.hud;

import com.nightshade.module.HudModule;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.ColorSetting;
import com.nightshade.render.Fonts;
import net.minecraft.client.gui.GuiGraphicsExtractor;

abstract class SimpleTextHud extends HudModule {
   protected final ColorSetting labelColor = this.add(new ColorSetting("Label Color", "Colour of the label", -4745985));
   protected String label;
   protected String value = "";
   protected int valueColor;

   SimpleTextHud(String name, String description, String label, double x, double y) {
      super(name, description, ModuleCategory.HUD, x, y);
      this.label = label;
   }

   @Override
   public boolean shouldRender() {
      return mc.player != null && mc.level != null;
   }

   @Override
   public int getWidth() {
      return Fonts.width(this.label) + Fonts.width(this.value) + 8;
   }

   @Override
   public int getHeight() {
      return Fonts.height() + 6;
   }

   @Override
   protected void renderElement(GuiGraphicsExtractor context, float tickDelta, boolean preview) {
      if (preview && this.value.isEmpty()) {
         this.value = "-";
      }

      this.drawBackground(context, this.getWidth(), this.getHeight());
      int x = Fonts.draw(context, this.label, 4, 4, this.labelColor.argb(), this.shadow()) - 1;
      Fonts.draw(context, this.value, x, 4, this.valueColor != 0 ? this.valueColor : this.textColor.argb(), this.shadow());
   }
}
