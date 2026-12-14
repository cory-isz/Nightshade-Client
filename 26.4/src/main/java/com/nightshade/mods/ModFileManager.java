package com.nightshade.mods;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.Blaze3D;
import com.nightshade.util.Log;
import com.nightshade.util.NotificationManager;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ContactInformation;
import net.fabricmc.loader.api.metadata.ModDependency;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.fabricmc.loader.api.metadata.Person;
import net.fabricmc.loader.api.metadata.ModDependency.Kind;
import net.minecraft.util.Util;
import net.minecraft.util.Util.OS;
import org.jetbrains.annotations.Nullable;

public final class ModFileManager {
   private static final Set<String> BUILTIN = Set.of("minecraft", "java", "fabricloader", "mixinextras");
   private static final String DISABLED_SUFFIX = ".disabled";
   private final NotificationManager notifications;
   private final Path modsDir;
   private final Path pendingFile;
   private final Map<Path, ModEntry.State> sessionStates = new HashMap<>();
   private final List<String[]> deferred = new ArrayList<>();

   public ModFileManager(Path configRoot, NotificationManager notifications) {
      this.notifications = notifications;
      this.modsDir = FabricLoader.getInstance().getGameDir().resolve("mods").toAbsolutePath().normalize();
      this.pendingFile = configRoot.resolve("pending-mod-changes.txt");

      try {
         Files.deleteIfExists(this.pendingFile);
      } catch (IOException var4) {
      }
   }

   public Path modsDir() {
      return this.modsDir;
   }

   public int pendingChanges() {
      return this.sessionStates.size();
   }

   public List<ModEntry> scan(boolean includeLibraries) {
      List<ModEntry> result = new ArrayList<>();
      Map<String, List<String>> dependents = this.dependents();

      for (ModContainer container : FabricLoader.getInstance().getAllMods()) {
         boolean nested = container.getContainingMod().isPresent();
         if (!nested || includeLibraries) {
            result.add(this.fromContainer(container, nested, dependents));
         }
      }

      try (DirectoryStream<Path> stream = Files.isDirectory(this.modsDir) ? Files.newDirectoryStream(this.modsDir, "*.jar.disabled") : null) {
         if (stream != null) {
            for (Path file : stream) {
               ModEntry entry = this.fromDisabledJar(file);
               if (entry != null) {
                  result.add(entry);
               }
            }
         }
      } catch (IOException var10) {
         Log.warn("Could not list mods folder: {}", var10.toString());
      }

      result.sort(Comparator.<ModEntry, Boolean>comparing(e -> e.builtin()).thenComparing(e -> e.name().toLowerCase(Locale.ROOT)));
      return result;
   }

   private Map<String, List<String>> dependents() {
      Map<String, List<String>> map = new HashMap<>();

      for (ModContainer container : FabricLoader.getInstance().getAllMods()) {
         for (ModDependency dependency : container.getMetadata().getDependencies()) {
            if (dependency.getKind() == Kind.DEPENDS) {
               map.computeIfAbsent(dependency.getModId(), k -> new ArrayList<>()).add(container.getMetadata().getName());
            }
         }
      }

      return map;
   }

   private ModEntry fromContainer(ModContainer container, boolean nested, Map<String, List<String>> dependents) {
      ModMetadata meta = container.getMetadata();
      Path jar = this.topLevelJar(container);
      ModEntry.State state = jar != null ? this.sessionStates.getOrDefault(jar, ModEntry.State.ENABLED) : ModEntry.State.ENABLED;
      Map<String, String> contact = new LinkedHashMap<>();
      ContactInformation info = meta.getContact();
      info.get("homepage").ifPresent(v -> contact.put("Website", v));
      info.get("sources").ifPresent(v -> contact.put("Source", v));
      info.get("issues").ifPresent(v -> contact.put("Issues", v));
      List<String> authors = new ArrayList<>();

      for (Person person : meta.getAuthors()) {
         authors.add(person.getName());
      }

      return new ModEntry(
         meta.getId(),
         meta.getName(),
         meta.getVersion().getFriendlyString(),
         meta.getDescription(),
         authors,
         new ArrayList<>(meta.getLicense()),
         contact,
         meta.getEnvironment().name().toLowerCase(Locale.ROOT),
         (String)meta.getIconPath(64).orElse(null),
         jar,
         true,
         BUILTIN.contains(meta.getId()) || isBuiltinOrigin(container),
         nested,
         state,
         dependents.getOrDefault(meta.getId(), List.of())
      );
   }

