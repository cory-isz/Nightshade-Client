package com.nightshade.account;

import com.nightshade.util.Log;
import com.sun.jna.platform.win32.Crypt32Util;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.TimeUnit;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

public final class TokenVault {
   private static final String SERVICE = "Nightshade Client";

   private TokenVault() {
   }

   public static String protect(String key, String token) {
      try {
         switch (Util.getPlatform()) {
            case WINDOWS:
               byte[] encrypted = Crypt32Util.cryptProtectData(token.getBytes(StandardCharsets.UTF_8));
               return "dpapi:" + Base64.getEncoder().encodeToString(encrypted);
            case OSX:
               if (run(null, "/usr/bin/security", "add-generic-password", "-U", "-a", key, "-s", "Nightshade Client", "-w", token) != null) {
                  return "keychain:" + key;
               }
               break;
            case LINUX:
               if (run(token, "secret-tool", "store", "--label=Nightshade Client " + key, "service", "Nightshade Client", "account", key) != null) {
                  return "secret-service:" + key;
               }
         }
      } catch (Throwable var3) {
         Log.warn("OS credential storage unavailable ({}); storing token in the owner-only file", var3.toString());
      }

      return "plain:" + token;
   }

   @Nullable
   public static String reveal(String stored) {
      if (stored == null) {
         return null;
      } else {
         try {
            if (stored.startsWith("dpapi:")) {
               byte[] decrypted = Crypt32Util.cryptUnprotectData(Base64.getDecoder().decode(stored.substring(6)));
               return new String(decrypted, StandardCharsets.UTF_8);
            } else if (stored.startsWith("keychain:")) {
               return run(null, "/usr/bin/security", "find-generic-password", "-a", stored.substring(9), "-s", "Nightshade Client", "-w");
            } else if (stored.startsWith("secret-service:")) {
               return run(null, "secret-tool", "lookup", "service", "Nightshade Client", "account", stored.substring(15));
            } else {
               return stored.startsWith("plain:") ? stored.substring(6) : stored;
            }
         } catch (Throwable var2) {
            Log.warn("Could not read protected token: {}", var2.toString());
            return null;
         }
      }
   }

   public static void forget(@Nullable String stored) {
      if (stored != null) {
         try {
            if (stored.startsWith("keychain:")) {
               run(null, "/usr/bin/security", "delete-generic-password", "-a", stored.substring(9), "-s", "Nightshade Client");
            } else if (stored.startsWith("secret-service:")) {
               run(null, "secret-tool", "clear", "service", "Nightshade Client", "account", stored.substring(15));
            }
         } catch (Throwable var2) {
         }
      }
   }

   public static TokenVault.Method methodOf(@Nullable String stored) {
      if (stored == null || stored.startsWith("plain:")) {
         return TokenVault.Method.PLAIN;
      } else if (stored.startsWith("dpapi:")) {
         return TokenVault.Method.DPAPI;
      } else if (stored.startsWith("keychain:")) {
         return TokenVault.Method.KEYCHAIN;
      } else {
         return stored.startsWith("secret-service:") ? TokenVault.Method.SECRET_SERVICE : TokenVault.Method.PLAIN;
      }
   }

   @Nullable
   private static String run(@Nullable String stdin, String... command) throws IOException, InterruptedException {
      Process process;
      try {
         process = new ProcessBuilder(command).redirectErrorStream(false).start();
      } catch (IOException var7) {
         return null;
      }

      if (stdin != null) {
         try (OutputStream out = process.getOutputStream()) {
            out.write(stdin.getBytes(StandardCharsets.UTF_8));
         }
      } else {
         process.getOutputStream().close();
      }

      if (!process.waitFor(10L, TimeUnit.SECONDS)) {
         process.destroyForcibly();
         return null;
      } else {
         String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
         return process.exitValue() == 0 ? output : null;
      }
   }

   public static enum Method {
      DPAPI("Windows DPAPI"),
      KEYCHAIN("macOS Keychain"),
      SECRET_SERVICE("Linux keyring"),
      PLAIN("file (owner-only)");

      private final String label;

      private Method(String label) {
         this.label = label;
      }

      public String label() {
         return this.label;
      }
   }
}
