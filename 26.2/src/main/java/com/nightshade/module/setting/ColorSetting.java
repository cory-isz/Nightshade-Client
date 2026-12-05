package com.nightshade.module.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import com.nightshade.module.ModuleSetting;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Theme;
import java.util.Locale;

public final class ColorSetting extends ModuleSetting<Integer> {
   public ColorSetting(String name, String description, int defaultArgb) {
      super(name, description, defaultArgb);
   }

   public int argb() {
      return this.value.equals(this.getDefault()) ? Theme.tint(this.value) : this.value;
   }

   public int alpha() {
      return this.value >>> 24 & 0xFF;
   }

   public float[] hsb() {
      return ColorUtil.rgbToHsb(this.value >> 16 & 0xFF, this.value >> 8 & 0xFF, this.value & 0xFF, new float[3]);
   }

   public void setHsba(float hue, float saturation, float brightness, int alpha) {
      int rgb = ColorUtil.hsbToRgb(hue, saturation, brightness) & 16777215;
      this.set(Math.max(0, Math.min(255, alpha)) << 24 | rgb);
   }

   public String toHex() {
      return String.format(Locale.ROOT, "#%08X", this.value);
   }

   public static Integer parseHex(String text) {
      if (text == null) {
         return null;
      } else {
         String hex = text.trim();
         if (hex.startsWith("#")) {
            hex = hex.substring(1);
         }

         try {
            if (hex.length() == 6) {
               return 0xFF000000 | Integer.parseUnsignedInt(hex, 16);
            } else {
               return hex.length() == 8 ? (int)Long.parseLong(hex, 16) : null;
            }
         } catch (NumberFormatException var3) {
            return null;
         }
      }
   }

   protected Integer validate(Integer input) {
      return input;
   }

   @Override
   public JsonElement toJson() {
      return new JsonPrimitive(this.toHex());
   }

   @Override
   public boolean fromJson(JsonElement element) {
      if (element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
         Integer parsed = parseHex(element.getAsString());
         if (parsed != null) {
            this.load(parsed);
            return true;
         }
      }

      return false;
   }
}
