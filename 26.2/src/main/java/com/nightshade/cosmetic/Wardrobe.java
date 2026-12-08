package com.nightshade.cosmetic;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.nightshade.NightshadeClient;
import com.nightshade.module.visual.Cosmetics;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import org.slf4j.LoggerFactory;

public final class Wardrobe {
   public static final int PREVIEW_ID = -735412;
   public static final int WELCOME = 300;
   public static final int DAILY = 25;
   public static final int DAILY_STEP = 5;
   public static final int DAILY_MAX = 60;
   public static final int STREAK = 200;
   public static final int WEEKLY_GOAL = 300;
   public static final int WEEKLY_BONUS = 250;
   public static final int AFK_SECONDS = 300;
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static boolean loaded;
   private static int points;
   private static long activeTicks;
   private static int ticksTowardPoint;
   private static int sessionEarned;
   private static String lastDay = "";
   private static int streak;
   private static long weekId = Long.MIN_VALUE;
   private static int weekMinutes;
   private static boolean weekPaid;
   private static boolean hidden;
   private static final Set<String> OWNED = new LinkedHashSet<>();
   private static final Map<Catalog.Category, String> EQUIPPED = new EnumMap<>(Catalog.Category.class);
   private static final Map<Catalog.Category, String> PREVIEW = new EnumMap<>(Catalog.Category.class);
   private static final List<String[]> HISTORY = new ArrayList<>();
   public static final int OUTFITS = 3;
   private static final List<Map<Catalog.Category, String>> OUTFIT = new ArrayList<>();
   private static final Set<String> FAVOURITES = new LinkedHashSet<>();
   public static int previewWings;
   private static boolean dirty;
   private static long lastSave;
   private static double lastX;
   private static double lastY;
   private static double lastZ;
   private static float lastYaw;
   private static float lastPitch;
   private static long lastActivity;
   private static boolean afkNotified;
   private static boolean dailyChecked;

   private Wardrobe() {
   }

   private static Path file() {
      return FabricLoader.getInstance().getConfigDir().resolve("nightshade").resolve("wardrobe.json");
   }

   public static synchronized void ensureLoaded() {
      if (!loaded) {
         loaded = true;
         RemoteContent.start();
         boolean fresh = true;

         try {
            if (Files.isRegularFile(file())) {
               JsonObject o = JsonParser.parseString(Files.readString(file(), StandardCharsets.UTF_8)).getAsJsonObject();
               fresh = false;
               points = o.has("points") ? o.get("points").getAsInt() : 0;
               activeTicks = o.has("activeTicks") ? o.get("activeTicks").getAsLong() : 0L;
               ticksTowardPoint = o.has("ticksTowardPoint") ? o.get("ticksTowardPoint").getAsInt() : 0;
               lastDay = o.has("lastDay") ? o.get("lastDay").getAsString() : "";
               streak = o.has("streak") ? o.get("streak").getAsInt() : 0;
               weekId = o.has("weekId") ? o.get("weekId").getAsLong() : Long.MIN_VALUE;
               weekMinutes = o.has("weekMinutes") ? o.get("weekMinutes").getAsInt() : 0;
               weekPaid = o.has("weekPaid") && o.get("weekPaid").getAsBoolean();
               hidden = o.has("hidden") && o.get("hidden").getAsBoolean();
               if (o.has("owned")) {
                  for (JsonElement e : o.getAsJsonArray("owned")) {
                     OWNED.add(e.getAsString());
                  }
               }

               if (o.has("equipped")) {
                  JsonObject eq = o.getAsJsonObject("equipped");

                  for (Catalog.Category c : Catalog.Category.values()) {
                     if (eq.has(c.name()) && Catalog.byId(eq.get(c.name()).getAsString()) != null) {
                        EQUIPPED.put(c, eq.get(c.name()).getAsString());
                     }
                  }
               }

               if (o.has("outfits")) {
                  JsonArray arr = o.getAsJsonArray("outfits");

                  for (int i = 0; i < Math.min(3, arr.size()); i++) {
                     JsonObject of = arr.get(i).getAsJsonObject();

                     for (Catalog.Category cx : Catalog.Category.values()) {
                        if (of.has(cx.name()) && Catalog.byId(of.get(cx.name()).getAsString()) != null) {
                           OUTFIT.get(i).put(cx, of.get(cx.name()).getAsString());
                        }
                     }
                  }
               }

               if (o.has("favourites")) {
                  for (JsonElement e : o.getAsJsonArray("favourites")) {
                     if (Catalog.byId(e.getAsString()) != null) {
                        FAVOURITES.add(e.getAsString());
                     }
                  }
               }

               if (o.has("history")) {
                  for (JsonElement ex : o.getAsJsonArray("history")) {
                     JsonArray a = ex.getAsJsonArray();
                     HISTORY.add(new String[]{a.get(0).getAsString(), a.get(1).getAsString(), a.get(2).getAsString()});
                  }
               }
            }
         } catch (Exception var9) {
            LoggerFactory.getLogger("Nightshade").warn("Wardrobe could not be read, starting fresh", var9);
         }

         if (fresh) {
            earn(300, "Welcome gift");
            EQUIPPED.put(Catalog.Category.CAPES, "cape_moon");
         }

         for (Catalog.Item i : Catalog.all()) {
            if (i.free()) {
               OWNED.add(i.id);
            }
         }

         dirty = true;
         save();
      }
   }

