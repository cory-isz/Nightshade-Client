package com.nightshade.account;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.nightshade.Edition;
import com.nightshade.net.Http;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpRequest.Builder;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

public final class MicrosoftAuth {
   private static final String CLIENT_ID = Edition.microsoftClientId();
   private static final String SCOPE = "service::user.auth.xboxlive.com::MBI_SSL";
   private static final String DEVICE_CODE_URL = "https://login.live.com/oauth20_connect.srf";
   private static final String TOKEN_URL = "https://login.live.com/oauth20_token.srf";
   private static final String XBL_URL = "https://user.auth.xboxlive.com/user/authenticate";
   private static final String XSTS_URL = "https://xsts.auth.xboxlive.com/xsts/authorize";
   private static final String MC_LOGIN_URL = "https://api.minecraftservices.com/authentication/login_with_xbox";
   private static final String MC_PROFILE_URL = "https://api.minecraftservices.com/minecraft/profile";
   private HttpClient http;

   // built on first sign-in: creating an HttpClient sets up TLS, which cost ~120 ms at start-up
   private synchronized HttpClient http() {
      if (this.http == null) {
         this.http = Http.client(Duration.ofSeconds(15L)).build();
      }

      return this.http;
   }

   public MicrosoftAuth.DeviceCode requestDeviceCode() throws IOException, InterruptedException, MicrosoftAuth.AuthException {
      if (CLIENT_ID.isEmpty()) {
         throw new IOException("Microsoft sign-in is not part of this edition");
      } else {
         JsonObject json = this.postForm(
            "https://login.live.com/oauth20_connect.srf",
            "client_id=" + CLIENT_ID + "&scope=" + enc("service::user.auth.xboxlive.com::MBI_SSL") + "&response_type=device_code"
         );
         if (!json.has("user_code")) {
            throw new MicrosoftAuth.AuthException("Microsoft did not return a device code: " + json);
         } else {
            return new MicrosoftAuth.DeviceCode(
               json.get("user_code").getAsString(),
               json.get("device_code").getAsString(),
               json.get("verification_uri").getAsString(),
               json.has("interval") ? json.get("interval").getAsInt() : 5,
               System.currentTimeMillis() + json.get("expires_in").getAsLong() * 1000L
            );
         }
      }
   }

   public MicrosoftAuth.Result pollAndLogin(MicrosoftAuth.DeviceCode code, AtomicBoolean cancelled, Consumer<String> status) throws IOException, InterruptedException, MicrosoftAuth.AuthException {
      int interval = Math.max(1, code.intervalSeconds());

      while (!cancelled.get()) {
         if (System.currentTimeMillis() > code.expiresAtMillis()) {
            throw new MicrosoftAuth.AuthException("The code expired. Start the sign-in again.");
         }

         Thread.sleep(interval * 1000L);
         if (cancelled.get()) {
            break;
         }

         JsonObject json = this.postForm(
            "https://login.live.com/oauth20_token.srf",
            "grant_type=" + enc("urn:ietf:params:oauth:grant-type:device_code") + "&client_id=" + CLIENT_ID + "&device_code=" + enc(code.deviceCode())
         );
         if (json.has("access_token")) {
            status.accept("Signing in to Xbox Live...");
            return this.completeLogin(json.get("access_token").getAsString(), json.get("refresh_token").getAsString(), status);
         }

         String error = json.has("error") ? json.get("error").getAsString() : "unknown_error";
         switch (error) {
            case "authorization_pending":
               break;
            case "slow_down":
               interval += 5;
               break;
            case "authorization_declined":
               throw new MicrosoftAuth.AuthException("Sign-in was declined.");
            case "expired_token":
               throw new MicrosoftAuth.AuthException("The code expired. Start the sign-in again.");
            default:
               throw new MicrosoftAuth.AuthException("Microsoft sign-in failed: " + error);
         }
      }

      throw new MicrosoftAuth.AuthException("Cancelled");
   }

