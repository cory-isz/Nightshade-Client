package com.nightshade.manager;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.nightshade.input.Keybind;
import com.nightshade.module.BindMode;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleSetting;
import com.nightshade.module.interfaces.ProfilesModule;
import com.nightshade.util.Log;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.Map.Entry;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.Disconnect;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.Join;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import org.jetbrains.annotations.Nullable;

public final class ProfileManager {
   private final ClientManager client;
   private final Path dir;
   private final Path serversFile;
   private final Map<String, String> serverProfiles = new LinkedHashMap<>();
   private final Path gamesFile;
   private final Map<String, String> gameProfiles = new LinkedHashMap<>();
   @Nullable
   private String currentGame;
   @Nullable
   private String candidateGame;
   private int candidateTicks;
   private int detectTicks;
   @Nullable
   private JsonObject beforeGameSnapshot;
   @Nullable
   private String activeGameProfile;
   @Nullable
   private JsonObject beforeServerSnapshot;
   @Nullable
   private String activeServerProfile;
   static final String CODE_PREFIX = "NSPROF1:";
   static final int MAX_CODE_BYTES = 262144;
   static final int MAX_BACKUP_BYTES = 8388608;
   private static final long AUTO_BACKUP_MS = 600000L;
   private final Path cloudFile;
   private long nextCloudCheck;
   private int lastBackupHash;
   private boolean cloudBusy;
   private boolean cloudNoticeShown;

   public ProfileManager(ClientManager client, Path configRoot) {
      this.client = client;
      this.dir = configRoot.resolve("profiles");
      this.serversFile = this.dir.resolve("servers.json");
      this.gamesFile = this.dir.resolve("games.json");
      this.cloudFile = this.dir.resolveSibling("cloud-backup.json");
   }