   public static synchronized void save() {
      CloudSync.outfitChanged();
      if (loaded && dirty) {
         dirty = false;
         lastSave = System.currentTimeMillis();

         try {
            JsonObject o = new JsonObject();
            o.addProperty("points", points);
            o.addProperty("activeTicks", activeTicks);
            o.addProperty("ticksTowardPoint", ticksTowardPoint);
            o.addProperty("lastDay", lastDay);
            o.addProperty("streak", streak);
            o.addProperty("weekId", weekId);
            o.addProperty("weekMinutes", weekMinutes);
            o.addProperty("weekPaid", weekPaid);
            o.addProperty("hidden", hidden);
            JsonArray owned = new JsonArray();
            OWNED.forEach(owned::add);
            o.add("owned", owned);
            JsonObject eq = new JsonObject();
            EQUIPPED.forEach((k, v) -> eq.addProperty(k.name(), v));
            o.add("equipped", eq);
            JsonArray outfits = new JsonArray();

            for (Map<Catalog.Category, String> of : OUTFIT) {
               JsonObject j = new JsonObject();
               of.forEach((k, v) -> j.addProperty(k.name(), v));
               outfits.add(j);
            }

            o.add("outfits", outfits);
            JsonArray fav = new JsonArray();
            FAVOURITES.forEach(fav::add);
            o.add("favourites", fav);
            JsonArray hist = new JsonArray();

            for (String[] h : HISTORY) {
               JsonArray a = new JsonArray();

               for (String s : h) {
                  a.add(s);
               }

               hist.add(a);
            }

            o.add("history", hist);
            Path f = file();
            Files.createDirectories(f.getParent());
            Path tmp = f.resolveSibling("wardrobe.json.tmp");
            Files.writeString(tmp, GSON.toJson(o), StandardCharsets.UTF_8);
            Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
         } catch (Exception var13) {
            LoggerFactory.getLogger("Nightshade").warn("Wardrobe could not be saved", var13);
         }
      }
   }

   private static void earn(int amount, String what) {
      points += amount;
      HISTORY.add(0, new String[]{what, (amount >= 0 ? "+" : "") + amount, LocalDateTime.now().format(DateTimeFormatter.ofPattern("MMM d, HH:mm"))});

      while (HISTORY.size() > 40) {
         HISTORY.remove(HISTORY.size() - 1);
      }

      dirty = true;
   }

