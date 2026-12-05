package com.nightshade.mods;

import com.nightshade.gui.ClickGuiScreen;
import com.nightshade.util.Log;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import java.util.function.Function;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;
import net.minecraft.client.gui.screens.Screen;
import org.jetbrains.annotations.Nullable;

public final class ModConfigScreens {
   private static final List<String> TEXT_EXTENSIONS = List.of(
      ".json", ".json5", ".jsonc", ".toml", ".properties", ".cfg", ".conf", ".txt", ".yml", ".yaml", ".ini"
   );
   private Map<String, Function<Screen, Screen>> factories;

   @Nullable
   public Function<Screen, Screen> factory(String modId) {
      if ("nightshade".equals(modId)) {
         return ClickGuiScreen::new;
      } else {
         if (this.factories == null) {
            this.factories = discover();
         }

         return this.factories.get(modId);
      }
   }

   private static Map<String, Function<Screen, Screen>> discover() {
      Map<String, Function<Screen, Screen>> map = new HashMap<>();

      List<EntrypointContainer<Object>> containers;
      try {
         containers = FabricLoader.getInstance().getEntrypointContainers("modmenu", Object.class);
      } catch (Throwable var17) {
         return map;
      }

      for (EntrypointContainer<Object> container : containers) {
         String modId = container.getProvider().getMetadata().getId();

         try {
            Object api = container.getEntrypoint();
            Method single = api.getClass().getMethod("getModConfigScreenFactory");
            Object factory = single.invoke(api);
            Function<Screen, Screen> function = wrap(factory);
            if (function != null) {
               map.put(modId, function);
            }

            Method provided = api.getClass().getMethod("getProvidedConfigScreenFactories");
            if (provided.invoke(api) instanceof Map<?, ?> otherMap) {
               for (Entry<?, ?> entry : otherMap.entrySet()) {
                  Function<Screen, Screen> other = wrap(entry.getValue());
                  if (other != null && entry.getKey() instanceof String id) {
                     map.putIfAbsent(id, other);
                  }
               }
            }
         } catch (Throwable var18) {
            Log.warn("Config screen of {} unavailable: {}", modId, var18.toString());
         }
      }

      return map;
   }

   @Nullable
   private static Function<Screen, Screen> wrap(@Nullable Object factory) {
      if (factory == null) {
         return null;
      } else {
         Method create = null;

         for (Method method : factory.getClass().getMethods()) {
            if (method.getName().equals("create") && method.getParameterCount() == 1) {
               create = method;
               break;
            }
         }

         if (create == null) {
            return null;
         } else {
            Method target = create;
            target.setAccessible(true);
            return parent -> {
               try {
                  return target.invoke(factory, parent) instanceof Screen s ? s : null;
               } catch (Throwable var5x) {
                  Log.warn("Config screen failed to open: {}", var5x.toString());
                  return null;
               }
            };
         }
      }
   }

   public List<Path> configFiles(String modId) {
      List<Path> result = new ArrayList<>();
      Path configDir = FabricLoader.getInstance().getConfigDir();
      String id = modId.toLowerCase(Locale.ROOT);
      String alt = id.replace('-', '_');

      try (DirectoryStream<Path> stream = Files.newDirectoryStream(configDir)) {
         for (Path path : stream) {
            String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
            if (name.startsWith(id) || name.startsWith(alt)) {
               if (Files.isDirectory(path)) {
                  collect(path, result, 2);
               } else if (isText(path)) {
                  result.add(path);
               }
            }
         }
      } catch (IOException var12) {
      }

      return result;
   }

   private static void collect(Path dir, List<Path> out, int depth) throws IOException {
      if (depth >= 0) {
         try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
            for (Path path : stream) {
               if (Files.isDirectory(path)) {
                  collect(path, out, depth - 1);
               } else if (isText(path)) {
                  out.add(path);
               }
            }
         }
      }
   }

   private static boolean isText(Path path) {
      String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
      return TEXT_EXTENSIONS.stream().anyMatch(name::endsWith) && !name.contains(".corrupt-");
   }
}
