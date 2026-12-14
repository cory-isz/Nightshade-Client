package com.nightshade.module.hud;

import com.nightshade.module.HudModule;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.render.Fonts;
import com.nightshade.render.Theme;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class ItemCounterHud extends HudModule {
   private final List<ItemCounterHud.Counter> counters = new ArrayList<>();
   private final List<ItemStack> icons = new ArrayList<>();
   private final List<String> counts = new ArrayList<>();
   private final BooleanSetting hideZero = this.add(new BooleanSetting("Hide Empty", "Hide items you have none of", false));

   public ItemCounterHud() {
      super("Item Counter", "Counts arrows, potions, pearls and more in your inventory", ModuleCategory.HUD, 0.99, 0.82);
      this.counter("Arrows", Items.ARROW, s -> s.is(Items.ARROW) || s.is(Items.SPECTRAL_ARROW) || s.is(Items.TIPPED_ARROW), true);
      this.counter("Potions", Items.SPLASH_POTION, s -> s.is(Items.POTION) || s.is(Items.SPLASH_POTION) || s.is(Items.LINGERING_POTION), true);
      this.counter("Ender Pearls", Items.ENDER_PEARL, s -> s.is(Items.ENDER_PEARL), true);
      this.counter("Totems", Items.TOTEM_OF_UNDYING, s -> s.is(Items.TOTEM_OF_UNDYING), true);
      this.counter("Golden Apples", Items.GOLDEN_APPLE, s -> s.is(Items.GOLDEN_APPLE) || s.is(Items.ENCHANTED_GOLDEN_APPLE), true);
      this.counter("Food", Items.COOKED_BEEF, s -> s.get(DataComponents.FOOD) != null, false);
      this.counter("Blocks", Items.COBBLESTONE, s -> s.getItem() instanceof BlockItem, false);
   }

   private void counter(String name, Item icon, Predicate<ItemStack> predicate, boolean defaultOn) {
      BooleanSetting setting = this.add(new BooleanSetting(name, "Count " + name.toLowerCase(), defaultOn));
      this.counters.add(new ItemCounterHud.Counter(setting, icon, predicate));
   }

   @Override
   protected void refresh() {
      this.icons.clear();
      this.counts.clear();
      if (mc.player != null) {
         Inventory inventory = mc.player.getInventory();

         for (ItemCounterHud.Counter counter : this.counters) {
            if (counter.enabled().get()) {
               int total = 0;

               for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                  ItemStack stack = inventory.getItem(slot);
                  if (!stack.isEmpty() && counter.matches().test(stack)) {
                     total += stack.getCount();
                  }
               }

               if (total != 0 || !this.hideZero.get()) {
                  this.icons.add(counter.icon());
                  this.counts.add(Integer.toString(total));
               }
            }
         }
      }
   }

   @Override
   public int getWidth() {
      int max = 0;

      for (String count : this.counts) {
         max = Math.max(max, Fonts.width(count));
      }

      return 24 + Math.max(10, max) + 4;
   }

   @Override
   public int getHeight() {
      return Math.max(1, this.icons.size()) * 18 + 2;
   }

   @Override
   protected void renderElement(GuiGraphicsExtractor context, float tickDelta, boolean preview) {
      this.drawBackground(context, this.getWidth(), this.getHeight());
      if (this.icons.isEmpty()) {
         Fonts.draw(context, "-", 6, 6, Theme.TEXT_DIM, this.shadow());
      } else {
         for (int i = 0; i < this.icons.size(); i++) {
            int y = 1 + i * 18;
            context.item(this.icons.get(i), 3, y);
            int color = this.counts.get(i).equals("0") ? -41862 : this.textColor.argb();
            Fonts.draw(context, this.counts.get(i), 23, y + 5, color, this.shadow());
         }
      }
   }

   private static final class Counter {
      private final BooleanSetting enabled;
      private final Item item;
      private final Predicate<ItemStack> matches;
      private ItemStack icon;

      Counter(BooleanSetting enabled, Item item, Predicate<ItemStack> matches) {
         this.enabled = enabled;
         this.item = item;
         this.matches = matches;
      }

      BooleanSetting enabled() {
         return this.enabled;
      }

      Predicate<ItemStack> matches() {
         return this.matches;
      }

      ItemStack icon() {
         if (this.icon == null) {
            this.icon = new ItemStack(this.item);
         }

         return this.icon;
      }
   }
}
