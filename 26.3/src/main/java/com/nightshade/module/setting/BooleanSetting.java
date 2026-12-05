package com.nightshade.module.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import com.nightshade.module.ModuleSetting;

public final class BooleanSetting extends ModuleSetting<Boolean> {
   public BooleanSetting(String name, String description, boolean defaultValue) {
      super(name, description, defaultValue);
   }

   public void toggle() {
      this.set(!this.value);
   }

   protected Boolean validate(Boolean input) {
      return input;
   }

   @Override
   public JsonElement toJson() {
      return new JsonPrimitive(this.value);
   }

   @Override
   public boolean fromJson(JsonElement element) {
      if (element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isBoolean()) {
         this.load(element.getAsBoolean());
         return true;
      } else {
         return false;
      }
   }
}