   /** Plain names for points history lines, old and new. */
   public static String historyLabel(String r) {
      if (r.equals("Played together with another Nightshade player")) return "Played with another Nightshade player";
      if (r.equals("Invited by a friend: 2 hours played")) return "Friend invite bonus";
      if (r.startsWith("Your friend ") && r.endsWith(" played 2 hours")) return "Invited " + r.substring(12, r.length() - 15) + " (played 2 hours)";
      if (r.startsWith("Code ")) return "Redeemed code " + r.substring(5);
      if (r.startsWith("Moved over from this computer")) return "Moved from this PC" + r.substring(29);
      if (r.equals("Owner gift") || r.equals("Owner: added points")) return "Gift from Nightshade";
      if (r.startsWith("Owner gift: ")) return "Gift: " + r.substring(12);
      if (r.startsWith("Owner set points") || r.equals("Owner: set points")) return "Points corrected";
      if (r.startsWith("Owner took back ")) return "Removed: " + r.substring(16);
      if (r.equals("Owner unlocked everything")) return "Everything unlocked";
      if (r.equals("Weekly goal: 5 hours played")) return "Weekly goal (5 hours played)";
      if (r.startsWith("Daily bonus (day ")) return "Daily bonus, day " + r.substring(17).replace(")", "") + " of streak";
      return r;
   }

   static synchronized void earnChallenge(int amount, String name) {
      earn(amount, "Weekly challenge: " + name);
      notify("Challenge done +" + amount, name);
   }

   static synchronized void earnGift(Catalog.Item item) {
      if (owns(item)) {
         earn(Challenges.GIFT_POINTS_IF_OWNED, "Weekly gift: " + item.name + " (already yours)");
         notify("Weekly gift +" + Challenges.GIFT_POINTS_IF_OWNED, "You already have " + item.name + ", so here are points instead");
      } else {
         OWNED.add(item.id);
         earn(0, "Weekly gift: " + item.name);
         notify("Free weekly gift", item.name + " is yours to keep - find it in the Wardrobe");
      }

      save();
   }

   public static void tick(Minecraft mc) {
      ensureLoaded();
      CloudSync.tick(mc);
      if (dirty && System.currentTimeMillis() - lastSave > 5000L) {
         save();
      }

      Challenges.tick(mc);
      if (mc.player != null && mc.level != null) {
         boolean moved = Math.abs(mc.player.getX() - lastX) > 0.01
            || Math.abs(mc.player.getY() - lastY) > 0.01
            || Math.abs(mc.player.getZ() - lastZ) > 0.01
            || Math.abs(mc.player.getYRot() - lastYaw) > 0.1
            || Math.abs(mc.player.getXRot() - lastPitch) > 0.1
            || mc.options.keyAttack.isDown()
            || mc.options.keyUse.isDown()
            || mc.gui.screen() != null && !(mc.gui.screen() instanceof PauseScreen);
         lastX = mc.player.getX();
         lastY = mc.player.getY();
         lastZ = mc.player.getZ();
         lastYaw = mc.player.getYRot();
         lastPitch = mc.player.getXRot();
         long now = System.currentTimeMillis();
         if (moved) {
            lastActivity = now;
            afkNotified = false;
         }

         if (!dailyChecked) {
            dailyChecked = true;
            checkDaily();
         }

         boolean paused = mc.isPaused() || mc.gui.screen() instanceof PauseScreen;
         boolean afk = now - lastActivity > 300000L;
         if (afk && !afkNotified) {
            afkNotified = true;
            notify("Points paused", "You're AFK - move to keep earning");
         }

         if (!paused && !afk) {
            activeTicks++;
            if (++ticksTowardPoint >= 1200) {
               ticksTowardPoint = 0;
               Challenges.minute(mc);
               if (CloudSync.online()) {
                  CloudSync.playedMinute();
                  return;
               }

               points++;
               sessionEarned++;
               dirty = true;
               weeklyMinute();
               if (sessionEarned % 60 == 0) {
                  HISTORY.add(0, new String[]{"Played 1 hour", "+60", LocalDateTime.now().format(DateTimeFormatter.ofPattern("MMM d, HH:mm"))});
                  notify("+60 points", "1 hour played  -  " + String.format("%,d", points) + " total");
                  announceAffordable();
               }
            }
         }
      } else {
         dailyChecked = false;
      }
   }

