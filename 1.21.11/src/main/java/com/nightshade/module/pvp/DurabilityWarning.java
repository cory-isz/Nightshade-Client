package com.nightshade.module.pvp;

import com.nightshade.NightshadeClient;
import com.nightshade.event.events.TickEvent;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.ModeSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.util.EffectProbe;
import com.nightshade.util.Sounds;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

public final class DurabilityWarning extends Module {
   private static final EquipmentSlot[] SLOTS = new EquipmentSlot[]{
      EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
   };
   private final NumberSetting threshold = this.add(new NumberSetting("Threshold", "Warn at this durability percentage", 15.0, 1.0, 50.0, 1.0, "%"));
   private final BooleanSetting held = this.add(new BooleanSetting("Held Items", "Also watch your main hand and off hand", true));
   private final BooleanSetting sound = this.add(new BooleanSetting("Sound", "Play a sound with the warning", true));
   private final ModeSetting soundType = this.add(new ModeSetting("Sound Type", "Warning sound", "Bell", Sounds.NAMES)).visibleWhen(this.sound::get);
   private final Map<EquipmentSlot, Boolean> warned = new EnumMap<>(EquipmentSlot.class);

   public DurabilityWarning() {
      super("Durability Warning", "Warns when armour or weapons are about to break", ModuleCategory.PVP);
      this.listen(TickEvent.Post.class, event -> this.tick());
   }

   public static float fraction(ItemStack stack) {
      return !stack.isEmpty() && stack.isDamageableItem() && stack.getMaxDamage() > 0
         ? (float)(stack.getMaxDamage() - stack.getDamageValue()) / stack.getMaxDamage()
         : -1.0F;
   }

   private void tick() {
      if (mc.player != null) {
         float limit = this.threshold.get().floatValue() / 100.0F;

         for (EquipmentSlot slot : SLOTS) {
            boolean isHand = slot == EquipmentSlot.MAINHAND || slot == EquipmentSlot.OFFHAND;
            if (!isHand || this.held.get()) {
               ItemStack stack = mc.player.getItemBySlot(slot);
               float left = fraction(stack);
               boolean low = left >= 0.0F && left <= limit;
               if (low && !this.warned.getOrDefault(slot, false)) {
                  this.warned.put(slot, true);
                  EffectProbe.hit("Durability Warning");
                  NightshadeClient.client()
                     .notifications()
                     .warn("Low Durability", stack.getHoverName().getString() + " is at " + Math.max(0, Math.round(left * 100.0F)) + "%");
                  if (this.sound.get()) {
                     Sounds.play(this.soundType.get(), 0.8F, 0.7F);
                  }
               } else if (!low) {
                  this.warned.put(slot, false);
               }
            }
         }
      }
   }

   public boolean isWarned(EquipmentSlot slot) {
      return this.warned.getOrDefault(slot, false);
   }

   @Override
   protected void onDisable() {
      this.warned.clear();
   }
}
