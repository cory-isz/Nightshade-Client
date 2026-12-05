package com.nightshade.input;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import java.util.Locale;

public record Keybind(Keybind.Type type, int code) {
   public static final Keybind NONE = new Keybind(Keybind.Type.NONE, -1);

   public static Keybind key(int glfwKey) {
      return glfwKey == -1 ? NONE : new Keybind(Keybind.Type.KEY, glfwKey);
   }

   public static Keybind mouse(int button) {
      return new Keybind(Keybind.Type.MOUSE, button);
   }

   public boolean isBound() {
      return this.type != Keybind.Type.NONE;
   }

   public boolean matchesKey(int key) {
      return this.type == Keybind.Type.KEY && this.code == key;
   }

   public boolean matchesMouse(int button) {
      return this.type == Keybind.Type.MOUSE && this.code == button;
   }

   public String displayName() {
      return switch (this.type) {
         case NONE -> "None";
         case KEY -> {
            String name = com.mojang.blaze3d.platform.InputConstants.Type.KEYBOARD.getOrCreate(this.code).getDisplayName().getString();
            yield name.length() == 1 ? name.toUpperCase(Locale.ROOT) : name;
         }
         case MOUSE -> {
            switch (this.code) {
               case 1:
                  yield "LMB";
               case 2:
                  yield "MMB";
               case 3:
                  yield "RMB";
               default:
                  yield "Mouse " + (this.code + 1);
            }
         }
      };
   }

   public JsonObject toJson() {
      JsonObject object = new JsonObject();
      object.addProperty("type", this.type.name());
      object.addProperty("code", this.code);
      String name = this.keyName();
      if (name != null) {
         object.addProperty("name", name);
      }

      return object;
   }

   public String keyName() {
      try {
         return switch (this.type) {
            case NONE -> null;
            case KEY -> com.mojang.blaze3d.platform.InputConstants.Type.KEYBOARD.getOrCreate(this.code).getName();
            case MOUSE -> com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(this.code).getName();
         };
      } catch (RuntimeException var2) {
         return null;
      }
   }

   public static Keybind fromJson(JsonElement element) {
      if (element != null && element.isJsonObject()) {
         JsonObject object = element.getAsJsonObject();

         try {
            Keybind.Type type = Keybind.Type.valueOf(object.get("type").getAsString());
            if (type == Keybind.Type.NONE) {
               return NONE;
            } else {
               if (object.has("name")) {
                  try {
                     Key key = InputConstants.getKey(object.get("name").getAsString());
                     boolean keyboard = key.getType() == com.mojang.blaze3d.platform.InputConstants.Type.KEYBOARD;
                     if (type == Keybind.Type.KEY && keyboard
                        || type == Keybind.Type.MOUSE && key.getType() == com.mojang.blaze3d.platform.InputConstants.Type.MOUSE) {
                        return new Keybind(type, key.getValue());
                     }
                  } catch (RuntimeException var5) {
                  }
               }

               int code = object.get("code").getAsInt();
               if (type == Keybind.Type.KEY) {
                  String legacyName = LegacyGlfwKeys.name(code);
                  return legacyName == null ? null : new Keybind(type, InputConstants.getKey(legacyName).getValue());
               } else {
                  if (type == Keybind.Type.MOUSE) {
                     code++;
                  }

                  return code >= 0 && (type != Keybind.Type.MOUSE || code <= 8) && (type != Keybind.Type.KEY || code <= 511) ? new Keybind(type, code) : null;
               }
            }
         } catch (RuntimeException var6) {
            return null;
         }
      } else {
         return null;
      }
   }

   public static enum Type {
      NONE,
      KEY,
      MOUSE;
   }
}
