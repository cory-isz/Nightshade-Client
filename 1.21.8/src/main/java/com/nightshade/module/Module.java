package com.nightshade.module;

import com.nightshade.NightshadeClient;
import com.nightshade.event.EventManager;
import com.nightshade.event.Listener;
import com.nightshade.input.Keybind;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;

public abstract class Module {
   protected static final Minecraft mc = Minecraft.getInstance();
   private final String id;
   private final String name;
   private final String description;
   private final ModuleCategory category;
   private final List<ModuleSetting<?>> settings = new ArrayList<>();
   private final List<Module.DeclaredListener<?>> declaredListeners = new ArrayList<>();
   private final List<EventManager.Subscription<?>> activeSubscriptions = new ArrayList<>();
   private final Set<Class<? extends Module>> requires = new LinkedHashSet<>();
   private final Set<Class<? extends Module>> conflicts = new LinkedHashSet<>();
   private final Set<String> incompatibleMods = new LinkedHashSet<>();
   private boolean enabled;
   private boolean enabledByDefault;
   private Keybind keybind = Keybind.NONE;
   private Keybind defaultKeybind = Keybind.NONE;
   private BindMode bindMode = BindMode.TOGGLE;
   private BindMode defaultBindMode = BindMode.TOGGLE;

   protected Module(String name, String description, ModuleCategory category) {
      this.id = toId(name);
      this.name = name;
      this.description = description;
      this.category = category;
   }

   private static String toId(String name) {
      return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
   }

   protected final <S extends ModuleSetting<?>> S add(S setting) {
      for (ModuleSetting<?> existing : this.settings) {
         if (existing.getName().equals(setting.getName())) {
            throw new IllegalStateException("Duplicate setting '" + setting.getName() + "' in " + this.name);
         }
      }

      setting.setOwner(this);
      this.settings.add(setting);
      return setting;
   }

   protected final <E> void listen(Class<E> type, Listener<E> listener) {
      this.declaredListeners.add(new Module.DeclaredListener<>(type, listener));
   }

   protected final void defaultKeybind(Keybind bind) {
      this.defaultKeybind = bind;
      this.keybind = bind;
   }

   protected final void defaultBindMode(BindMode mode) {
      this.defaultBindMode = mode;
      this.bindMode = mode;
   }

   protected final void enabledByDefault() {
      this.enabledByDefault = true;
   }

   public boolean isEnabledByDefault() {
      return this.enabledByDefault;
   }

   protected final void requires(Class<? extends Module> module) {
      this.requires.add(module);
   }

   protected final void conflictsWith(Class<? extends Module> module) {
      this.conflicts.add(module);
   }

   protected final void incompatibleWithMod(String modId) {
      this.incompatibleMods.add(modId);
   }

   public final void activate(EventManager events) {
      for (Module.DeclaredListener<?> declared : this.declaredListeners) {
         this.activeSubscriptions.add(declared.subscribe(events, this));
      }

      try {
         this.onEnable();
      } catch (RuntimeException var4) {
         this.unsubscribeAll(events);
         throw var4;
      }

      this.enabled = true;
   }

   public final void deactivate(EventManager events) {
      this.enabled = false;

      try {
         this.onDisable();
      } finally {
         this.unsubscribeAll(events);
      }
   }

   private void unsubscribeAll(EventManager events) {
      for (EventManager.Subscription<?> subscription : this.activeSubscriptions) {
         events.unsubscribe(subscription);
      }

      this.activeSubscriptions.clear();
   }

   protected void onEnable() {
   }

   protected void onDisable() {
   }

   public boolean isToggleable() {
      return true;
   }

   public void onAction() {
   }

   @Nullable
   public String getCompatibilityIssue() {
      for (String modId : this.incompatibleMods) {
         if (FabricLoader.getInstance().isModLoaded(modId)) {
            return "Incompatible with installed mod '" + modId + "'";
         }
      }

      return null;
   }

   public void resetSettings() {
      for (ModuleSetting<?> setting : this.settings) {
         setting.reset();
      }

      this.markDirty();
   }

   public final void markDirty() {
      NightshadeClient.client().config().markDirty(this);
   }

   protected static boolean inGame() {
      return mc.player != null && mc.level != null && mc.gameMode != null;
   }

   public String getId() {
      return this.id;
   }

   public String getName() {
      return this.name;
   }

   public String getDescription() {
      return this.description;
   }

   public ModuleCategory getCategory() {
      return this.category;
   }

   @Nullable
   public boolean isEnabled() {
      return this.enabled;
   }

   public List<ModuleSetting<?>> getSettings() {
      return Collections.unmodifiableList(this.settings);
   }

   public Keybind getKeybind() {
      return this.keybind;
   }

   public Keybind getDefaultKeybind() {
      return this.defaultKeybind;
   }

   public void setKeybindRaw(Keybind keybind) {
      this.keybind = keybind == null ? Keybind.NONE : keybind;
   }

   public BindMode getBindMode() {
      return this.bindMode;
   }

   public BindMode getDefaultBindMode() {
      return this.defaultBindMode;
   }

   public void setBindMode(BindMode mode) {
      if (mode != null && mode != this.bindMode) {
         this.bindMode = mode;
         this.markDirty();
      }
   }

   public Set<Class<? extends Module>> getRequirements() {
      return Collections.unmodifiableSet(this.requires);
   }

   public Set<Class<? extends Module>> getConflicts() {
      return Collections.unmodifiableSet(this.conflicts);
   }

   @Override
   public String toString() {
      return this.name;
   }

   private record DeclaredListener<E>(Class<E> type, Listener<E> listener) {
      EventManager.Subscription<E> subscribe(EventManager events, Module owner) {
         return events.subscribe(this.type, this.listener, owner);
      }
   }
}
