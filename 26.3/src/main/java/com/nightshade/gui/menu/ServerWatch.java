package com.nightshade.gui.menu;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.nightshade.NightshadeClient;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import org.jetbrains.annotations.Nullable;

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

/**
 * Server Watch: remembers how many players each server had (every time it is pinged, and every 5 minutes for watched
 * servers in the background) for the player-count graph, and tells you when a watched server comes back online.
 */
public final class ServerWatch {
    /** One sample: when (ms) and how many players were online (-1 = offline). */
    public record Sample(long time, int players) {
    }

    private static final class Data {
        Map<String, String> watched = new LinkedHashMap<>(); // ip -> name
        Map<String, List<long[]>> history = new LinkedHashMap<>(); // ip -> [time, players]
    }

    private record Pending(ServerData data, String key, long started) {
    }

    public static final long INTERVAL_MS = 5 * 60_000L;
    public static final long KEEP_MS = 24 * 3_600_000L;
    private static final long MIN_GAP_MS = 60_000L;      // at most one sample a minute per server
    private static final long PING_TIMEOUT_MS = 10_000L;
    private static final int MAX_SERVERS = 80;
    private static final Gson GSON = new GsonBuilder().create();

    private static Data data;
    private static final List<Pending> pending = new ArrayList<>();
    private static final Set<String> wasOffline = new LinkedHashSet<>();
    private static ServerStatusPinger pinger;
    private static long lastRound;
    private static long dirtyAt;
    /** Test hook: sample interval override (ms). */
    public static Long intervalForTest;

    private ServerWatch() {
    }

    static String key(String ip) {
        return ip == null ? "" : ip.trim().toLowerCase(Locale.ROOT);
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("nightshade").resolve("server-watch.json");
    }

