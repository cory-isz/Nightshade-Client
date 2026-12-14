package com.nightshade.gui.menu;

import com.nightshade.compat.SodiumCompat;
import com.nightshade.gui.ClickGuiScreen;
import com.nightshade.gui.GuiDraw;
import com.nightshade.gui.mods.ModManagerScreen;
import com.nightshade.module.interfaces.Notifications;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.Fx;
import com.nightshade.render.PixelIcons;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import com.nightshade.render.WidgetStyle;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.CreditsAndAttributionScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.ChatOptionsScreen;
import net.minecraft.client.gui.screens.options.DifficultyButtons;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OnlineOptionsScreen;
import net.minecraft.client.gui.screens.options.SkinCustomizationScreen;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.client.gui.screens.options.controls.ControlsScreen;
import net.minecraft.client.gui.screens.telemetry.TelemetryInfoScreen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

public final class NightshadeOptionsScreen extends NsMenuScreen {
   @Nullable
   private final Screen parent;
   private final MenuTiles tiles = new MenuTiles();
   private final List<MenuTiles.Tile> grid = new ArrayList<>();
   private long openedAt = System.nanoTime();
   private AbstractWidget fov;
   private AbstractWidget difficultyButton;
   private int px1;
   private int py1;
   private int px2;
   private int py2;

   public NightshadeOptionsScreen(@Nullable Screen parent) {
      super(Component.literal("Options"));
      this.parent = parent;
   }

   public void added() {
      super.added();
      this.openedAt = System.nanoTime();
   }

   private void open(Screen screen) {
      this.minecraft.gui.setScreen(screen);
   }

   protected void init() {
      this.layout();
      Options o = this.minecraft.options;
      this.grid.clear();
      this.grid
         .add(
            new MenuTiles.Tile(
               "video",
               SodiumCompat.loaded() ? "Video (Sodium)" : "Video",
               SodiumCompat.loaded() ? "Sodium's video settings: graphics, performance, quality..." : "Render distance, graphics, brightness, GUI scale...",
               PixelIcons.ICON_VIDEO,
               () -> this.open(SodiumCompat.videoSettings(this, () -> new VideoSettingsScreen(this, this.minecraft, o))),
               true,
               false
            )
         );
      this.grid
         .add(
            new MenuTiles.Tile(
               "tour",
               "Take the tour",
               "A one-minute look at modules, the HUD, Wardrobe, Friends and Accessibility",
               PixelIcons.ICON_STAR,
               () -> this.open(new TourScreen(this)),
               true,
               false
            )
         );
      this.grid
         .add(
            new MenuTiles.Tile(
               "boost",
               "Boost FPS",
               "Install the best performance mods in one click, and test your FPS",
               PixelIcons.ICON_STATS,
               () -> this.open(new PerformancePackScreen(this)),
               true,
               false
            )
         );
      this.grid
         .add(
            new MenuTiles.Tile(
               "controls", "Controls", "Key binds and mouse settings", PixelIcons.ICON_CONTROLS, () -> this.open(new ControlsScreen(this, o)), true, false
            )
         );
      this.grid
         .add(
            new MenuTiles.Tile(
               "sound",
               "Music & Sounds",
               "Volume for each sound category",
               PixelIcons.ICON_SOUND,
               () -> this.open(new SoundOptionsScreen(this, o)),
               true,
               false
            )
         );
      this.grid
         .add(
            new MenuTiles.Tile(
               "skin", "Skin", "Skin layers and main hand", PixelIcons.ICON_SKIN, () -> this.open(new SkinCustomizationScreen(this, o)), true, false
            )
         );
      this.grid
         .add(
            new MenuTiles.Tile(
               "language",
               "Language",
               "Game language",
               PixelIcons.ICON_LANGUAGE,
               () -> this.open(new LanguageSelectScreen(this, o, this.minecraft.getLanguageManager())),
               true,
               false
            )
         );
      this.grid
         .add(
            new MenuTiles.Tile(
               "packs",
               "Resource Packs",
               "Search, favourites, folders and pack sets",
               PixelIcons.MENU_MODS,
               () -> this.open(new PacksScreen(this)),
               true,
               false
            )
         );
      this.grid
         .add(
            new MenuTiles.Tile(
               "chat", "Chat", "Chat visibility, size and colours", PixelIcons.ICON_CHAT, () -> this.open(new ChatOptionsScreen(this, o)), true, false
            )
         );
      this.grid
         .add(
            new MenuTiles.Tile(
               "access",
               "Accessibility",
               "Narrator, subtitles, motion and contrast",
               PixelIcons.ICON_EYE,
               () -> this.open(new AccessibilityOptionsScreen(this, o)),
               true,
               false
            )
         );
      this.grid
         .add(
            new MenuTiles.Tile(
               "online",
               "Online",
               "Realms notifications, server lists, skins",
               PixelIcons.ICON_ONLINE,
               () -> this.open(new OnlineOptionsScreen(this, o)),
               true,
               false
            )
         );
      this.grid
         .add(
            new MenuTiles.Tile(
               "telemetry",
               "Telemetry",
               "Data Minecraft sends to Mojang",
               PixelIcons.ICON_TELEMETRY,
               () -> this.open(new TelemetryInfoScreen(this, o)),
               true,
               false
            )
         );
      this.grid
         .add(
            new MenuTiles.Tile(
               "credits", "Credits", "Credits and attribution", PixelIcons.ICON_STAR, () -> this.open(new CreditsAndAttributionScreen(this)), true, false
            )
         );
      this.grid
         .add(
            new MenuTiles.Tile(
               "client",
               "Client Settings",
               "Nightshade modules, HUD and theme",
               PixelIcons.MENU_SETTINGS,
               () -> this.open(new ClickGuiScreen(this)),
               true,
               false
            )
         );
      this.grid
         .add(
            new MenuTiles.Tile(
               "mods",
               "Mods",
               "Configure your installed mods (their own settings, or their config files)",
               PixelIcons.MENU_MODS,
               () -> this.open(new ModManagerScreen(this)),
               true,
               false
            )
         );
      boolean difficulty = this.minecraft.level != null && this.minecraft.hasSingleplayerServer();
      int fovW = difficulty ? (this.px2 - this.px1 - 38) / 2 : this.px2 - this.px1 - 32;
      this.fov = o.fov().createButton(o, this.px1 + 16, this.py1 + 40, fovW);
      this.addRenderableWidget(this.fov);
      if (difficulty) {
         this.difficultyButton = DifficultyButtons.create(this.minecraft, this.minecraft.level, this).difficultyButton();
         this.difficultyButton.setX(this.px1 + 22 + fovW);
         this.difficultyButton.setY(this.py1 + 40);
         this.difficultyButton.setWidth(fovW);
         this.addRenderableWidget(this.difficultyButton);
      }
   }

