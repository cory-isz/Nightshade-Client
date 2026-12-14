package com.nightshade.module.hud;

import com.nightshade.module.HudModule;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.ColorSetting;
import com.nightshade.module.setting.ModeSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

public final class ArmorStatusHud extends HudModule {
   private static final EquipmentSlot[] SLOTS = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
   private static final int ROW = 18;
   private final ModeSetting layout = this.add(new ModeSetting("Layout", "Arrangement of armour pieces", "Vertical", "Vertical", "Horizontal"));
   private final ModeSetting durability = this.add(new ModeSetting("Durability", "How durability is shown", "Percent", "Percent", "Value", "Both", "None"));
   private final NumberSetting warnThreshold = this.add(
      new NumberSetting("Warning Threshold", "Warn when durability falls to this percentage", 20.0, 1.0, 75.0, 1.0, "%")
   );
   private final BooleanSetting flashWarning = this.add(new BooleanSetting("Flash Warning", "Pulse low-durability pieces", true));
   private final BooleanSetting showEmpty = this.add(new BooleanSetting("Show Empty Slots", "Show placeholders for empty armour slots", true));
   private final BooleanSetting durabilityBar = this.add(new BooleanSetting("Durability Bar", "Draw a bar under each icon", true));
   private final BooleanSetting showHeld = this.add(new BooleanSetting("Show Held Item", "Also show the main-hand item", false));
   private final ColorSetting warnColor = this.add(new ColorSetting("Warning Color", "Colour used for low durability", -41862));
   private final ItemStack[] stacks = new ItemStack[5];
   private final String[] texts = new String[5];
   private final float[] fractions = new float[5];
   private int textWidth;
   private int count = 4;

   public ArmorStatusHud() {
      super("Armor Status", "Shows equipped armour and durability", ModuleCategory.HUD, 0.99, 0.6, false);
      this.enabledByDefault();
   }

   @Override
   protected void refresh() {
      this.count = this.showHeld.get() ? 5 : 4;
      int maxWidth = 0;

      for (int i = 0; i < this.count; i++) {
         ItemStack stack = mc.player == null ? ItemStack.EMPTY : (i < 4 ? mc.player.getItemBySlot(SLOTS[i]) : mc.player.getMainHandItem());
         this.stacks[i] = stack;
         if (stack.isEmpty()) {
            this.fractions[i] = -1.0F;
            this.texts[i] = this.showEmpty.get() && i < 4 ? "-" : "";
         } else if (stack.isDamageableItem()) {
            int max = stack.getMaxDamage();
            int remaining = max - stack.getDamageValue();
            this.fractions[i] = (float)remaining / max;
            int percent = Math.round(this.fractions[i] * 100.0F);
            String[] var10000 = this.texts;
            String var7 = this.durability.get();

            var10000[i] = switch (var7) {
               case "Percent" -> percent + "%";
               case "Value" -> Integer.toString(remaining);
               case "Both" -> remaining + " (" + percent + "%)";
               default -> "";
            };
         } else {
            this.fractions[i] = -1.0F;
            this.texts[i] = stack.getCount() > 1 ? "x" + stack.getCount() : "";
         }

         maxWidth = Math.max(maxWidth, Fonts.width(this.texts[i]));
      }

      this.textWidth = maxWidth;
   }

   private boolean vertical() {
      return this.layout.is("Vertical");
   }

   private int cellWidth() {
      return 16 + (this.textWidth > 0 ? this.textWidth + 4 : 0);
   }

   @Override
   public int getWidth() {
      return this.vertical() ? this.cellWidth() + 4 : this.count * (this.cellWidth() + 4) + 2;
   }

   @Override
   public int getHeight() {
      return this.vertical() ? this.count * 18 + 2 : 22;
   }

   @Override
   protected void renderElement(GuiGraphicsExtractor context, float tickDelta, boolean preview) {
      this.drawBackground(context, this.getWidth(), this.getHeight());
      boolean pulseOn = System.currentTimeMillis() / 400L % 2L == 0L;
      int threshold = this.warnThreshold.intValue();

      for (int i = 0; i < this.count; i++) {
         int x = this.vertical() ? 2 : 2 + i * (this.cellWidth() + 4);
         int y = this.vertical() ? 1 + i * 18 : 2;
         ItemStack stack = this.stacks[i] == null ? ItemStack.EMPTY : this.stacks[i];
         if (stack.isEmpty()) {
            if (this.showEmpty.get() && i < 4) {
               RenderUtil.roundedOutline(context, x, y, x + 16, y + 16, 3, 1090519039);
               this.drawText(context, this.texts[i], x, y, Theme.TEXT_DIM);
            }
         } else {
            context.item(stack, x, y);
            float fraction = this.fractions[i];
            boolean low = fraction >= 0.0F && fraction * 100.0F <= threshold;
            if (this.durabilityBar.get() && fraction >= 0.0F) {
               int barColor = low ? this.warnColor.argb() : durabilityColor(fraction);
               RenderUtil.rect(context, x + 1, y + 15, x + 15, y + 17, -1073741824);
               RenderUtil.rect(context, x + 1, y + 15, x + 1 + Math.max(1, Math.round(14.0F * fraction)), y + 16, barColor);
            }

            int color = fraction < 0.0F ? this.textColor.argb() : (low ? this.warnColor.argb() : durabilityColor(fraction));
            if (low && this.flashWarning.get() && !pulseOn) {
               color = ColorUtil.fade(color, 0.35F);
            }

            this.drawText(context, this.texts[i], x, y, color);
            if (low) {
               context.pose().pushMatrix();
               Fonts.draw(context, "!", x + 12, y - 1, this.warnColor.argb(), true);
               context.pose().popMatrix();
            }
         }
      }
   }

   private void drawText(GuiGraphicsExtractor context, String text, int x, int y, int color) {
      if (!text.isEmpty()) {
         Fonts.draw(context, text, x + 20, y + (16 - Fonts.height()) / 2 + 1, color, this.shadow());
      }
   }

   private static int durabilityColor(float fraction) {
      return fraction > 0.5F ? ColorUtil.lerp(-14249, -10754917, (fraction - 0.5F) * 2.0F) : ColorUtil.lerp(-41862, -14249, fraction * 2.0F);
   }
}
