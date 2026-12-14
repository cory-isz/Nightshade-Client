package com.nightshade.cosmetic;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import net.fabricmc.loader.api.FabricLoader;

public final class OwnerKey {
   private static final String LOCK = "93d4b5cfe0b05f65e6cf1f85a0a28715c64fe2ce5e9b2f846909d706aa7fa8b8";
   private static Boolean cached;
   private static long checkedAt;

   private OwnerKey() {
   }

   public static boolean present() {
      long now = System.currentTimeMillis();
      if (cached != null && now - checkedAt < 5000L) {
         return cached;
      } else {
         checkedAt = now;
         cached = check(FabricLoader.getInstance().getConfigDir().resolve("nightshade").resolve("owner.key"));
         return cached;
      }
   }

   static boolean check(Path file) {
      try {
         if (Files.isRegularFile(file) && Files.size(file) <= 4096L) {
            String secret = Files.readString(file, StandardCharsets.UTF_8).trim();
            byte[] d = MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();

            for (byte b : d) {
               sb.append(String.format("%02x", b));
            }

            return MessageDigest.isEqual(
               sb.toString().getBytes(StandardCharsets.US_ASCII),
               "93d4b5cfe0b05f65e6cf1f85a0a28715c64fe2ce5e9b2f846909d706aa7fa8b8".getBytes(StandardCharsets.US_ASCII)
            );
         } else {
            return false;
         }
      } catch (Exception var8) {
         return false;
      }
   }

   public static String secret() {
      try {
         Path f = FabricLoader.getInstance().getConfigDir().resolve("nightshade").resolve("owner.key");
         return present() ? Files.readString(f, StandardCharsets.UTF_8).trim() : "";
      } catch (Exception var1) {
         return "";
      }
   }

   public static void forgetCache() {
      cached = null;
   }
}
