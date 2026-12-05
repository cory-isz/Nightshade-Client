package com.nightshade.module.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import com.nightshade.module.ModuleSetting;
import java.util.Locale;

public final class NumberSetting extends ModuleSetting<Double> {
   private final double min;
   private final double max;
   private final double step;
   private final String suffix;

   public NumberSetting(String name, String description, double defaultValue, double min, double max, double step) {
      this(name, description, defaultValue, min, max, step, "");
   }

   public NumberSetting(String name, String description, double defaultValue, double min, double max, double step, String suffix) {
      super(name, description, defaultValue);
      if (!(min >= max) && !(step <= 0.0)) {
         this.min = min;
         this.max = max;
         this.step = step;
         this.suffix = suffix;
      } else {
         throw new IllegalArgumentException("Invalid number setting bounds for " + name);
      }
   }

   public double min() {
      return this.min;
   }

   public double max() {
      return this.max;
   }

   public double step() {
      return this.step;
   }

   public int intValue() {
      return (int)Math.round(this.value);
   }

   public float floatValue() {
      return this.value.floatValue();
   }

   public void setFraction(double fraction) {
      this.set(this.min + (this.max - this.min) * Math.max(0.0, Math.min(1.0, fraction)));
   }

   public double getFraction() {
      return (this.value - this.min) / (this.max - this.min);
   }

   public String format() {
      boolean integral = this.step >= 1.0 && Math.abs(this.step - Math.rint(this.step)) < 1.0E-9;
      String number = integral ? Integer.toString(this.intValue()) : String.format(Locale.ROOT, this.step >= 0.1 ? "%.1f" : "%.2f", this.value);
      return number + this.suffix;
   }

   protected Double validate(Double input) {
      if (input != null && !input.isNaN() && !input.isInfinite()) {
         double clamped = Math.max(this.min, Math.min(this.max, input));
         double snapped = this.min + Math.round((clamped - this.min) / this.step) * this.step;
         snapped = Math.max(this.min, Math.min(this.max, snapped));
         return Math.round(snapped * 1000000.0) / 1000000.0;
      } else {
         return null;
      }
   }

   @Override
   public JsonElement toJson() {
      return new JsonPrimitive(this.value);
   }

   @Override
   public boolean fromJson(JsonElement element) {
      if (element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
         this.load(element.getAsDouble());
         return true;
      } else {
         return false;
      }
   }
}
