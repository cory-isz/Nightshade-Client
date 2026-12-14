package com.nightshade.module.interfaces;

import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.util.EffectProbe;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.resources.Identifier;

public final class VanillaHud extends Module {
   private static volatile VanillaHud active;
   private static boolean registered;
   private final BooleanSetting potions = this.add(new BooleanSetting("Hide Potion Icons", "The status effect icons in the top right", true));
   private final BooleanSetting bossBars = this.add(new BooleanSetting("Hide Boss Bars", "Boss health bars at the top", false));
   private final BooleanSetting armor = this.add(new BooleanSetting("Hide Armor Bar", "Armour points above the hotbar", false));
   private final BooleanSetting health = this.add(new BooleanSetting("Hide Health", "Hearts above the hotbar", false));
   private final BooleanSetting food = this.add(new BooleanSetting("Hide Food", "Hunger above the hotbar", false));
   private final BooleanSetting air = this.add(new BooleanSetting("Hide Air", "Bubbles while underwater", false));
   private final BooleanSetting experience = this.add(new BooleanSetting("Hide Experience", "XP bar and level number", false));
   private final BooleanSetting heldItem = this.add(new BooleanSetting("Hide Held Item Name", "The item name shown when you switch slots", false));
   private final BooleanSetting hotbar = this.add(new BooleanSetting("Hide Hotbar", "The hotbar itself", false));
   private final BooleanSetting crosshair = this.add(
      new BooleanSetting("Hide Vanilla Crosshair", "The vanilla crosshair (Custom Crosshair draws its own)", false)
   );
   private final BooleanSetting actionBar = this.add(new BooleanSetting("Hide Action Bar", "Messages above the hotbar", false));
   private final BooleanSetting titles = this.add(new BooleanSetting("Hide Titles", "Big title and subtitle text", false));
   private final BooleanSetting scoreboard = this.add(new BooleanSetting("Hide Scoreboard", "The sidebar scoreboard", false));
   private final BooleanSetting subtitles = this.add(new BooleanSetting("Hide Subtitles", "Sound subtitles in the corner", false));

   public VanillaHud() {
      super("Vanilla HUD", "Hide parts of the vanilla HUD, like the potion icons", ModuleCategory.INTERFACE);
      registerOnce();
   }

   private static synchronized void registerOnce() {
      if (!registered) {
         registered = true;
         hide(VanillaHudElements.MOB_EFFECTS, () -> active != null && active.potions.get());
         hide(VanillaHudElements.BOSS_BAR, () -> active != null && active.bossBars.get());
         hide(VanillaHudElements.ARMOR_BAR, () -> active != null && active.armor.get());
         hide(VanillaHudElements.HEALTH_BAR, () -> active != null && active.health.get());
         hide(VanillaHudElements.FOOD_BAR, () -> active != null && active.food.get());
         hide(VanillaHudElements.AIR_BAR, () -> active != null && active.air.get());
         hide(VanillaHudElements.INFO_BAR, () -> active != null && active.experience.get());
         hide(VanillaHudElements.EXPERIENCE_LEVEL, () -> active != null && active.experience.get());
         hide(VanillaHudElements.HELD_ITEM_TOOLTIP, () -> active != null && active.heldItem.get());
         hide(VanillaHudElements.HOTBAR, () -> active != null && active.hotbar.get());
         hide(VanillaHudElements.CROSSHAIR, () -> active != null && active.crosshair.get());
         hide(VanillaHudElements.OVERLAY_MESSAGE, () -> active != null && active.actionBar.get());
         hide(VanillaHudElements.TITLE_AND_SUBTITLE, () -> active != null && active.titles.get());
         hide(VanillaHudElements.SCOREBOARD, () -> active != null && active.scoreboard.get());
         hide(VanillaHudElements.SUBTITLES, () -> active != null && active.subtitles.get());
      }
   }

   private static void hide(Identifier element, BooleanSupplier hidden) {
      HudElementRegistry.replaceElement(element, original -> context -> {
         net.minecraft.client.DeltaTracker tickCounter = context.deltaTracker();
         if (hidden.getAsBoolean()) {
            EffectProbe.hit("Vanilla HUD");
         } else {
            original.extractRenderState(context);
         }
      });
   }

   @Override
   protected void onEnable() {
      active = this;
   }

   @Override
   protected void onDisable() {
      active = null;
   }
}
