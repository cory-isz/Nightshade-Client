package com.nightshade.module;

import com.google.gson.JsonElement;
import java.util.function.BooleanSupplier;

public abstract class ModuleSetting<T> {
   private final String name;
   private final String description;
   private final T defaultValue;
   protected T value;
   private Module owner;
   private BooleanSupplier visibility = () -> true;
   private Runnable onChange = () -> {};

   protected ModuleSetting(String name, String description, T defaultValue) {
      this.name = name;
      this.description = description;
      this.defaultValue = defaultValue;
      this.value = defaultValue;
   }

   public String getName() {
      return this.name;
   }

   public String getDescription() {
      return this.description;
   }

   public T get() {
      return this.value;
   }

   public T getDefault() {
      return this.defaultValue;
   }

   public void set(T newValue) {
      T validated = this.validate(newValue);
      if (validated != null && !validated.equals(this.value)) {
         this.value = validated;
         this.onChange.run();
         if (this.owner != null) {
            this.owner.markDirty();
         }
      }
   }

   public void reset() {
      this.set(this.defaultValue);
   }

   public boolean isDefault() {
      return this.value.equals(this.defaultValue);
   }

   public boolean persistent() {
      return true;
   }

   public boolean isVisible() {
      return this.visibility.getAsBoolean();
   }

   public <S extends ModuleSetting<T>> S visibleWhen(BooleanSupplier supplier) {
      this.visibility = supplier;
      return (S)this;
   }

   public <S extends ModuleSetting<T>> S onChange(Runnable runnable) {
      this.onChange = runnable;
      return (S)this;
   }

   void setOwner(Module owner) {
      this.owner = owner;
   }

   protected abstract T validate(T var1);

   public abstract JsonElement toJson();

   public JsonElement defaultJson() {
      T current = this.value;
      this.value = this.getDefault();

      JsonElement var2;
      try {
         var2 = this.toJson();
      } finally {
         this.value = current;
      }

      return var2;
   }

   public abstract boolean fromJson(JsonElement var1);

   protected void load(T newValue) {
      T validated = this.validate(newValue);
      if (validated != null) {
         this.value = validated;
         this.onChange.run();
      }
   }
}