   private static boolean isBuiltinOrigin(ModContainer container) {
      return container.getOrigin().getKind() != net.fabricmc.loader.api.metadata.ModOrigin.Kind.PATH;
   }

   @Nullable
   private Path topLevelJar(ModContainer container) {
      if (!container.getContainingMod().isPresent() && container.getOrigin().getKind() == net.fabricmc.loader.api.metadata.ModOrigin.Kind.PATH) {
         List<Path> paths = container.getOrigin().getPaths();
         if (paths.size() != 1) {
            return null;
         } else {
            Path path = paths.get(0).toAbsolutePath().normalize();
            return path.getFileName().toString().endsWith(".jar") && this.modsDir.equals(path.getParent()) ? path : null;
         }
      } else {
         return null;
      }
   }

   @Nullable
   private ModEntry fromDisabledJar(Path file) {
      try {
         ModEntry var9;
         try (ZipFile zip = new ZipFile(file.toFile())) {
            ZipEntry entry = zip.getEntry("fabric.mod.json");
            if (entry == null) {
               return null;
            }

            JsonObject json;
            try (InputStream in = zip.getInputStream(entry)) {
               json = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            }

            String id = string(json, "id", file.getFileName().toString());
            ModEntry.State state = this.sessionStates.getOrDefault(file, ModEntry.State.DISABLED);
            Map<String, String> contact = new LinkedHashMap<>();
            if (json.has("contact") && json.get("contact").isJsonObject()) {
               JsonObject c = json.getAsJsonObject("contact");
               if (c.has("homepage")) {
                  contact.put("Website", c.get("homepage").getAsString());
               }

               if (c.has("sources")) {
                  contact.put("Source", c.get("sources").getAsString());
               }

               if (c.has("issues")) {
                  contact.put("Issues", c.get("issues").getAsString());
               }
            }

            String icon = json.has("icon") && json.get("icon").isJsonPrimitive() ? json.get("icon").getAsString() : null;
            var9 = new ModEntry(
               id,
               string(json, "name", id),
               string(json, "version", "?"),
               string(json, "description", ""),
               stringList(json, "authors"),
               stringList(json, "license"),
               contact,
               string(json, "environment", "*"),
               icon,
               file,
               false,
               false,
               false,
               state,
               List.of()
            );
         }

         return var9;
      } catch (Exception var14) {
         Log.warn("Could not read disabled mod {}: {}", file.getFileName(), var14.toString());
         return null;
      }
   }

   private static String string(JsonObject json, String key, String fallback) {
      return json.has(key) && json.get(key).isJsonPrimitive() ? json.get(key).getAsString() : fallback;
   }

   private static List<String> stringList(JsonObject json, String key) {
      List<String> list = new ArrayList<>();
      JsonElement element = json.get(key);
      if (element == null) {
         return list;
      } else {
         if (element.isJsonPrimitive()) {
            list.add(element.getAsString());
         } else if (element.isJsonArray()) {
            for (JsonElement item : (JsonArray)element) {
               if (item.isJsonPrimitive()) {
                  list.add(item.getAsString());
               } else if (item.isJsonObject() && item.getAsJsonObject().has("name")) {
                  list.add(item.getAsJsonObject().get("name").getAsString());
               }
            }
         }

         return list;
      }
   }

   @Nullable
   public byte[] readFromJar(Path jar, String path) {
      try {
         byte[] var6;
         try (ZipFile zip = new ZipFile(jar.toFile())) {
            ZipEntry entry = zip.getEntry(path.startsWith("/") ? path.substring(1) : path);
            if (entry == null) {
               return null;
            }

            try (InputStream in = zip.getInputStream(entry)) {
               var6 = in.readAllBytes();
            }
         }

         return var6;
      } catch (IOException var12) {
         return null;
      }
   }

   public boolean disable(ModEntry entry) {
      if (entry.editable() && entry.state() == ModEntry.State.ENABLED) {
         Path target = entry.jar().resolveSibling(entry.jar().getFileName() + ".disabled");
         this.move(entry.jar(), target);
         this.sessionStates.put(entry.jar(), ModEntry.State.PENDING_DISABLE);
         return true;
      } else {
         return false;
      }
   }

