package com.nightshade.module.utility;

import com.nightshade.NightshadeClient;
import com.nightshade.gui.GuiDraw;
import com.nightshade.gui.NsScreen;
import com.nightshade.mixin.accessor.ChatHudAccess;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterInit;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterExtract;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Chat tabs (All / Party / Private / Mentions / Server) with unread counts, right-click to copy a line, and chat kept when you rejoin a server. */
public final class ChatTabs {
   public enum Tab {
      ALL("All"),
      PARTY("Party"),
      PRIVATE("Private"),
      MENTIONS("Mentions"),
      SERVER("Server");

      final String label;

      Tab(String label) {
         this.label = label;
      }
   }

   private static final Pattern PRIVATE = Pattern.compile(
      "(?i)^(\\[?(from|to) [^\\s:]{1,24}\\]?:|[^\\s]{1,24} whispers( to you)?:|you whisper to |\\[?[^\\s\\]]{1,24} -> (me|you)\\]?|\\[?(me|you) -> [^\\s\\]]{1,24}\\]?|\\[(msg|pm|dm)\\])"
   );
   private static final Pattern PARTY = Pattern.compile("(?i)^(\\[?party\\]?\\s*(>|»|:|\\|)|\\(party\\)|p\\s*>|\\[p\\]|party chat)");
   /** "<Name> hi", "[Rank] Name: hi", "Name » hi": a player talking, not the server. */
   private static final Pattern PLAYER = Pattern.compile("^(\\[[^\\]]{1,24}\\]\\s*)*<?[~*]?[A-Za-z0-9_]{2,16}>?\\s*(:|»|>|\\|)\\s");
   /** A private message someone sent you (not one you sent). */
   private static final Pattern INCOMING = Pattern.compile(
      "(?i)^(\\[?from [^\\s:]{1,24}\\]?:|[^\\s]{1,24} whispers( to you)?:|\\[?[^\\s\\]]{1,24} -> (me|you)\\]?)"
   );
   static final int MAX_MENTIONS = 50;
   /** The last 50 lines that mentioned you, newest first (the lines as shown in chat). */
   private static final ArrayDeque<Component> MENTIONED = new ArrayDeque<>();
   private static final Map<Component, Tab> TAGS = Collections.synchronizedMap(new WeakHashMap<>());
   private static final Map<String, List<GuiMessage>> SAVED = new LinkedHashMap<>(16, 0.75F, true) {
      protected boolean removeEldestEntry(Map.Entry<String, List<GuiMessage>> eldest) {
         return this.size() > 10;
      }
   };
   private static final int[] UNREAD = new int[Tab.values().length];
   private static final List<Object[]> RECTS = new ArrayList<>();
   private static Tab current = Tab.ALL;
   private static String lastKey;
   private static boolean away = true;

   private ChatTabs() {
   }

   static Tab classify(String text) {
      String t = text.strip();
      if (PRIVATE.matcher(t).find()) {
         return Tab.PRIVATE;
      } else if (PARTY.matcher(t).find()) {
         return Tab.PARTY;
      } else {
         return PLAYER.matcher(t).find() ? Tab.ALL : Tab.SERVER;
      }
   }

   /** Called for every chat line as it arrives: raw is the text before timestamps or mention marks, shown is what goes into chat. */
   public static void tag(Component raw, Component shown) {
      String text = raw.getString();
      Tab t = classify(text);
      TAGS.put(shown, t);
      boolean mentioned = ChatTools.consumeMention();
      if (mentioned) {
         synchronized (MENTIONED) {
            MENTIONED.addFirst(shown);
            if (MENTIONED.size() > MAX_MENTIONS) {
               MENTIONED.removeLast();
            }
         }
      }

      if (t == Tab.PRIVATE && INCOMING.matcher(text.strip()).find()) {
         ChatTools.privatePing();
      }

      if (current != Tab.ALL && t != current) {
         // on All you've seen everything, so only count while another tab is open
         UNREAD[Tab.ALL.ordinal()]++;
         if (t != Tab.ALL) {
            UNREAD[t.ordinal()]++;
         }
      }

      if (mentioned && current != Tab.ALL && current != Tab.MENTIONS) {
         UNREAD[Tab.MENTIONS.ordinal()]++;
      }
   }

   /** Whether a chat line belongs in the tab being viewed. */
   public static boolean shows(Component content) {
      if (current == Tab.ALL || !ChatTools.tabsOn()) {
         return true;
      } else if (current == Tab.MENTIONS) {
         synchronized (MENTIONED) {
            for (Component c : MENTIONED) {
               if (c == content) {
                  return true;
               }
            }

            return false;
         }
      } else {
         return TAGS.get(content) == current;
      }
   }

   public static void select(Tab tab) {
      current = tab;
      UNREAD[tab.ordinal()] = 0;
      ChatComponent chat = Minecraft.getInstance().gui.hud.getChat();
      ((ChatHudAccess)chat).nightshade$refresh();
   }

   public static Tab current() {
      return current;
   }

   // ---- keep chat when you rejoin ----

   private static String serverKey(Minecraft mc) {
      if (mc.getConnection() == null || mc.player == null) {
         return null;
      } else if (mc.getCurrentServer() != null) {
         return mc.getCurrentServer().ip.toLowerCase(Locale.ROOT);
      } else {
         return mc.getSingleplayerServer() != null ? "sp:" + mc.getSingleplayerServer().getWorldData().getLevelName() : null;
      }
   }

