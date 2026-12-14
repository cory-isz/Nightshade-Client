package com.nightshade.module.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import com.nightshade.module.ModuleSetting;
import java.util.List;

public final class ModeSetting extends ModuleSetting<String> {
   private final List<String> modes;

   public ModeSetting(String name, String description, String defaultValue, String... modes) {
      super(name, description, defaultValue);
      this.modes = List.of(modes);
      if (!this.modes.contains(defaultValue)) {
         throw new IllegalArgumentException("Default mode " + defaultValue + " not in " + this.modes);
      }
   }

   public List<String> getModes() {
      return this.modes;
   }

   public boolean is(String mode) {
      return this.value.equals(mode);
   }

   public void cycle(int direction) {
      int index = this.modes.indexOf(this.value);
      int next = Math.floorMod(index + direction, this.modes.size());
      this.set(this.modes.get(next));
   }

   protected String validate(String input) {
      return input != null && this.modes.contains(input) ? input : null;
   }

   @Override
   public JsonElement toJson() {
      return new JsonPrimitive(this.value);
   }

   @Override
   public boolean fromJson(JsonElement element) {
      if (element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isString() && this.modes.contains(element.getAsString())) {
         this.load(element.getAsString());
         return true;
      } else {
         return false;
      }
   }
}
