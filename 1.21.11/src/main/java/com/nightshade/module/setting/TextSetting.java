package com.nightshade.module.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import com.nightshade.module.ModuleSetting;

public final class TextSetting extends ModuleSetting<String> {
   private final int maxLength;

   public TextSetting(String name, String description, String defaultValue, int maxLength) {
      super(name, description, defaultValue);
      this.maxLength = maxLength;
   }

   public int maxLength() {
      return this.maxLength;
   }

   protected String validate(String input) {
      if (input == null) {
         return null;
      } else {
         String clean = input.replaceAll("[\\p{Cntrl}§]", "");
         return clean.length() > this.maxLength ? clean.substring(0, this.maxLength) : clean;
      }
   }

   @Override
   public JsonElement toJson() {
      return new JsonPrimitive(this.value);
   }

   @Override
   public boolean fromJson(JsonElement element) {
      if (element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
         String v = this.validate(element.getAsString());
         if (v != null) {
            this.load(v);
            return true;
         }
      }

      return false;
   }
}