   public void init() {
      this.loadServerMap();
      this.loadGameMap();
      ClientPlayConnectionEvents.JOIN.register((Join)(handler, sender, mc) -> mc.execute(this::onJoin));
      ClientPlayConnectionEvents.DISCONNECT.register((Disconnect)(handler, mc) -> mc.execute(this::onLeave));
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)mc -> {
         if (this.beforeServerSnapshot != null && mc.getConnection() == null) {
            this.onLeave();
         }

         this.tickGame(mc);
         this.tickCloud(mc);
      });
   }

   public static boolean isValidName(String name) {
      return name != null && name.matches("[A-Za-z0-9 _-]{1,32}") && !name.isBlank();
   }

   private Path file(String name) {
      return this.dir.resolve(name.trim().replace(' ', '_') + ".json");
   }

   public List<String> list() {
      List<String> names = new ArrayList<>();
      if (!Files.isDirectory(this.dir)) {
         return names;
      } else {
         try (DirectoryStream<Path> stream = Files.newDirectoryStream(this.dir, "*.json")) {
            for (Path path : stream) {
               String file = path.getFileName().toString();
               if (!file.equals("servers.json") && !file.equals("games.json") && !file.contains(".corrupt-")) {
                  names.add(file.substring(0, file.length() - 5).replace('_', ' '));
               }
            }
         } catch (IOException var8) {
            Log.warn("Could not list profiles: {}", var8.toString());
         }

         names.sort(String.CASE_INSENSITIVE_ORDER);
         return names;
      }
   }

   public JsonObject snapshot() {
      JsonObject root = new JsonObject();
      root.addProperty("version", 1);
      JsonObject modules = new JsonObject();

      for (Module module : this.client.modules().getModules()) {
         modules.add(module.getId(), this.client.config().exportModule(module));
      }

      root.add("modules", modules);
      return root;
   }

   public void apply(JsonObject snapshot) {
      if (snapshot.has("modules") && snapshot.get("modules").isJsonObject()) {
         JsonObject modules = snapshot.getAsJsonObject("modules");
         boolean compact = snapshot.has("compact") && snapshot.get("compact").getAsBoolean();

         for (Entry<String, JsonElement> entry : modules.entrySet()) {
            Module module = this.client.modules().getById(entry.getKey());
            if (module != null && entry.getValue().isJsonObject()) {
               if (compact) {
                  JsonObject m = entry.getValue().getAsJsonObject();
                  JsonObject listed = m.has("settings") && m.get("settings").isJsonObject() ? m.getAsJsonObject("settings") : new JsonObject();

                  for (ModuleSetting<?> setting : module.getSettings()) {
                     if (setting.persistent() && !listed.has(setting.getName())) {
                        setting.reset();
                     }
                  }

               }

               // keybinds belong to the player, not the profile: switching profiles (or servers) keeps your keys
               Keybind keys = module.getKeybind();
               BindMode mode = module.getBindMode();
               Boolean enabled = this.client.config().readModuleData(module, entry.getValue().getAsJsonObject());
               module.setKeybindRaw(keys);
               module.setBindMode(mode);
               if (enabled != null
                  && module.isToggleable()
                  && module.isEnabled() != enabled
                  && (!enabled || this.client.modules().isCategoryEnabled(module.getCategory()))) {
                  this.client.modules().setEnabled(module, enabled);
               }

               module.markDirty();
            }
         }
      }
   }

   @Nullable
   public String shareCode(String name) {
      Path path = this.file(name);
      JsonObject full = Files.exists(path) ? this.client.config().readJson(path) : null;
      if (full != null && full.has("modules") && full.get("modules").isJsonObject()) {
         JsonObject out = new JsonObject();
         out.addProperty("version", 1);
         out.addProperty("compact", true);
         out.addProperty("name", name);
         JsonObject modules = new JsonObject();

         for (Entry<String, JsonElement> entry : full.getAsJsonObject("modules").entrySet()) {
            Module module = this.client.modules().getById(entry.getKey());
            if (module != null && entry.getValue().isJsonObject()) {
               JsonObject src = entry.getValue().getAsJsonObject();
               JsonObject m = new JsonObject();
               boolean enabled = src.has("enabled") && src.get("enabled").getAsBoolean();
               m.addProperty("enabled", enabled);
               if (src.has("keybind") && !src.get("keybind").equals(module.getDefaultKeybind().toJson())) {
                  m.add("keybind", src.get("keybind"));
               }

               if (src.has("bindMode") && !src.get("bindMode").getAsString().equals(module.getDefaultBindMode().name())) {
                  m.add("bindMode", src.get("bindMode"));
               }

               if (src.has("settings") && src.get("settings").isJsonObject()) {
                  JsonObject changed = new JsonObject();
                  JsonObject settings = src.getAsJsonObject("settings");

                  for (ModuleSetting<?> setting : module.getSettings()) {
                     JsonElement v = settings.get(setting.getName());
                     if (v != null && setting.persistent() && !v.equals(setting.defaultJson())) {
                        changed.add(setting.getName(), v);
                     }
                  }

                  if (changed.size() > 0) {
                     m.add("settings", changed);
                  }
               }

               if (enabled && src.has("hud")) {
                  m.add("hud", src.get("hud"));
               }

               modules.add(entry.getKey(), m);
            }
         }

         out.add("modules", modules);

         try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();

            try (GZIPOutputStream gz = new GZIPOutputStream(bytes)) {
               gz.write(out.toString().getBytes(StandardCharsets.UTF_8));
            }

            return "NSPROF1:" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
         } catch (IOException var19) {
            return null;
         }
      } else {
         return null;
      }
   }

   /** The base64 part of a profile code found anywhere in the text (chat messages, line breaks, standard or URL-safe alphabet), or null. */
   @Nullable
   static String codeBody(String text) {
      if (text == null) {
         return null;
      }

      int at = text.toUpperCase(Locale.ROOT).indexOf("NSPROF1:");
      if (at < 0) {
         return null;
      }

      StringBuilder out = new StringBuilder();

      for (char c : text.substring(at + "NSPROF1:".length()).toCharArray()) {
         if (Character.isLetterOrDigit(c) && c < 128 || c == '-' || c == '_') {
            out.append(c);
         } else if (c == '+') {
            out.append('-');
         } else if (c == '/') {
            out.append('_');
         } else if (!Character.isWhitespace(c) && c != '=') {
            break;
         }
      }

      return out.length() == 0 ? null : out.toString();
   }

   /** Whether the text holds a long profile code. */
   @Nullable
   public static String codeBodyOf(String text) {
      return codeBody(text);
   }

   public ProfileManager.Imported importCode(String text) {
      String body = codeBody(text);
      if (body != null) {
         JsonObject json;
         try {
            label100: {
               byte[] packed = Base64.getUrlDecoder().decode(body);
               if (packed.length > 0 && packed[0] == '{') {
                  // very early codes were plain JSON with no compression
                  json = JsonParser.parseString(new String(packed, StandardCharsets.UTF_8)).getAsJsonObject();
                  break label100;
               }

               ProfileManager.Imported i;
               try (GZIPInputStream gz = new GZIPInputStream(new ByteArrayInputStream(packed))) {
                  byte[] raw = gz.readNBytes(262145);
                  if (raw.length <= 262144) {
                     json = JsonParser.parseString(new String(raw, StandardCharsets.UTF_8)).getAsJsonObject();
                     break label100;
                  }

                  i = new ProfileManager.Imported(null, "That code is too big");
               }

               return i;
            }
         } catch (Exception var10) {
            return new ProfileManager.Imported(null, "That profile code is damaged - copy it again");
         }

         if (json.has("modules") && json.get("modules").isJsonObject()) {
            json.addProperty("compact", true);
            String base = json.has("name") && json.get("name").isJsonPrimitive() ? json.get("name").getAsString().replaceAll("[^A-Za-z0-9 _-]", "").trim() : "";
            if (base.isEmpty()) {
               base = "Shared";
            }

            if (base.length() > 26) {
               base = base.substring(0, 26).trim();
            }

            String name = base;
            Set<String> taken = new HashSet<>();

            for (String n : this.list()) {
               taken.add(n.toLowerCase(Locale.ROOT));
            }

            for (int i = 2; taken.contains(name.toLowerCase(Locale.ROOT)) && i < 100; i++) {
               name = base + " " + i;
            }

            json.addProperty("name", name);
            this.client.config().write(this.file(name), json);
            return new ProfileManager.Imported(name, null);
         } else {
            return new ProfileManager.Imported(null, "That profile code is damaged - copy it again");
         }
      } else {
         return new ProfileManager.Imported(null, "No profile code on your clipboard (they start with NSPROF1:)");
      }
   }

   // ---- cloud backup (1.53) ----

   /** Your current settings and every saved profile, gzipped and base64url-encoded, or null if it couldn't be built. */
   @Nullable
   public String backupBlob() {
      JsonObject root = new JsonObject();
      root.addProperty("version", 1);
      root.addProperty("saved", System.currentTimeMillis());
      root.add("current", this.snapshot());
      JsonObject saved = new JsonObject();

      for (String name : this.list()) {
         Path path = this.file(name);
         JsonObject json = Files.exists(path) ? this.client.config().readJson(path) : null;
         if (json != null) {
            saved.add(name, json);
         }
      }

      root.add("profiles", saved);

      try {
         ByteArrayOutputStream bytes = new ByteArrayOutputStream();

         try (GZIPOutputStream gz = new GZIPOutputStream(bytes)) {
            gz.write(root.toString().getBytes(StandardCharsets.UTF_8));
         }

         return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
      } catch (IOException e) {
         return null;
      }
   }

   /** Puts a backup back: saved profiles are written, then the settings are applied. Your keybinds stay as they are. Returns an error, or null. */
   @Nullable
   public String restoreBlob(String blob) {
      JsonObject root;
      try (GZIPInputStream gz = new GZIPInputStream(new ByteArrayInputStream(Base64.getUrlDecoder().decode(blob)))) {
         byte[] raw = gz.readNBytes(MAX_BACKUP_BYTES + 1);
         if (raw.length > MAX_BACKUP_BYTES) {
            return "That backup is too big";
         }

         root = JsonParser.parseString(new String(raw, StandardCharsets.UTF_8)).getAsJsonObject();
      } catch (Exception e) {
         return "That backup is damaged";
      }

      if (!root.has("current") || !root.get("current").isJsonObject()) {
         return "That backup is damaged";
      }

      if (root.has("profiles") && root.get("profiles").isJsonObject()) {
         for (Entry<String, JsonElement> entry : root.getAsJsonObject("profiles").entrySet()) {
            if (isValidName(entry.getKey()) && entry.getValue().isJsonObject()) {
               this.client.config().write(this.file(entry.getKey()), entry.getValue().getAsJsonObject());
            }
         }
      }

      this.apply(root.getAsJsonObject("current"));
      this.client.config().saveDirty();
      this.linkCloud();
      return null;
   }

   /** This install now backs up to the signed-in account by itself (after a manual backup or restore, or when the account has no backup yet). */
   public void linkCloud() {
      String who = accountName();
      if (who != null) {
         JsonObject json = Files.exists(this.cloudFile) ? this.client.config().readJson(this.cloudFile) : null;
         JsonObject out = json == null ? new JsonObject() : json;
         out.addProperty(who.toLowerCase(Locale.ROOT), true);
         this.client.config().write(this.cloudFile, out);
      }
   }

   private boolean cloudLinked() {
      String who = accountName();
      JsonObject json = who != null && Files.exists(this.cloudFile) ? this.client.config().readJson(this.cloudFile) : null;
      return json != null && json.has(who.toLowerCase(Locale.ROOT));
   }

   @Nullable
   private static String accountName() {
      try {
         return Minecraft.getInstance().getUser().getName();
      } catch (RuntimeException e) {
         return null;
      }
   }

   /**
    * Every 10 minutes while signed in: upload the backup if anything changed. A new install never uploads over a backup it
    * hasn't restored, so a fresh PC can't wipe your settings; it tells you a backup is waiting instead.
    */
   private void tickCloud(Minecraft mc) {
      long now = System.currentTimeMillis();
      if (this.cloudBusy || now < this.nextCloudCheck || !com.nightshade.cosmetic.CloudSync.online()) {
         return;
      }

      this.nextCloudCheck = now + AUTO_BACKUP_MS;
      if (this.cloudLinked()) {
         // the blob holds a timestamp, so compare a hash without it
         int hash = this.backupHashWithoutTime();
         String blob = hash != this.lastBackupHash ? this.backupBlob() : null;
         if (blob != null) {
            this.cloudBusy = true;
            com.nightshade.cosmetic.CloudSync.uploadBackup(blob, error -> {
               this.cloudBusy = false;
               if (error == null) {
                  this.lastBackupHash = hash;
               }
            });
         }
      } else {
         this.cloudBusy = true;
         com.nightshade.cosmetic.CloudSync.fetchBackup(r -> {
            this.cloudBusy = false;
            if (r != null) {
               if (r.has("data") && r.get("data").isJsonPrimitive()) {
                  if (this.cloudNoticeShown) {
                     return;
                  }

                  this.cloudNoticeShown = true;
                  this.client.notifications().info("Cloud backup", "Your settings backup was found - open Profiles and press Restore");
               } else {
                  this.linkCloud();
                  this.nextCloudCheck = 0L;
               }
            }
         });
      }
   }

   private int backupHashWithoutTime() {
      JsonObject root = new JsonObject();
      root.add("current", this.snapshot());
      JsonObject saved = new JsonObject();

      for (String name : this.list()) {
         Path path = this.file(name);
         JsonObject json = Files.exists(path) ? this.client.config().readJson(path) : null;
         if (json != null) {
            saved.add(name, json);
         }
      }

      root.add("profiles", saved);
      int h = root.toString().hashCode();
      return h == 0 ? 1 : h;
   }

   public String save(String name) {
      if (!isValidName(name)) {
         return "Use 1-32 letters, numbers, spaces, _ or -";
      } else {
         this.client.config().write(this.file(name), this.snapshot());
         return null;
      }
   }

   public boolean load(String name) {
      Path path = this.file(name);
      if (!Files.exists(path)) {
         return false;
      } else {
         JsonObject json = this.client.config().readJson(path);
         if (json == null) {
            this.client.notifications().error("Profiles", "Profile '" + name + "' is corrupt");
            return false;
         } else {
            this.apply(json);
            this.client.config().saveDirty();
            return true;
         }
      }
   }

   public boolean delete(String name) {
      try {
         boolean deleted = Files.deleteIfExists(this.file(name));
         this.serverProfiles.values().removeIf(value -> value.equalsIgnoreCase(name));
         if (this.gameProfiles.values().removeIf(value -> value.equalsIgnoreCase(name))) {
            this.saveGameMap();
         }

         this.saveServerMap();
         return deleted;
      } catch (IOException var3) {
         return false;
      }
   }

   @Nullable
   public static String currentServerAddress() {
      Minecraft mc = Minecraft.getInstance();
      ServerData info = mc.getCurrentServer();
      return info != null && !mc.isLocalServer() ? info.ip.trim().toLowerCase(Locale.ROOT) : null;
   }

   @Nullable
   public String profileForServer(String address) {
      return this.serverProfiles.get(address.toLowerCase(Locale.ROOT));
   }

   public Map<String, String> serverProfiles() {
      return this.serverProfiles;
   }

   public void linkServer(String address, @Nullable String profile) {
      String key = address.trim().toLowerCase(Locale.ROOT);
      if (profile == null) {
         this.serverProfiles.remove(key);
      } else {
         this.serverProfiles.put(key, profile);
      }

      this.saveServerMap();
   }

   private void onJoin() {
      String address = currentServerAddress();
      if (address != null) {
         String profile = this.profileForServer(address);
         if (profile != null && Files.exists(this.file(profile))) {
            this.beforeServerSnapshot = this.snapshot();
            if (this.load(profile)) {
               this.activeServerProfile = profile;
               this.client.notifications().info("Profiles", "Loaded '" + profile + "' for " + address);
            } else {
               this.beforeServerSnapshot = null;
            }
         }
      }
   }

   @Nullable
   public String currentGame() {
      return this.currentGame;
   }

   @Nullable
   public String profileForGame(@Nullable String game) {
      return game == null ? null : this.gameProfiles.get(game.toLowerCase(Locale.ROOT));
   }

   public Map<String, String> gameProfiles() {
      return this.gameProfiles;
   }

   @Nullable
   public String activeGameProfile() {
      return this.activeGameProfile;
   }

   public void linkGame(String game, @Nullable String profile) {
      String key = game.toLowerCase(Locale.ROOT);
      if (profile == null) {
         this.gameProfiles.remove(key);
      } else {
         this.gameProfiles.put(key, profile);
      }

      this.saveGameMap();
      if (game.equalsIgnoreCase(this.currentGame)) {
         this.switchGame(this.currentGame);
      }
   }

   private void tickGame(Minecraft mc) {
      if (++this.detectTicks >= 20) {
         this.detectTicks = 0;
         String game = mc.getConnection() == null ? null : GameDetector.current(mc);
         if (Objects.equals(game, this.currentGame)) {
            this.candidateGame = null;
            this.candidateTicks = 0;
         } else {
            if (!Objects.equals(game, this.candidateGame)) {
               this.candidateGame = game;
               this.candidateTicks = 0;
            }

            if (++this.candidateTicks >= 3 || game == null && mc.getConnection() == null) {
               this.candidateGame = null;
               this.candidateTicks = 0;
               this.switchGame(game);
            }
         }
      }
   }

   private void switchGame(@Nullable String game) {
      String next = this.profileForGame(game);
      if (next != null && !Files.exists(this.file(next))) {
         next = null;
      }

      if (this.activeGameProfile != null && next != null && next.equalsIgnoreCase(this.activeGameProfile)) {
         this.currentGame = game;
      } else {
         if (this.beforeGameSnapshot != null) {
            if (this.activeGameProfile != null && ProfilesModule.rememberServerChanges()) {
               this.save(this.activeGameProfile);
            }

            this.apply(this.beforeGameSnapshot);
            this.client.config().saveDirty();
            if (next == null) {
               this.client.notifications().info("Profiles", "Left " + this.currentGame + " - back to your usual setup");
            }

            this.beforeGameSnapshot = null;
            this.activeGameProfile = null;
         }

         this.currentGame = game;
         if (next != null) {
            this.beforeGameSnapshot = this.snapshot();
            if (this.load(next)) {
               this.activeGameProfile = next;
               this.client.notifications().info("Profiles", "Loaded '" + next + "' for " + game);
            } else {
               this.beforeGameSnapshot = null;
            }
         }
      }
   }

   public void setGameForTest(@Nullable String game) {
      this.switchGame(game);
   }

   private void loadGameMap() {
      this.gameProfiles.clear();
      if (Files.exists(this.gamesFile)) {
         JsonObject json = this.client.config().readJson(this.gamesFile);
         if (json != null) {
            for (Entry<String, JsonElement> entry : json.entrySet()) {
               if (entry.getValue().isJsonPrimitive()) {
                  this.gameProfiles.put(entry.getKey().toLowerCase(Locale.ROOT), entry.getValue().getAsString());
               }
            }
         }
      }
   }

   private void saveGameMap() {
      JsonObject json = new JsonObject();
      this.gameProfiles.forEach(json::addProperty);
      this.client.config().write(this.gamesFile, json);
   }

   private void onLeave() {
      if (this.beforeGameSnapshot != null) {
         this.apply(this.beforeGameSnapshot);
         this.beforeGameSnapshot = null;
         this.activeGameProfile = null;
      }

      this.currentGame = null;
      if (this.beforeServerSnapshot != null && this.activeServerProfile != null && ProfilesModule.rememberServerChanges()) {
         this.save(this.activeServerProfile);
      }

      if (this.beforeServerSnapshot != null) {
         this.apply(this.beforeServerSnapshot);
         this.client.config().saveDirty();
         this.client.notifications().info("Profiles", "Restored your setup from before '" + this.activeServerProfile + "'");
      }

      this.beforeServerSnapshot = null;
      this.activeServerProfile = null;
   }

   @Nullable
   public String activeServerProfile() {
      return this.activeServerProfile;
   }

   private void loadServerMap() {
      this.serverProfiles.clear();
      if (Files.exists(this.serversFile)) {
         JsonObject json = this.client.config().readJson(this.serversFile);
         if (json != null) {
            for (Entry<String, JsonElement> entry : json.entrySet()) {
               if (entry.getValue().isJsonPrimitive()) {
                  this.serverProfiles.put(entry.getKey().toLowerCase(Locale.ROOT), entry.getValue().getAsString());
               }
            }
         }
      }
   }

   private void saveServerMap() {
      JsonObject json = new JsonObject();
      this.serverProfiles.forEach(json::addProperty);
      this.client.config().write(this.serversFile, json);
   }

   public record Imported(@Nullable String name, @Nullable String error) {
   }
}