    private static synchronized Data data() {
        if (data == null) {
            try {
                data = Files.exists(file()) ? GSON.fromJson(Files.readString(file(), StandardCharsets.UTF_8), Data.class) : null;
            } catch (Exception e) {
                data = null;
            }
            if (data == null) {
                data = new Data();
            }
            if (data.watched == null) {
                data.watched = new LinkedHashMap<>();
            }
            if (data.history == null) {
                data.history = new LinkedHashMap<>();
            }
            // a watched server that was offline when the game closed still counts as offline (so "back online" fires)
            for (String ip : data.watched.keySet()) {
                List<long[]> h = data.history.get(ip);
                if (h != null && !h.isEmpty() && h.get(h.size() - 1)[1] < 0) {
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
        } catch (Exception ignored) {
            // the graph is a nicety; never crash over it
        }
        dirtyAt = 0;
    }

    // ------------------------------------------------------------------ watching

    public static synchronized boolean watched(String ip) {
        return data().watched.containsKey(key(ip));
    }

    public static synchronized void setWatched(String ip, String name, boolean watch) {
        String k = key(ip);
        if (watch) {
            data().watched.put(k, name == null || name.isBlank() ? ip : name);
            lastRound = 0; // ping it soon
        } else {
            data().watched.remove(k);
            wasOffline.remove(k);
        }
        save();
    }

    public static synchronized Map<String, String> watchedServers() {
        return Map.copyOf(data().watched);
    }

    // ------------------------------------------------------------------ history

    public static synchronized List<Sample> history(String ip) {
        List<Sample> out = new ArrayList<>();
        for (long[] s : data().history.getOrDefault(key(ip), List.of())) {
            out.add(new Sample(s[0], (int) s[1]));
        }
        return out;
    }

    /** Records a sample (online player count, or -1 offline) and fires the "back online" alert for watched servers. */
    public static synchronized void record(String ip, int players, long now) {
        String k = key(ip);
        if (k.isEmpty()) {
            return;
        }
        Data d = data();
        List<long[]> h = d.history.computeIfAbsent(k, x -> new ArrayList<>());
        boolean latest = h.isEmpty() || now >= h.get(h.size() - 1)[0] - MIN_GAP_MS; // only the newest sample can trigger an alert
        int at = h.size(); // keep the samples in time order (they normally arrive in order)
        while (at > 0 && h.get(at - 1)[0] > now) {
            at--;
        }
        if (at > 0 && Math.abs(now - h.get(at - 1)[0]) < MIN_GAP_MS) {
            h.get(at - 1)[1] = players; // same minute: keep the newest
        } else if (at < h.size() && Math.abs(h.get(at)[0] - now) < MIN_GAP_MS) {
            h.get(at)[1] = players;
        } else {
            h.add(at, new long[]{now, players});
        }
        long newest = h.get(h.size() - 1)[0];
        h.removeIf(s -> newest - s[0] > KEEP_MS);
        if (d.history.size() > MAX_SERVERS) { // forget the servers not seen for the longest time (never the watched ones)
            String oldest = null;
            long oldestTime = Long.MAX_VALUE;
            for (Map.Entry<String, List<long[]>> e : d.history.entrySet()) {
                long t = e.getValue().isEmpty() ? 0 : e.getValue().get(e.getValue().size() - 1)[0];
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
        if (dirtyAt == 0) {
            dirtyAt = now;
        }
    }

    private static void alert(String name, int players) {
        NightshadeClient.client().notifications().success("Server online",
                name + " is back online" + (players > 0 ? " - " + String.format(Locale.ROOT, "%,d", players) + " playing" : ""));
        alerts++;
    }

    private static int alerts;

    /** Highest player count in the history, and when it was. */
    @Nullable
    public static Sample peak(List<Sample> h) {
        Sample best = null;
        for (Sample s : h) {
            if (s.players() >= 0 && (best == null || s.players() > best.players())) {
                best = s;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ pinging

    /** Called from the server list's own pings: the result is recorded once it arrives (or times out). */
    static synchronized void track(ServerData d) {
        if (d.ip != null && !d.ip.isBlank()) {
            pending.add(new Pending(d, key(d.ip), System.currentTimeMillis()));
        }
    }

    /** Every client tick: pings watched servers every 5 minutes and records finished pings. */
    public static void tick(Minecraft mc) {
        long now = System.currentTimeMillis();
        synchronized (ServerWatch.class) {
            Data d = data();
            long interval = intervalForTest != null ? intervalForTest : INTERVAL_MS;
            if (!d.watched.isEmpty() && now - lastRound >= interval) {
                lastRound = now;
                if (pinger == null) {
                    pinger = new ServerStatusPinger();
                }
                for (Map.Entry<String, String> e : d.watched.entrySet()) {
                    ServerData sd = new ServerData(e.getValue(), e.getKey(), ServerData.Type.OTHER);
                    ServersScreen.ping(pinger, sd); // also tracks it
                }
            }
            for (Iterator<Pending> it = pending.iterator(); it.hasNext(); ) {
                Pending p = it.next();
                ServerData sd = p.data();
                boolean done = sd.state() == ServerData.State.SUCCESSFUL || sd.state() == ServerData.State.INCOMPATIBLE;
                if (done && sd.players != null && sd.ping >= 0) {
                    record(p.key(), sd.players.online(), now);
                    it.remove();
                } else if (sd.state() == ServerData.State.UNREACHABLE || now - p.started() > PING_TIMEOUT_MS) {
                    record(p.key(), -1, now);
                    it.remove();
                }
            }
            if (dirtyAt != 0 && now - dirtyAt > 5000) {
                save();
            }
        }
        if (pinger != null) {
            pinger.tick();
        }
    }

    // ------------------------------------------------------------------ test hooks

    public static int alertsForTest() {
        return alerts;
    }

    public static synchronized void resetForTest() {
        data = new Data();
        pending.clear();
        wasOffline.clear();
        alerts = 0;
        lastRound = 0;
        save();
    }

    public static synchronized int pendingForTest() {
        return pending.size();
    }
}
