package com.nightshade.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;

public final class InventoryUtil {
   public static final int OFFHAND_BUTTON = 40;

   private InventoryUtil() {
   }

   public static int toHandlerSlot(int inventoryIndex) {
      return inventoryIndex < 9 ? 36 + inventoryIndex : inventoryIndex;
   }

   public static int armorHandlerSlot(EquipmentSlot slot) {
      return switch (slot) {
         case HEAD -> 5;
         case CHEST -> 6;
         case LEGS -> 7;
         case FEET -> 8;
         default -> throw new IllegalArgumentException("Not an armour slot: " + slot);
      };
   }

   public static boolean canUsePlayerHandler() {
      Minecraft mc = Minecraft.getInstance();
      return mc.player != null
         && mc.gameMode != null
         && (mc.gui.screen() == null || mc.gui.screen() instanceof InventoryScreen)
         && mc.player.containerMenu == mc.player.inventoryMenu
         && mc.player.inventoryMenu.getCarried().isEmpty();
   }

   public static void click(int handlerSlot, int button, ContainerInput action) {
      Minecraft mc = Minecraft.getInstance();
      mc.gameMode.handleContainerInput(mc.player.inventoryMenu.containerId, handlerSlot, button, action, mc.player);
   }

   public static double attackDamage(ItemStack stack) {
      if (stack.isEmpty()) {
         return 0.0;
      } else {
         ItemAttributeModifiers modifiers = (ItemAttributeModifiers)stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
         double[] total = new double[]{0.0};
         modifiers.forEach(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            if (attribute.equals(Attributes.ATTACK_DAMAGE) && modifier.operation() == Operation.ADD_VALUE) {
               total[0] += modifier.amount();
            }
         });
         return total[0];
      }
   }

   public static float durabilityFraction(ItemStack stack) {
      return stack.isDamageableItem() && stack.getMaxDamage() > 0 ? (float)(stack.getMaxDamage() - stack.getDamageValue()) / stack.getMaxDamage() : 1.0F;
   }
}
