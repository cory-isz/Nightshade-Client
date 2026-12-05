package com.nightshade.module.pvp;

import com.nightshade.cosmetic.PetMood;
import com.nightshade.event.events.TickEvent;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.ModeSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.util.EffectProbe;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;

public final class AutoGG extends Module {
   private static AutoGG instance;
   private static final Pattern[] END_PATTERNS = new Pattern[]{
      Pattern.compile("^\\s*winners?\\s*[:-]", 2),
      Pattern.compile("^\\s*(1st|first) killer\\s*[:-]", 2),
      Pattern.compile("\\b(won|wins) the (game|match|round)\\b", 2),
      Pattern.compile("^\\s*(victory|you won|you win|game over)!?\\s*$", 2),
      Pattern.compile("^\\s*winning team\\s*[:-]", 2),
      Pattern.compile("^\\s*reward summary\\s*$", 2)
   };
   private final ModeSetting message = this.add(new ModeSetting("Message", "What to say", "gg", "gg", "GG", "gg wp", "Good game"));
   private final NumberSetting delay = this.add(new NumberSetting("Delay", "Seconds to wait before sending", 1.0, 0.0, 5.0, 0.5, "s"));
   private final NumberSetting cooldown = this.add(new NumberSetting("Cooldown", "Minimum seconds between messages", 15.0, 5.0, 60.0, 5.0, "s"));
   private long lastSent;
   private int sendInTicks = -1;

   public AutoGG() {
      super("Auto GG", "Says gg when a minigame round ends", ModuleCategory.PVP);
      instance = this;
      this.listen(TickEvent.Post.class, event -> this.tick());
   }

   public static boolean isGameEnd(String line) {
      String plain = line.replaceAll("§.", "").trim();
      if (!plain.isEmpty() && plain.length() <= 120 && !plain.startsWith("<")) {
         for (Pattern pattern : END_PATTERNS) {
            if (pattern.matcher(plain).find()) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public static void onChat(Component message) {
      AutoGG gg = instance;
      if (gg != null && gg.isEnabled() && !mc.isLocalServer() && mc.getConnection() != null) {
         if (gg.sendInTicks < 0 && System.currentTimeMillis() - gg.lastSent > gg.cooldown.get() * 1000.0 && isGameEnd(message.getString())) {
            gg.sendInTicks = (int)Math.round(gg.delay.get() * 20.0);
         }
      }
   }

   private void tick() {
      if (this.sendInTicks >= 0) {
         if (this.sendInTicks-- == 0) {
            if (mc.getConnection() != null && !mc.isLocalServer()) {
               mc.getConnection().sendChat(this.message.get());
               EffectProbe.hit("Auto GG");
               PetMood.cheer();
               PetMood.cheer();
               this.lastSent = System.currentTimeMillis();
            }

            this.sendInTicks = -1;
         }
      }
   }

   @Override
   protected void onDisable() {
      this.sendInTicks = -1;
   }
}
