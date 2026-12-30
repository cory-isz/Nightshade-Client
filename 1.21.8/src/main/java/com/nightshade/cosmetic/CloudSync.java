package com.nightshade.cosmetic;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.minecraft.MinecraftSessionService;
import com.nightshade.NightshadeClient;
import com.nightshade.module.visual.Cosmetics;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpRequest.Builder;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

public final class CloudSync {
   public static final String BASE = "https://nightshade-cosmetics.nightshadeclient.workers.dev";
   private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6L)).build();
   private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "Nightshade cosmetics sync");
      t.setDaemon(true);
      return t;
   });
   private static final long REMOTE_TTL = 120000L;
   private static final long RETRY_AFTER = 600000L;
   private static volatile boolean online;
   private static volatile String status = "Not signed in";
   private static volatile String token;
   private static volatile UUID signedInAs;
   private static volatile boolean signingIn;
   private static long lastAttempt;
   private static final int MAX_SIGN_IN_TRIES = 10;
   private static volatile int signInFails;
   private static UUID triedAs;
   private static volatile int points;
   private static volatile int streak;
   private static volatile Set<String> owned = Set.of();
   private static volatile List<String[]> history = List.of();
   private static volatile long outfitDirtyAt;
   private static long lastRemoteTick;
   private static volatile String invitedBy;
   private static volatile boolean canBeInvited;
   private static volatile int invitesJoined;
   private static volatile int invitesPaid;
   private static volatile int invitesMax = 10;
   private static volatile int togetherToday;
   private static volatile int togetherMax = 60;
   private static volatile String lastError;
   private static final Map<UUID, Map<Catalog.Category, String>> REMOTE = new ConcurrentHashMap<>();
   private static final Map<UUID, Long> FETCHED = new ConcurrentHashMap<>();
   private static final Set<UUID> IN_FLIGHT = ConcurrentHashMap.newKeySet();
   private static final Set<UUID> USERS = ConcurrentHashMap.newKeySet();
   public static volatile boolean shareMine = true;
   public static volatile boolean seeOthers = true;
   public static volatile boolean disabledForTest;
   public static volatile boolean pretendOnlineForTest;
   private static volatile int weekMinutes;
   private static volatile Set<Integer> challengesClaimed = Set.of();
   private static volatile boolean giftClaimed;
   private static volatile boolean weekGoalDone;
   @Nullable
   public static volatile String webCodeForTest;

   @Nullable
   public static String invitedBy() {
      return invitedBy;
   }

   public static boolean canBeInvited() {
      return canBeInvited;
   }

   public static int invitesJoined() {
      return invitesJoined;
   }

   public static int invitesPaid() {
      return invitesPaid;
   }

   public static int invitesMax() {
      return invitesMax;
   }

   public static Set<Integer> challengesClaimed() {
      return challengesClaimed;
   }

   /** Ask the server to pay a finished weekly challenge; done(true) once it's paid (or was already). */
   public static void claimChallenge(int id, java.util.function.Consumer<Boolean> done) {
      WORKER.submit(() -> {
         JsonObject b = new JsonObject();
         b.addProperty("id", id);
         done.accept(withNotes(call("POST", "/v1/me/challenge", b)) == null);
      });
   }

   public static boolean giftClaimed() {
      return giftClaimed;
   }

   public static void claimGift(java.util.function.Consumer<Boolean> done) {
      WORKER.submit(() -> done.accept(withNotes(call("POST", "/v1/me/gift", new JsonObject())) == null));
   }

   public static int togetherToday() {
      return togetherToday;
   }

   public static int togetherMax() {
      return togetherMax;
   }

   private CloudSync() {
   }

   public static boolean online() {
      return pretendOnlineForTest || online && !disabledForTest;
   }

   public static String status() {
      return status;
   }

   public static int points() {
      return points;
   }

   public static int weekMinutes() {
      return weekMinutes;
   }

   public static boolean weekGoalDone() {
      return weekGoalDone;
   }

   public static int streak() {
      return streak;
   }

   public static boolean owns(String id) {
      return owned.contains(id);
   }

   public static List<String[]> history() {
      return history;
   }

   public static void tick(Minecraft mc) {
      if (!disabledForTest) {
         boolean share = Cosmetics.shareMine();
         if (share != shareMine) {
            shareMine = share;
            outfitChanged();
         }

         seeOthers = Cosmetics.seeOthers();
         long now = System.currentTimeMillis();
         UUID me = mc.getUser().getProfileId();
         if (online && me != null && !me.equals(signedInAs)) {
            online = false;
            token = null;
         }

         if (me != null && !me.equals(triedAs)) { // switching account gets a fresh set of tries
            triedAs = me;
            signInFails = 0;
         }

         // retry a failed sign-in after a minute, not ten: a failed first try at startup left the menu offline
         if (!online && !signingIn && signInFails < MAX_SIGN_IN_TRIES && now - lastAttempt > 60000L) {
            lastAttempt = now;
            signingIn = true;
            WORKER.submit(CloudSync::signIn);
         }

         if (online && friendsDirtyAt > 0L && now - friendsDirtyAt > 1500L) {
            friendsDirtyAt = 0L;
            WORKER.submit(CloudSync::syncFriends);
         }

         if (online && outfitDirtyAt > 0L && now - outfitDirtyAt > 1500L) {
            outfitDirtyAt = 0L;
            WORKER.submit(CloudSync::sendOutfit);
         }

         if (seeOthers && mc.level != null && mc.player != null && now - lastRemoteTick > 2000L) {
            lastRemoteTick = now;
            List<UUID> want = new ArrayList<>();

            for (AbstractClientPlayer p : mc.level.players()) {
               UUID id = p.getUUID();
               if (p != mc.player && !IN_FLIGHT.contains(id)) {
                  Long at = FETCHED.get(id);
                  if (at == null || now - at > 120000L) {
                     want.add(id);
                  }

                  if (want.size() >= 100) {
                     break;
                  }
               }
            }

            if (!want.isEmpty()) {
               IN_FLIGHT.addAll(want);
               WORKER.submit(() -> fetchOutfits(want));
            }
         }
      }
   }

   // ---- 1.54: friends' servers and invites ----

   private static volatile long friendsDirtyAt = 1L; // send the list once after signing in
   private static volatile long lastFriendsPoll;

   public static void friendsChanged() {
      friendsDirtyAt = System.currentTimeMillis();
   }

   /** Asks where friends are now; the Friends screen calls this while it's open. */
   public static void pollFriends() {
      long now = System.currentTimeMillis();
      if (online() && now - lastFriendsPoll > 15000L) {
         lastFriendsPoll = now;
         WORKER.submit(() -> applyFriends(call("GET", "/v1/me/friends", null)));
      }
   }

   private static void syncFriends() {
      JsonObject b = new JsonObject();
      com.google.gson.JsonArray names = new com.google.gson.JsonArray();
      for (String n : com.nightshade.manager.Friends.all()) {
         names.add(n);
      }

      b.add("names", names);
      lastFriendsPoll = System.currentTimeMillis();
      applyFriends(call("PUT", "/v1/me/friends", b));
   }

   private static void applyFriends(JsonObject r) {
      if (r != null) {
         if (r.has("friends")) {
            List<com.nightshade.manager.Friends.Status> list = new ArrayList<>();
            for (JsonElement e : r.getAsJsonArray("friends")) {
               JsonObject o = e.getAsJsonObject();
               list.add(new com.nightshade.manager.Friends.Status(o.get("name").getAsString(), o.get("online").getAsBoolean(), o.get("address").getAsString()));
            }

            com.nightshade.manager.Friends.setStatuses(list);
         }

         applyInvites(r);
      }
   }

   private static void applyInvites(JsonObject r) {
      if (r.has("invites")) {
         for (JsonElement e : r.getAsJsonArray("invites")) {
            JsonObject o = e.getAsJsonObject();
            String from = o.get("from").getAsString(), address = o.get("address").getAsString();
            Minecraft.getInstance().execute(() -> com.nightshade.manager.Friends.invited(from, address));
         }
      }
   }

   /** Invites a mutual friend to your server; done gets an error, or null when it was sent. Runs done on the game thread. */
   public static void inviteFriend(String name, String address, java.util.function.Consumer<String> done) {
      WORKER.submit(() -> {
         String error;
         if (!online()) {
            error = "Sign in to Nightshade first (Wardrobe)";
         } else {
            JsonObject b = new JsonObject();
            b.addProperty("to", name);
            b.addProperty("address", address);
            error = call("POST", "/v1/me/friends/invite", b) != null ? null : (lastError != null ? lastError : "Couldn't reach Nightshade - try again in a moment");
         }

         Minecraft.getInstance().execute(() -> done.accept(error));
      });
   }

   public static void outfitChanged() {
      outfitDirtyAt = System.currentTimeMillis();
   }

   public static void playedMinute() {
      if (online()) {
         String server = currentServer();
         String address = com.nightshade.manager.Friends.sharedAddress();
         WORKER.submit(() -> {
            JsonObject body = new JsonObject();
            if (server != null) {
               body.addProperty("server", server);
            }

            if (!address.isEmpty()) {
               body.addProperty("address", address);
            }

            JsonObject r = call("POST", "/v1/me/heartbeat", body);
            if (r != null) {
               applyInvites(r);
            }

            if (r != null && r.has("points")) {
               points = r.get("points").getAsInt();
               streak = r.get("streak").getAsInt();
               weekMinutes = r.has("weekMinutes") ? r.get("weekMinutes").getAsInt() : weekMinutes;
               weekGoalDone = r.has("weekGoalDone") ? r.get("weekGoalDone").getAsBoolean() : weekGoalDone;
               if (r.has("notes") && !r.getAsJsonArray("notes").isEmpty()) {
                  for (JsonElement n : r.getAsJsonArray("notes")) {
                     JsonObject o = n.getAsJsonObject();
                     notify(o.get("title").getAsString(), o.get("text").getAsString());
                  }

                  refreshProfile();
               }
            }
         });
      }
   }

   @Nullable
   static String currentServer() {
      Minecraft mc = Minecraft.getInstance();
      if (!mc.isLocalServer() && mc.getCurrentServer() != null && mc.getCurrentServer().ip != null) {
         String ip = mc.getCurrentServer().ip.trim().toLowerCase(Locale.ROOT);
         if (ip.endsWith(":25565")) {
            ip = ip.substring(0, ip.length() - 6);
         }

         return ip.isEmpty() ? null : ip;
      } else {
         return null;
      }
   }

   @Nullable
   public static String setInviter(String name) {
      JsonObject b = new JsonObject();
      b.addProperty("name", name.trim());
      return withNotes(call("POST", "/v1/me/invite", b));
   }

   public static String webCode() {
      if (webCodeForTest != null) {
         return webCodeForTest;
      } else {
         JsonObject r = call("POST", "/v1/me/weblink", new JsonObject());
         return r != null && r.has("code") ? r.get("code").getAsString() : null;
      }
   }

   public static String redeemCode(String code) {
      JsonObject b = new JsonObject();
      b.addProperty("code", code.trim());
      return withNotes(call("POST", "/v1/me/redeem", b));
   }

   private static String withNotes(JsonObject r) {
      if (r != null && r.has("points")) {
         applyProfile(r);
         if (r.has("notes")) {
            for (JsonElement n : r.getAsJsonArray("notes")) {
               JsonObject o = n.getAsJsonObject();
               notify(o.get("title").getAsString(), o.get("text").getAsString());
            }
         }

         return null;
      } else {
         return lastError != null ? lastError : "Couldn't reach the Nightshade service - try again in a moment";
      }
   }

   public static Map<Catalog.Category, String> outfitOf(Entity e) {
      if (seeOthers && e != null) {
         Map<Catalog.Category, String> o = REMOTE.get(e.getUUID());
         return o != null && !o.isEmpty() ? o : null;
      } else {
         return null;
      }
   }

   public static boolean isUser(UUID id) {
      if (USERS.contains(id)) {
         return true;
      } else {
         Minecraft mc = Minecraft.getInstance();
         return online() && shareMine && !Wardrobe.hidden() && id.equals(mc.getUser().getProfileId());
      }
   }

   public static void markUserForTest(UUID id, boolean user) {
      if (user) {
         USERS.add(id);
      } else {
         USERS.remove(id);
      }
   }

   public static void putRemoteForTest(UUID id, Map<Catalog.Category, String> outfit) {
      USERS.add(id);
      REMOTE.put(id, outfit);
      FETCHED.put(id, 4611686018427387903L);
   }

   private static void fetchOutfits(List<UUID> ids) {
      try {
         StringBuilder q = new StringBuilder();

         for (UUID id : ids) {
            q.append(q.isEmpty() ? "" : ",").append(id.toString().replace("-", ""));
         }

         JsonObject r = call("GET", "/v1/outfits?uuids=" + q, null);
         long now = System.currentTimeMillis();

         for (UUID id : ids) {
            String key = id.toString().replace("-", "");
            REMOTE.put(id, r != null && r.has(key) ? parseOutfit(r.getAsJsonObject(key)) : Map.of());
            if (r != null && r.has(key)) {
               USERS.add(id);
            } else if (r != null) {
               USERS.remove(id);
            }

            FETCHED.put(id, r == null ? now - 120000L + 30000L : now);
         }
      } finally {
         IN_FLIGHT.removeAll(ids);
      }
   }

   private static Map<Catalog.Category, String> parseOutfit(JsonObject o) {
      Map<Catalog.Category, String> out = new EnumMap<>(Catalog.Category.class);

      for (Catalog.Category c : Catalog.Category.values()) {
         if (o.has(c.name())) {
            Catalog.Item item = Catalog.byId(o.get(c.name()).getAsString());
            if (item != null && item.category == c) {
               out.put(c, item.id);
            }
         }
      }

      return out;
   }

   private static Path tokenFile() {
      return FabricLoader.getInstance().getConfigDir().resolve("nightshade").resolve("cosmetics-session.json");
   }

   private static void signIn() {
      try {
         Minecraft mc = Minecraft.getInstance();
         User user = mc.getUser();
         UUID id = user.getProfileId();
         if (id == null) {
            status = "Offline account - cosmetics stay on this computer";
         } else {
            String uuid = id.toString().replace("-", "");
            String saved = readSavedToken(uuid);
            if (saved != null) {
               token = saved;
               if (refreshProfile()) {
                  finishSignIn(id);
                  return;
               }

               token = null;
            }

            JsonObject start = new JsonObject();
            start.addProperty("uuid", uuid);
            start.addProperty("name", user.getName());
            JsonObject s = call("POST", "/v1/auth/start", start);
            if (s != null && s.has("serverId")) {
               String serverId = s.get("serverId").getAsString();

               try {
                  MinecraftSessionService sessions = mc.getMinecraftSessionService();
                  sessions.joinServer(id, user.getAccessToken(), serverId);
               } catch (Exception var14) {
                  status = "Only Microsoft accounts can share cosmetics";
                  return;
               }

               JsonObject fin = new JsonObject();
               fin.addProperty("serverId", serverId);
               JsonObject f = call("POST", "/v1/auth/finish", fin);
               if (f != null && f.has("token")) {
                  token = f.get("token").getAsString();
                  saveToken(uuid, token);
                  applyProfile(f.getAsJsonObject("profile"));
                  finishSignIn(id);
               } else {
                  status = "Sign-in was refused - working offline";
               }
            } else {
               status = "Cosmetics service unreachable - working offline";
            }
         }
      } catch (Exception var15) {
         status = "Cosmetics sync failed - working offline";
      } finally {
         if (online) {
            signInFails = 0;
         } else if (++signInFails >= MAX_SIGN_IN_TRIES) {
            status = "Sign-in failed " + MAX_SIGN_IN_TRIES + " times - restart the game to try again";
         }

         signingIn = false;
      }
   }

   private static void finishSignIn(UUID id) {
      signedInAs = id;
      online = true;
      status = "Online - other Nightshade players can see your cosmetics";
      importOnce();
      // owner: items unlocked locally while offline never reached the server, so the menu showed them as unowned
      if (OwnerKey.present() && !owned.containsAll(Wardrobe.localOwned())) {
         admin("unlock_all", 0, OwnerKey.secret());
      }

      outfitChanged();
   }

   private static void importOnce() {
      JsonObject me = call("GET", "/v1/me", null);
      if (me != null && (!me.has("imported") || !me.get("imported").getAsBoolean())) {
         JsonObject b = new JsonObject();
         b.addProperty("points", Wardrobe.localPoints());
         JsonArray arr = new JsonArray();

         for (String id : Wardrobe.localOwned()) {
            arr.add(id);
         }

         b.add("owned", arr);
         JsonObject r = call("POST", "/v1/me/import", b);
         if (r != null && r.has("points")) {
            applyProfile(r);
            notify("Cosmetics are online", "Moved over " + r.get("importedItems").getAsInt() + " items and " + r.get("importedPoints").getAsInt() + " points");
         }
      }
   }

   private static boolean refreshProfile() {
      JsonObject me = call("GET", "/v1/me", null);
      if (me != null && me.has("points")) {
         applyProfile(me);
         return true;
      } else {
         return false;
      }
   }

   private static void applyProfile(JsonObject p) {
      if (p != null) {
         points = p.get("points").getAsInt();
         streak = p.has("streak") ? p.get("streak").getAsInt() : streak;
         weekMinutes = p.has("weekMinutes") ? p.get("weekMinutes").getAsInt() : weekMinutes;
         weekGoalDone = p.has("weekGoalDone") ? p.get("weekGoalDone").getAsBoolean() : weekGoalDone;
         Set<String> own = new HashSet<>();

         for (JsonElement e : p.getAsJsonArray("owned")) {
            own.add(e.getAsString());
         }

         owned = own;
         invitedBy = p.has("invitedBy") && !p.get("invitedBy").isJsonNull() ? p.get("invitedBy").getAsString() : null;
         canBeInvited = p.has("canBeInvited") && p.get("canBeInvited").getAsBoolean();
         if (p.has("invites") && p.get("invites").isJsonObject()) {
            JsonObject inv = p.getAsJsonObject("invites");
            invitesJoined = inv.has("joined") ? inv.get("joined").getAsInt() : 0;
            invitesPaid = inv.has("paid") && !inv.get("paid").isJsonNull() ? inv.get("paid").getAsInt() : 0;
            invitesMax = inv.has("max") ? inv.get("max").getAsInt() : 10;
         }

         if (p.has("challenges")) {
            Set<Integer> c = new HashSet<>();
            for (JsonElement e : p.getAsJsonArray("challenges")) {
               c.add(e.getAsInt());
            }

            challengesClaimed = c;
         }

         giftClaimed = p.has("gift") && p.get("gift").getAsBoolean();

         togetherToday = p.has("togetherToday") ? p.get("togetherToday").getAsInt() : 0;
         togetherMax = p.has("togetherMax") ? p.get("togetherMax").getAsInt() : 60;
         if (p.has("history")) {
            List<String[]> h = new ArrayList<>();

            for (JsonElement e : p.getAsJsonArray("history")) {
               JsonObject o = e.getAsJsonObject();
               int d = o.get("delta").getAsInt();
               String when = Instant.ofEpochMilli(o.get("ts").getAsLong()).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("MMM d, HH:mm"));
               h.add(new String[]{o.get("reason").getAsString(), (d >= 0 ? "+" : "") + d, when});
            }

            history = h;
         }
      }
   }

   public static boolean unlock(Catalog.Item item) {
      JsonObject b = new JsonObject();
      b.addProperty("item", item.id);
      JsonObject r = call("POST", "/v1/me/unlock", b);
      if (r != null && r.has("points")) {
         applyProfile(r);
         return owned.contains(item.id);
      } else {
         return false;
      }
   }

   public static boolean buyBundle() {
      JsonObject r = call("POST", "/v1/me/bundle", null);
      if (r != null && r.has("points")) {
         applyProfile(r);
         return true;
      } else {
         return false;
      }
   }

   public static boolean admin(String action, int amount, String ownerKey) {
      UUID me = signedInAs;
      if (me == null) {
         return false;
      } else {
         JsonObject b = new JsonObject();
         b.addProperty("key", ownerKey);
         b.addProperty("action", action);
         b.addProperty("uuid", me.toString().replace("-", ""));
         b.addProperty("amount", amount);
         JsonObject r = call("POST", "/v1/admin", b);
         if (r != null && r.has("points")) {
            applyProfile(r);
            return true;
         } else {
            return false;
         }
      }
   }

   private static void sendOutfit() {
      JsonObject b = new JsonObject();
      JsonObject o = new JsonObject();
      boolean hide = Wardrobe.hidden() || !shareMine;

      for (Catalog.Category c : Catalog.Category.values()) {
         String id = Wardrobe.equipped(c);
         if (id != null && !hide) {
            o.addProperty(c.name(), id);
         }
      }

      b.add("outfit", o);
      b.addProperty("show", !hide);
      call("PUT", "/v1/me/outfit", b);
   }

   private static JsonObject call(String method, String path, JsonObject body) {
      try {
         Builder b = HttpRequest.newBuilder(URI.create("https://nightshade-cosmetics.nightshadeclient.workers.dev" + path))
            .timeout(Duration.ofSeconds(8L))
            .header("User-Agent", "Nightshade/" + NightshadeClient.VERSION)
            .header("Content-Type", "application/json");
         if (token != null) {
            b.header("Authorization", "Bearer " + token);
         }

         b.method(method, body == null ? BodyPublishers.noBody() : BodyPublishers.ofString(body.toString()));
         HttpResponse<String> r = HTTP.send(b.build(), BodyHandlers.ofString());
         if (r.statusCode() == 401 && token != null && !path.startsWith("/v1/auth")) {
            online = false;
            token = null;
            if (!signingIn) { // an expired saved token during sign-in must still wait its minute
               lastAttempt = 0L;
            }
         }

         if (r.statusCode() / 100 == 2) {
            lastError = null;
            JsonElement e = JsonParser.parseString(r.body());
            return e.isJsonObject() ? e.getAsJsonObject() : null;
         } else {
            try {
               JsonElement e = JsonParser.parseString(r.body());
               lastError = e.isJsonObject() && e.getAsJsonObject().has("error")
                  ? e.getAsJsonObject().get("error").getAsString()
                  : "The service said no (" + r.statusCode() + ")";
            } catch (Exception var6) {
               lastError = "The service said no (" + r.statusCode() + ")";
            }

            return null;
         }
      } catch (Exception var7) {
         return null;
      }
   }

   private static String readSavedToken(String uuid) {
      try {
         if (Files.isRegularFile(tokenFile())) {
            JsonObject o = JsonParser.parseString(Files.readString(tokenFile(), StandardCharsets.UTF_8)).getAsJsonObject();
            if (o.has(uuid)) {
               return o.get(uuid).getAsString();
            }
         }
      } catch (Exception var2) {
      }

      return null;
   }

   private static void saveToken(String uuid, String value) {
      try {
         JsonObject o = Files.isRegularFile(tokenFile())
            ? JsonParser.parseString(Files.readString(tokenFile(), StandardCharsets.UTF_8)).getAsJsonObject()
            : new JsonObject();
         o.addProperty(uuid, value);
         Files.createDirectories(tokenFile().getParent());
         Files.writeString(tokenFile(), o.toString(), StandardCharsets.UTF_8);
      } catch (Exception var3) {
      }
   }

   private static void notify(String title, String text) {
      Minecraft.getInstance().execute(() -> {
         try {
            NightshadeClient.client().notifications().success(title, text);
         } catch (RuntimeException var3) {
         }
      });
   }

   // ---- cloud backup and short profile codes (1.53); callbacks run on the game thread ----

   /** Uploads a settings backup; done gets an error, or null when it worked. */
   public static void uploadBackup(String blob, java.util.function.Consumer<String> done) {
      WORKER.submit(() -> {
         String error;
         if (!online()) {
            error = "Sign in to Nightshade first (Wardrobe)";
         } else {
            JsonObject b = new JsonObject();
            b.addProperty("data", blob);
            error = call("PUT", "/v1/me/settings", b) != null ? null : (lastError != null ? lastError : "Couldn't reach Nightshade - try again in a moment");
         }

         Minecraft.getInstance().execute(() -> done.accept(error));
      });
   }

   /** Fetches your backup: done gets {data, updated} (data is null when there is none), or null when it failed. */
   public static void fetchBackup(java.util.function.Consumer<JsonObject> done) {
      WORKER.submit(() -> {
         JsonObject r = online() ? call("GET", "/v1/me/settings", null) : null;
         Minecraft.getInstance().execute(() -> done.accept(r));
      });
   }

   /** Stores a long profile code and gives back its 8-letter short code, or null. */
   public static void shareProfile(String longCode, java.util.function.Consumer<String> done) {
      WORKER.submit(() -> {
         JsonObject r = null;
         if (online()) {
            JsonObject b = new JsonObject();
            b.addProperty("code", longCode);
            r = call("POST", "/v1/me/share", b);
         }

         String code = r != null && r.has("code") ? r.get("code").getAsString() : null;
         Minecraft.getInstance().execute(() -> done.accept(code));
      });
   }

   /** The long profile code behind a short one, or null. Works without signing in. */
   public static void fetchShared(String shortCode, java.util.function.Consumer<String> done) {
      WORKER.submit(() -> {
         JsonObject r = call("GET", "/v1/share/" + shortCode, null);
         String code = r != null && r.has("code") ? r.get("code").getAsString() : null;
         Minecraft.getInstance().execute(() -> done.accept(code));
      });
   }

   public static String currentServerForTest() {
      return currentServer();
   }

   public static void socialForTest(String inviter, boolean canInvite, int joined, int paid, int together) {
      invitedBy = inviter;
      canBeInvited = canInvite;
      invitesJoined = joined;
      invitesPaid = paid;
      togetherToday = together;
   }

   public static JsonObject shopForTest() {
      return call("GET", "/v1/shop", null);
   }

   public static JsonObject lookupForTest(String uuids) {
      return call("GET", "/v1/outfits?uuids=" + uuids, null);
   }
}
