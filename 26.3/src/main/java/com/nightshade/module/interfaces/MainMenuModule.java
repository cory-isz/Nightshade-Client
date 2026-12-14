package com.nightshade.module.interfaces;

import com.nightshade.NightshadeClient;
import com.nightshade.gui.menu.ClassicMenuScreen;
import com.nightshade.gui.menu.NightshadeMenuScreen;
import com.nightshade.gui.menu.PreviousMenuScreen;
import com.nightshade.gui.menu.TourScreen;
import com.nightshade.gui.menu.SetupWizardScreen;
import com.nightshade.gui.menu.WhatsNewScreen;
import com.nightshade.manager.ClientManager;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.ActionSetting;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.ModeSetting;
import com.nightshade.render.WidgetStyle;
import net.minecraft.client.gui.screens.Screen;

public final class MainMenuModule extends Module {
   private static volatile MainMenuModule active;
   public static final String STYLE_MODERN = "Modern";
   public static final String STYLE_PREVIOUS = "Aurora (1.12)";
   public static final String STYLE_CLASSIC = "Classic (1.11)";
   private final ModeSetting style = this.add(
      new ModeSetting(
         "Menu Style",
         "Modern: top bar and play panel (new). Aurora: the 1.12 tile menu. Classic: the original Nightshade menu",
         "Modern",
         "Modern",
         "Aurora (1.12)",
         "Classic (1.11)"
      )
   );
   private final BooleanSetting realms = this.add(new BooleanSetting("Show Realms", "Show the Realms entry in the menu", true));
   private final ModeSetting background = this.add(
      new ModeSetting(
         "Background",
         "Aurora Peaks: aurora over mountains. Night Forest: moonlit pine forest in mist. Deep Space: planet, nebula and shooting stars. Nightshade Sky: drifting nebula. Panorama / Blurred Panorama: the Minecraft panorama. All follow your client colour",
         "Aurora Peaks",
         "Aurora Peaks",
         "Night Forest",
         "Deep Space",
         "Nightshade Sky",
         "Blurred Panorama",
         "Panorama"
      )
   );
   private final BooleanSetting styledButtons = this.add(
         new BooleanSetting("Styled Buttons", "Rounded buttons and sliders in the client colour on every screen (Options, world creation, pause menu...)", true)
      )
      .onChange(() -> WidgetStyle.setEnabled(this.styledButtons.get()));
   private final BooleanSetting customPause = this.add(new BooleanSetting("Custom Pause Menu", "Nightshade pause menu instead of the vanilla one", true));
   private final BooleanSetting customOptions = this.add(
      new BooleanSetting("Custom Options", "Nightshade options screen (tiles that open Minecraft's settings pages)", true)
   );
   private final BooleanSetting pauseStats = this.add(new BooleanSetting("Pause Stats Bar", "Show FPS, ping and coordinates in the pause menu", true))
      .visibleWhen(this.customPause::get);
   private final BooleanSetting pauseCoords = this.add(
         new BooleanSetting("Show Coordinates", "Include your coordinates in the pause menu bar (turn off when streaming)", true)
      )
      .visibleWhen(() -> this.customPause.get() && this.pauseStats.get());
   private final BooleanSetting pausePlayer = this.add(new BooleanSetting("Show Player", "Show your character beside the pause menu", true))
      .visibleWhen(this.customPause::get);
   private final ActionSetting setup = this.add(
      new ActionSetting("Setup", "Run the first-launch setup again (playstyle, look and performance)", "Run Again", () -> {
         NightshadeClient.client().config().clearFlag("setupDone");
         if (mc.level == null) {
            mc.gui.setScreen(createMenu());
         } else {
            NightshadeClient.client().notifications().info("Setup", "It will open next time you are on the main menu");
         }
      })
   );
   private final ActionSetting tour = this.add(new ActionSetting("Tour", "Show the first-launch tour of the main menu again", "Show Again", () -> {
      NightshadeClient.client().config().clearFlag("tourDone");
      NightshadeClient.client().config().saveDirty();
      if (mc.level == null) {
         mc.gui.setScreen(createMenu());
      } else {
         NightshadeClient.client().notifications().info("Tour", "It will show next time you open the main menu");
      }
   }));
   private final BooleanSetting animate = this.add(
      new BooleanSetting("Animate Background", "Let the panorama spin and the backgrounds drift (turn off for a still background)", true)
   );
   private final BooleanSetting updates = this.add(
      new BooleanSetting("Check For Updates", "Look on Modrinth for a newer Nightshade when the main menu opens (reads the public version list only)", true)
   );
   private final BooleanSetting betas = this.add(new BooleanSetting("Include Betas", "Also tell you about beta versions", false))
      .visibleWhen(this.updates::get);
   private final BooleanSetting particles = this.add(new BooleanSetting("Floating Lights", "Soft glowing motes drifting up the menu", true));

   public MainMenuModule() {
      super("Main Menu", "Nightshade main menu with account switcher and mod manager", ModuleCategory.INTERFACE);
      this.enabledByDefault();
   }

   @Override
   protected void onEnable() {
      active = this;
   }

   @Override
   protected void onDisable() {
      active = null;
   }

   public static Screen createMenu() {
      ClientManager client = NightshadeClient.client();
      if (client.isInitialized() && !client.config().hasFlag("setupDone")) {
         WhatsNewScreen.markSeen();
         return new SetupWizardScreen();
      } else {
         MainMenuModule m = active;
         String s = m == null ? "Modern" : m.style.get();
         Screen menu = "Aurora (1.12)".equals(s)
            ? new PreviousMenuScreen()
            : ("Classic (1.11)".equals(s) ? new ClassicMenuScreen() : new NightshadeMenuScreen());
         return client.isInitialized() ? WhatsNewScreen.orMenu(TourScreen.orMenu(menu)) : menu;
      }
   }

   public void setStyle(String value) {
      this.style.set(value);
      this.markDirty();
   }

   public static boolean isActive() {
      return active != null;
   }

   public static boolean customPauseMenu() {
      MainMenuModule m = active;
      return m != null && m.customPause.get();
   }

   public static boolean pauseStats() {
      MainMenuModule m = active;
      return m == null || m.pauseStats.get();
   }

   public static boolean animateBackground() {
      MainMenuModule m = active;
      return m == null || m.animate.get();
   }

   public static boolean checkUpdates() {
      MainMenuModule m = active;
      return m == null || m.updates.get();
   }

   public static boolean includeBetas() {
      MainMenuModule m = active;
      return m != null && m.betas.get();
   }

   public static boolean pausePlayer() {
      MainMenuModule m = active;
      return m == null || m.pausePlayer.get();
   }

   public static boolean pauseCoordinates() {
      MainMenuModule m = active;
      return m == null || m.pauseCoords.get();
   }

   public static boolean customOptions() {
      MainMenuModule m = active;
      return m != null && m.customOptions.get();
   }

   public boolean showRealms() {
      return this.realms.get();
   }

   public String background() {
      return this.background.get();
   }

   public boolean particles() {
      return this.particles.get();
   }
}
