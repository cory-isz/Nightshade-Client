package com.nightshade.manager;

import com.nightshade.event.events.ModuleToggleEvent;
import com.nightshade.module.HudModule;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.util.Log;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;

public final class ModuleManager {
   private final ClientManager client;
   private final Map<Class<? extends Module>, Module> byClass = new LinkedHashMap<>();
   private final Map<String, Module> byId = new LinkedHashMap<>();
   private final List<Module> modules = new ArrayList<>();
   private final List<HudModule> hudModules = new ArrayList<>();
   private final Map<ModuleCategory, Boolean> categoryEnabled = new EnumMap<>(ModuleCategory.class);
   private final Set<Module> suspended = new HashSet<>();
   private final Set<Module> transitioning = new HashSet<>();
   private boolean locked;

   public ModuleManager(ClientManager client) {
      this.client = client;

      for (ModuleCategory category : ModuleCategory.values()) {
         this.categoryEnabled.put(category, true);
      }
   }

   public void register(Module module) {
      if (this.locked) {
         throw new IllegalStateException("Module registration is closed: " + module.getName());
      } else if (this.byClass.containsKey(module.getClass())) {
         throw new IllegalStateException("Module class registered twice: " + module.getClass().getName());
      } else if (this.byId.containsKey(module.getId())) {
         throw new IllegalStateException("Duplicate module id '" + module.getId() + "'");
      } else {
         this.byClass.put((Class<? extends Module>)module.getClass(), module);
         this.byId.put(module.getId(), module);
         this.modules.add(module);
         if (module instanceof HudModule hud) {
            this.hudModules.add(hud);
         }
      }
   }

   public void lockAndValidate() {
      for (Module module : this.modules) {
         for (Class<? extends Module> required : module.getRequirements()) {
            if (!this.byClass.containsKey(required)) {
               throw new IllegalStateException(module.getName() + " requires unregistered module " + required.getSimpleName());
            }
         }

         for (Class<? extends Module> conflict : module.getConflicts()) {
            if (!this.byClass.containsKey(conflict)) {
               throw new IllegalStateException(module.getName() + " conflicts with unregistered module " + conflict.getSimpleName());
            }
         }
      }

      this.modules.sort(Comparator.comparing(Module::getName, String.CASE_INSENSITIVE_ORDER));
      this.locked = true;
      Log.info("Registered {} modules", this.modules.size());
   }

   public List<Module> getModules() {
      return Collections.unmodifiableList(this.modules);
   }

   public List<HudModule> getHudModules() {
      return Collections.unmodifiableList(this.hudModules);
   }

   public <T extends Module> T get(Class<T> type) {
      return (T)this.byClass.get(type);
   }

   @Nullable
   public Module getById(String id) {
      return this.byId.get(id);
   }

   public List<Module> getByCategory(ModuleCategory category) {
      List<Module> result = new ArrayList<>();

      for (Module module : this.modules) {
         if (module.getCategory() == category) {
            result.add(module);
         }
      }

      return result;
   }

   public List<Module> search(String query, @Nullable ModuleCategory category) {
      String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
      List<Module> result = new ArrayList<>();

      for (Module module : this.modules) {
         if ((category == null || module.getCategory() == category)
            && matchesAll(module.getName() + " " + module.getDescription(), needle)) {
            result.add(module);
         }
      }

      return result;
   }

   /** True when every word of the query appears in the text, in any order ("cap fps" finds "Menu FPS Cap"). */
   public static boolean matchesAll(String text, String query) {
      String hay = text.toLowerCase(Locale.ROOT);

      for (String word : query.toLowerCase(Locale.ROOT).trim().split("\\s+")) {
         if (!hay.contains(word)) {
            return false;
         }
      }

      return true;
   }

   public int countEnabled(@Nullable ModuleCategory category) {
      int count = 0;

      for (Module module : this.modules) {
         if (module.isEnabled() && (category == null || module.getCategory() == category)) {
            count++;
         }
      }

      return count;
   }

   public boolean toggle(Module module) {
      if (this.suspended.contains(module)) {
         this.suspended.remove(module);
         this.client.config().markDirty(module);
         this.client.notifications().info(module.getName(), "Will stay off when the category is re-enabled");
         return true;
      } else {
         return this.setEnabled(module, !module.isEnabled());
      }
   }

