package com.nightshade.mods;

import com.mojang.blaze3d.platform.NativeImage;
import com.nightshade.net.Http;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public final class RemoteIcons {
   private final HttpClient http = Http.client(Duration.ofSeconds(10L)).followRedirects(Redirect.NORMAL).build();
   private final Map<String, ModIcons.Icon> loaded = new HashMap<>();
   private final Map<String, Boolean> requested = new HashMap<>();
   private int counter;
   private volatile boolean closed;

   @Nullable
   public ModIcons.Icon get(@Nullable String url) {
      if (url != null && !url.isEmpty()) {
         ModIcons.Icon icon = this.loaded.get(url);
         if (icon == null && this.requested.putIfAbsent(url, Boolean.TRUE) == null) {
            CompletableFuture.<byte[]>supplyAsync(() -> {
               try {
                  HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(15L)).GET().build();
                  byte[] bytes = this.http.send(request, BodyHandlers.ofByteArray()).body();
                  return bytes.length > 8 && bytes[0] == -119 && bytes[1] == 80 ? bytes : null;
               } catch (Exception var4) {
                  return null;
               }
            }, Util.nonCriticalIoPool()).thenAccept(bytes -> {
               if (bytes != null) {
                  Minecraft.getInstance().execute(() -> {
                     if (!this.closed) {
                        try {
                           NativeImage image = NativeImage.read(new ByteArrayInputStream(bytes));
                           ResourceLocation id = ResourceLocation.fromNamespaceAndPath("nightshade", "remote_icon/" + this.counter++);
                           Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "nightshade remote icon", image));
                           this.loaded.put(url, new ModIcons.Icon(id, image.getWidth(), image.getHeight()));
                        } catch (Exception var5) {
                        }
                     }
                  });
               }
            });
            return null;
         } else {
            return icon;
         }
      } else {
         return null;
      }
   }

   public void release() {
      this.closed = true;

      for (ModIcons.Icon icon : this.loaded.values()) {
         Minecraft.getInstance().getTextureManager().release(icon.id());
      }

      this.loaded.clear();
      this.requested.clear();
   }
}
