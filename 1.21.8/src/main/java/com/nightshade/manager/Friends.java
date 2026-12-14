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
         com.nightshade.cosmetic.CloudSync.friendsChanged();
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

   // ---- 1.54: which server friends are on, join them, invite them ----

   public record Status(String name, boolean online, String address) {
   }

   public record Invite(String from, String address, long at) {
   }

   private static volatile Map<String, Friends.Status> statuses = Map.of();
   private static final List<Friends.Invite> invites = new ArrayList<>();
   private static final long INVITE_MS = 600000L;

   /** What the server knows about a mutual friend, or null if they aren't one (or aren't on Nightshade). */
   @Nullable
   public static Friends.Status status(String name) {
      return statuses.get(key(name));
   }

   public static void setStatuses(List<Friends.Status> list) {
      Map<String, Friends.Status> m = new java.util.HashMap<>();
      for (Friends.Status s : list) {
         m.put(key(s.name()), s);
      }

      statuses = m;
   }

   public static synchronized boolean shareServer() {
      return data().shareServer;
   }

   public static synchronized void setShareServer(boolean share) {
      data().shareServer = share;
      save();
   }

   /** Why your server isn't shared right now, or null when it is. */
   @Nullable
   public static String notSharingBecause() {
      if (!shareServer()) {
         return "turned off";
      } else {
         return com.nightshade.module.utility.NickHider.nickname() != null ? "Nick Hider is on" : null;
      }
   }

   /** The address friends would use to join you: the server you're on, or your LAN world once it's open to LAN. Empty when there's none. */
   public static String myAddress() {
      Minecraft mc = Minecraft.getInstance();
      if (!mc.isLocalServer()) {
         net.minecraft.client.multiplayer.ServerData s = mc.getCurrentServer();
         return s != null && !s.isRealm() && s.ip != null ? s.ip.trim() : "";
      } else {
         net.minecraft.client.server.IntegratedServer sp = mc.getSingleplayerServer();
         String ip = sp != null && sp.isPublished() ? lanIp() : null;
         return ip == null ? "" : ip + ":" + sp.getPort();
      }
   }

   /** The address to tell friends in the background, or empty when sharing is off. */
   public static String sharedAddress() {
      return notSharingBecause() == null ? myAddress() : "";
   }

   @Nullable
   private static String lanIp() {
      try {
         for (java.net.NetworkInterface ni : java.util.Collections.list(java.net.NetworkInterface.getNetworkInterfaces())) {
            if (ni.isUp() && !ni.isLoopback() && !ni.isVirtual()) {
               for (java.net.InetAddress a : java.util.Collections.list(ni.getInetAddresses())) {
                  if (a instanceof java.net.Inet4Address && a.isSiteLocalAddress()) {
                     return a.getHostAddress();
                  }
               }
            }
         }
      } catch (Exception var4) {
      }

      return null;
   }

   public static boolean sameServer(String address) {
      String mine = myAddress();
      return !mine.isEmpty() && strip(mine).equals(strip(address));
   }

   private static String strip(String a) {
      String s = a.trim().toLowerCase(Locale.ROOT);
      return s.endsWith(":25565") ? s.substring(0, s.length() - 6) : s;
   }

   public static synchronized void invited(String from, String address) {
      invites.removeIf(i -> i.from().equalsIgnoreCase(from));
      invites.add(new Friends.Invite(from, address, System.currentTimeMillis()));
      notice("Friends", from + " invited you to play. Open Friends to join.");
   }

   public static synchronized List<Friends.Invite> invites() {
      long now = System.currentTimeMillis();
      invites.removeIf(i -> now - i.at() > INVITE_MS);
      return List.copyOf(invites);
   }

   public static synchronized void dismissInvite(String from) {
      invites.removeIf(i -> i.from().equalsIgnoreCase(from));
   }

   private static final class Data {
      Map<String, String> friends = new LinkedHashMap<>();
      boolean shareServer = true;
   }
}