   public boolean setEnabled(Module module, boolean enable) {
      if (!module.isToggleable() || module.isEnabled() == enable) {
         return module.isToggleable();
      } else if (!this.transitioning.add(module)) {
         return false;
      } else {
         boolean var3;
         try {
            var3 = enable ? this.enable(module) : this.disable(module);
         } finally {
            this.transitioning.remove(module);
         }

         return var3;
      }
   }

   private boolean enable(Module module) {
      if (!this.isCategoryEnabled(module.getCategory())) {
         this.client.notifications().warn(module.getName(), module.getCategory().displayName() + " category is switched off");
         return false;
      } else {
         String issue = module.getCompatibilityIssue();
         if (issue != null) {
            this.client.notifications().warn(module.getName(), issue);
            return false;
         } else {
            for (Class<? extends Module> requiredType : module.getRequirements()) {
               Module required = this.byClass.get(requiredType);
               if (required == null || !required.isEnabled() && !this.setEnabled(required, true)) {
                  this.client.notifications().warn(module.getName(), "Requires " + (required == null ? requiredType.getSimpleName() : required.getName()));
                  return false;
               }
            }

            for (Module other : this.modules) {
               if (other != module
                  && other.isEnabled()
                  && (module.getConflicts().contains(other.getClass()) || other.getConflicts().contains(module.getClass()))) {
                  this.setEnabled(other, false);
                  this.client.notifications().info(other.getName(), "Disabled (conflicts with " + module.getName() + ")");
               }
            }

            try {
               module.activate(this.client.events());
            } catch (Throwable var6) {
               Log.error("Failed to enable module " + module.getName(), var6);
               this.client.notifications().error(module.getName(), "Failed to enable: " + describe(var6));
               return false;
            }

            this.client.events().post(new ModuleToggleEvent(module, true));
            this.client.config().markDirty(module);
            return true;
         }
      }
   }

   private boolean disable(Module module) {
      for (Module other : this.modules) {
         if (other.isEnabled() && other.getRequirements().contains(module.getClass())) {
            this.setEnabled(other, false);
            this.client.notifications().info(other.getName(), "Disabled (requires " + module.getName() + ")");
         }
      }

      try {
         module.deactivate(this.client.events());
      } catch (Throwable var4) {
         Log.error("Error while disabling module " + module.getName(), var4);
      }

      this.client.events().post(new ModuleToggleEvent(module, false));
      this.client.config().markDirty(module);
      return true;
   }

   public void handleModuleFailure(Module module, Throwable throwable) {
      Log.error("Module " + module.getName() + " threw an exception and will be disabled", throwable);
      Minecraft.getInstance().execute(() -> {
         if (module.isEnabled()) {
            this.setEnabled(module, false);
            this.client.notifications().error(module.getName(), "Crashed and was disabled: " + describe(throwable));
         }
      });
   }

   private static String describe(Throwable t) {
      String message = t.getMessage();
      return t.getClass().getSimpleName() + (message == null ? "" : ": " + message);
   }

   public boolean isCategoryEnabled(ModuleCategory category) {
      return this.categoryEnabled.getOrDefault(category, true);
   }

   public boolean isSuspended(Module module) {
      return this.suspended.contains(module);
   }

   public void setCategoryEnabled(ModuleCategory category, boolean enabled) {
      if (this.isCategoryEnabled(category) != enabled) {
         if (!enabled) {
            for (Module module : this.getByCategory(category)) {
               if (module.isEnabled()) {
                  this.setEnabled(module, false);
                  this.suspended.add(module);
                  this.client.config().markDirty(module);
               }
            }

            this.categoryEnabled.put(category, false);
         } else {
            this.categoryEnabled.put(category, true);

            for (Module modulex : this.getByCategory(category)) {
               if (this.suspended.remove(modulex)) {
                  this.setEnabled(modulex, true);
               }
            }
         }

         this.client.config().markClientDirty();
      }
   }

   void restoreCategoryState(ModuleCategory category, boolean enabled) {
      this.categoryEnabled.put(category, enabled);
   }

   void restoreSuspended(Module module) {
      this.suspended.add(module);
   }

   public void shutdown() {
      for (Module module : this.modules) {
         if (module.isEnabled()) {
            try {
               module.deactivate(this.client.events());
            } catch (Throwable var4) {
               Log.error("Error shutting down module " + module.getName(), var4);
            }
         }
      }
   }
}
