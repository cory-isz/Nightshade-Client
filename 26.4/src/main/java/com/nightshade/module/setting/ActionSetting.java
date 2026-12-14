package com.nightshade.module.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.nightshade.module.ModuleSetting;

public final class ActionSetting extends ModuleSetting<Boolean> {
   private final String buttonLabel;
   private final Runnable action;

   public ActionSetting(String name, String description, String buttonLabel, Runnable action) {
      super(name, description, Boolean.FALSE);
      this.buttonLabel = buttonLabel;
      this.action = action;
   }

   public String buttonLabel() {
      return this.buttonLabel;
   }

   public void run() {
      this.action.run();
   }

   @Override
   public boolean persistent() {
      return false;
   }

   protected Boolean validate(Boolean input) {
      return Boolean.FALSE;
   }

   @Override
   public JsonElement toJson() {
      return JsonNull.INSTANCE;
   }

   @Override
   public boolean fromJson(JsonElement element) {
      return true;
   }
}