   public boolean enable(ModEntry entry) {
      if (entry.jar() == null) {
         return false;
      } else if (entry.state() == ModEntry.State.PENDING_DISABLE) {
         Path disabled = entry.jar().resolveSibling(entry.jar().getFileName() + ".disabled");
         this.cancelDeferredFor(entry.jar());
         if (Files.exists(disabled)) {
            this.move(disabled, entry.jar());
         }

         this.sessionStates.remove(entry.jar());
         return true;
      } else if (entry.state() == ModEntry.State.DISABLED) {
         String fileName = entry.jar().getFileName().toString();
         Path target = entry.jar().resolveSibling(fileName.substring(0, fileName.length() - ".disabled".length()));
         if (Files.exists(target)) {
            this.notifications.error(entry.name(), target.getFileName() + " already exists");
            return false;
         } else {
            this.move(entry.jar(), target);
            this.sessionStates.put(entry.jar(), ModEntry.State.PENDING_ENABLE);
            return true;
         }
      } else if (entry.state() == ModEntry.State.PENDING_ENABLE) {
         String fileName = entry.jar().getFileName().toString();
         Path renamed = entry.jar().resolveSibling(fileName.substring(0, fileName.length() - ".disabled".length()));
         this.move(renamed, entry.jar());
         this.sessionStates.remove(entry.jar());
         return true;
      } else {
         return false;
      }
   }

   public boolean delete(ModEntry entry) {
      if (entry.editable() || entry.jar() != null && !entry.loaded()) {
         Path current = this.currentLocation(entry);

         try {
            Files.deleteIfExists(current);
         } catch (IOException var4) {
            this.deferred.add(new String[]{"delete", current.toString()});
         }

         this.sessionStates.put(entry.jar(), ModEntry.State.PENDING_DELETE);
         return true;
      } else {
         return false;
      }
   }

   public void deleteFile(Path jar) {
      try {
         Files.deleteIfExists(jar);
      } catch (IOException var3) {
         this.deferred.add(new String[]{"delete", jar.toString()});
      }
   }

   private Path currentLocation(ModEntry entry) {
      ModEntry.State state = entry.state();
      if (state == ModEntry.State.PENDING_DISABLE) {
         return entry.jar().resolveSibling(entry.jar().getFileName() + ".disabled");
      } else if (state == ModEntry.State.PENDING_ENABLE) {
         String fileName = entry.jar().getFileName().toString();
         return entry.jar().resolveSibling(fileName.substring(0, fileName.length() - ".disabled".length()));
      } else {
         return entry.jar();
      }
   }

   private void move(Path from, Path to) {
      try {
         Files.move(from, to);
      } catch (IOException var4) {
         Log.info("Deferring move of {} until the game exits ({})", from.getFileName(), var4.getClass().getSimpleName());
         this.deferred.add(new String[]{"move", from.toString(), to.toString()});
      }
   }

   private void cancelDeferredFor(Path jar) {
      this.deferred.removeIf(op -> op[1].equals(jar.toString()));
   }

   public void openModsFolder() {
      try {
         Files.createDirectories(this.modsDir);
      } catch (IOException var2) {
      }

      Blaze3D.openPath(this.modsDir);
   }

   public void onShutdown() {
      if (!this.deferred.isEmpty()) {
         StringBuilder script = new StringBuilder();
         script.append("Wait-Process -Id ").append(ProcessHandle.current().pid()).append(" -ErrorAction SilentlyContinue; Start-Sleep -Milliseconds 700; ");
         StringBuilder summary = new StringBuilder();

         for (String[] op : this.deferred) {
            if (op[0].equals("move")) {
               script.append("Move-Item -LiteralPath '").append(ps(op[1])).append("' -Destination '").append(ps(op[2])).append("' -Force; ");
               summary.append("move ").append(op[1]).append(" -> ").append(op[2]).append('\n');
            } else {
               script.append("Remove-Item -LiteralPath '").append(ps(op[1])).append("' -Force; ");
               summary.append("delete ").append(op[1]).append('\n');
            }
         }

         try {
            Files.writeString(this.pendingFile, summary.toString(), StandardCharsets.UTF_8);
         } catch (IOException var6) {
         }

         if (Util.getPlatform() != OS.WINDOWS) {
            Log.warn("Some mod file changes could not be applied:\n{}", summary);
         } else {
            try {
               new ProcessBuilder("powershell", "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden", "-Command", script.toString())
                  .redirectErrorStream(true)
                  .start();
               Log.info("Scheduled {} mod file change(s) to apply after exit", this.deferred.size());
            } catch (IOException var5) {
               Log.error("Could not start helper to apply mod changes; apply them manually:\n" + summary, var5);
            }
         }
      }
   }

   private static String ps(String path) {
      return path.replace("'", "''");
   }
}
