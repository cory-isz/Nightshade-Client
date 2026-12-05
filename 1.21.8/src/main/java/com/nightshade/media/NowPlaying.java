package com.nightshade.media;

import com.mojang.blaze3d.platform.NativeImage;
import com.nightshade.util.Log;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public final class NowPlaying {
   public static final ResourceLocation ART = ResourceLocation.fromNamespaceAndPath("nightshade", "now_playing_art");
   private static final int ART_SIZE = 64;
   private static volatile MediaInfo current;
   private static volatile String status = "";
   private static volatile boolean spotifyOnly;
   private static int users;
   private static Thread worker;
   private static MediaSource source;
   private static volatile MediaSource override;
   private static String artKey = "";
   private static volatile boolean artReady;
   private static DynamicTexture artTexture;

   private NowPlaying() {
   }

   @Nullable
   public static MediaInfo current() {
      return current;
   }

   public static String status() {
      return status;
   }

   public static boolean hasArt() {
      return artReady;
   }

   public static void setSpotifyOnly(boolean value) {
      spotifyOnly = value;
   }

   public static void setOverrideForTest(@Nullable MediaSource fake) {
      override = fake;
   }

   public static synchronized void acquire() {
      users++;
      if (worker == null) {
         worker = new Thread(NowPlaying::loop, "Nightshade Now Playing");
         worker.setDaemon(true);
         worker.start();
      }
   }

   public static synchronized void release() {
      users = Math.max(0, users - 1);
      if (users == 0 && worker != null) {
         worker.interrupt();
         worker = null;
      }
   }

   public static void control(String command) {
      MediaSource s = override != null ? override : source;
      if (s != null) {
         Thread t = new Thread(() -> {
            try {
               s.control(command);
            } catch (Exception var3) {
               status = "Could not control the player: " + var3.getMessage();
            }
         }, "Nightshade media control");
         t.setDaemon(true);
         t.start();
      }
   }

   private static MediaSource createSource() throws Exception {
      String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
      if (os.contains("win")) {
         return new WindowsMediaSource();
      } else {
         return (MediaSource)(os.contains("mac") ? new MacMediaSource() : new LinuxMediaSource());
      }
   }

   private static void loop() {
      try {
         for (; !Thread.currentThread().isInterrupted(); Thread.sleep(1000L)) {
            try {
               MediaSource s = override;
               if (s == null) {
                  if (source == null) {
                     source = createSource();
                  }

                  s = source;
               }

               MediaInfo info = s.poll(spotifyOnly);
               current = info;
               status = info == null ? "Nothing playing" : "Playing from " + info.player();
               if (info != null && !info.key().equals(artKey)) {
                  artKey = info.key();
                  loadArt(info.art());
               }
            } catch (Exception var14) {
               current = null;
               status = var14.getMessage() == null ? var14.getClass().getSimpleName() : var14.getMessage();
            }
         }
      } catch (InterruptedException var15) {
      } finally {
         synchronized (NowPlaying.class) {
            if (source != null && worker == null) {
               source.close();
               source = null;
            }
         }

         current = null;
      }
   }

   private static void loadArt(@Nullable String where) {
      artReady = false;
      if (where != null && !where.isBlank()) {
         try {
            byte[] bytes;
            if (!where.startsWith("http://") && !where.startsWith("https://")) {
               Path path = where.startsWith("file://") ? Path.of(URI.create(where)) : Path.of(where);
               bytes = Files.readAllBytes(path);
            } else {
               HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5L)).followRedirects(Redirect.NORMAL).build();
               bytes = http.send(HttpRequest.newBuilder(URI.create(where)).timeout(Duration.ofSeconds(8L)).GET().build(), BodyHandlers.ofByteArray()).body();
            }

            BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
            if (image == null) {
               return;
            }

            int side = Math.min(image.getWidth(), image.getHeight());
            BufferedImage square = new BufferedImage(64, 64, 2);
            Graphics2D g = square.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(
               image,
               0,
               0,
               64,
               64,
               (image.getWidth() - side) / 2,
               (image.getHeight() - side) / 2,
               (image.getWidth() + side) / 2,
               (image.getHeight() + side) / 2,
               null
            );
            g.dispose();
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            ImageIO.write(square, "png", png);
            byte[] pngBytes = png.toByteArray();
            Minecraft.getInstance().execute(() -> {
               try (InputStream in = new ByteArrayInputStream(pngBytes)) {
                  NativeImage nativeImage = NativeImage.read(in);
                  if (artTexture == null) {
                     artTexture = new DynamicTexture(() -> "nightshade now playing art", nativeImage);
                     Minecraft.getInstance().getTextureManager().register(ART, artTexture);
                  } else {
                     artTexture.setPixels(nativeImage);
                     artTexture.upload();
                  }

                  artReady = true;
               } catch (Exception var6x) {
                  Log.warn("Now Playing: could not show album art: {}", var6x.getMessage());
               }
            });
         } catch (Exception var8) {
            Log.warn("Now Playing: could not load album art: {}", var8.getMessage());
         }
      }
   }
}
