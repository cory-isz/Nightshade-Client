package com.nightshade.manager;

import com.mojang.blaze3d.platform.InputConstants;
import com.nightshade.event.events.KeyEvent;
import com.nightshade.event.events.MouseButtonEvent;
import com.nightshade.event.events.TickEvent;
import com.nightshade.input.Keybind;
import com.nightshade.module.BindMode;
import com.nightshade.module.Module;
import com.nightshade.module.interfaces.ClickGuiModule;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

public final class KeybindManager {
   private final ClientManager client;
   private final Minecraft mc = Minecraft.getInstance();
   private final Set<Module> heldByBind = new HashSet<>();
   private static int lastDispatchedKey = -1;
   private static long lastDispatchedAt;

   public KeybindManager(ClientManager client) {
      this.client = client;
   }

   public void init() {
      this.client.events().subscribe(KeyEvent.class, this::onKey, this);
      this.client.events().subscribe(MouseButtonEvent.class, this::onMouse, this);
      this.client.events().subscribe(TickEvent.Post.class, event -> this.releaseStaleHolds(), this);
   }

   private void onKey(KeyEvent event) {
      if (event.key() != -1) {
         if (event.action() == 1) {
            if (this.canTrigger() && !InputConstants.isKeyDown(this.mc.getWindow().getWindow(), 292)) {
               this.dispatchPress(Keybind.Type.KEY, event.key());
            }
         } else if (event.action() == 0) {
            this.dispatchRelease(Keybind.Type.KEY, event.key());
         }
      }
   }

   private void onMouse(MouseButtonEvent event) {
      if (event.action() == 1) {
         if (this.canTrigger()) {
            this.dispatchPress(Keybind.Type.MOUSE, event.button());
         }
      } else if (event.action() == 0) {
         this.dispatchRelease(Keybind.Type.MOUSE, event.button());
      }
   }

   private boolean canTrigger() {
      return this.mc.screen == null && this.mc.getOverlay() == null;
   }

   public static boolean wasJustPressed(int key) {
      return key == lastDispatchedKey && System.currentTimeMillis() - lastDispatchedAt < 500L;
   }

   private void dispatchPress(Keybind.Type type, int code) {
      if (type == Keybind.Type.KEY) {
         lastDispatchedKey = code;
         lastDispatchedAt = System.currentTimeMillis();
      }

      for (Module module : this.matching(type, code)) {
         if (!module.isToggleable()) {
            try {
               module.onAction();
            } catch (Throwable var6) {
               this.client.modules().handleModuleFailure(module, var6);
            }
         } else if (module.getBindMode() == BindMode.HOLD) {
            if (!module.isEnabled() && this.client.modules().setEnabled(module, true)) {
               this.heldByBind.add(module);
            }
         } else {
            this.client.modules().toggle(module);
         }
      }
   }

   private void dispatchRelease(Keybind.Type type, int code) {
      for (Module module : this.matching(type, code)) {
         if (this.heldByBind.remove(module) && module.isEnabled()) {
            this.client.modules().setEnabled(module, false);
         }
      }
   }

   private void releaseStaleHolds() {
      if (!this.heldByBind.isEmpty()) {
         Iterator<Module> iterator = this.heldByBind.iterator();

         while (iterator.hasNext()) {
            Module module = iterator.next();
            if (!module.isEnabled()) {
               iterator.remove();
            } else if (!this.isPhysicallyDown(module.getKeybind())) {
               iterator.remove();
               this.client.modules().setEnabled(module, false);
            }
         }
      }
   }

   public boolean isPhysicallyDown(Keybind bind) {
      long handle = this.mc.getWindow().getWindow();

      return switch (bind.type()) {
         case KEY -> InputConstants.isKeyDown(this.mc.getWindow().getWindow(), bind.code());
         case MOUSE -> GLFW.glfwGetMouseButton(handle, bind.code()) == 1;
         case NONE -> false;
      };
   }

   private List<Module> matching(Keybind.Type type, int code) {
      List<Module> result = new ArrayList<>(2);

      for (Module module : this.client.modules().getModules()) {
         Keybind bind = module.getKeybind();
         if (bind.type() == type && bind.code() == code) {
            result.add(module);
         }
      }

      return result;
   }

   public KeybindManager.ConflictMode conflictMode() {
      ClickGuiModule gui = this.client.modules().get(ClickGuiModule.class);
      return gui != null && gui.replaceConflictingBinds() ? KeybindManager.ConflictMode.REPLACE : KeybindManager.ConflictMode.WARN;
   }

   public List<Module> getConflicts(Module module) {
      return this.getConflicts(module, module.getKeybind());
   }

   public List<Module> getConflicts(Module module, Keybind bind) {
      List<Module> result = new ArrayList<>();
      if (!bind.isBound()) {
         return result;
      } else {
         for (Module other : this.client.modules().getModules()) {
            if (other != module && other.getKeybind().equals(bind)) {
               result.add(other);
            }
         }

         return result;
      }
   }

   /** A Minecraft or other-mod control on the same key, by its shown name, or null. */
   public String gameConflict(Keybind bind) {
      if (bind.isBound() && this.mc.options != null) {
         com.mojang.blaze3d.platform.InputConstants.Type t = bind.type() == Keybind.Type.MOUSE
            ? com.mojang.blaze3d.platform.InputConstants.Type.MOUSE
            : com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM;
         for (net.minecraft.client.KeyMapping km : this.mc.options.keyMappings) {
            // F3 debug shortcuts (key.debug.*) only fire while F3 is held, so they don't clash
            if (!km.getName().startsWith("key.debug.") && com.nightshade.input.KeyState.isBoundTo(km, t, bind.code())) {
               return net.minecraft.network.chat.Component.translatable(km.getName()).getString();
            }
         }
      }

      return null;
   }

   /** What else uses this module's key (another module first, then a game control), or null. */
   public String conflictName(Module module) {
      List<Module> c = this.getConflicts(module);
      return !c.isEmpty() ? c.get(0).getName() : this.gameConflict(module.getKeybind());
   }

   public List<Module> assign(Module module, Keybind bind) {
      Keybind target = bind == null ? Keybind.NONE : bind;
      List<Module> conflicts = this.getConflicts(module, target);
      if (!conflicts.isEmpty() && this.conflictMode() == KeybindManager.ConflictMode.REPLACE) {
         for (Module other : conflicts) {
            other.setKeybindRaw(Keybind.NONE);
            other.markDirty();
            this.client.notifications().info("Keybind", target.displayName() + " removed from " + other.getName());
         }

         conflicts.clear();
      } else if (!conflicts.isEmpty()) {
         this.client.notifications().warn("Keybind conflict", target.displayName() + " is also bound to " + conflicts.get(0).getName());
      }

      if (!module.getKeybind().equals(target)) {
         module.setKeybindRaw(target);
         module.markDirty();
      }

      return conflicts;
   }

   public void clear(Module module) {
      this.assign(module, Keybind.NONE);
   }

   public static enum ConflictMode {
      WARN,
      REPLACE;
   }
}
