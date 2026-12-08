package com.nightshade.cosmetic;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.nightshade.manager.Friends;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/** Three challenges a week, picked from POOL by week number. The server picks the same three (cosmetics-server/src/worker.js CHALLENGES). */
public final class Challenges {
   public record Challenge(int id, String name, int target, int points, String unit) {
   }

   public static final Challenge[] POOL = new Challenge[]{
      new Challenge(0, "Play 3 hours on servers", 180, 200, "min"),
      new Challenge(1, "Play on 3 different servers", 3, 150, ""),
      new Challenge(2, "Play on 4 different days", 4, 200, ""),
      new Challenge(3, "Walk 10,000 blocks", 10000, 150, ""),
      new Challenge(4, "Play 2 hours in singleplayer", 120, 150, "min"),
      new Challenge(5, "Play 30 minutes on a server with a friend", 30, 200, "min"),
      new Challenge(6, "Play for 1 hour in one go", 60, 150, "min")
   };
   /** A free cosmetic each week for everyone who plays GIFT_MINUTES. Same list and pick as the server (worker.js GIFTS). */
   public static final String[] GIFTS = new String[]{"party_hat", "fox_ears", "fireflies", "beanie", "pet_wisp", "headphones", "bubbles", "cape_checker"};
   public static final int GIFT_MINUTES = 15;
   public static final int GIFT_POINTS_IF_OWNED = 100;
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static boolean giftClaiming;

   private static final class Data {
      long week = Long.MIN_VALUE;
      int serverMinutes;
      Set<String> servers = new LinkedHashSet<>();
      Set<String> days = new LinkedHashSet<>();
      double walked;
      int singleMinutes;
      int friendMinutes;
      int bestSession;
      Set<Integer> claimed = new LinkedHashSet<>();
      boolean gift;
   }

   private static Data data;
   private static int session;
   private static double lastX = Double.NaN;
   private static double lastZ;
   private static boolean dirty;
   private static long lastSave;
   private static final Set<Integer> CLAIMING = new LinkedHashSet<>();

   private Challenges() {
   }

   public static long week() {
      return Math.floorDiv(LocalDate.now(ZoneOffset.UTC).toEpochDay() - 4L, 7);
   }

   /** Same rule as the server: w, w+2 and w+4 (mod 7) are always three different challenges. */
   public static Challenge[] thisWeek() {
      long w = week();
      return new Challenge[]{POOL[(int)Math.floorMod(w, 7L)], POOL[(int)Math.floorMod(w + 2L, 7L)], POOL[(int)Math.floorMod(w + 4L, 7L)]};
   }

   public static Catalog.Item gift() {
      return Catalog.byId(GIFTS[(int)Math.floorMod(week(), (long)GIFTS.length)]);
   }

   public static synchronized int giftMinutes() {
      // the same weekly minutes the server checks before giving the gift
      return Math.min(GIFT_MINUTES, Wardrobe.weekMinutes());
   }

   public static synchronized boolean giftClaimed() {
      return data().gift || CloudSync.online() && CloudSync.giftClaimed();
   }

   private static void checkGift() {
      Catalog.Item item = gift();
      if (item != null && Wardrobe.weekMinutes() >= GIFT_MINUTES && !giftClaimed() && !giftClaiming) {
         giftClaiming = true;
         if (CloudSync.online()) {
            CloudSync.claimGift(Challenges::finishGift);
         } else {
            Wardrobe.earnGift(item);
            finishGift(true);
         }
      }
   }

   private static synchronized void finishGift(boolean ok) {
      giftClaiming = false;
      if (ok) {
         data().gift = true;
         dirty = true;
         save();
      }
   }

   private static Path file() {
      return FabricLoader.getInstance().getConfigDir().resolve("nightshade").resolve("challenges.json");
   }

   private static synchronized Data data() {
      if (data == null) {
         try {
            data = GSON.fromJson(Files.readString(file(), StandardCharsets.UTF_8), Data.class);
         } catch (Exception ignored) {
         }

         if (data == null) {
            data = new Data();
         }
      }

      long w = week();
      if (data.week != w) {
         data = new Data();
         data.week = w;
         dirty = true;
      }

      return data;
   }

   public static synchronized int progress(Challenge c) {
      Data d = data();
      int p = switch (c.id) {
         case 0 -> d.serverMinutes;
         case 1 -> d.servers.size();
         case 2 -> d.days.size();
         case 3 -> (int)d.walked;
         case 4 -> d.singleMinutes;
         case 5 -> d.friendMinutes;
         default -> d.bestSession;
      };
      return Math.min(c.target, p);
   }

   public static synchronized boolean claimed(Challenge c) {
      return data().claimed.contains(c.id) || CloudSync.online() && CloudSync.challengesClaimed().contains(c.id);
   }

   /** Every tick: walking distance (not flying, riding or teleporting) and the one-sitting timer. */
   public static synchronized void tick(Minecraft mc) {
      if (mc.player == null || mc.level == null) {
         session = 0;
         lastX = Double.NaN;
      } else {
         double x = mc.player.getX();
         double z = mc.player.getZ();
         if (!Double.isNaN(lastX) && !mc.player.getAbilities().flying && !mc.player.isPassenger()) {
            double dist = Math.hypot(x - lastX, z - lastZ);
            if (dist < 1.0) {
               data().walked += dist;
               dirty = dirty || dist > 0.0;
            }
         }

         lastX = x;
         lastZ = z;
      }

      if (dirty && System.currentTimeMillis() - lastSave > 10000L) {
         save();
      }
   }

   /** Called once for every minute that earns a point (not paused, not AFK). */
   public static synchronized void minute(Minecraft mc) {
      Data d = data();
      d.days.add(LocalDate.now().toString());
      session++;
      d.bestSession = Math.max(d.bestSession, session);
      if (mc.isLocalServer()) {
         d.singleMinutes++;
      } else if (mc.getCurrentServer() != null && mc.getCurrentServer().ip != null) {
         d.serverMinutes++;
         d.servers.add(mc.getCurrentServer().ip.trim().toLowerCase(Locale.ROOT));
         if (!Friends.online().isEmpty()) {
            d.friendMinutes++;
         }
      }

      dirty = true;
      checkDone();
      checkGift();
   }

   private static void checkDone() {
      for (Challenge c : thisWeek()) {
         if (progress(c) >= c.target && !claimed(c) && CLAIMING.add(c.id)) {
            if (CloudSync.online()) {
               CloudSync.claimChallenge(c.id, ok -> finish(c, ok));
            } else {
               Wardrobe.earnChallenge(c.points, c.name);
               finish(c, true);
            }
         }
      }
   }

   private static synchronized void finish(Challenge c, boolean ok) {
      CLAIMING.remove(c.id);
      if (ok) {
         data().claimed.add(c.id);
         dirty = true;
         save();
      }
   }

   public static synchronized void save() {
      try {
         Files.createDirectories(file().getParent());
         Files.writeString(file(), GSON.toJson(data()), StandardCharsets.UTF_8);
      } catch (Exception ignored) {
      }

      dirty = false;
      lastSave = System.currentTimeMillis();
   }

   public static synchronized void addForTest(int id, int amount) {
      Data d = data();
      switch (id) {
         case 0 -> d.serverMinutes += amount;
         case 1 -> d.servers.add("test" + amount);
         case 2 -> d.days.add("day" + amount);
         case 3 -> d.walked += amount;
         case 4 -> d.singleMinutes += amount;
         case 5 -> d.friendMinutes += amount;
         default -> d.bestSession += amount;
      }

      checkDone();
   }
}
