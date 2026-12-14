package com.nightshade.account;

import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;

public final class Account {
   private final Account.Type type;
   private String name;
   private UUID uuid;
   @Nullable
   private String refreshToken;
   @Nullable
   private transient String storedToken;
   @Nullable
   private transient String accessToken;
   private transient long accessTokenExpiry;
   @Nullable
   private transient String xuid;

   public Account(Account.Type type, String name, UUID uuid, @Nullable String refreshToken) {
      this.type = type;
      this.name = name;
      this.uuid = uuid;
      this.refreshToken = refreshToken;
   }

   public static Account offline(String name) {
      return new Account(Account.Type.OFFLINE, name, offlineUuid(name), null);
   }

   public static UUID offlineUuid(String name) {
      return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
   }

   public static boolean isValidOfflineName(String name) {
      return name != null && name.matches("[A-Za-z0-9_]{3,16}");
   }

   public Account.Type type() {
      return this.type;
   }

   public String name() {
      return this.name;
   }

   public UUID uuid() {
      return this.uuid;
   }

   @Nullable
   public String refreshToken() {
      return this.refreshToken;
   }

   @Nullable
   public String accessToken() {
      return this.accessToken;
   }

   @Nullable
   public String xuid() {
      return this.xuid;
   }

   public boolean hasValidAccessToken() {
      return this.accessToken != null && System.currentTimeMillis() < this.accessTokenExpiry - 60000L;
   }

   void updateFromLogin(MicrosoftAuth.Result result) {
      this.name = result.name();
      this.uuid = result.uuid();
      if (!Objects.equals(this.refreshToken, result.refreshToken())) {
         this.storedToken = null;
      }

      this.refreshToken = result.refreshToken();
      this.accessToken = result.accessToken();
      this.accessTokenExpiry = result.expiresAtMillis();
      this.xuid = result.xuid();
   }

   void setLauncherToken(String token) {
      this.accessToken = token;
      this.accessTokenExpiry = Long.MAX_VALUE;
   }

   public TokenVault.Method tokenProtection() {
      return TokenVault.methodOf(this.storedToken);
   }

   @Nullable
   String storedToken() {
      return this.storedToken;
   }

   public String key() {
      return this.type.name() + ":" + this.uuid;
   }

   JsonObject toJson() {
      JsonObject object = new JsonObject();
      object.addProperty("type", this.type.name());
      object.addProperty("name", this.name);
      object.addProperty("uuid", this.uuid.toString());
      if (this.refreshToken != null) {
         if (this.storedToken == null) {
            this.storedToken = TokenVault.protect(this.key(), this.refreshToken);
         }

         object.addProperty("refreshToken", this.storedToken);
      }

      return object;
   }

   @Nullable
   static Account fromJson(JsonObject object) {
      try {
         Account.Type type = Account.Type.valueOf(object.get("type").getAsString());
         if (type == Account.Type.LAUNCHER) {
            return null;
         } else {
            String name = object.get("name").getAsString();
            UUID uuid = UUID.fromString(object.get("uuid").getAsString());
            String stored = object.has("refreshToken") ? object.get("refreshToken").getAsString() : null;
            String refresh = TokenVault.reveal(stored);
            if (type == Account.Type.OFFLINE && !isValidOfflineName(name)) {
               return null;
            } else if (type == Account.Type.MICROSOFT && refresh == null) {
               return null;
            } else {
               Account account = new Account(type, name, uuid, refresh);
               account.storedToken = stored != null
                     && stored.contains(":")
                     && TokenVault.reveal(stored) != null
                     && !TokenVault.methodOf(stored).equals(TokenVault.Method.PLAIN)
                  ? stored
                  : null;
               return account;
            }
         }
      } catch (RuntimeException var7) {
         return null;
      }
   }

   public static enum Type {
      LAUNCHER("Launcher", -8622849),
      MICROSOFT("Microsoft", -12868368),
      OFFLINE("Offline", -7696477);

      private final String label;
      private final int color;

      private Type(String label, int color) {
         this.label = label;
         this.color = color;
      }

      public String label() {
         return this.label;
      }

      public int color() {
         return this.color;
      }
   }
}