   private static void checkDaily() {
      if (!CloudSync.online()) {
         String today = LocalDate.now().toString();
         if (!today.equals(lastDay)) {
            String yesterday = LocalDate.now().minusDays(1L).toString();
            streak = yesterday.equals(lastDay) ? streak + 1 : 1;
            lastDay = today;
            int bonus = dailyBonus(streak);
            earn(bonus, "Daily bonus (day " + streak + ")");
            String msg = "Day " + streak + " streak";
            if (streak % 7 == 0) {
               earn(200, "7-day streak");
               msg = msg + " - +200 streak bonus!";
            } else {
               msg = msg + ", " + (7 - streak % 7) + " more for +200";
            }

            notify("Daily bonus +" + bonus, msg);
            Catalog.Item deal = Shop.featured();
            if (deal != null && !owns(deal)) {
               notify("New in the shop", deal.name + " is 40% off today");
            }

            List<Catalog.Item> wished = wishlistInShop();
            if (!wished.isEmpty()) {
               notify(
                  "From your wishlist", wished.get(0).name + (wished.size() > 1 ? " and " + (wished.size() - 1) + " more are" : " is") + " in the shop today"
               );
            }
         }
      }
   }

   public static int dailyBonus(int streakDay) {
      return Math.min(60, 25 + 5 * Math.max(0, streakDay - 1));
   }

   private static long currentWeek() {
      return Math.floorDiv(LocalDate.now(ZoneOffset.UTC).toEpochDay() - 4L, 7);
   }

   private static void weeklyMinute() {
      long w = currentWeek();
      if (w != weekId) {
         weekId = w;
         weekMinutes = 0;
         weekPaid = false;
      }

      weekMinutes++;
      if (!weekPaid && weekMinutes >= 300) {
         weekPaid = true;
         earn(250, "Weekly goal: 5 hours played");
         notify("Weekly goal +250", "You played 5 hours this week");
      }
   }

   public static int weekMinutes() {
      if (CloudSync.online()) {
         return CloudSync.weekMinutes();
      } else {
         return weekId == currentWeek() ? weekMinutes : 0;
      }
   }

   public static boolean weekGoalDone() {
      return CloudSync.online() ? CloudSync.weekGoalDone() : weekId == currentWeek() && weekPaid;
   }

   public static void weeklyMinutesForTest(int n) {
      for (int i = 0; i < n; i++) {
         weeklyMinute();
      }
   }

   private static void announceAffordable() {
      for (Catalog.Item i : Catalog.all()) {
         int price = Shop.price(i);
         if (!owns(i) && Shop.available(i) && price <= points && price > points - 60) {
            notify("You can afford " + i.name, "It's in the shop right now - open the Wardrobe to unlock it");
            return;
         }
      }
   }

   private static void notify(String title, String msg) {
      try {
         NightshadeClient.client().notifications().success(title, msg);
      } catch (RuntimeException var3) {
      }
   }

   public static int points() {
      ensureLoaded();
      return CloudSync.online() ? CloudSync.points() : points;
   }

   public static int localPoints() {
      ensureLoaded();
      return points;
   }

   public static Set<String> localOwned() {
      ensureLoaded();
      return new HashSet<>(OWNED);
   }

   public static long activeMinutes() {
      return activeTicks / 1200L;
   }

   public static int streak() {
      return CloudSync.online() ? CloudSync.streak() : streak;
   }