   public MicrosoftAuth.Result refresh(String refreshToken, Consumer<String> status) throws IOException, InterruptedException, MicrosoftAuth.AuthException {
      status.accept("Refreshing Microsoft session...");
      if (CLIENT_ID.isEmpty()) {
         throw new IOException("Microsoft sign-in is not part of this edition");
      } else {
         JsonObject json = this.postForm(
            "https://login.live.com/oauth20_token.srf",
            "grant_type=refresh_token&client_id="
               + CLIENT_ID
               + "&scope="
               + enc("service::user.auth.xboxlive.com::MBI_SSL")
               + "&refresh_token="
               + enc(refreshToken)
         );
         if (!json.has("access_token")) {
            throw new MicrosoftAuth.AuthException("Saved sign-in expired. Remove the account and sign in again.");
         } else {
            return this.completeLogin(
               json.get("access_token").getAsString(), json.has("refresh_token") ? json.get("refresh_token").getAsString() : refreshToken, status
            );
         }
      }
   }

   private MicrosoftAuth.Result completeLogin(String msAccessToken, String refreshToken, Consumer<String> status) throws IOException, InterruptedException, MicrosoftAuth.AuthException {
      JsonObject xblBody = new JsonObject();
      JsonObject xblProps = new JsonObject();
      xblProps.addProperty("AuthMethod", "RPS");
      xblProps.addProperty("SiteName", "user.auth.xboxlive.com");
      xblProps.addProperty("RpsTicket", msAccessToken);
      xblBody.add("Properties", xblProps);
      xblBody.addProperty("RelyingParty", "http://auth.xboxlive.com");
      xblBody.addProperty("TokenType", "JWT");
      HttpResponse<String> xblResponse = this.postJson("https://user.auth.xboxlive.com/user/authenticate", xblBody, null);
      if (xblResponse.statusCode() != 200) {
         throw new MicrosoftAuth.AuthException("Xbox Live authentication failed (HTTP " + xblResponse.statusCode() + ")");
      } else {
         JsonObject xbl = JsonParser.parseString(xblResponse.body()).getAsJsonObject();
         String xblToken = xbl.get("Token").getAsString();
         status.accept("Authorising with Xbox services...");
         JsonObject xstsBody = new JsonObject();
         JsonObject xstsProps = new JsonObject();
         xstsProps.addProperty("SandboxId", "RETAIL");
         JsonArray userTokens = new JsonArray();
         userTokens.add(xblToken);
         xstsProps.add("UserTokens", userTokens);
         xstsBody.add("Properties", xstsProps);
         xstsBody.addProperty("RelyingParty", "rp://api.minecraftservices.com/");
         xstsBody.addProperty("TokenType", "JWT");
         HttpResponse<String> xstsResponse = this.postJson("https://xsts.auth.xboxlive.com/xsts/authorize", xstsBody, null);
         if (xstsResponse.statusCode() == 401) {
            throw new MicrosoftAuth.AuthException(xstsError(xstsResponse.body()));
         } else if (xstsResponse.statusCode() != 200) {
            throw new MicrosoftAuth.AuthException("XSTS authorisation failed (HTTP " + xstsResponse.statusCode() + ")");
         } else {
            JsonObject xsts = JsonParser.parseString(xstsResponse.body()).getAsJsonObject();
            String xstsToken = xsts.get("Token").getAsString();
            JsonObject claims = xsts.getAsJsonObject("DisplayClaims").getAsJsonArray("xui").get(0).getAsJsonObject();
            String userHash = claims.get("uhs").getAsString();
            String xuid = claims.has("xid") ? claims.get("xid").getAsString() : "";
            status.accept("Signing in to Minecraft...");
            JsonObject mcBody = new JsonObject();
            mcBody.addProperty("identityToken", "XBL3.0 x=" + userHash + ";" + xstsToken);
            HttpResponse<String> mcResponse = this.postJson("https://api.minecraftservices.com/authentication/login_with_xbox", mcBody, null);
            if (mcResponse.statusCode() != 200) {
               throw new MicrosoftAuth.AuthException("Minecraft login failed (HTTP " + mcResponse.statusCode() + ")");
            } else {
               JsonObject mc = JsonParser.parseString(mcResponse.body()).getAsJsonObject();
               String mcToken = mc.get("access_token").getAsString();
               long expiresAt = System.currentTimeMillis() + mc.get("expires_in").getAsLong() * 1000L;
               status.accept("Loading profile...");
               HttpRequest profileRequest = HttpRequest.newBuilder(URI.create("https://api.minecraftservices.com/minecraft/profile"))
                  .timeout(Duration.ofSeconds(20L))
                  .header("Authorization", "Bearer " + mcToken)
                  .GET()
                  .build();
               HttpResponse<String> profileResponse = this.http().send(profileRequest, BodyHandlers.ofString());
               if (profileResponse.statusCode() == 404) {
                  throw new MicrosoftAuth.AuthException("This Microsoft account does not own Minecraft: Java Edition.");
               } else if (profileResponse.statusCode() != 200) {
                  throw new MicrosoftAuth.AuthException("Could not load Minecraft profile (HTTP " + profileResponse.statusCode() + ")");
               } else {
                  JsonObject profile = JsonParser.parseString(profileResponse.body()).getAsJsonObject();
                  String name = profile.get("name").getAsString();
                  UUID uuid = parseUndashedUuid(profile.get("id").getAsString());
                  return new MicrosoftAuth.Result(name, uuid, mcToken, expiresAt, refreshToken, xuid);
               }
            }
         }
      }
   }

