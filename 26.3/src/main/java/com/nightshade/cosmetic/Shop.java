package com.nightshade.cosmetic;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

public final class Shop {
   public static final int DAILY_SLOTS = 6;
   public static final int WEEKLY_SLOTS = 2;
   public static final int FEATURED_DISCOUNT = 40;
   public static final int FLASH_DISCOUNT = 50;
   public static final int BUNDLE_DISCOUNT = 30;
   public static final int FLASH_HOURS = 4;
   private static final int[] DAILY_DISCOUNTS = new int[]{0, 0, 10, 15, 20, 25};
   private static final int[] WEEKLY_DISCOUNTS = new int[]{0, 10, 20};
   public static Long dayOverride;
   public static Integer flashSlotOverride;
   private static long cachedDay = Long.MIN_VALUE;
   private static List<Catalog.Item> daily = List.of();
   private static List<Catalog.Item> weekly = List.of();
   public static Long nowOverride;
   private static final Map<String, Integer> BACK = new HashMap<>();
   private static long backDay = Long.MIN_VALUE;

   private Shop() {
   }

   public static long today() {
      return dayOverride != null ? dayOverride : LocalDate.now(ZoneOffset.UTC).toEpochDay();
   }

   private static long week(long day) {
      return Math.floorDiv(day - 4L, 7);
   }

   public static long millisToDailyReset() {
      long next = (today() + 1L) * 86400000L;
      return Math.max(0L, next - Instant.now().toEpochMilli());
   }

   public static long millisToWeeklyReset() {
      long nextMonday = (week(today()) + 1L) * 7L + 4L;
      return Math.max(0L, nextMonday * 86400000L - Instant.now().toEpochMilli());
   }

   public static String format(long millis) {
      long mins = millis / 60000L;
      return mins >= 1440L ? mins / 1440L + "d " + mins % 1440L / 60L + "h" : mins / 60L + "h " + mins % 60L + "m";
   }

   // The server decides what is for sale. Its rotation is built from its own item list, so a client with a different
   // catalog works out different picks and every purchase gets refused; use the server's shop whenever we have it.
   private static volatile JsonObject server;
   private static volatile long serverFetchedAt;
   private static final Map<String, Integer> SERVER_OFF = new HashMap<>();
   private static List<Catalog.Item> serverDaily = List.of();
   private static List<Catalog.Item> serverWeekly = List.of();
   private static List<Catalog.Item> serverBundle = List.of();
   private static Catalog.Item serverFlash;
   private static JsonObject applied;

   private static boolean serverShop() {
      if (dayOverride != null || nowOverride != null || flashSlotOverride != null) {
         return false;
      }
      long nowMs = System.currentTimeMillis();
      JsonObject s = server;
      boolean stale = s == null || !s.has("day") || s.get("day").getAsLong() != today()
         || nowMs - serverFetchedAt > (s.has("resets") && s.getAsJsonObject("resets").has("flash")
            ? Math.max(60000L, s.getAsJsonObject("resets").get("flash").getAsLong()) : 600000L);
      if (stale && nowMs - serverFetchedAt > 60000L) {
         serverFetchedAt = nowMs;
         Thread t = new Thread(() -> {
            JsonObject r = CloudSync.shopForTest();
            if (r != null && r.has("day") && r.has("daily")) {
               server = r;
            }
         }, "Nightshade shop");
         t.setDaemon(true);
         t.start();
      }
      if (s == null || !s.has("day") || s.get("day").getAsLong() != today()) {
         return false;
      }
      if (s != applied) {
         synchronized (SERVER_OFF) {
            SERVER_OFF.clear();
            serverDaily = picks(s, "daily");
            serverWeekly = picks(s, "weekly");
            serverFlash = null;
            if (s.has("flash") && s.get("flash").isJsonObject()) {
               JsonObject f = s.getAsJsonObject("flash");
               serverFlash = Catalog.byId(f.get("id").getAsString());
               if (serverFlash != null && f.has("off")) {
                  SERVER_OFF.put(serverFlash.id, f.get("off").getAsInt());
               }
            }
            List<Catalog.Item> b = new ArrayList<>();
            if (s.has("bundle") && s.get("bundle").isJsonObject() && s.getAsJsonObject("bundle").has("items")) {
               for (JsonElement e : s.getAsJsonObject("bundle").getAsJsonArray("items")) {
                  Catalog.Item i = Catalog.byId(e.getAsString());
                  if (i != null) {
                     b.add(i);
                  }
               }
            }
            serverBundle = b;
            applied = s;
         }
      }
      return true;
   }