   public static List<String[]> history() {
      return CloudSync.online() && !CloudSync.history().isEmpty() ? CloudSync.history() : HISTORY;
   }

   public static void grantForTest(Catalog.Item i, boolean own) {
      ensureLoaded();
      if (own) {
         OWNED.add(i.id);
      } else {
         OWNED.remove(i.id);
      }
   }

   public static boolean owns(Catalog.Item i) {
      ensureLoaded();
      // offline: something you're wearing was owned when you put it on, so don't show it as locked
      return i.free() || (CloudSync.online() ? CloudSync.owns(i.id) : OWNED.contains(i.id) || i.id.equals(EQUIPPED.get(i.category)));
   }

   public static String equipped(Catalog.Category c) {
      ensureLoaded();
      return EQUIPPED.get(c);
   }

   public static double hoursNeeded(Catalog.Item i) {
      return Math.max(0, Shop.price(i) - points()) / 60.0;
   }

   public static boolean unlock(Catalog.Item i) {
      ensureLoaded();
      if (owns(i)) {
         return true;
      } else if (CloudSync.online()) {
         return CloudSync.unlock(i);
      } else {
         int price = Shop.price(i);
         if (Shop.available(i) && points >= price) {
            OWNED.add(i.id);
            earn(-price, "Unlocked " + i.name + (price < i.price ? " (" + Shop.discount(i) + "% off)" : ""));
            save();
            return true;
         } else {
            return false;
         }
      }
   }

   public static boolean unlockBundle() {
      ensureLoaded();
      if (CloudSync.online()) {
         return CloudSync.buyBundle();
      } else {
         int price = Shop.bundlePrice(Wardrobe::owns);
         List<Catalog.Item> items = Shop.bundle();
         if (!items.isEmpty() && !items.stream().allMatch(Wardrobe::owns) && points >= price) {
            for (Catalog.Item i : items) {
               OWNED.add(i.id);
            }

            earn(-price, "Unlocked the weekly bundle (30% off)");
            save();
            return true;
         } else {
            return false;
         }
      }
   }

   public static List<Catalog.Item> wishlistInShop() {
      List<Catalog.Item> out = new ArrayList<>();

      for (Catalog.Item i : Shop.listing()) {
         if (favourite(i) && !owns(i)) {
            out.add(i);
         }
      }

      Catalog.Item f = Shop.flash();
      if (f != null && favourite(f) && !owns(f) && !out.contains(f)) {
         out.add(f);
      }

      return out;
   }

   public static boolean equip(Catalog.Item i) {
      if (!owns(i)) {
         return false;
      } else {
         EQUIPPED.put(i.category, i.id);
         if (i.category == Catalog.Category.CAPES) {
            Cosmetics m = Cosmetics.instance();
            if (m != null) {
               m.setCape(i.classicCape != null ? i.classicCape : "None");
            } else if (i.classicCape != null) {
               NightshadeClient.client().modules().setEnabled(NightshadeClient.client().modules().get(Cosmetics.class), true);
               if (Cosmetics.instance() != null) {
                  Cosmetics.instance().setCape(i.classicCape);
               }
            }
         }

         dirty = true;
         save();
         return true;
      }
   }

   public static void unequip(Catalog.Category c) {
      EQUIPPED.remove(c);
      if (c == Catalog.Category.CAPES && Cosmetics.instance() != null) {
         Cosmetics.instance().setCape("None");
      }

      dirty = true;
      save();
   }

   public static void saveOutfit(int slot) {
      Map<Catalog.Category, String> of = OUTFIT.get(slot);
      of.clear();
      of.putAll(EQUIPPED);
      dirty = true;
      save();
   }

   public static boolean wearOutfit(int slot) {
      Map<Catalog.Category, String> of = OUTFIT.get(slot);
      if (of.isEmpty()) {
         return false;
      } else {
         for (Catalog.Category c : Catalog.Category.values()) {
            Catalog.Item it = Catalog.byId(of.get(c));
            if (it != null && owns(it)) {
               equip(it);
            } else {
               unequip(c);
            }
         }

         return true;
      }
   }

