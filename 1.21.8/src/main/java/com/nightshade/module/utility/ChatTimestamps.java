package com.nightshade.module.utility;

import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.ColorSetting;
import com.nightshade.module.setting.ModeSetting;
import com.nightshade.util.EffectProbe;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public final class ChatTimestamps extends Module {
   private static volatile ChatTimestamps active;
   private static final DateTimeFormatter H24 = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);
   private static final DateTimeFormatter H24S = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ROOT);
   private static final DateTimeFormatter H12 = DateTimeFormatter.ofPattern("h:mm a", Locale.ROOT);
   private static final DateTimeFormatter H12S = DateTimeFormatter.ofPattern("h:mm:ss a", Locale.ROOT);
   private final ModeSetting format = this.add(new ModeSetting("Format", "Clock format", "24h", "24h", "12h"));
   private final BooleanSetting seconds = this.add(new BooleanSetting("Seconds", "Include seconds", false));
   private final ColorSetting color = this.add(new ColorSetting("Color", "Timestamp colour", -7700560));

   public ChatTimestamps() {
      super("Chat Timestamps", "Adds the time to chat messages", ModuleCategory.UTILITY);
   }

   @Override
   protected void onEnable() {
      active = this;
   }

   @Override
   protected void onDisable() {
      active = null;
   }

   public static Component decorate(Component message) {
      ChatTimestamps module = active;
      if (module == null) {
         return message;
      } else {
         DateTimeFormatter formatter = module.format.is("24h") ? (module.seconds.get() ? H24S : H24) : (module.seconds.get() ? H12S : H12);
         MutableComponent prefix = Component.literal("[" + LocalTime.now().format(formatter) + "] ")
            .withStyle(style -> style.withColor(module.color.argb() & 16777215));
         EffectProbe.hit("Chat Timestamps");
         return prefix.append(message);
      }
   }
}
