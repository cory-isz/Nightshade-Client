package com.nightshade.module.pvp;

import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.ModeSetting;
import com.nightshade.util.EffectProbe;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

public final class HealthTags extends Module {
   private static volatile HealthTags active;
   private final BooleanSetting playersOnly = this.add(new BooleanSetting("Players Only", "Only players (not mobs with name tags)", true));
   private final ModeSetting format = this.add(new ModeSetting("Format", "Health as a number or in hearts", "Health", "Health", "Hearts", "Percent"));

   public HealthTags() {
      super("Health Tags", "Shows players' health next to their name tag", ModuleCategory.PVP);
   }

   @Override
   protected void onEnable() {
      active = this;
   }

   @Override
   protected void onDisable() {
      active = null;
   }

   public static Component decorate(LivingEntity entity, Component nameTag) {
      HealthTags m = active;
      if (m != null && nameTag != null && (!m.playersOnly.get() || entity instanceof Player)) {
         float hp = entity.getHealth() + entity.getAbsorptionAmount();
         float max = Math.max(1.0F, entity.getMaxHealth());
         float frac = Math.min(1.0F, entity.getHealth() / max);
         ChatFormatting color = frac > 0.66F ? ChatFormatting.GREEN : (frac > 0.33F ? ChatFormatting.YELLOW : ChatFormatting.RED);
         String out = m.format.get();

         String text = switch (out) {
            case "Hearts" -> String.format(Locale.ROOT, "%.1f ❤", hp / 2.0F);
            case "Percent" -> Math.round(frac * 100.0F) + "%";
            default -> String.format(Locale.ROOT, "%.1f ❤", hp);
         };
         EffectProbe.hit("Health Tags");
         return nameTag.copy().append(Component.literal(" " + text).withStyle(color));
      } else {
         return nameTag;
      }
   }
}
