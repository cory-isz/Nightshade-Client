package com.nightshade.module.utility;

import com.nightshade.event.events.WorldChangeEvent;
import com.nightshade.gui.menu.ChatSearchScreen;
import com.nightshade.mixin.accessor.ChatHudAccess;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.ColorSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.module.setting.TextSetting;
import com.nightshade.util.EffectProbe;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

public final class ChatTools extends Module {
   private static volatile ChatTools active;
   private final BooleanSetting stack = this.add(new BooleanSetting("Stack Repeats", "Merge identical consecutive messages into one line with a counter", true));
   private final BooleanSetting mentions = this.add(
      new BooleanSetting("Highlight Mentions", "Mark messages that mention your name (or your Nick Hider name)", true)
   );
   private final BooleanSetting mentionSound = this.add(new BooleanSetting("Mention Sound", "Play a ping when someone mentions you", true))
      .visibleWhen(this.mentions::get);
   private final ColorSetting mentionColor = this.add(new ColorSetting("Mention Color", "Colour of the mention marker", -14249))
      .visibleWhen(this.mentions::get);
   private final TextSetting extraWords = this.add(
         new TextSetting("Extra Words", "More words that count as a mention, separated by commas (e.g. your clan tag)", "", 64)
      )
      .visibleWhen(this.mentions::get);
   private final NumberSetting history = this.add(
      new NumberSetting("Chat History", "How many messages chat keeps (vanilla keeps 100)", 500.0, 100.0, 2000.0, 100.0, "")
   );
   private final BooleanSetting tabs = this.add(
      new BooleanSetting("Chat Tabs", "All, Party, Private and Server tabs above the chat box, with unread counts", true)
   );
   private final BooleanSetting keep = this.add(
      new BooleanSetting("Keep Chat On Rejoin", "Bring back your chat from last time when you rejoin a server", true)
   );
   private long lastPing;
   private String lastRaw;
   private int count;

   public ChatTools() {
      super("Chat Tools", "Stacks repeated messages, highlights mentions of your name and keeps more chat history", ModuleCategory.UTILITY);
      this.enabledByDefault();
      this.listen(WorldChangeEvent.class, event -> {
         this.lastRaw = null;
         this.count = 0;
      });
   }

   @Override
   protected void onEnable() {
      active = this;
   }

   @Override
   protected void onDisable() {
      active = null;
      this.lastRaw = null;
   }

   public static void openSearch() {
      mc.gui.setScreen(new ChatSearchScreen(mc.gui.screen()));
   }

   public static boolean tabsOn() {
      ChatTools module = active;
      return module != null && module.tabs.get();
   }

   public static boolean keepOnRejoin() {
      ChatTools module = active;
      return module != null && module.keep.get();
   }

   public static int historyLimit() {
      ChatTools module = active;
      return module == null ? 100 : module.history.intValue();
   }

   public static Component mention(Component message) {
      ChatTools module = active;
      if (module != null && module.mentions.get() && mc.player != null) {
         String text = message.getString();
         String lower = text.toLowerCase(Locale.ROOT);
         List<String> words = new ArrayList<>();
         words.add(mc.getUser().getName());
         String nick = NickHider.nickname();
         if (nick != null && !nick.isBlank()) {
            words.add(nick);
         }

         for (String w : module.extraWords.get().split(",")) {
            if (!w.isBlank()) {
               words.add(w.trim());
            }
         }

         for (String wx : words.subList(0, Math.min(2, words.size()))) {
            String wl = wx.toLowerCase(Locale.ROOT);
            if (lower.startsWith("<" + wl + ">") || lower.startsWith(wl + ":") || lower.startsWith("[" + wl + "]")) {
               return message;
            }
         }

         boolean hit = false;

         for (String wxx : words) {
            String wl = wxx.toLowerCase(Locale.ROOT);

            for (int i = lower.indexOf(wl); i >= 0 && !hit; i = lower.indexOf(wl, i + 1)) {
               boolean startOk = i == 0 || !Character.isLetterOrDigit(lower.charAt(i - 1)) && lower.charAt(i - 1) != '_';
               int end = i + wl.length();
               boolean endOk = end >= lower.length() || !Character.isLetterOrDigit(lower.charAt(end)) && lower.charAt(end) != '_';
               hit = startOk && endOk;
            }

            if (hit) {
               break;
            }
         }

         if (!hit) {
            return message;
         } else {
            EffectProbe.hit("Chat Tools");
            long now = System.currentTimeMillis();
            if (module.mentionSound.get() && now - module.lastPing > 1000L) {
               module.lastPing = now;
               mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING, 1.6F));
            }

            int color = module.mentionColor.argb() & 16777215;
            return Component.literal("▌ ").withStyle(s -> s.withColor(color)).append(message);
         }
      } else {
         return message;
      }
   }

   public static Component stack(ChatComponent hud, Component message) {
      ChatTools module = active;
      if (module != null && module.stack.get()) {
         String raw = message.getString();
         List<GuiMessage> messages = ((ChatHudAccess)hud).nightshade$getMessages();
         if (raw.equals(module.lastRaw) && !messages.isEmpty()) {
            module.count++;
            EffectProbe.hit("Chat Tools");
            messages.remove(0);
            ((ChatHudAccess)hud).nightshade$refresh();
            return message.copy().append(Component.literal(" [x" + module.count + "]").withStyle(ChatFormatting.GRAY));
         } else {
            module.lastRaw = raw;
            module.count = 1;
            return message;
         }
      } else {
         return message;
      }
   }
}
