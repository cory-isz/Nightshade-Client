package com.nightshade.manager;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.nightshade.input.Keybind;
import com.nightshade.module.BindMode;
import com.nightshade.module.HudModule;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.ModuleSetting;
import com.nightshade.util.Log;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class ConfigManager {
   public static final int CONFIG_VERSION = 1;
   private static final long SAVE_DELAY_MILLIS = 750L;
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
   private final ClientManager client;
   private final Path root;
   private final Path modulesDir;
   private final Path clientFile;
   private final Set<Module> dirtyModules = new LinkedHashSet<>();
   private boolean clientDirty;
   private boolean loading;
   private long lastChangeMillis;
   private ModuleCategory lastCategory = ModuleCategory.HUD;
   private final Set<String> flags = new HashSet<>();

   public ConfigManager(ClientManager client, Path root) {
      this.client = client;
      this.root = root;
      this.modulesDir = root.resolve("modules");
      this.clientFile = root.resolve("client.json");
   }

   public void markDirty(Module module) {
      if (!this.loading) {
         synchronized (this.dirtyModules) {
            this.dirtyModules.add(module);
         }

         this.lastChangeMillis = System.currentTimeMillis();
      }
   }

   public void markClientDirty() {
      if (!this.loading) {
         this.clientDirty = true;
         this.lastChangeMillis = System.currentTimeMillis();
      }
   }

   public void tick() {
      if ((this.clientDirty || !this.dirtyModules.isEmpty()) && System.currentTimeMillis() - this.lastChangeMillis >= 750L) {
         this.saveDirty();
      }
   }

   public boolean hasPendingChanges() {
      return this.clientDirty || !this.dirtyModules.isEmpty();
   }

   public void loadAll() {
      this.loading = true;
      List<Module> toEnable = new ArrayList<>();

      try {
         Files.createDirectories(this.modulesDir);
         this.loadClientFile();

         for (Module module : this.client.modules().getModules()) {
            Boolean enabled = this.loadModule(module);
            boolean wantEnabled = enabled != null ? enabled : module.isEnabledByDefault();
            if (wantEnabled && module.isToggleable()) {
               if (this.client.modules().isCategoryEnabled(module.getCategory())) {
                  toEnable.add(module);
               } else {
                  this.client.modules().restoreSuspended(module);
               }
            }
         }
      } catch (IOException var15) {
         Log.error("Could not create config directory " + this.root, var15);
      } finally {
         this.loading = false;
      }

      this.loading = true;

      try {
         for (Module modulex : toEnable) {
            this.client.modules().setEnabled(modulex, true);
         }
      } finally {
         this.loading = false;
      }

      Log.info("Configuration loaded from {}", this.root);
   }

   private void loadClientFile() {
      if (!Files.exists(this.clientFile)) {
         this.clientDirty = true;
      } else {
         JsonObject json = this.readJson(this.clientFile);
         if (json == null) {
            this.clientDirty = true;
         } else {
            if (json.has("categories") && json.get("categories").isJsonObject()) {
               JsonObject categories = json.getAsJsonObject("categories");

               for (ModuleCategory category : ModuleCategory.values()) {
                  JsonElement element = categories.get(category.id());
                  if (element != null && element.isJsonObject()) {
                     JsonObject object = element.getAsJsonObject();
                     if (object.has("enabled") && object.get("enabled").isJsonPrimitive()) {
                        this.client.modules().restoreCategoryState(category, object.get("enabled").getAsBoolean());
                     }
                  }
               }
            }

            if (json.has("flags") && json.get("flags").isJsonArray()) {
               for (JsonElement flag : json.getAsJsonArray("flags")) {
                  this.flags.add(flag.getAsString());
               }
            }

            if (json.has("gui") && json.get("gui").isJsonObject()) {
               JsonObject gui = json.getAsJsonObject("gui");
               this.lastCategory = parseEnum(ModuleCategory.class, gui.get("lastCategory"), ModuleCategory.HUD);
            }
         }
      }
   }

   private Boolean loadModule(Module module) {
      Path file = this.moduleFile(module);
      if (!Files.exists(file)) {
         synchronized (this.dirtyModules) {
            this.dirtyModules.add(module);
            return null;
         }
      } else {
         JsonObject json = this.readJson(file);
         if (json == null) {
            synchronized (this.dirtyModules) {
               this.dirtyModules.add(module);
               return null;
            }
         } else {
            return this.readModuleData(module, json);
         }
      }
   }

   public Boolean readModuleData(Module module, JsonObject json) {
      if (json.has("keybind")) {
         Keybind bind = Keybind.fromJson(json.get("keybind"));
         if (bind != null) {
            module.setKeybindRaw(bind);
         } else {
            Log.warn("Invalid keybind for module {} ignored", module.getId());
         }
      }

      BindMode mode = parseEnum(BindMode.class, json.get("bindMode"), null);
      if (mode != null) {
         module.setBindMode(mode);
      }

      if (json.has("settings") && json.get("settings").isJsonObject()) {
         JsonObject settings = json.getAsJsonObject("settings");

         for (ModuleSetting<?> setting : module.getSettings()) {
            JsonElement value = settings.get(setting.getName());
            if (value != null && !setting.fromJson(value)) {
               Log.warn("Invalid value for {}.{} ignored", module.getId(), setting.getName());
            }
         }
      }

      if (module instanceof HudModule hud && json.has("hud") && json.get("hud").isJsonObject()) {
         hud.readHud(json.getAsJsonObject("hud"));
      }

      return json.has("enabled") && json.get("enabled").isJsonPrimitive() ? json.get("enabled").getAsBoolean() : null;
   }

   public JsonObject readJson(Path file) {
      try {
         String content = Files.readString(file, StandardCharsets.UTF_8);
         JsonElement element = JsonParser.parseString(content);
         if (element.isJsonObject()) {
            return element.getAsJsonObject();
         } else {
            throw new IOException("Root element is not an object");
         }
      } catch (Exception var6) {
         Exception e = var6;
         Path backup = file.resolveSibling(file.getFileName().toString().replace(".json", "") + ".corrupt-" + System.currentTimeMillis() + ".json");

         try {
            Files.move(file, backup, StandardCopyOption.REPLACE_EXISTING);
            Log.warn("Corrupt config {} moved to {} ({})", file, backup.getFileName(), e.getMessage());
         } catch (IOException var5) {
            Log.error("Could not back up corrupt config " + file, var5);
         }

         return null;
      }
   }

   private static <E extends Enum<E>> E parseEnum(Class<E> type, JsonElement element, E fallback) {
      if (element != null && element.isJsonPrimitive()) {
         try {
            return Enum.valueOf(type, element.getAsString());
         } catch (IllegalArgumentException var4) {
            return fallback;
         }
      } else {
         return fallback;
      }
   }

   public void saveDirty() {
      List<Module> pending;
      synchronized (this.dirtyModules) {
         pending = new ArrayList<>(this.dirtyModules);
         this.dirtyModules.clear();
      }

      for (Module module : pending) {
         this.saveModule(module);
      }

      if (this.clientDirty) {
         this.clientDirty = false;
         this.saveClientFile();
      }
   }

   public void saveAll() {
      synchronized (this.dirtyModules) {
         this.dirtyModules.clear();
      }

      for (Module module : this.client.modules().getModules()) {
         this.saveModule(module);
      }

      this.clientDirty = false;
      this.saveClientFile();
   }

   private void saveModule(Module module) {
      this.write(this.moduleFile(module), this.exportModule(module));
   }

   public JsonObject exportModule(Module module) {
      JsonObject json = new JsonObject();
      json.addProperty("version", 1);
      json.addProperty("enabled", module.isEnabled() || this.client.modules().isSuspended(module));
      json.add("keybind", module.getKeybind().toJson());
      json.addProperty("bindMode", module.getBindMode().name());
      JsonObject settings = new JsonObject();

      for (ModuleSetting<?> setting : module.getSettings()) {
         if (setting.persistent()) {
            settings.add(setting.getName(), setting.toJson());
         }
      }

      json.add("settings", settings);
      if (module instanceof HudModule hud) {
         json.add("hud", hud.writeHud());
      }

      return json;
   }

   private void saveClientFile() {
      JsonObject json = new JsonObject();
      json.addProperty("version", 1);
      JsonObject categories = new JsonObject();

      for (ModuleCategory category : ModuleCategory.values()) {
         JsonObject object = new JsonObject();
         object.addProperty("enabled", this.client.modules().isCategoryEnabled(category));
         JsonArray suspended = new JsonArray();

         for (Module module : this.client.modules().getByCategory(category)) {
            if (this.client.modules().isSuspended(module)) {
               suspended.add(module.getId());
            }
         }

         object.add("suspended", suspended);
         categories.add(category.id(), object);
      }

      json.add("categories", categories);
      JsonObject gui = new JsonObject();
      gui.addProperty("lastCategory", this.lastCategory.name());
      json.add("gui", gui);
      JsonArray flagArray = new JsonArray();
      this.flags.forEach(flagArray::add);
      json.add("flags", flagArray);
      this.write(this.clientFile, json);
   }

   public void write(Path file, JsonObject json) {
      try {
         Files.createDirectories(file.getParent());
         Path temp = file.resolveSibling(file.getFileName() + ".tmp");
         Files.writeString(temp, GSON.toJson(json), StandardCharsets.UTF_8);

         try {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
         } catch (AtomicMoveNotSupportedException var5) {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
         }
      } catch (IOException var6) {
         Log.error("Failed to write config " + file, var6);
      }
   }

   private Path moduleFile(Module module) {
      return this.modulesDir.resolve(module.getCategory().id()).resolve(module.getId() + ".json");
   }

   public ModuleCategory getLastCategory() {
      return this.lastCategory;
   }

   public void setGuiState(ModuleCategory category) {
      if (category != this.lastCategory) {
         this.lastCategory = category;
         this.markClientDirty();
      }
   }

   public boolean hasFlag(String flag) {
      return this.flags.contains(flag);
   }

   public void setFlag(String flag) {
      if (this.flags.add(flag)) {
         this.markClientDirty();
      }
   }

   public void clearFlag(String flag) {
      if (this.flags.remove(flag)) {
         this.markClientDirty();
      }
   }

   public Path getRoot() {
      return this.root;
   }
}
