package com.nightshade.mods;

import com.mojang.blaze3d.platform.NativeImage;
import com.nightshade.util.Log;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public final class ModIcons {
   private final ModFileManager files;
   private final Map<String, Optional<ModIcons.Icon>> cache = new HashMap<>();
   private int counter;

   public ModIcons(ModFileManager files) {
      this.files = files;
   }

   @Nullable
   public ModIcons.Icon get(ModEntry entry) {
      String key = entry.id() + (entry.loaded() ? "" : ":disabled");
      return this.cache.computeIfAbsent(key, k -> this.load(entry)).orElse(null);
   }

   private Optional<ModIcons.Icon> load(ModEntry entry) {
      if (entry.iconPath() == null) {
         return Optional.empty();
      } else {
         try {
            Optional var5;
            try (InputStream in = this.open(entry)) {
               if (in == null) {
                  return Optional.empty();
               }

               NativeImage image = NativeImage.read(in);
               ResourceLocation id = ResourceLocation.fromNamespaceAndPath("nightshade", "modicon/" + sanitize(entry.id()) + "_" + this.counter++);
               Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "nightshade mod icon " + entry.id(), image));
               var5 = Optional.of(new ModIcons.Icon(id, image.getWidth(), image.getHeight()));
            }

            return var5;
         } catch (Exception var8) {
            Log.warn("Could not load icon for {}: {}", entry.id(), var8.toString());
            return Optional.empty();
         }
      }
   }

   @Nullable
   private InputStream open(ModEntry entry) throws Exception {
      if (entry.loaded()) {
         Optional<ModContainer> container = FabricLoader.getInstance().getModContainer(entry.id());
         if (container.isEmpty()) {
            return null;
         } else {
            Optional<Path> path = container.get().findPath(entry.iconPath());
            return path.isPresent() ? Files.newInputStream(path.get()) : null;
         }
      } else {
         byte[] bytes = this.files.readFromJar(entry.jar(), entry.iconPath());
         return bytes == null ? null : new ByteArrayInputStream(bytes);
      }
   }

   private static String sanitize(String id) {
      return id.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_");
   }

   public void release() {
      for (Optional<ModIcons.Icon> icon : this.cache.values()) {
         icon.ifPresent(value -> Minecraft.getInstance().getTextureManager().release(value.id()));
      }

      this.cache.clear();
   }

   public record Icon(ResourceLocation id, int width, int height) {
   }
}