   private static List<Catalog.Item> picks(JsonObject s, String key) {
      List<Catalog.Item> out = new ArrayList<>();
      if (s.has(key) && s.get(key).isJsonArray()) {
         for (JsonElement e : s.getAsJsonArray(key)) {
            JsonObject o = e.getAsJsonObject();
            Catalog.Item i = Catalog.byId(o.get("id").getAsString());
            if (i != null) {
               out.add(i);
               SERVER_OFF.put(i.id, o.has("off") ? o.get("off").getAsInt() : 0);
            }
         }
      }
      return out;
   }

   private static void refresh() {
      long day = today();
      if (day != cachedDay) {
         cachedDay = day;
         daily = dailyFor(day);
         weekly = weeklyFor(day);
      }
   }

   private static List<Catalog.Item> dailyFor(long day) {
      return slice(pool(false), 6, day, 24301L);
   }

   private static List<Catalog.Item> weeklyFor(long day) {
      return slice(pool(true), 2, week(day), 12648430L);
   }

   private static List<Catalog.Item> pool(boolean rare) {
      List<Catalog.Item> out = new ArrayList<>();

      for (Catalog.Item i : Catalog.all()) {
         if (!i.free()) {
            boolean high = i.tier == Catalog.Tier.LEGENDARY || i.tier == Catalog.Tier.MYTHIC;
            if (high == rare) {
               out.add(i);
            }
         }
      }

      out.sort(Comparator.comparing(ix -> ix.id));
      return out;
   }

   private static List<Catalog.Item> slice(List<Catalog.Item> pool, int slots, long n, long salt) {
      if (pool.isEmpty()) {
         return List.of();
      } else {
         int perCycle = Math.max(1, (pool.size() + slots - 1) / slots);
         long cycle = Math.floorDiv(n, perCycle);
         int part = Math.floorMod(n, perCycle);
         List<Catalog.Item> order = new ArrayList<>(pool);
         Collections.shuffle(order, new Random(cycle * -7046029254386353131L ^ salt));
         List<Catalog.Item> out = new ArrayList<>();

         for (int k = 0; k < slots && k < order.size(); k++) {
            out.add(order.get((part * slots + k) % order.size()));
         }

         return out;
      }
   }

   public static List<Catalog.Item> daily() {
      if (serverShop()) {
         return serverDaily;
      }
      refresh();
      return daily;
   }

   public static List<Catalog.Item> weekly() {
      if (serverShop()) {
         return serverWeekly;
      }
      refresh();
      return weekly;
   }

   public static List<Catalog.Item> listing() {
      List<Catalog.Item> out = new ArrayList<>(limitedAndNew());
      out.addAll(daily());

      for (Catalog.Item i : weekly()) {
         if (!out.contains(i)) {
            out.add(i);
         }
      }

      return out;
   }

   public static Catalog.Item featured() {
      List<Catalog.Item> d = daily();
      return d.isEmpty() ? null : d.get(0);
   }

   public static boolean available(Catalog.Item i) {
      return i != null && i.remote
         ? i.free() || !i.limited() || i.limitedOn(now())
         : i != null && (i.free() || daily().contains(i) || weekly().contains(i) || i == flash());
   }

   public static long now() {
      return nowOverride != null ? nowOverride : System.currentTimeMillis();
   }

   public static List<Catalog.Item> limitedAndNew() {
      long now = now();
      List<Catalog.Item> out = new ArrayList<>();

      for (Catalog.Item i : Catalog.remote()) {
         if (i.limitedOn(now)) {
            out.add(i);
         }
      }

      out.sort(Comparator.comparingLong(ix -> ix.limitedUntil));

      for (Catalog.Item ix : Catalog.remote()) {
         if (!ix.limited() && !ix.free()) {
            out.add(ix);
         }
      }

      return out;
   }

   public static long millisLeft(Catalog.Item i) {
      return i != null && i.limited() ? Math.max(0L, i.limitedUntil - now()) : 0L;
   }

   private static int flashSlot() {
      if (flashSlotOverride != null) {
         return flashSlotOverride;
      } else {
         return dayOverride != null ? 0 : LocalTime.now(ZoneOffset.UTC).getHour() / 4;
      }
   }

