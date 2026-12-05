package com.nightshade.manager;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.nightshade.module.Module;
import com.nightshade.module.interfaces.ProfilesModule;
import com.nightshade.util.Log;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Map.Entry;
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

   public ProfileManager(ClientManager client, Path configRoot) {
      this.client = client;
      this.dir = configRoot.resolve("profiles");
      this.serversFile = this.dir.resolve("servers.json");
      this.gamesFile = this.dir.resolve("games.json");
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
               if (!file.equals("servers.json") && !file.contains(".corrupt-")) {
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

         for (Entry<String, JsonElement> entry : modules.entrySet()) {
            Module module = this.client.modules().getById(entry.getKey());
            if (module != null && entry.getValue().isJsonObject()) {
               Boolean enabled = this.client.config().readModuleData(module, entry.getValue().getAsJsonObject());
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
}
