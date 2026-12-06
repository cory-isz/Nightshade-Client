package com.nightshade.mixin;

import com.nightshade.gui.menu.NightshadeCreateWorldScreen;
import com.nightshade.gui.menu.NightshadeMenuScreen;
import com.nightshade.gui.menu.NightshadeOptionsScreen;
import com.nightshade.gui.menu.NightshadePauseScreen;
import com.nightshade.gui.menu.ServersScreen;
import com.nightshade.gui.menu.WorldsScreen;
import com.nightshade.mixin.accessor.OptionsScreenAccess;
import com.nightshade.module.interfaces.MainMenuModule;
import com.nightshade.util.EffectProbe;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin({Gui.class})
public abstract class MinecraftClientScreenMixin {
   @ModifyVariable(
      method = {"setScreen"},
      at = {@At("HEAD")},
      argsOnly = true
   )
   private Screen nightshade$replaceTitleScreen(Screen screen) {
      if (screen != null && screen.getClass() == TitleScreen.class && MainMenuModule.isActive()) {
         if (NightshadeMenuScreen.vanillaRequested) {
            NightshadeMenuScreen.vanillaRequested = false;
            return screen;
         } else {
            EffectProbe.hit("Main Menu");
            return MainMenuModule.createMenu();
         }
      } else if (screen != null && screen.getClass() == PauseScreen.class && ((PauseScreen)screen).showsPauseMenu() && MainMenuModule.customPauseMenu()) {
         EffectProbe.hit("Main Menu");
         return new NightshadePauseScreen();
      } else {
         if (screen != null && MainMenuModule.isActive()) {
            Minecraft mc = Minecraft.getInstance();
            boolean fromVanillaTitle = mc.gui.screen() instanceof TitleScreen;
            if (!fromVanillaTitle && screen.getClass() == JoinMultiplayerScreen.class) {
               return new ServersScreen(MainMenuModule.createMenu());
            }

            if (!fromVanillaTitle && screen.getClass() == SelectWorldScreen.class) {
               return new WorldsScreen(MainMenuModule.createMenu());
            }

            if (screen.getClass() == CreateWorldScreen.class && !NightshadeCreateWorldScreen.ADVANCED.contains(screen)) {
               return new NightshadeCreateWorldScreen((CreateWorldScreen)screen);
            }
         }

         return (Screen)(screen != null && screen.getClass() == OptionsScreen.class && MainMenuModule.customOptions()
            ? new NightshadeOptionsScreen(((OptionsScreenAccess)screen).nightshade$parent())
            : screen);
      }
   }
}
