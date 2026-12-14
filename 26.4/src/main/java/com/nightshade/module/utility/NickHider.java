package com.nightshade.module.utility;

import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.TextSetting;
import com.nightshade.util.EffectProbe;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

public final class NickHider extends Module {
   private static volatile NickHider active;
   private final TextSetting nick = this.add(new TextSetting("Nick", "The name shown instead of yours", "You", 16));
   private final BooleanSetting chat = this.add(new BooleanSetting("In Chat", "Replace your name in chat messages", true));
   private final BooleanSetting tab = this.add(new BooleanSetting("In Tab List", "Replace your name in the player list", true));
   private final BooleanSetting nametag = this.add(new BooleanSetting("On Name Tag", "Replace your name above your head (F5)", true));

   public NickHider() {
      super("Nick Hider", "Shows a nickname instead of your name in chat, tab and your name tag (only you see it)", ModuleCategory.UTILITY);
   }

   @Override
   protected void onEnable() {
      active = this;
   }

   @Override
   protected void onDisable() {
      active = null;
   }

   public static String nickname() {
      NickHider m = active;
      return m == null ? null : m.nick.get();
   }

   private static String realName() {
      Minecraft mc = Minecraft.getInstance();
      return mc.getUser() == null ? null : mc.getUser().getName();
   }

   public static Component chat(Component message) {
      NickHider m = active;
      return m != null && m.chat.get() ? replace(message, m) : message;
   }

   public static Component tab(Component name) {
      NickHider m = active;
      return m != null && m.tab.get() ? replace(name, m) : name;
   }

   public static Component nametag(Component name) {
      NickHider m = active;
      return m != null && m.nametag.get() ? replace(name, m) : name;
   }

   private static Component replace(Component in, NickHider m) {
      String real = realName();
      String nick = m.nick.get();
      if (in != null && real != null && !real.isEmpty() && !nick.isEmpty() && in.getString().contains(real)) {
         Pattern word = Pattern.compile("(?<![A-Za-z0-9_])" + Pattern.quote(real) + "(?![A-Za-z0-9_])");
         if (!word.matcher(in.getString()).find()) {
            return in;
         } else {
            String safeNick = Matcher.quoteReplacement(nick);
            MutableComponent out = Component.empty();
            in.visitUnbounded((style, text) -> {
               out.append(Component.literal(word.matcher(text).replaceAll(safeNick)).withStyle(style));
               return Optional.empty();
            }, Style.EMPTY);
            EffectProbe.hit("Nick Hider");
            return out;
         }
      } else {
         return in;
      }
   }
}