   public static void tick(Minecraft mc) {
      String key = serverKey(mc);
      if (key == null) {
         away = true;
      } else if (away || !key.equals(lastKey)) {
         away = false;
         lastKey = key;
         List<GuiMessage> old = SAVED.remove(key);
         if (old != null && ChatTools.keepOnRejoin()) {
            ChatComponent chat = mc.gui.hud.getChat();
            List<GuiMessage> all = ((ChatHudAccess)chat).nightshade$getMessages();
            // all is newest-first, so last visit's messages go after whatever arrived while joining
            all.addAll(old);

            while (all.size() > ChatTools.historyLimit()) {
               all.remove(all.size() - 1);
            }

            ((ChatHudAccess)chat).nightshade$refresh();
         }
      }
   }

   /** The game clears chat (with sent history) when you leave a server: remember it for that server first. */
   public static void beforeClear(ChatComponent chat, boolean leaving) {
      if (leaving && lastKey != null && ChatTools.keepOnRejoin()) {
         List<GuiMessage> all = ((ChatHudAccess)chat).nightshade$getMessages();
         if (!all.isEmpty()) {
            SAVED.put(lastKey, new ArrayList<>(all));
         }
      }
   }

   // ---- tab bar and right-click copy in the chat screen ----

   public static void register() {
      ScreenEvents.AFTER_INIT.register((AfterInit)(client, screen, w, h) -> {
         if (screen instanceof ChatScreen) {
            ScreenEvents.afterExtract(screen).register((AfterExtract)(s, ctx, mouseX, mouseY, delta) -> render(ctx, s.height, mouseX, mouseY));
            ScreenMouseEvents.allowMouseClick(screen).register((s, click) -> !click(click.x(), click.y(), NsScreen.glfwButton(click.button()), s.height));
         }
      });
   }

   static void render(GuiGraphicsExtractor ctx, int height, int mouseX, int mouseY) {
      RECTS.clear();
      if (!ChatTools.tabsOn()) {
         return;
      }

      int x = 2;
      int y = height - 28;

      for (Tab t : Tab.values()) {
         int n = UNREAD[t.ordinal()];
         String label = n > 0 ? t.label + " " + Math.min(99, n) : t.label;
         int w = GuiDraw.pillWidth(label);
         boolean active = t == current;
         boolean hov = RenderUtil.isHovered(mouseX, mouseY, x, y, x + w, y + 12);
         GuiDraw.pill(ctx, x, y, label, 12, hov, active ? -1 : (n > 0 ? -14249 : Theme.TEXT_MUTED), active ? ColorUtil.withAlpha(Theme.accent(), 170) : -1442840576);
         RECTS.add(new Object[]{t, x, x + w});
         x += w + 3;
      }

      String search = "Search";
      int w = GuiDraw.pillWidth(search);
      GuiDraw.pill(ctx, x + 4, y, search, 12, RenderUtil.isHovered(mouseX, mouseY, x + 4, y, x + 4 + w, y + 12), Theme.TEXT_MUTED, -1442840576);
      RECTS.add(new Object[]{null, x + 4, x + 4 + w});
   }

   /** True when the click was ours (a tab, the search pill, or a right-click copy). */
   static boolean click(double mouseX, double mouseY, int button, int height) {
      int y = height - 28;
      if (mouseY >= y && mouseY < y + 12) {
         for (Object[] r : RECTS) {
            if (mouseX >= (int)r[1] && mouseX < (int)r[2]) {
               if (r[0] == null) {
                  ChatTools.openSearch();
               } else {
                  select((Tab)r[0]);
               }

               return true;
            }
         }
      }

      return button == 1 && copyLineAt(mouseX, mouseY, height);
   }

   private static boolean copyLineAt(double mouseX, double mouseY, int height) {
      Minecraft mc = Minecraft.getInstance();
      ChatComponent chat = mc.gui.hud.getChat();
      double scale = mc.options.chatScale().get();
      int lineH = (int)(9.0 * (mc.options.chatLineSpacing().get() + 1.0));
      int bottom = (int)Math.floor((height - 40) / scale);
      double cx = mouseX / scale - 4.0;
      double cy = mouseY / scale;
      if (cx < 0.0 || cx > ChatComponent.getWidth(mc.options.chatWidth().get()) + 8 || cy > bottom || lineH <= 0) {
         return false;
      }

      int row = (int)((bottom - cy) / lineH);
      List<GuiMessage.Line> lines = ((ChatHudAccess)chat).nightshade$getLines();
      int index = row + ((ChatHudAccess)chat).nightshade$getScroll();
      if (row < 0 || row >= chat.getLinesPerPage() || index < 0 || index >= lines.size()) {
         return false;
      }

      String text = messageText(lines, index);
      if (text.isBlank()) {
         return false;
      }

      mc.keyboardHandler.setClipboard(text);
      NightshadeClient.client().notifications().info("Chat", "Copied: " + (text.length() > 40 ? text.substring(0, 40) + "..." : text));
      return true;
   }

   /** The whole message a wrapped line belongs to. Lines are newest-first; a message's last line has endOfEntry set. */
   static String messageText(List<GuiMessage.Line> lines, int index) {
      int start = index;

      while (start > 0 && !lines.get(start).endOfEntry()) {
         start--;
      }

      int end = index;

      while (end + 1 < lines.size() && !lines.get(end + 1).endOfEntry()) {
         end++;
      }

      StringBuilder out = new StringBuilder();

      for (int i = end; i >= start; i--) {
         out.append(plain(lines.get(i).content())).append(' ');
      }

      String s = out.toString().replaceAll(" {2,}", " ").strip();
      return s.startsWith("▌ ") ? s.substring(2) : s;
   }

   private static String plain(FormattedCharSequence seq) {
      StringBuilder sb = new StringBuilder();
      seq.accept((i, style, cp) -> {
         sb.appendCodePoint(cp);
         return true;
      });
      return sb.toString();
   }
}