   public static boolean hasOutfit(int slot) {
      return !OUTFIT.get(slot).isEmpty();
   }

   public static String outfitSummary(int slot) {
      List<String> names = new ArrayList<>();

      for (String id : OUTFIT.get(slot).values()) {
         Catalog.Item it = Catalog.byId(id);
         if (it != null) {
            names.add(it.name);
         }
      }

      return names.isEmpty() ? "Empty" : String.join(", ", names);
   }

   public static boolean favourite(Catalog.Item i) {
      return FAVOURITES.contains(i.id);
   }

   public static void toggleFavourite(Catalog.Item i) {
      if (!FAVOURITES.remove(i.id)) {
         FAVOURITES.add(i.id);
      }

      dirty = true;
      save();
   }

   public static void randomOutfit(Random rnd) {
      for (Catalog.Category c : Catalog.Category.values()) {
         List<Catalog.Item> own = new ArrayList<>();

         for (Catalog.Item i : Catalog.listed(c)) {
            if (owns(i)) {
               own.add(i);
            }
         }

         if (!own.isEmpty() && (c == Catalog.Category.WINGS || rnd.nextInt(4) != 0)) {
            equip(own.get(rnd.nextInt(own.size())));
         } else {
            unequip(c);
         }
      }
   }

   public static int ownedCount() {
      int n = 0;

      for (Catalog.Item i : Catalog.everything()) {
         if (owns(i)) {
            n++;
         }
      }

      return n;
   }

   public static boolean hidden() {
      ensureLoaded();
      return hidden;
   }

   public static void setHidden(boolean h) {
      hidden = h;
      dirty = true;
      save();
   }

   public static void setPreview(Catalog.Category c, String id) {
      if (id == null) {
         PREVIEW.remove(c);
      } else {
         PREVIEW.put(c, id);
      }
   }

   public static void clearPreview() {
      PREVIEW.clear();
   }

   public static String shown(Catalog.Category c, boolean preview) {
      ensureLoaded();
      return preview && PREVIEW.containsKey(c) ? PREVIEW.get(c) : EQUIPPED.get(c);
   }

   public static void ownerAdd(int amount) {
      if (OwnerKey.present()) {
         if (CloudSync.online()) {
            CloudSync.admin("points_add", amount, OwnerKey.secret());
            return;
         }

         earn(amount, "Owner: added points");
         save();
      }
   }

   public static void ownerSet(int amount) {
      if (OwnerKey.present()) {
         if (CloudSync.online()) {
            CloudSync.admin("points_set", amount, OwnerKey.secret());
            return;
         }

         earn(amount - points, "Owner: set points");
         save();
      }
   }

   public static int ownerUnlockAll() {
      if (!OwnerKey.present()) {
         return 0;
      } else {
         if (CloudSync.online()) {
            CloudSync.admin("unlock_all", 0, OwnerKey.secret());
         }

         int n = 0;

         for (Catalog.Item i : Catalog.everything()) {
            if (OWNED.add(i.id)) {
               n++;
            }
         }

         dirty = true;
         save();
         return n;
      }
   }

   public static void tickForTest(int ticks) {
      for (int i = 0; i < ticks; i++) {
         activeTicks++;
         if (++ticksTowardPoint >= 1200) {
            ticksTowardPoint = 0;
            points++;
            dirty = true;
         }
      }
   }

   public static void setActivityForTest(long millisAgo) {
      lastActivity = System.currentTimeMillis() - millisAgo;
   }

   static {
      for (int i = 0; i < 3; i++) {
         OUTFIT.add(new EnumMap<>(Catalog.Category.class));
      }

      lastActivity = System.currentTimeMillis();
   }
}
