package com.nightshade.compat;

import com.nightshade.util.Log;
import java.lang.reflect.Method;
import java.util.function.Supplier;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;

public final class SodiumCompat {
   private static final boolean LOADED = FabricLoader.getInstance().isModLoaded("sodium");
   private static Method createScreen;
   private static boolean failed;

   private SodiumCompat() {
   }

   public static boolean loaded() {
      return LOADED;
   }

   public static Screen videoSettings(Screen parent, Supplier<Screen> vanilla) {
      if (LOADED && !failed) {
         try {
            if (createScreen == null) {
               Class<?> cls;
               try {
                  cls = Class.forName("net.caffeinemc.mods.sodium.client.gui.VideoSettingsScreen");
               } catch (ClassNotFoundException var4) {
                  cls = Class.forName("net.caffeinemc.mods.sodium.client.gui.SodiumOptionsGUI");
               }

               createScreen = cls.getMethod("createScreen", Screen.class);
            }

            if (createScreen.invoke(null, parent) instanceof Screen s) {
               return s;
            }
         } catch (LinkageError | ReflectiveOperationException var5) {
            failed = true;
            Log.warn("Could not open Sodium's video settings, using the vanilla screen: {}", var5.toString());
         }
      }

      return vanilla.get();
   }
}
