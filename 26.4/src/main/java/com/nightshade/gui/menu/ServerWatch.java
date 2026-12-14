package com.nightshade.gui.menu;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.nightshade.NightshadeClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.client.multiplayer.ServerData.State;
import net.minecraft.client.multiplayer.ServerData.Type;
import org.jetbrains.annotations.Nullable;

public final class ServerWatch {
   public static final long INTERVAL_MS = 300000L;
   public static final long KEEP_MS = 86400000L;
   private static final long MIN_GAP_MS = 60000L;
   private static final long PING_TIMEOUT_MS = 10000L;
   private static final int MAX_SERVERS = 80;
   private static final Gson GSON = new GsonBuilder().create();
   private static ServerWatch.Data data;
   private static final List<ServerWatch.Pending> pending = new ArrayList<>();
   private static final Set<String> wasOffline = new LinkedHashSet<>();
   private static ServerStatusPinger pinger;
   private static long lastRound;
   private static long dirtyAt;
   public static Long intervalForTest;
   private static int alerts;

   private ServerWatch() {
   }

   static String key(String ip) {
      return ip == null ? "" : ip.trim().toLowerCase(Locale.ROOT);
   }

   private static Path file() {
      return FabricLoader.getInstance().getConfigDir().resolve("nightshade").resolve("server-watch.json");
   }

   private static synchronized ServerWatch.Data data() {
      if (data == null) {
         try {
            data = Files.exists(file()) ? (ServerWatch.Data)GSON.fromJson(Files.readString(file(), StandardCharsets.UTF_8), ServerWatch.Data.class) : null;
         } catch (Exception var3) {
            data = null;
         }

         if (data == null) {
            data = new ServerWatch.Data();
         }

         if (data.watched == null) {
            data.watched = new LinkedHashMap<>();
         }

         if (data.history == null) {
            data.history = new LinkedHashMap<>();
         }

         for (String ip : data.watched.keySet()) {
            List<long[]> h = data.history.get(ip);
            if (h != null && !h.isEmpty() && h.get(h.size() - 1)[1] < 0L) {
               wasOffline.add(ip);
            }
         }
      }

      return data;
   }

   private static synchronized void save() {
      try {
         Files.createDirectories(file().getParent());
         Files.writeString(file(), GSON.toJson(data()), StandardCharsets.UTF_8);
      } catch (Exception var1) {
      }

      dirtyAt = 0L;
   }

   public static synchronized boolean watched(String ip) {
      return data().watched.containsKey(key(ip));
   }

   public static synchronized void setWatched(String ip, String name, boolean watch) {
      String k = key(ip);
      if (watch) {
         data().watched.put(k, name != null && !name.isBlank() ? name : ip);
         lastRound = 0L;
      } else {
         data().watched.remove(k);
         wasOffline.remove(k);
      }

      save();
   }

   public static synchronized Map<String, String> watchedServers() {
      return Map.copyOf(data().watched);
   }

   public static synchronized List<ServerWatch.Sample> history(String ip) {
      List<ServerWatch.Sample> out = new ArrayList<>();

      for (long[] s : data().history.getOrDefault(key(ip), List.of())) {
         out.add(new ServerWatch.Sample(s[0], (int)s[1]));
      }

      return out;
   }