   private void layout() {
      int w = Math.min(this.width - 32, 600);
      int h = this.height - 4;
      this.px1 = (this.width - w) / 2;
      this.px2 = this.px1 + w;
      this.py1 = 2;
      this.py2 = this.py1 + h;
      if (this.fov != null) {
         int fovW = this.difficultyButton != null ? (this.px2 - this.px1 - 38) / 2 : this.px2 - this.px1 - 32;
         this.fov.setX(this.px1 + 16);
         this.fov.setY(this.py1 + 40);
         this.fov.setWidth(fovW);
         if (this.difficultyButton != null) {
            this.difficultyButton.setX(this.px1 + 22 + fovW);
            this.difficultyButton.setY(this.py1 + 40);
            this.difficultyButton.setWidth(fovW);
         }
      }
   }

   public void extractRenderState(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
      this.layout();
      float a = Fx.easeOutCubic((float)(System.nanoTime() - this.openedAt) / 1.0E9F / 0.35F);
      this.tiles.beginFrame();
      this.renderPage(ctx, this.px1, this.px2);
      RenderUtil.roundedRect(ctx, this.px1 + 12, this.py1 + 9, this.px1 + 34, this.py1 + 31, 5, ColorUtil.withAlpha(Theme.accent(), 96));
      PixelIcons.menu(ctx, PixelIcons.MENU_OPTIONS, this.px1 + 14, this.py1 + 11, 2, -1448705, Theme.accentLight());
      Fonts.draw(ctx, "Options", this.px1 + 42, this.py1 + 11, -1906960, false);
      Fonts.draw(ctx, "Minecraft settings", this.px1 + 42, this.py1 + 22, Theme.TEXT_DIM, false);
      int cols = 4;
      int gap = 6;
      int gx1 = this.px1 + 16;
      int gw = (this.px2 - this.px1 - 32 - gap * (cols - 1)) / cols;
      int top = this.py1 + 68;
      int rows = (this.grid.size() + cols - 1) / cols;
      int th = Math.max(30, Math.min(62, (this.py2 - 40 - top - gap * (rows - 1)) / rows));

      for (int i = 0; i < this.grid.size(); i++) {
         int r = i / cols;
         int c = i % cols;
         float appear = Fx.easeOutCubic(((float)(System.nanoTime() - this.openedAt) / 1.0E9F - 0.03F * i) / 0.35F);
         this.tiles.draw(ctx, this.grid.get(i), gx1 + c * (gw + gap), top + r * (th + gap), gw, th, mouseX, mouseY, appear, false);
      }

      super.extractRenderState(ctx, mouseX, mouseY, delta);
      String done = "Done";
      int dw = 80;
      int dx = (this.width - dw) / 2;
      int dy = this.py2 - 24;
      boolean dh = RenderUtil.isHovered(mouseX, mouseY, dx, dy, dx + dw, dy + 16);
      WidgetStyle.button(ctx, dx, dy, dw, 16, true, dh, a);
      Fonts.drawCentered(ctx, done, this.width / 2, dy + 4, -1906960, false);
      Notifications.renderIfEnabled(ctx);
      if (this.tiles.tooltip() != null) {
         GuiDraw.tooltip(ctx, this.tiles.tooltip(), mouseX, mouseY, this.width, this.height);
      }
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      if (button == 0 && RenderUtil.isHovered(mouseX, mouseY, (this.width - 80) / 2, this.py2 - 24, (this.width + 80) / 2, this.py2 - 8)) {
         this.onClose();
         return true;
      } else {
         return button == 0 && this.tiles.click(mouseX, mouseY);
      }
   }

   public void onClose() {
      this.minecraft.options.save();
      this.minecraft.gui.setScreen(this.parent);
   }

   public int tileCountForTest() {
      return this.grid.size();
   }
}