   private static String xstsError(String body) {
      try {
         long code = JsonParser.parseString(body).getAsJsonObject().get("XErr").getAsLong();
         if (code == 2148916233L) {
            return "This Microsoft account has no Xbox profile. Sign in once at xbox.com, then try again.";
         } else if (code == 2148916235L) {
            return "Xbox Live is not available in your country.";
         } else if (code == 2148916236L || code == 2148916237L) {
            return "This account needs adult verification on xbox.com.";
         } else {
            return code == 2148916238L ? "Child account: an adult must add it to a Microsoft family." : "Xbox authorisation refused (XErr " + code + ")";
         }
      } catch (RuntimeException var3) {
         return "Xbox authorisation refused";
      }
   }

   static UUID parseUndashedUuid(String id) {
      String dashed = id.length() == 32 ? id.replaceFirst("(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})", "$1-$2-$3-$4-$5") : id;
      return UUID.fromString(dashed);
   }

   private JsonObject postForm(String url, String body) throws IOException, InterruptedException, MicrosoftAuth.AuthException {
      HttpRequest request = HttpRequest.newBuilder(URI.create(url))
         .timeout(Duration.ofSeconds(20L))
         .header("Content-Type", "application/x-www-form-urlencoded")
         .POST(BodyPublishers.ofString(body))
         .build();
      HttpResponse<String> response = this.http().send(request, BodyHandlers.ofString());

      try {
         return JsonParser.parseString(response.body()).getAsJsonObject();
      } catch (RuntimeException var6) {
         throw new MicrosoftAuth.AuthException("Unexpected response from Microsoft (HTTP " + response.statusCode() + ")");
      }
   }

   private HttpResponse<String> postJson(String url, JsonObject body, String bearer) throws IOException, InterruptedException {
      Builder builder = HttpRequest.newBuilder(URI.create(url))
         .timeout(Duration.ofSeconds(20L))
         .header("Content-Type", "application/json")
         .header("Accept", "application/json")
         .POST(BodyPublishers.ofString(body.toString()));
      if (bearer != null) {
         builder.header("Authorization", "Bearer " + bearer);
      }

      return this.http().send(builder.build(), BodyHandlers.ofString());
   }

   private static String enc(String value) {
      return URLEncoder.encode(value, StandardCharsets.UTF_8);
   }

   public static final class AuthException extends Exception {
      public AuthException(String message) {
         super(message);
      }
   }

   public record DeviceCode(String userCode, String deviceCode, String verificationUri, int intervalSeconds, long expiresAtMillis) {
   }

   public record Result(String name, UUID uuid, String accessToken, long expiresAtMillis, String refreshToken, String xuid) {
   }
}
