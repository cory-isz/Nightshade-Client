package com.nightshade.module.pvp;

import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.ColorSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.util.EffectProbe;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class ShieldStatus extends Module {
   private static ShieldStatus instance;
   public static boolean firstPersonPass;
   public static boolean guiPass;
   private static ItemStack probe;
   private final ColorSetting readyColor = this.add(new ColorSetting("Ready Color", "Tint while the shield can block", -11731094));
   private final ColorSetting brokenColor = this.add(new ColorSetting("Broken Color", "Tint while the shield is disabled", -50373));
   private final NumberSetting strength = this.add(new NumberSetting("Strength", "How strongly the shield is tinted", 0.65, 0.1, 1.0, 0.05));
   private final BooleanSetting lowDurability = this.add(
      new BooleanSetting("Low Durability Is Broken", "Also show red when the shield is about to break", true)
   );
   private final NumberSetting durabilityThreshold = this.add(
         new NumberSetting("Durability Threshold", "Durability that counts as broken", 10.0, 1.0, 50.0, 1.0, "%")
      )
      .visibleWhen(this.lowDurability::get);
   private final BooleanSetting inHand = this.add(new BooleanSetting("In Hand", "Tint the shield you are holding", true));
   private final BooleanSetting inInventory = this.add(new BooleanSetting("Hotbar And Inventory", "Tint shield icons", true));

   public ShieldStatus() {
      super("Shield Status", "Colours your shield green when ready and red when disabled", ModuleCategory.PVP);
      instance = this;
   }

   public static boolean active() {
      return instance != null && instance.isEnabled();
   }

   public static boolean isBroken() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         return false;
      } else {
         if (probe == null) {
            probe = new ItemStack(Items.SHIELD);
         }

         if (mc.player.getCooldowns().isOnCooldown(probe)) {
            return true;
         } else {
            if (instance.lowDurability.get()) {
               for (ItemStack held : new ItemStack[]{mc.player.getOffhandItem(), mc.player.getMainHandItem()}) {
                  if (held.is(Items.SHIELD) && held.isDamageableItem()) {
                     float left = (float)(held.getMaxDamage() - held.getDamageValue()) / held.getMaxDamage();
                     if (left * 100.0F <= instance.durabilityThreshold.get()) {
                        return true;
                     }
                  }
               }
            }

            return false;
         }
      }
   }

   public static boolean shouldTint() {
      return !active() ? false : firstPersonPass && instance.inHand.get() || guiPass && instance.inInventory.get();
   }

   public static Object identity() {
      return isBroken() ? "nightshade:shield_broken" : "nightshade:shield_ready";
   }

   public static int tint(int vanilla) {
      EffectProbe.hit("Shield Status");
      int target = isBroken() ? instance.brokenColor.argb() : instance.readyColor.argb();
      float f = instance.strength.get().floatValue();
      int r = lerp(255, target >> 16 & 0xFF, f);
      int g = lerp(255, target >> 8 & 0xFF, f);
      int b = lerp(255, target & 0xFF, f);
      int base = vanilla == 0 ? -1 : vanilla;
      return base & 0xFF000000 | mul(base >> 16 & 0xFF, r) << 16 | mul(base >> 8 & 0xFF, g) << 8 | mul(base & 0xFF, b);
   }

   private static int lerp(int a, int b, float f) {
      return Math.round(a + (b - a) * f);
   }

   private static int mul(int a, int b) {
      return a * b / 255;
   }
}