   public static synchronized void record(String ip, int players, long now) {
      String k = key(ip);
      if (!k.isEmpty()) {
         ServerWatch.Data d = data();
         List<long[]> h = d.history.computeIfAbsent(k, x -> new ArrayList<>());
         boolean latest = h.isEmpty() || now >= h.get(h.size() - 1)[0] - 60000L;
         int at = h.size();

         while (at > 0 && ((long[])h.get(at - 1))[0] > now) {
            at--;
         }

         if (at > 0 && Math.abs(now - h.get(at - 1)[0]) < 60000L) {
            h.get(at - 1)[1] = players;
         } else if (at < h.size() && Math.abs(h.get(at)[0] - now) < 60000L) {
            h.get(at)[1] = players;
         } else {
            h.add(at, new long[]{now, players});
         }

         long newest = h.get(h.size() - 1)[0];
         h.removeIf(s -> newest - s[0] > 86400000L);
         if (d.history.size() > 80) {
            String oldest = null;
            long oldestTime = Long.MAX_VALUE;

            for (Entry<String, List<long[]>> e : d.history.entrySet()) {
               long t = e.getValue().isEmpty() ? 0L : e.getValue().get(e.getValue().size() - 1)[0];
               if (!d.watched.containsKey(e.getKey()) && t < oldestTime) {
                  oldest = e.getKey();
                  oldestTime = t;
               }
            }

            if (oldest != null) {
               d.history.remove(oldest);
            }
         }

         if (latest && d.watched.containsKey(k)) {
            if (players < 0) {
               wasOffline.add(k);
            } else if (wasOffline.remove(k)) {
               alert(d.watched.get(k), players);
            }
         }

         if (dirtyAt == 0L) {
            dirtyAt = now;
         }
      }
   }

   private static void alert(String name, int players) {
      NightshadeClient.client()
         .notifications()
         .success("Server online", name + " is back online" + (players > 0 ? " - " + String.format(Locale.ROOT, "%,d", players) + " playing" : ""));
      alerts++;
   }

   @Nullable
   public static ServerWatch.Sample peak(List<ServerWatch.Sample> h) {
      ServerWatch.Sample best = null;

      for (ServerWatch.Sample s : h) {
         if (s.players() >= 0 && (best == null || s.players() > best.players())) {
            best = s;
         }
      }

      return best;
   }

   static synchronized void track(ServerData d) {
      if (d.ip != null && !d.ip.isBlank()) {
         pending.add(new ServerWatch.Pending(d, key(d.ip), System.currentTimeMillis()));
      }
   }

   public static void tick(Minecraft mc) {
      long now = System.currentTimeMillis();
      synchronized (ServerWatch.class) {
         ServerWatch.Data d = data();
         long interval = intervalForTest != null ? intervalForTest : 300000L;
         if (!d.watched.isEmpty() && now - lastRound >= interval) {
            lastRound = now;
            if (pinger == null) {
               pinger = new ServerStatusPinger();
            }

            for (Entry<String, String> e : d.watched.entrySet()) {
               ServerData sd = new ServerData(e.getValue(), e.getKey(), Type.OTHER);
               ServersScreen.ping(pinger, sd);
            }
         }

         Iterator<ServerWatch.Pending> it = pending.iterator();

         while (it.hasNext()) {
            ServerWatch.Pending p = it.next();
            ServerData sd = p.data();
            boolean done = sd.state() == State.SUCCESSFUL || sd.state() == State.INCOMPATIBLE;
            if (done && sd.players != null && sd.ping >= 0L) {
               record(p.key(), sd.players.online(), now);
               it.remove();
            } else if (sd.state() == State.UNREACHABLE || now - p.started() > 10000L) {
               record(p.key(), -1, now);
               it.remove();
            }
         }

         if (dirtyAt != 0L && now - dirtyAt > 5000L) {
            save();
         }
      }

      if (pinger != null) {
         pinger.tick();
      }
   }

   public static int alertsForTest() {
      return alerts;
   }

   public static synchronized void resetForTest() {
      data = new ServerWatch.Data();
      pending.clear();
      wasOffline.clear();
      alerts = 0;
      lastRound = 0L;
      save();
   }

   public static synchronized int pendingForTest() {
      return pending.size();
   }

   private static final class Data {
      Map<String, String> watched = new LinkedHashMap<>();
      Map<String, List<long[]>> history = new LinkedHashMap<>();
   }

   private record Pending(ServerData data, String key, long started) {
   }

   public record Sample(long time, int players) {
   }
}