   public static Catalog.Item flash() {
      if (serverShop()) {
         return serverFlash;
      }
      List<Catalog.Item> all = new ArrayList<>();

      for (Catalog.Item i : Catalog.all()) {
         if (!i.free() && i.tier != Catalog.Tier.MYTHIC && !daily().contains(i) && !weekly().contains(i)) {
            all.add(i);
         }
      }

      if (all.isEmpty()) {
         return null;
      } else {
         all.sort(Comparator.comparing(ix -> ix.id));
         long slot = today() * 6L + flashSlot();
         return all.get(Math.floorMod(mix(slot, "flash"), all.size()));
      }
   }

   public static long millisToFlashEnd() {
      long period = 14400000L;
      long now = Instant.now().toEpochMilli();
      return period - Math.floorMod(now, period);
   }

   public static List<Catalog.Item> bundle() {
      if (serverShop()) {
         return serverBundle;
      }
      long w = week(today());
      Random r = new Random(w * 2685821657736338717L ^ 724254L);
      List<Catalog.Item> out = new ArrayList<>();
      List<Catalog.Category> cats = new ArrayList<>(List.of(Catalog.Category.values()));
      cats.sort(Comparator.comparing(Enum::name));
      Collections.shuffle(cats, r);

      for (Catalog.Category c : cats) {
         if (out.size() == 3) {
            break;
         }

         List<Catalog.Item> pick = new ArrayList<>();

         for (Catalog.Item i : Catalog.in(c)) {
            if (!i.free() && i.tier != Catalog.Tier.MYTHIC && i.classicCape == null) {
               pick.add(i);
            }
         }

         if (!pick.isEmpty()) {
            pick.sort(Comparator.comparing(ix -> ix.id));
            out.add(pick.get(r.nextInt(pick.size())));
         }
      }

      return out;
   }

   public static int bundlePrice(Predicate<Catalog.Item> owned) {
      int sum = 0;

      for (Catalog.Item i : bundle()) {
         if (!owned.test(i)) {
            sum += i.price;
         }
      }

      return Math.round(sum * 70 / 1000.0F) * 10;
   }

   public static int bundleFullPrice(Predicate<Catalog.Item> owned) {
      int sum = 0;

      for (Catalog.Item i : bundle()) {
         if (!owned.test(i)) {
            sum += i.price;
         }
      }

      return sum;
   }

   public static int daysUntilBack(Catalog.Item i) {
      if (i.remote) {
         return -1;
      } else {
         long day = today();
         if (day != backDay) {
            backDay = day;
            BACK.clear();

            for (int d = 366; d >= 0; d--) {
               for (Catalog.Item x : dailyFor(day + d)) {
                  BACK.put(x.id, d);
               }

               for (Catalog.Item x : weeklyFor(day + d)) {
                  BACK.put(x.id, d);
               }
            }
         }

         return BACK.getOrDefault(i.id, -1);
      }
   }

   public static Catalog.Item tomorrowsFeatured() {
      List<Catalog.Item> d = dailyFor(today() + 1L);
      return d.isEmpty() ? null : d.get(0);
   }

   public static boolean weeklyPick(Catalog.Item i) {
      return weekly().contains(i);
   }

   public static int discount(Catalog.Item i) {
      if (i == null || i.free() || i.remote) {
         return 0;
      } else if (serverShop()) {
         synchronized (SERVER_OFF) {
            return SERVER_OFF.getOrDefault(i.id, 0);
         }
      } else if (i == featured()) {
         return 40;
      } else if (i == flash()) {
         return 50;
      } else {
         long day = today();
         if (daily().contains(i)) {
            return DAILY_DISCOUNTS[Math.floorMod(mix(day, i.id), DAILY_DISCOUNTS.length)];
         } else {
            return weekly().contains(i) ? WEEKLY_DISCOUNTS[Math.floorMod(mix(week(day), i.id), WEEKLY_DISCOUNTS.length)] : 0;
         }
      }
   }

   public static int price(Catalog.Item i) {
      int d = discount(i);
      return d == 0 ? i.price : Math.round(i.price * (100 - d) / 1000.0F) * 10;
   }

   private static long mix(long n, String id) {
      long h = n * -7046029254386353131L + id.hashCode();
      h ^= h >>> 29;
      return h * -4658895280553007687L >>> 33;
   }
}
