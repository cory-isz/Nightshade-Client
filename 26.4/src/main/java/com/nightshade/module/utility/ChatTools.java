package com.nightshade.module.utility;

import com.nightshade.event.events.WorldChangeEvent;
import com.nightshade.gui.menu.ChatSearchScreen;
import com.nightshade.mixin.accessor.ChatHudAccess;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.ColorSetting;
import com.nightshade.module.setting.ModeSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.module.setting.TextSetting;
import com.nightshade.util.EffectProbe;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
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
   private final BooleanSetting hideJoins = this.add(new BooleanSetting("Hide Join/Leave", "Hide \"joined the game\" and \"left the game\" messages", false));
   private final BooleanSetting hideDeaths = this.add(new BooleanSetting("Hide Deaths", "Hide death messages", false));
   private final BooleanSetting hideAdvancements = this.add(new BooleanSetting("Hide Advancements", "Hide \"has made the advancement\" messages", false));
   private final TextSetting filterWords = this.add(
      new TextSetting("Word Filter", "Words you don't want to see in chat, separated by commas", "", 128)
   );
   private final ModeSetting filterMode = this.add(
         new ModeSetting("Filter Mode", "Replace filtered words with *** or hide the whole message", "Stars", "Stars", "Hide")
      )
      .visibleWhen(() -> !this.filterWords.get().isBlank());
   private final BooleanSetting privateSound = this.add(
      new BooleanSetting("Private Message Sound", "Play a sound when someone messages you privately", true)
   );
   private boolean lastMention;
   private String filterSource;
   private Pattern filterPattern;
   private long lastPing;
   private String lastRaw;
   private int count;

   public ChatTools() {
      super("Chat Tools", "Stacks repeated messages, highlights mentions of your name, filters chat and keeps more chat history", ModuleCategory.UTILITY);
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
            module.lastMention = true;
            long now = System.currentTimeMillis();
            if (module.mentionSound.get() && now - module.lastPing > 1000L) {
               module.lastPing = now;
               mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING, 1.6F, 0.25F));
            }

            int color = module.mentionColor.argb() & 16777215;
            return Component.literal("▌ ").withStyle(s -> s.withColor(color)).append(message);
         }
      } else {
         return message;
      }
   }

   /** Whether the message just passed to mention() mentioned you. Clears itself. */
   public static boolean consumeMention() {
      ChatTools module = active;
      if (module != null && module.lastMention) {
         module.lastMention = false;
         return true;
      } else {
         return false;
      }
   }

   public static void privatePing() {
      ChatTools module = active;
      long now = System.currentTimeMillis();
      if (module != null && module.privateSound.get() && now - module.lastPing > 1000L) {
         module.lastPing = now;
         mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL, 1.2F, 0.25F));
      }
   }

   /** True when a message should not reach chat at all: a hidden message type, or a filtered word in Hide mode. */
   public static boolean hidden(Component message) {
      ChatTools module = active;
      if (module == null) {
         return false;
      }

      // translation keys, not text, so this works in every language
      if (message.getContents() instanceof TranslatableContents tc) {
         String key = tc.getKey();
         if (module.hideJoins.get()
            && (key.equals("multiplayer.player.joined") || key.equals("multiplayer.player.joined.renamed") || key.equals("multiplayer.player.left"))) {
            return true;
         }

         if (module.hideDeaths.get() && key.startsWith("death.")) {
            return true;
         }

         if (module.hideAdvancements.get() && key.startsWith("chat.type.advancement.")) {
            return true;
         }
      }

      Pattern filter = module.filterMode.is("Hide") ? module.filter() : null;
      return filter != null && filter.matcher(message.getString()).find();
   }

   /** Replaces filtered words with stars (Stars mode), keeping colours and click actions. */
   public static Component censor(Component message) {
      ChatTools module = active;
      Pattern filter = module != null && module.filterMode.is("Stars") ? module.filter() : null;
      if (filter == null || !filter.matcher(message.getString()).find()) {
         return message;
      }

      MutableComponent out = Component.empty();
      message.visitUnbounded((style, text) -> {
         out.append(Component.literal(stars(filter, text)).withStyle(style));
         return Optional.empty();
      }, Style.EMPTY);
      // a word split across two differently styled parts survives that: fall back to plain text
      return filter.matcher(out.getString()).find() ? Component.literal(stars(filter, message.getString())).withStyle(message.getStyle()) : out;
   }

   static String stars(Pattern filter, String text) {
      return filter.matcher(text).replaceAll(m -> "*".repeat(m.group().length()));
   }

   /** Whole words only, any case: "ass" filters "ass" but not "class". Null when the list is empty. */
   private Pattern filter() {
      String src = this.filterWords.get();
      if (!src.equals(this.filterSource)) {
         this.filterPattern = compileFilter(src);
         this.filterSource = src;
      }

      return this.filterPattern;
   }

   static Pattern compileFilter(String src) {
      List<String> parts = new ArrayList<>();

      for (String w : src.split(",")) {
         if (!w.isBlank()) {
            parts.add(Pattern.quote(w.trim()));
         }
      }

      return parts.isEmpty() ? null : Pattern.compile("(?iu)(?<![\\p{L}\\p{N}_])(?:" + String.join("|", parts) + ")(?![\\p{L}\\p{N}_])");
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
