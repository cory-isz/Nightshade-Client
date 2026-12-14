package com.nightshade.update;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.nightshade.NightshadeClient;
import com.nightshade.net.Http;
import com.nightshade.util.Log;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import net.minecraft.SharedConstants;

public final class UpdateChecker {
   public static final String PROJECT = "nightshadeclient";
   public static final String PAGE = "https://modrinth.com/mod/nightshadeclient";
   private static volatile UpdateChecker.Update available;
   private static volatile String status = "not checked";
   private static volatile boolean started;

   private UpdateChecker() {
   }

   public static void checkOnce(boolean includeBeta) {
      if (!started) {
         started = true;
         Thread thread = new Thread(() -> check(includeBeta), "Nightshade update check");
         thread.setDaemon(true);
         thread.start();
      }
   }

   public static UpdateChecker.Update available() {
      return available;
   }

   public static String status() {
      return status;
   }

   static void check(boolean includeBeta) {
      String mc = SharedConstants.getCurrentVersion().name();

      try {
         HttpClient http = Http.client(Duration.ofSeconds(10L)).followRedirects(Redirect.NORMAL).build();
         String query = "?loaders=" + enc("[\"fabric\"]") + "&game_versions=" + enc("[\"" + mc + "\"]");
         HttpRequest request = HttpRequest.newBuilder(URI.create("https://api.modrinth.com/v2/project/nightshadeclient/version" + query))
            .timeout(Duration.ofSeconds(15L))
            .header("User-Agent", "Nightshade-Client/" + NightshadeClient.VERSION + " (update check; https://modrinth.com/mod/nightshadeclient)")
            .GET()
            .build();
         HttpResponse<String> response = http.send(request, BodyHandlers.ofString());
         if (response.statusCode() == 404) {
            status = "project not public yet";
            return;
         }

         if (response.statusCode() != 200) {
            status = "Modrinth returned HTTP " + response.statusCode();
            return;
         }

         available = newest(JsonParser.parseString(response.body()), NightshadeClient.VERSION, includeBeta);
         status = available == null ? "up to date" : "update " + available.version();
      } catch (Exception var6) {
         status = "offline (" + var6.getClass().getSimpleName() + ")";
         Log.info("Update check skipped: {}", var6.toString());
      }
   }

   static UpdateChecker.Update newest(JsonElement json, String current, boolean includeBeta) {
      if (json != null && json.isJsonArray()) {
         UpdateChecker.Update best = null;

         for (JsonElement element : json.getAsJsonArray()) {
            JsonObject v = element.getAsJsonObject();
            String type = v.has("version_type") ? v.get("version_type").getAsString() : "release";
            if (!"alpha".equals(type) && (!"beta".equals(type) || includeBeta)) {
               String number = v.get("version_number").getAsString();
               if (compare(number, current) > 0 && (best == null || compare(number, best.version()) > 0)) {
                  best = new UpdateChecker.Update(number, "https://modrinth.com/mod/nightshadeclient/version/" + v.get("id").getAsString(), type);
               }
            }
         }

         return best;
      } else {
         return null;
      }
   }

   public static int compare(String a, String b) {
      int[] x = numbers(a);
      int[] y = numbers(b);

      for (int i = 0; i < Math.max(x.length, y.length); i++) {
         int p = i < x.length ? x[i] : 0;
         int q = i < y.length ? y[i] : 0;
         if (p != q) {
            return p < q ? -1 : 1;
         }
      }

      return 0;
   }

   private static int[] numbers(String version) {
      String core = version.replaceFirst("^[^0-9]*", "").split("[^0-9.]", 2)[0];
      String[] parts = core.split("\\.");
      int[] out = new int[parts.length];

      for (int i = 0; i < parts.length; i++) {
         try {
            out[i] = parts[i].isEmpty() ? 0 : Integer.parseInt(parts[i]);
         } catch (NumberFormatException var6) {
            out[i] = 0;
         }
      }

      return out;
   }

   private static String enc(String s) {
      return URLEncoder.encode(s, StandardCharsets.UTF_8);
   }

   public record Update(String version, String url, String type) {
   }
}
