package com.nightshade.manager;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.nightshade.NightshadeClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

public final class Friends {
   public static final int MAX_FRIENDS = 200;
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static Friends.Data data;
   private static final Set<String> present = new LinkedHashSet<>();
   private static boolean connected;
   private static final java.util.Map<String, Long> lastSeen = new java.util.HashMap<>();
   private static final List<String> joinBatch = new ArrayList<>();
   private static long joinWindowEnds;
   private static int tickCounter;
   public static volatile String lastNoticeForTest;
   public static final Set<String> extraOnlineForTest = new LinkedHashSet<>();

   private Friends() {
   }

   static String key(String name) {
      return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
   }

   private static Path file() {
      return FabricLoader.getInstance().getConfigDir().resolve("nightshade").resolve("friends.json");
   }

   private static synchronized Friends.Data data() {
      if (data == null) {
         try {
            data = Files.exists(file()) ? (Friends.Data)GSON.fromJson(Files.readString(file(), StandardCharsets.UTF_8), Friends.Data.class) : null;
         } catch (Exception var1) {
            data = null;
         }

         if (data == null) {
            data = new Friends.Data();
         }

         if (data.friends == null) {
            data.friends = new LinkedHashMap<>();
         }
      }

      return data;
   }

   private static synchronized void save() {
      try {
         Files.createDirectories(file().getParent());
         Path tmp = file().resolveSibling("friends.json.tmp");
         Files.writeString(tmp, GSON.toJson(data()), StandardCharsets.UTF_8);
         Files.move(tmp, file(), StandardCopyOption.REPLACE_EXISTING);
      } catch (Exception var1) {
      }
   }

   public static synchronized boolean isFriend(String name) {
      return data().friends.containsKey(key(name));
   }

   public static synchronized boolean setFriend(String name, boolean friend) {
      String k = key(name);
      if (k.isEmpty()) {
         return false;
      } else {
         if (friend) {
            if (!data().friends.containsKey(k) && data().friends.size() >= 200) {
               return false;
            }

            data().friends.put(k, name.trim());
            present.add(k);
         } else {
            data().friends.remove(k);
         }

         save();
         return true;
      }
   }

   public static synchronized List<String> all() {
      List<String> out = new ArrayList<>(data().friends.values());
      out.sort(String.CASE_INSENSITIVE_ORDER);
      return out;
   }

   public static Set<String> onlineNames() {
      Set<String> out = new LinkedHashSet<>();
      Minecraft mc = Minecraft.getInstance();
      if (mc.getConnection() != null) {
         for (PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
            out.add(key(nameOf(info)));
         }
      }

      for (String n : extraOnlineForTest) {
         out.add(key(n));
      }

      return out;
   }

   public static String nameOf(PlayerInfo info) {
      return info.getProfile().getName();
   }

   public static synchronized List<String> online() {
      Set<String> here = onlineNames();
      List<String> out = new ArrayList<>();

      for (Entry<String, String> e : data().friends.entrySet()) {
         if (here.contains(e.getKey())) {
            out.add(e.getValue());
         }
      }

      out.sort(String.CASE_INSENSITIVE_ORDER);
      return out;
   }

   public static void tick(Minecraft mc) {
      if (++tickCounter % 20 == 0) {
         boolean now = mc.getConnection() != null && mc.player != null;
         if (!now) {
            connected = false;
            present.clear();
            joinBatch.clear();
         } else {
            check(!connected);
            connected = true;
         }
      }
   }

   static synchronized void check(boolean joined) {
      Set<String> here = onlineNames();
      String self = Minecraft.getInstance().player == null ? "" : key(nameOf(Minecraft.getInstance().player));
      List<String> arrived = new ArrayList<>();

      for (Entry<String, String> e : data().friends.entrySet()) {
         String k = e.getKey();
         if (here.contains(k) && !present.contains(k) && !k.equals(self)) {
            arrived.add(e.getValue());
         }
      }

      long now = System.currentTimeMillis();
      for (String k : present) {
         if (!here.contains(k)) {
            lastSeen.put(k, now);
         }
      }

      present.retainAll(here);
      if (joined) {
         // the tab list fills in over a few seconds after joining: collect those into one notice
         joinWindowEnds = now + 8000L;
      }

      List<String> fresh = new ArrayList<>();
      for (String a : arrived) {
         present.add(key(a));
         Long gone = lastSeen.remove(key(a));
         if (gone == null || now - gone > 60000L) {
            fresh.add(a); // a friend who flickered out of the tab list for under a minute isn't news
         }
      }

      if (now < joinWindowEnds) {
         joinBatch.addAll(fresh);
      } else {
         if (!joinBatch.isEmpty()) {
            notice("Friends", (joinBatch.size() == 1 ? joinBatch.get(0) + " is" : String.join(", ", joinBatch) + " are") + " on this server");
            joinBatch.clear();
         }

         if (!fresh.isEmpty()) {
            notice("Friends", String.join(", ", fresh) + " joined the server");
         }
      }
   }

   private static String nameOf(Player player) {
      return player.getGameProfile().getName();
   }

   private static void notice(String title, String message) {
      lastNoticeForTest = title + ": " + message;

      try {
         NightshadeClient.client().notifications().info(title, message);
      } catch (Exception var3) {
      }
   }

   public static synchronized void resetPresenceForTest() {
      present.clear();
      joinBatch.clear();
      lastSeen.clear();
      joinWindowEnds = 0L;
      connected = false;
   }

   public static void checkForTest(boolean joined) {
      check(joined);
   }

   @Nullable
   public static synchronized String storedName(String name) {
      return data().friends.get(key(name));
   }

   private static final class Data {
      Map<String, String> friends = new LinkedHashMap<>();
   }
}
