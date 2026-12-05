package com.nightshade.module.pvp;

import com.nightshade.module.HudModule;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.ModeSetting;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class CooldownHud extends HudModule {
   private static final Map<ResourceLocation, long[]> TIMES = new HashMap<>();
   private final ModeSetting layout = this.add(new ModeSetting("Layout", "Arrangement", "Vertical", "Vertical", "Horizontal"));
   private final BooleanSetting showBar = this.add(new BooleanSetting("Progress Bar", "Draw a bar under each item", true));
   private final List<ItemStack> items = new ArrayList<>();
   private final List<Float> progress = new ArrayList<>();
   private final List<String> labels = new ArrayList<>();

   public CooldownHud() {
      super("Cooldown HUD", "Shows item cooldowns like ender pearls and shields", ModuleCategory.PVP, 0.6, 0.86);
   }

   public static synchronized void record(ResourceLocation group, int durationTicks) {
      long now = System.currentTimeMillis();
      TIMES.put(group, new long[]{now, now + durationTicks * 50L});
   }

   public static synchronized long remainingMillis(ResourceLocation group) {
      long[] time = TIMES.get(group);
      return time == null ? 0L : Math.max(0L, time[1] - System.currentTimeMillis());
   }

   private static synchronized long[] times(ResourceLocation group) {
      return TIMES.get(group);
   }

   @Override
   protected void refresh() {
      this.items.clear();
      this.progress.clear();
      this.labels.clear();
      if (mc.player != null) {
         ItemCooldowns cooldowns = mc.player.getCooldowns();
         Inventory inventory = mc.player.getInventory();
         Set<ResourceLocation> seen = new HashSet<>();

         for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && cooldowns.isOnCooldown(stack)) {
               ResourceLocation group = cooldowns.getCooldownGroup(stack);
               if (seen.add(group)) {
                  float left = cooldowns.getCooldownPercent(stack, 0.0F);
                  long[] time = times(group);
                  String label;
                  if (time != null && time[1] > System.currentTimeMillis()) {
                     label = String.format(Locale.ROOT, "%.1fs", (time[1] - System.currentTimeMillis()) / 1000.0);
                  } else {
                     label = Math.round(left * 100.0F) + "%";
                  }

                  this.items.add(stack);
                  this.progress.add(left);
                  this.labels.add(label);
               }
            }
         }
      }
   }

   @Override
   public boolean shouldRender() {
      if (mc.player == null) {
         return false;
      } else {
         ItemCooldowns cooldowns = mc.player.getCooldowns();
         Inventory inventory = mc.player.getInventory();

         for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && cooldowns.isOnCooldown(stack)) {
               return true;
            }
         }

         return false;
      }
   }

   private boolean vertical() {
      return this.layout.is("Vertical");
   }

   private int cellWidth() {
      return 20 + Fonts.width("00.0s");
   }

   private int count(boolean preview) {
      return preview && this.items.isEmpty() ? 2 : Math.max(1, this.items.size());
   }

   @Override
   public int getWidth() {
      int cells = this.count(true);
      return 4 + (this.vertical() ? this.cellWidth() : cells * (this.cellWidth() + 4) - 4) + 4;
   }

   @Override
   public int getHeight() {
      int cells = this.count(true);
      return 4 + (this.vertical() ? cells * 20 - 2 : 18) + 4;
   }

   @Override
   protected void renderElement(GuiGraphics context, float tickDelta, boolean preview) {
      this.drawBackground(context, this.getWidth(), this.getHeight());
      boolean sample = preview && this.items.isEmpty();
      int n = sample ? 2 : this.items.size();

      for (int i = 0; i < n; i++) {
         ItemStack stack = sample ? new ItemStack(i == 0 ? Items.ENDER_PEARL : Items.SHIELD) : this.items.get(i);
         float left = sample ? (i == 0 ? 0.6F : 0.3F) : this.progress.get(i);
         String label = sample ? (i == 0 ? "0.6s" : "1.5s") : this.labels.get(i);
         int x = 4 + (this.vertical() ? 0 : i * (this.cellWidth() + 4));
         int y = 4 + (this.vertical() ? i * 20 : 0);
         context.renderItem(stack, x, y);
         Fonts.draw(context, label, x + 20, y + 4, this.textColor.argb(), this.textShadow.get());
         if (this.showBar.get()) {
            RenderUtil.rect(context, x, y + 16, x + 16, y + 17, Integer.MIN_VALUE);
            RenderUtil.rect(context, x, y + 16, x + Math.round(16.0F * left), y + 17, Theme.accent());
         }
      }
   }
}
