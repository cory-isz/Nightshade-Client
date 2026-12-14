package com.nightshade.gui.menu;

import com.mojang.blaze3d.Blaze3D;
import com.mojang.blaze3d.platform.NativeImage;
import com.nightshade.Edition;
import com.nightshade.NightshadeClient;
import com.nightshade.account.Account;
import com.nightshade.account.AccountManager;
import com.nightshade.gui.ClickGuiScreen;
import com.nightshade.gui.GuiDraw;
import com.nightshade.gui.mods.ModManagerScreen;
import com.nightshade.gui.widget.NsButton;
import com.nightshade.module.interfaces.MainMenuModule;
import com.nightshade.module.interfaces.Notifications;
import com.nightshade.render.Animation;
import com.nightshade.render.BrandLogo;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.Fx;
import com.nightshade.render.PixelIcons;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import com.nightshade.update.CrashReports;
import com.nightshade.update.UpdateChecker;
import com.nightshade.util.Lang;
import com.nightshade.util.LastPlayed;
import com.nightshade.util.RecentGames;
import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.FaviconTexture;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelSummary;
import org.jetbrains.annotations.Nullable;

public final class NightshadeMenuScreen extends NsMenuScreen {
   public static boolean vanillaRequested;
   private static final String HINT_FLAG = "modernMenuHintDone";
   private static final int BAR_H = 26;
   private static final int MAX_ROWS = 3;
   private final List<NightshadeMenuScreen.Hit> hits = new ArrayList<>();
   private final Map<String, Animation> hover = new HashMap<>();
   private final Animation tabSlide = new Animation(14.0F, 0.0F);
   private final int modCount;
   private long openedAt = System.nanoTime();
   private int mode;
   private final List<LevelSummary> worlds = new ArrayList<>();
   private final List<ServerData> servers = new ArrayList<>();
   private int worldTotal;
   private int serverTotal;
   private final ServerStatusPinger pinger = new ServerStatusPinger();
   /** True when the list holds popular servers because you haven't saved any yet. */
   private boolean suggestedServers;
   private boolean worldsLoading = true;
   private int selectedRow;
   private long lastRowClick;
   private int lastRowIndex = -1;
   private LastPlayed.Entry lastPlayed;
   private final Map<String, FaviconTexture> icons = new HashMap<>();
   private int panelX1;
   private int panelY1;
   private int panelX2;
   private int panelY2;
   private int accountX1;
   private int accountY1;
   private int accountX2;
   private int accountY2;
   private int modsX1;
   private int modsY1;
   private int modsX2;
   private int modsY2;
   private int greetingBottom = 26;
   /** Width of the left navigation column (0 on narrow windows, which keep the top bar). */
   private int left;
   private int lastMouseX;
   private int lastMouseY;
   private int hintX1;
   private int hintY1;
   private int hintX2;
   private int hintY2;
   private Path crashReport = CrashReports.unseen().orElse(null);
   private static boolean updateDismissed;
   private static final String TOUR_FLAG = "tourDone";
   private static final int TOUR_STEPS = 5;
   private int tourStep = -1;
   private final NsButton tourNext = new NsButton("", NsButton.Style.PRIMARY, this::nextTourStep);
   private final NsButton tourSkip = new NsButton("", NsButton.Style.GHOST, this::endTour);

   public NightshadeMenuScreen() {
      super(Component.literal("Nightshade Client"));
      this.modCount = (int)FabricLoader.getInstance().getAllMods().stream().filter(m -> m.getContainingMod().isEmpty()).count();
   }

   private AccountManager accounts() {
      return NightshadeClient.client().accounts();
   }

   protected void init() {
      if (MainMenuModule.checkUpdates()) {
         UpdateChecker.checkOnce(MainMenuModule.includeBetas());
      }

      this.lastPlayed = LastPlayed.get();
      this.loadServers();
      this.loadWorlds();
      if (this.lastPlayed != null && this.lastPlayed.kind() == LastPlayed.Kind.SERVER) {
         this.mode = 1;
         this.tabSlide.snap(1.0F);
      }
   }

   @Override
   public void added() {
      super.added();
      this.openedAt = System.nanoTime();
   }

   @Nullable
   private Identifier worldIcon(LevelSummary world) {
      String key = "w:" + world.getLevelId();
      FaviconTexture icon = this.icons.get(key);
      if (icon != null) {
         return icon.isClosed() ? null : icon.textureLocation();
      } else {
         icon = FaviconTexture.forWorld(this.minecraft.getTextureManager(), world.getLevelId());
         this.icons.put(key, icon);

         try {
            if (world.getIcon() != null && Files.isRegularFile(world.getIcon())) {
               try (InputStream in = Files.newInputStream(world.getIcon())) {
                  icon.upload(NativeImage.read(in));
               }

               return icon.textureLocation();
            }
         } catch (Exception var9) {
         }

         icon.close();
         return null;
      }
   }

   @Nullable
   private Identifier serverIcon(ServerData data) {
      byte[] bytes = data.getIconBytes();
      if (bytes == null) {
         return null;
      } else {
         String key = "s:" + data.ip;
         FaviconTexture icon = this.icons.get(key);
         if (icon == null) {
            icon = FaviconTexture.forServer(this.minecraft.getTextureManager(), data.ip);
            this.icons.put(key, icon);

            try {
               icon.upload(NativeImage.read(bytes));
            } catch (Exception var6) {
               icon.close();
               return null;
            }
         }

         return icon.isClosed() ? null : icon.textureLocation();
      }
   }

   @Override
   public void tick() {
      super.tick();
      this.pinger.tick();
   }

   @Override
   public void removed() {
      this.pinger.removeAll();
      this.icons.values().forEach(icon -> {
         if (!icon.isClosed()) {
            icon.close();
         }
      });
      this.icons.clear();
      super.removed();
   }

   private void loadServers() {
      this.servers.clear();

      try {
         ServerList list = new ServerList(this.minecraft);
         list.load();
         this.serverTotal = list.size();
         List<ServerData> all = new ArrayList<>();

         for (int i = 0; i < list.size(); i++) {
            all.add(list.get(i));
         }

         if (this.lastPlayed != null && this.lastPlayed.kind() == LastPlayed.Kind.SERVER) {
            all.sort((a, b) -> Boolean.compare(b.ip.equalsIgnoreCase(this.lastPlayed.id()), a.ip.equalsIgnoreCase(this.lastPlayed.id())));
         }

         this.suggestedServers = all.isEmpty();
         if (this.suggestedServers) {
            for (int i = 0; i < 3; i++) {
               all.add(new ServerData(ServersScreen.FEATURED[i][0], ServersScreen.FEATURED[i][1], ServerData.Type.OTHER));
            }
         }

         this.servers.addAll(all.subList(0, Math.min(3, all.size())));
            // init() reloads fresh ServerData every time, so they need a fresh ping too
            all.forEach(s -> ServersScreen.ping(this.pinger, s));
      } catch (Exception var4) {
         this.serverTotal = 0;
      }
   }

   private void loadWorlds() {
      this.worldsLoading = true;
      LevelStorageSource source = this.minecraft.getLevelSource();

      try {
         source.loadLevelSummaries(source.findLevelCandidates()).whenComplete((list, failure) -> this.minecraft.execute(() -> {
            this.worldsLoading = false;
            this.worlds.clear();
            if (failure == null && list != null) {
               List<LevelSummary> sorted = new ArrayList<>(list);
               sorted.sort((a, b) -> Long.compare(b.getLastPlayed(), a.getLastPlayed()));
               this.worldTotal = sorted.size();
               this.worlds.addAll(sorted.subList(0, Math.min(3, sorted.size())));
            } else {
               this.worldTotal = 0;
            }
         }));
      } catch (Exception var3) {
         this.worldsLoading = false;
         this.worldTotal = 0;
      }
   }

   public boolean shouldCloseOnEsc() {
      return false;
   }

   private float elapsed() {
      return (float)(System.nanoTime() - this.openedAt) / 1.0E9F;
   }

   private float appear(int i) {
      return Fx.easeOutCubic((this.elapsed() - 0.05F * i) / 0.45F);
   }

   private float hover(String id, boolean hovered) {
      return this.hover.computeIfAbsent(id, k -> new Animation(16.0F, 0.0F)).setTarget(hovered ? 1.0F : 0.0F).update();
   }

   private boolean blocked() {
      return this.tourActive();
   }

   private boolean over(int mouseX, int mouseY, int x1, int y1, int x2, int y2) {
      return !this.blocked() && RenderUtil.isHovered(mouseX, mouseY, x1, y1, x2, y2);
   }

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      this.hits.clear();
      this.lastMouseX = mouseX;
      this.lastMouseY = mouseY;
      this.left = this.width >= 470 ? Math.max(118, Math.min(150, this.width / 6)) : 0;
      String tooltip = this.left > 0 ? this.renderSidebar(ctx, mouseX, mouseY, this.appear(0)) : this.renderTopBar(ctx, mouseX, mouseY, this.appear(0));
      this.renderGreeting(ctx, this.appear(1));
      this.renderPlayPanel(ctx, mouseX, mouseY, this.appear(2));
      this.renderFooter(ctx, mouseX, mouseY, this.appear(3));
      if (!this.tourActive()) {
         this.renderNotices(ctx, mouseX, mouseY, this.appear(4));
      }

      if (this.tourActive()) {
         this.renderTour(ctx, mouseX, mouseY);
      }

      Notifications.renderIfEnabled(ctx);
      if (tooltip != null && !this.tourActive()) {
         GuiDraw.tooltip(ctx, tooltip, mouseX, mouseY, this.width, this.height);
      }
   }

   private static void glass(GuiGraphicsExtractor ctx, int x1, int y1, int x2, int y2, int radius, float a) {
      Fx.shadow(ctx, x1, y1 + 2, x2, y2 + 2, 8, ColorUtil.fade(-1879048192, a));
      RenderUtil.roundedRect(ctx, x1, y1, x2, y2, radius, ColorUtil.fade(ColorUtil.withAlpha(Theme.BACKGROUND, 208), a));
      ctx.fill(x1 + radius, y1 + 1, x2 - radius, y1 + 2, ColorUtil.fade(352321535, a));
      RenderUtil.roundedOutline(ctx, x1, y1, x2, y2, radius, ColorUtil.fade(654311423, a));
      int mid = (x1 + x2) / 2;
      RenderUtil.horizontalGradient(ctx, x1 + radius, y1, mid, y1 + 1, 0, ColorUtil.fade(ColorUtil.withAlpha(Theme.accentLight(), 176), a));
      RenderUtil.horizontalGradient(ctx, mid, y1, x2 - radius, y1 + 1, ColorUtil.fade(ColorUtil.withAlpha(Theme.accentLight(), 176), a), 0);
   }

   private String renderTopBar(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float a) {
      String tooltip = null;
      int lift = Math.round((1.0F - a) * -8.0F);
      Fx.verticalGradient(ctx, 0, 0, this.width, 40, ColorUtil.fade(ColorUtil.withAlpha(Theme.BACKGROUND, 200), a), 0);
      int cy = 13 + lift;
      boolean narrow = this.width < 430;
      int rightEdge = this.width - 44 - 6 - (22 + Fonts.width(Fonts.trim(this.accounts().active().name(), 90)) + 8) - 10;
      int brandW = Fonts.width("NIGHTSHADE") + 18;
      BrandLogo.drawMark(ctx, 10, cy - 8, 16, ColorUtil.fade(Theme.accentLight(), a));
      List<NightshadeMenuScreen.Tab> tabs = List.of(
         new NightshadeMenuScreen.Tab("play", "Play", () -> {}),
         new NightshadeMenuScreen.Tab("client", "Client", () -> this.minecraft.gui.setScreen(new ClickGuiScreen(this))),
         new NightshadeMenuScreen.Tab("cosmetics", "Wardrobe", () -> this.minecraft.gui.setScreen(new WardrobeScreen(this))),
         new NightshadeMenuScreen.Tab("shots", "Screenshots", () -> this.minecraft.gui.setScreen(new ScreenshotsScreen(this))),
         new NightshadeMenuScreen.Tab("options", "Options", () -> this.minecraft.gui.setScreen(new NightshadeOptionsScreen(this)))
      );
      int gap = narrow ? 10 : 16;
      boolean showBrand = !narrow;
      int leftEdge = showBrand ? 30 + brandW + 12 : 30;
      int total = tabsWidth(tabs, gap);

      while (total > rightEdge - leftEdge && gap > 8) {
         total = tabsWidth(tabs, --gap);
      }

      if (total > rightEdge - leftEdge && showBrand) {
         showBrand = false;
         leftEdge = 30;
      }

      if (total > rightEdge - leftEdge) {
         List<NightshadeMenuScreen.Tab> shorter = new ArrayList<>();

         for (NightshadeMenuScreen.Tab t : tabs) {
            shorter.add(t.id().equals("shots") ? new NightshadeMenuScreen.Tab(t.id(), "Shots", t.action()) : t);
         }

         tabs = shorter;
         total = tabsWidth(shorter, gap);
      }

      if (showBrand) {
         drawSpaced(ctx, "NIGHTSHADE", 30, cy - 3, ColorUtil.fade(-1906960, a));
      }

      int tx = Math.max(leftEdge, Math.min((this.width - total) / 2, rightEdge - total));

      for (NightshadeMenuScreen.Tab tab : tabs) {
         int w = Fonts.width(tab.label());
         boolean active = tab.id().equals("play");
         boolean hovered = !active && this.over(mouseX, mouseY, tx - 4, 0, tx + w + 4, 26);
         float p = this.hover("tab." + tab.id(), hovered);
         int color = active ? -1906960 : ColorUtil.lerp(Theme.TEXT_MUTED, -1906960, p);
         Fonts.draw(ctx, tab.label(), tx, cy - 3, ColorUtil.fade(color, a), false);
         if (active) {
            RenderUtil.roundedRect(ctx, tx + w / 2 - 6, cy + 7, tx + w / 2 + 6, cy + 9, 1, ColorUtil.fade(Theme.accent(), a));
         } else if (p > 0.01F) {
            int half = Math.round(6.0F * p);
            ctx.fill(tx + w / 2 - half, cy + 7, tx + w / 2 + half, cy + 8, ColorUtil.fade(ColorUtil.withAlpha(Theme.accentLight(), Math.round(160.0F * p)), a));
         }

         if (!active) {
            this.hits.add(new NightshadeMenuScreen.Hit(tx - 4, 0, tx + w + 4, 26, tab.action()));
         }

         if (tab.id().equals("client")) {
            this.modsX1 = tx - 4;
            this.modsY1 = 2;
            this.modsY2 = 24;
         }

         if (tab.id().equals("client") || tab.id().equals("cosmetics") || tab.id().equals("shots")) {
            this.modsX2 = tx + w + 4;
         }

         tx += w + gap;
      }

      int qx2 = this.width - 8;
      int qx1 = qx2 - 16;
      boolean qh = this.over(mouseX, mouseY, qx1, cy - 8, qx2, cy + 8);
      float qp = this.hover("quit", qh);
      if (qp > 0.01F) {
         RenderUtil.roundedRect(ctx, qx1, cy - 8, qx2, cy + 8, 4, ColorUtil.fade(ColorUtil.withAlpha(-41862, Math.round(80.0F * qp)), a));
      }

      PixelIcons.menu(ctx, PixelIcons.MENU_QUIT, qx1 + 4, cy - 4, 1, ColorUtil.fade(ColorUtil.lerp(Theme.TEXT_MUTED, -1, qp), a), 0);
      this.hits.add(new NightshadeMenuScreen.Hit(qx1, cy - 8, qx2, cy + 8, this.minecraft::stop));
      if (qh) {
         tooltip = Lang.t("menu.quit");
      }

      int fx2 = qx1 - 4;
      int fx1 = fx2 - 16;
      boolean fh = this.over(mouseX, mouseY, fx1, cy - 8, fx2, cy + 8);
      float fp = this.hover("fullscreen", fh);
      if (fp > 0.01F) {
         RenderUtil.roundedRect(ctx, fx1, cy - 8, fx2, cy + 8, 4, ColorUtil.fade(ColorUtil.withAlpha(Theme.accent(), Math.round(80.0F * fp)), a));
      }

      boolean full = (Boolean)this.minecraft.options.fullscreen().get();
      fullscreenIcon(ctx, fx1 + 3, cy - 5, ColorUtil.fade(ColorUtil.lerp(Theme.TEXT_MUTED, -1, fp), a), full);
      this.hits
         .add(
            new NightshadeMenuScreen.Hit(
               fx1, cy - 8, fx2, cy + 8, () -> this.minecraft.options.fullscreen().set(!(Boolean)this.minecraft.options.fullscreen().get())
            )
         );
      if (fh) {
         tooltip = full ? "Leave fullscreen (F11)" : "Fullscreen (F11)";
      }

      Account account = this.accounts().active();
      String name = Fonts.trim(account.name(), 90);
      int chipW = 22 + Fonts.width(name) + 8;
      this.accountX2 = fx1 - 6;
      this.accountX1 = this.accountX2 - chipW;
      this.accountY1 = cy - 9;
      this.accountY2 = cy + 9;
      boolean ah = this.over(mouseX, mouseY, this.accountX1, this.accountY1, this.accountX2, this.accountY2);
      float ap = this.hover("account", ah);
      RenderUtil.roundedRect(
         ctx,
         this.accountX1,
         this.accountY1,
         this.accountX2,
         this.accountY2,
         9,
         ColorUtil.fade(ColorUtil.lerp(1342177280, ColorUtil.withAlpha(Theme.accent(), 96), ap), a)
      );
      RenderUtil.roundedOutline(
         ctx,
         this.accountX1,
         this.accountY1,
         this.accountX2,
         this.accountY2,
         9,
         ColorUtil.fade(ColorUtil.lerp(654311423, ColorUtil.withAlpha(Theme.accent(), 192), ap), a)
      );
      PlayerFaceExtractor.extractRenderState(ctx, this.accounts().skin(account), this.accountX1 + 2, this.accountY1 + 2, 14);
      Fonts.draw(ctx, name, this.accountX1 + 22, cy - 3, ColorUtil.fade(-1906960, a), false);
      this.hits
         .add(
            new NightshadeMenuScreen.Hit(
               this.accountX1, this.accountY1, this.accountX2, this.accountY2, () -> this.minecraft.gui.setScreen(new AccountsScreen(this))
            )
         );
      if (ah) {
         tooltip = account.type().label() + " account - " + (this.accounts().isSwitching() ? Lang.t("menu.switching") : Lang.t("menu.switch"));
      }

      return tooltip;
   }

   private String renderSidebar(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float a) {
      String tooltip = null;
      int w = this.left;
      int slide = Math.round((1.0F - a) * -14.0F);
      int x1 = slide;
      int x2 = w + slide;
      ctx.fill(x1, 0, x2, this.height, ColorUtil.fade(ColorUtil.withAlpha(Theme.BACKGROUND, 214), a));
      Fx.verticalGradient(ctx, x2, 0, x2 + 10, this.height, ColorUtil.fade(1342177280, a), 0);
      ctx.fill(x2 - 1, 0, x2, this.height, ColorUtil.fade(352321535, a));
      BrandLogo.drawMark(ctx, x1 + 12, 12, 18, ColorUtil.fade(Theme.accentLight(), a));
      drawSpaced(ctx, "NIGHTSHADE", x1 + 34, 14, ColorUtil.fade(-1, a));
      Fonts.draw(ctx, "CLIENT  v" + NightshadeClient.VERSION, x1 + 34, 24, ColorUtil.fade(Theme.TEXT_DIM, a), false);
      Object[][] items = new Object[][]{
         {"play", "Play", PixelIcons.MENU_PLAY, null},
         {"client", "Mods", PixelIcons.MENU_MODS, (Runnable)() -> this.minecraft.gui.setScreen(new ClickGuiScreen(this))},
         {"cosmetics", "Wardrobe", PixelIcons.ICON_SKIN, (Runnable)() -> this.minecraft.gui.setScreen(new WardrobeScreen(this))},
         {"shots", "Screenshots", PixelIcons.ICON_EYE, (Runnable)() -> this.minecraft.gui.setScreen(new ScreenshotsScreen(this))},
         {"options", "Options", PixelIcons.MENU_OPTIONS, (Runnable)() -> this.minecraft.gui.setScreen(new NightshadeOptionsScreen(this))}
      };
      int y = 50;
      Fonts.draw(ctx, "MENU", x1 + 14, y, ColorUtil.fade(Theme.TEXT_DIM, a), false);
      y += 13;
      for (Object[] it : items) {
         String id = (String)it[0];
         boolean active = id.equals("play");
         boolean h = !active && this.over(mouseX, mouseY, x1 + 8, y, x2 - 8, y + 22);
         float p = this.hover("side." + id, h);
         if (active) {
            RenderUtil.roundedRect(ctx, x1 + 8, y, x2 - 8, y + 22, 5, ColorUtil.fade(ColorUtil.withAlpha(Theme.accent(), 120), a));
            RenderUtil.roundedRect(ctx, x1 + 8, y + 5, x1 + 10, y + 17, 1, ColorUtil.fade(Theme.accentLight(), a));
         } else if (p > 0.01F) {
            RenderUtil.roundedRect(ctx, x1 + 8, y, x2 - 8, y + 22, 5, ColorUtil.fade(ColorUtil.withAlpha(16777215, Math.round(22.0F * p)), a));
         }
         int c = active ? -1 : ColorUtil.lerp(Theme.TEXT_MUTED, -1, p);
         PixelIcons.menu(ctx, (String[])it[2], x1 + 16 + Math.round(p * 2.0F), y + 7, 1, ColorUtil.fade(c, a), ColorUtil.fade(Theme.accentLight(), a));
         Fonts.draw(ctx, (String)it[1], x1 + 32 + Math.round(p * 2.0F), y + 7, ColorUtil.fade(c, a), false);
         if (!active) {
            this.hits.add(new NightshadeMenuScreen.Hit(x1 + 8, y, x2 - 8, y + 22, (Runnable)it[3]));
         }
         if (id.equals("client")) {
            this.modsX1 = x1 + 8;
            this.modsY1 = y;
         }
         if (id.equals("shots")) {
            this.modsX2 = x2 - 8;
            this.modsY2 = y + 22;
         }
         y += 25;
      }

      // account card at the bottom
      Account account = this.accounts().active();
      this.accountX1 = x1 + 8;
      this.accountX2 = x2 - 8;
      this.accountY2 = this.height - 32;
      this.accountY1 = this.accountY2 - 26;
      boolean ah = this.over(mouseX, mouseY, this.accountX1, this.accountY1, this.accountX2, this.accountY2);
      float ap = this.hover("account", ah);
      RenderUtil.roundedRect(ctx, this.accountX1, this.accountY1, this.accountX2, this.accountY2, 6, ColorUtil.fade(ColorUtil.lerp(1342177280, ColorUtil.withAlpha(Theme.accent(), 96), ap), a));
      RenderUtil.roundedOutline(ctx, this.accountX1, this.accountY1, this.accountX2, this.accountY2, 6, ColorUtil.fade(ColorUtil.lerp(654311423, ColorUtil.withAlpha(Theme.accent(), 192), ap), a));
      PlayerFaceExtractor.extractRenderState(ctx, this.accounts().skin(account), this.accountX1 + 5, this.accountY1 + 5, 16);
      int tw = this.accountX2 - this.accountX1 - 30;
      Fonts.draw(ctx, Fonts.trim(account.name(), tw), this.accountX1 + 26, this.accountY1 + 5, ColorUtil.fade(-1, a), false);
      Fonts.draw(ctx, Fonts.trim(account.type().label(), tw), this.accountX1 + 26, this.accountY1 + 15, ColorUtil.fade(Theme.TEXT_DIM, a), false);
      this.hits.add(new NightshadeMenuScreen.Hit(this.accountX1, this.accountY1, this.accountX2, this.accountY2, () -> this.minecraft.gui.setScreen(new AccountsScreen(this))));
      if (ah) {
         tooltip = this.accounts().isSwitching() ? Lang.t("menu.switching") : Lang.t("menu.switch");
      }

      // fullscreen and quit
      int by = this.height - 24;
      boolean full = (Boolean)this.minecraft.options.fullscreen().get();
      String[] labels = new String[]{full ? "Windowed" : "Fullscreen", Lang.t("menu.quit")};
      // the fullscreen label is the long one, so it gets the wider button
      int wide = Math.round((x2 - x1 - 20) * 0.6F);
      for (int i = 0; i < 2; i++) {
         int bx1 = i == 0 ? x1 + 8 : x1 + 12 + wide;
         int bx2 = i == 0 ? bx1 + wide : x2 - 8;
         int half = bx2 - bx1;
         boolean h = this.over(mouseX, mouseY, bx1, by, bx2, by + 16);
         float p = this.hover(i == 0 ? "fullscreen" : "quit", h);
         int base = i == 1 ? -41862 : Theme.accent();
         RenderUtil.roundedRect(ctx, bx1, by, bx2, by + 16, 4, ColorUtil.fade(ColorUtil.lerp(822083583, ColorUtil.withAlpha(base, 120), p), a));
         Fonts.drawCentered(ctx, Fonts.trim(labels[i], half - 4), (bx1 + bx2) / 2, by + 4, ColorUtil.fade(ColorUtil.lerp(Theme.TEXT_MUTED, -1, p), a), false);
         Runnable act = i == 0 ? () -> this.minecraft.options.fullscreen().set(!(Boolean)this.minecraft.options.fullscreen().get()) : this.minecraft::stop;
         this.hits.add(new NightshadeMenuScreen.Hit(bx1, by, bx2, by + 16, act));
      }

      return tooltip;
   }

   private static void fullscreenIcon(GuiGraphicsExtractor ctx, int x, int y, int c, boolean full) {
      int n = 10;
      int l = 3;
      int[][] corners = new int[][]{{x, y, 1, 1}, {x + n - 1, y, -1, 1}, {x, y + n - 1, 1, -1}, {x + n - 1, y + n - 1, -1, -1}};

      for (int[] k : corners) {
         int cx = full ? k[0] + k[2] * (l - 1) : k[0];
         int cy = full ? k[1] + k[3] * (l - 1) : k[1];
         int dx = full ? -k[2] : k[2];
         int dy = full ? -k[3] : k[3];
         int hx1 = Math.min(cx, cx + dx * (l - 1));
         int hx2 = Math.max(cx, cx + dx * (l - 1)) + 1;
         int vy1 = Math.min(cy, cy + dy * (l - 1));
         int vy2 = Math.max(cy, cy + dy * (l - 1)) + 1;
         ctx.fill(hx1, cy, hx2, cy + 1, c);
         ctx.fill(cx, vy1, cx + 1, vy2, c);
      }
   }

   private static int tabsWidth(List<NightshadeMenuScreen.Tab> tabs, int gap) {
      int total = -gap;

      for (NightshadeMenuScreen.Tab tab : tabs) {
         total += Fonts.width(tab.label()) + gap;
      }

      return total;
   }

   private static void drawSpaced(GuiGraphicsExtractor ctx, String s, int x, int y, int color) {
      for (int i = 0; i < s.length(); i++) {
         Fonts.draw(ctx, String.valueOf(s.charAt(i)), x + Fonts.width(s.substring(0, i)) + i * 2, y, color, false);
      }
   }

   private void renderGreeting(GuiGraphicsExtractor ctx, float a) {
      int hour = LocalTime.now().getHour();
      String key = hour < 5 ? "night" : (hour < 12 ? "morning" : (hour < 18 ? "afternoon" : (hour < 22 ? "evening" : "night")));
      int panelW = this.panelWidth();
      int maxW = this.width - panelW - 50 - this.left;
      if (maxW < 120) {
         this.greetingBottom = 26;
      } else {
         int x = this.left + 22 - Math.round((1.0F - a) * 12.0F);
         boolean hint = this.noticeShown();
         int y = Math.max(44, hint ? Math.min(this.height / 2 - 40, this.height - 22 - 66 - 8 - 75) : this.height / 2 - 40);
         Fonts.draw(ctx, Lang.t("menu.greeting." + key).toUpperCase(Locale.ROOT), x, y, ColorUtil.fade(Theme.accentLight(), a), false);
         float scale = maxW > 220 ? 2.5F : 2.0F;
         String name = this.accounts().active().name();

         while (name.length() > 3 && Fonts.width(name) * scale > maxW) {
            name = name.substring(0, name.length() - 1);
         }

         ctx.pose().pushMatrix();
         ctx.pose().translate(x, y + 13);
         ctx.pose().scale(scale, scale);
         Fonts.draw(ctx, name, 0, 0, ColorUtil.fade(-1, a), true);
         ctx.pose().popMatrix();
         int ly = y + 13 + Math.round(Fonts.height() * scale) + 6;
         Fonts.draw(ctx, "Nightshade v" + NightshadeClient.VERSION, x, ly, ColorUtil.fade(Theme.TEXT_MUTED, a), false);
         String what = this.lastPlayed == null
            ? "One mod. Everything you need."
            : "Last played " + Fonts.trim(this.lastPlayed.name(), Math.max(40, maxW - 90)) + " " + ago(this.lastPlayed.time()) + ".";
         Fonts.draw(ctx, what, x, ly + 12, ColorUtil.fade(Theme.TEXT_DIM, a), false);
         this.greetingBottom = ly + 22;
         this.renderPlayAgain(ctx, x, ly + 28, maxW, a);
      }
   }

   private void renderPlayAgain(GuiGraphicsExtractor ctx, int x, int y, int maxW, float a) {
      if (!(a < 0.99F) && y + 16 <= this.height - 40) {
         int mx = this.lastMouseX;
         int my = this.lastMouseY;
         int px = x;
         List<RecentGames.Game> games = RecentGames.list();
         int shown = 0;

         for (RecentGames.Game g : games) {
            String label = "▶ " + g.label();
            int w = GuiDraw.pillWidth(label);
            if (px + w > x + maxW || shown >= 3) {
               break;
            }

            boolean h = this.over(mx, my, px, y, px + w, y + 16);
            GuiDraw.pill(ctx, px, y, label, 16, h, -1, ColorUtil.withAlpha(Theme.accent(), 176));
            this.hits.add(new NightshadeMenuScreen.Hit(px, y, px + w, y + 16, () -> RecentGames.play(g, this)));
            px += w + 4;
            shown++;
         }

         String qp = shown == 0 ? "Quick Play" : "More games";
         int w = GuiDraw.pillWidth(qp);
         if (px + w <= x + maxW) {
            boolean h = this.over(mx, my, px, y, px + w, y + 16);
            GuiDraw.pill(ctx, px, y, qp, 16, h, -1906960, Theme.SWITCH_OFF);
            this.hits.add(new NightshadeMenuScreen.Hit(px, y, px + w, y + 16, () -> this.minecraft.gui.setScreen(new QuickPlayScreen(this))));
         }

         this.greetingBottom = y + 18;
      }
   }

   private int panelWidth() {
      return Math.max(170, Math.min(236, (int)(this.width * 0.4F)));
   }

   private void renderPlayPanel(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float a) {
      boolean sp = this.mode == 0;
      int rowH = 24;
      int w = this.panelWidth();
      int pad = 8;
      int rows = Math.max(1, sp ? this.worlds.size() : this.servers.size());
      int count = sp ? this.worlds.size() : this.servers.size();
      boolean info = !sp && count > 0;
      boolean header = !sp && this.suggestedServers;
      int h = pad + 18 + 8 + (header ? 12 : 0) + rows * (rowH + 3) - 3 + 8 + (info ? INFO_H + 6 : 0) + 24 + 6 + 10 + pad;
      int x2 = this.width - 14 + Math.round((1.0F - a) * 16.0F);
      int x1 = x2 - w;
      int y2 = this.height - 24;
      int y1 = Math.max(36, y2 - h);
      this.panelX1 = x1;
      this.panelY1 = y1;
      this.panelX2 = x2;
      this.panelY2 = y2;
      glass(ctx, x1, y1, x2, y2, 8, a);
      int sx1 = x1 + pad;
      int sx2 = x2 - pad;
      int sy = y1 + pad;
      int half = (sx2 - sx1) / 2;
      RenderUtil.roundedRect(ctx, sx1, sy, sx2, sy + 18, 5, ColorUtil.fade(1610612736, a));
      float slide = this.tabSlide.setTarget(this.mode).update();
      int kx = sx1 + 2 + Math.round(slide * (half - 2));
      RenderUtil.roundedRect(ctx, kx, sy + 2, kx + half - 2, sy + 16, 4, ColorUtil.fade(Theme.accent(), a));
      String[] labels = new String[]{"Singleplayer", "Multiplayer"};

      for (int i = 0; i < 2; i++) {
         int cx = sx1 + half * i + half / 2;
         boolean hovered = this.mode != i && this.over(mouseX, mouseY, sx1 + half * i, sy, sx1 + half * (i + 1), sy + 18);
         float p = this.hover("seg" + i, hovered);
         int color = this.mode == i ? -1 : ColorUtil.lerp(Theme.TEXT_MUTED, -1906960, p);
         Fonts.drawCentered(ctx, Fonts.trim(labels[i], half - 6), cx, sy + 5, ColorUtil.fade(color, a), false);
         final var iF = i;
         this.hits.add(new NightshadeMenuScreen.Hit(sx1 + half * i, sy, sx1 + half * (i + 1), sy + 18, () -> this.selectMode(iF)));
      }

      int ry = sy + 18 + 8;
      if (header) {
         Fonts.draw(ctx, "POPULAR SERVERS", sx1 + 1, ry, ColorUtil.fade(Theme.TEXT_DIM, a), false);
         ry += 12;
      }

      if (count == 0) {
         RenderUtil.roundedRect(ctx, sx1, ry, sx1 + rowH, ry + rowH, 5, ColorUtil.fade(16777215, a));
         PixelIcons.menu(
            ctx,
            sp ? PixelIcons.MENU_SINGLEPLAYER : PixelIcons.MENU_MULTIPLAYER,
            sx1 + 3,
            ry + 3,
            2,
            ColorUtil.fade(Theme.TEXT_MUTED, a),
            ColorUtil.fade(Theme.accentLight(), a)
         );
         String title = sp ? (this.worldsLoading ? "Loading worlds..." : "No worlds yet") : "No servers yet";
         String sub = sp ? (this.worldsLoading ? "" : "Create one to start playing") : "Add one to start playing";
         Fonts.draw(ctx, title, sx1 + rowH + 8, ry + 3, ColorUtil.fade(-1906960, a), false);
         Fonts.draw(ctx, sub, sx1 + rowH + 8, ry + 14, ColorUtil.fade(Theme.TEXT_DIM, a), false);
      }

      this.selectedRow = Math.min(this.selectedRow, Math.max(0, count - 1));

      for (int i = 0; i < count; i++) {
         int y = ry + i * (rowH + 3);
         boolean selected = i == this.selectedRow;
         boolean hovered = this.over(mouseX, mouseY, sx1, y, sx2, y + rowH);
         float p = this.hover("row" + this.mode + "." + i, hovered || selected);
         RenderUtil.roundedRect(
            ctx, sx1, y, sx2, y + rowH, 5, ColorUtil.fade(ColorUtil.lerp(0, selected ? ColorUtil.withAlpha(Theme.accent(), 64) : 587202559, p), a)
         );
         if (selected) {
            RenderUtil.roundedOutline(ctx, sx1, y, sx2, y + rowH, 5, ColorUtil.fade(ColorUtil.withAlpha(Theme.accent(), 176), a));
         }

         Identifier iconTex = sp ? this.worldIcon(this.worlds.get(i)) : this.serverIcon(this.servers.get(i));
         if (iconTex != null) {
            int is = rowH - 6;
            ctx.blit(GuiPipeline.TEXTURED, iconTex, sx1 + 3, y + 3, 0.0F, 0.0F, is, is, 64, 64, 64, 64, ColorUtil.fade(-1, a));
            RenderUtil.roundedOutline(ctx, sx1 + 3, y + 3, sx1 + 3 + is, y + 3 + is, 3, ColorUtil.fade(822083583, a));
         } else {
            RenderUtil.roundedRect(ctx, sx1 + 3, y + 3, sx1 + rowH - 3, y + rowH - 3, 4, ColorUtil.fade(ColorUtil.withAlpha(Theme.accent(), 80), a));
            PixelIcons.menu(
               ctx,
               sp ? PixelIcons.MENU_SINGLEPLAYER : PixelIcons.MENU_MULTIPLAYER,
               sx1 + (rowH - 9) / 2,
               y + (rowH - 9) / 2,
               1,
               ColorUtil.fade(-1448705, a),
               ColorUtil.fade(Theme.accentLight(), a)
            );
         }

         String sub;
         String title;
         if (sp) {
            LevelSummary wld = this.worlds.get(i);
            title = wld.getLevelName();
            String gm = wld.isHardcore() ? "Hardcore" : capitalise(wld.getGameMode().getName());
            sub = gm + "  ·  " + ago(wld.getLastPlayed());
         } else {
            ServerData srv = this.servers.get(i);
            title = srv.name;
            String status = ServersScreen.shortStatus(srv);
            sub = status != null ? status : srv.ip;
            int dot = ServersScreen.statusColor(srv);
            RenderUtil.roundedRect(ctx, sx1 + rowH - 6, y + rowH - 9, sx1 + rowH - 1, y + rowH - 4, 2, ColorUtil.fade(dot, a));
         }

         int tx = sx1 + rowH + 5;
         Fonts.draw(ctx, Fonts.trim(title, sx2 - tx - 16), tx, y + 4, ColorUtil.fade(-1906960, a), false);
         Fonts.draw(ctx, Fonts.trim(sub, sx2 - tx - 16), tx, y + 14, ColorUtil.fade(Theme.TEXT_DIM, a), false);
         if (p > 0.02F) {
            PixelIcons.menu(
               ctx,
               PixelIcons.MENU_PLAY,
               sx2 - 13,
               y + (rowH - 9) / 2,
               1,
               ColorUtil.fade(ColorUtil.withAlpha(Theme.accentLight(), Math.round(255.0F * p)), a),
               0
            );
         }

         int idx = i;
         this.hits.add(new NightshadeMenuScreen.Hit(sx1, y, sx2, y + rowH, () -> this.clickRow(idx)));
      }

      int by = ry + rows * (rowH + 3) - 3 + 8;
      if (info) {
         this.renderServerInfo(ctx, this.servers.get(Math.min(this.selectedRow, count - 1)), sx1, by, sx2, a);
         by += INFO_H + 6;
      }

      String label;
      Runnable action;
      if (count > 0) {
         String target = sp ? this.worlds.get(this.selectedRow).getLevelName() : this.servers.get(this.selectedRow).name;
         label = (sp ? "Play " : "Join ") + target;
         action = this::playSelected;
      } else {
         label = sp ? "Choose a world" : "Choose a server";
         action = sp ? this::openWorlds : this::openServers;
      }

      boolean bh = this.over(mouseX, mouseY, sx1, by, sx2, by + 24);
      float bp = this.hover("primary", bh);
      if (bp > 0.01F) {
         Fx.glowRect(ctx, sx1 - 18, by - 10, sx2 + 18, by + 34, ColorUtil.fade(ColorUtil.withAlpha(Theme.accent(), Math.round(80.0F * bp)), a));
      }

      RenderUtil.roundedRect(ctx, sx1, by, sx2, by + 24, 6, ColorUtil.fade(ColorUtil.lerp(Theme.accent(), Theme.accentLight(), bp * 0.35F), a));
      RenderUtil.horizontalGradient(ctx, sx1 + 6, by, sx2 - 6, by + 24, 16777215, ColorUtil.fade(654311423, a));
      float sweep = Fx.time() * 0.35F % 1.6F;
      int swx = sx1 + Math.round((sx2 - sx1 + 40) * sweep) - 40;
      int s1 = Math.max(sx1 + 4, swx);
      int s2 = Math.min(sx2 - 4, swx + 40);
      if (s2 > s1) {
         RenderUtil.horizontalGradient(ctx, s1, by + 1, (s1 + s2) / 2, by + 23, 16777215, ColorUtil.fade(721420287, a));
         RenderUtil.horizontalGradient(ctx, (s1 + s2) / 2, by + 1, s2, by + 23, ColorUtil.fade(721420287, a), 16777215);
      }

      ctx.fill(sx1 + 6, by + 1, sx2 - 6, by + 2, ColorUtil.fade(822083583, a));
      Fonts.drawCentered(ctx, Fonts.trim(label, sx2 - sx1 - 12), (sx1 + sx2) / 2, by + 8, ColorUtil.fade(-1, a), false);
      this.hits.add(new NightshadeMenuScreen.Hit(sx1, by, sx2, by + 24, action));
      int fy = by + 24 + 7;
      int total = sp ? this.worldTotal : this.serverTotal;
      String countText = sp
         ? (this.worldsLoading ? "" : total + (total == 1 ? " world" : " worlds"))
         : (this.suggestedServers ? "No saved servers" : total + (total == 1 ? " server" : " servers"));
      Fonts.draw(ctx, countText, sx1 + 1, fy, ColorUtil.fade(Theme.TEXT_DIM, a), false);
      String all = sp ? "All worlds →" : "All servers →";
      int aw = Fonts.width(all);
      boolean lh = this.over(mouseX, mouseY, sx2 - aw - 2, fy - 2, sx2, fy + 10);
      float lp = this.hover("all", lh);
      Fonts.draw(ctx, all, sx2 - aw, fy, ColorUtil.fade(ColorUtil.lerp(Theme.TEXT_MUTED, Theme.accentLight(), lp), a), false);
      this.hits.add(new NightshadeMenuScreen.Hit(sx2 - aw - 2, fy - 2, sx2, fy + 10, sp ? this::openWorlds : this::openServers));
   }

   private static final int INFO_H = 40;

   /** Message of the day, players and ping of the selected server, under the list. */
   private void renderServerInfo(GuiGraphicsExtractor ctx, ServerData srv, int x1, int y, int x2, float a) {
      RenderUtil.roundedRect(ctx, x1, y, x2, y + INFO_H, 5, ColorUtil.fade(1610612736, a));
      int tx = x1 + 6;
      int tw = x2 - x1 - 12;
      if (ServersScreen.pinging(srv)) {
         Fonts.draw(ctx, "Checking " + Fonts.trim(srv.ip, tw - 60) + "...", tx, y + 6, ColorUtil.fade(Theme.TEXT_DIM, a), false);
         return;
      }

      if (!ServersScreen.online(srv)) {
         Fonts.draw(ctx, "Can't reach this server", tx, y + 6, ColorUtil.fade(-38015, a), false);
         Fonts.draw(ctx, Fonts.trim(srv.ip, tw), tx, y + 17, ColorUtil.fade(Theme.TEXT_DIM, a), false);
         return;
      }

      String[] motd = srv.motd == null ? new String[0] : srv.motd.getString().strip().split("\\n");
      for (int i = 0; i < Math.min(2, motd.length); i++) {
         Fonts.draw(ctx, Fonts.trim(motd[i].strip(), tw), tx, y + 4 + i * 10, ColorUtil.fade(Theme.TEXT_MUTED, a), false);
      }

      int online = srv.players.online();
      int max = Math.max(1, srv.players.max());
      int barY = y + INFO_H - 9;
      RenderUtil.roundedRect(ctx, tx, barY, x2 - 6, barY + 4, 2, ColorUtil.fade(587202559, a));
      int fill = Math.round((x2 - 6 - tx) * Math.min(1.0F, (float)online / max));
      if (fill > 3) {
         RenderUtil.roundedRect(ctx, tx, barY, tx + fill, barY + 4, 2, ColorUtil.fade(Theme.accentLight(), a));
      }

      String players = String.format(java.util.Locale.ROOT, "%,d / %,d", online, srv.players.max());
      String right = srv.ping >= 0L ? srv.ping + " ms" : "online";
      if (srv.version != null && !srv.version.getString().isBlank()) {
         right = Fonts.trim(srv.version.getString(), Math.max(20, tw - Fonts.width(players) - Fonts.width(right) - 24)) + "  ·  " + right;
      }

      Fonts.draw(ctx, players, tx, barY - 10, ColorUtil.fade(-1906960, a), false);
      Fonts.draw(ctx, right, x2 - 6 - Fonts.width(right), barY - 10, ColorUtil.fade(ServersScreen.statusColor(srv), a), false);
   }

   private void renderFooter(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float a) {
      String left = "Minecraft " + SharedConstants.getCurrentVersion().name() + "  ·  Fabric  ·  " + this.modCount + " mods";
      String copyright = "Copyright Mojang AB. Do not distribute!";
      // narrow windows: shorten both sides so the links never run into the copyright
      int linksW = Fonts.width("  ·  Website  ·  Discord");
      if (this.left + 18 + Fonts.width(left) + linksW + Fonts.width(copyright) > this.width - 8) {
         copyright = "Copyright Mojang AB";
         left = "Minecraft " + SharedConstants.getCurrentVersion().name();
      }
      Fonts.draw(ctx, left, this.left + 10, this.height - 12, ColorUtil.fade(Theme.TEXT_DIM, a), false);
      int lx = this.left + 10 + Fonts.width(left);
      String[][] links = new String[][]{{"Website", "https://nightshade.vercel.app"}, {"Discord", "https://discord.gg/SWuCFbTFuK"}};

      for (String[] link : links) {
         Fonts.draw(ctx, "  ·  ", lx, this.height - 12, ColorUtil.fade(Theme.TEXT_DIM, a), false);
         lx += Fonts.width("  ·  ");
         int w = Fonts.width(link[0]);
         boolean h = this.over(mouseX, mouseY, lx - 2, this.height - 14, lx + w + 2, this.height - 2);
         float p = this.hover("link." + link[0], h);
         Fonts.draw(ctx, link[0], lx, this.height - 12, ColorUtil.fade(ColorUtil.lerp(Theme.accentLight(), -1, p), a), false);
         String url = link[1];
         this.hits.add(new NightshadeMenuScreen.Hit(lx - 2, this.height - 14, lx + w + 2, this.height - 2, () -> Blaze3D.openUri(URI.create(url))));
         lx += w;
      }

      Fonts.draw(ctx, copyright, this.width - Fonts.width(copyright) - 8, this.height - 12, ColorUtil.fade(Theme.TEXT_DIM, a), false);
   }

   private void renderStyleHint(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float a) {
      int w = Math.min(206, (this.panelX1 > 0 ? this.panelX1 - 10 : this.width - this.panelWidth() - 28) - this.left - 12);
      if (w >= 150) {
         int x1 = this.left + 12;
         int h = 66;
         int y1 = this.height - 22 - h;
         if (y1 >= this.greetingBottom + 8) {
            this.hintX1 = x1;
            this.hintY1 = y1;
            this.hintX2 = x1 + w;
            this.hintY2 = y1 + h;
            glass(ctx, x1, y1, x1 + w, y1 + h, 6, a);
            Fonts.draw(ctx, "Prefer the old menu?", x1 + 8, y1 + 7, ColorUtil.fade(-1906960, a), false);
            Fonts.draw(ctx, Fonts.trim("Switch any time: Client > Main Menu", w - 16), x1 + 8, y1 + 19, ColorUtil.fade(Theme.TEXT_DIM, a), false);
            Fonts.draw(ctx, Fonts.trim("> Menu Style.", w - 16), x1 + 8, y1 + 29, ColorUtil.fade(Theme.TEXT_DIM, a), false);
            int cx = x1 + w - 14;
            boolean ch = RenderUtil.isHovered(mouseX, mouseY, cx - 2, y1 + 4, cx + 10, y1 + 16);
            Fonts.draw(ctx, "×", cx + 1, y1 + 6, ColorUtil.fade(ch ? -1906960 : Theme.TEXT_DIM, a), false);
            this.hits.add(0, new NightshadeMenuScreen.Hit(cx - 2, y1 + 4, cx + 10, y1 + 16, this::dismissHint));
            int by = y1 + h - 22;
            int bx = x1 + 8;
            bx = this.hintButton(ctx, bx, by, "Aurora menu", mouseX, mouseY, a, () -> this.switchStyle("Aurora (1.12)"));
            bx = this.hintButton(ctx, bx, by, "Classic menu", mouseX, mouseY, a, () -> this.switchStyle("Classic (1.11)"));
            if (bx + Fonts.width("Vanilla") + 12 <= x1 + w - 8) {
               this.hintButton(ctx, bx, by, "Vanilla", mouseX, mouseY, a, this::openVanilla);
            }
         }
      }
   }

   private boolean noticeShown() {
      return this.crashReport != null
         || UpdateChecker.available() != null && !updateDismissed
         || !NightshadeClient.client().config().hasFlag("modernMenuHintDone");
   }

   private void renderNotices(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float a) {
      if (this.crashReport != null) {
         Path report = this.crashReport;
         this.renderNotice(
            ctx, mouseX, mouseY, a, "Minecraft crashed last time", "Copy a short report to share in Discord,", "or open the crash-reports folder.", () -> {
               CrashReports.dismiss(report);
               this.crashReport = null;
            }, new String[]{"Copy report", "Open folder"}, new Runnable[]{() -> {
               this.minecraft.keyboardHandler.setClipboard(CrashReports.summary(report));
               NightshadeClient.client().notifications().success("Crash report", "Copied - paste it in Discord or an issue");
            }, () -> Blaze3D.openPath(CrashReports.folderPath())}
         );
      } else {
         UpdateChecker.Update update = UpdateChecker.available();
         if (update != null && !updateDismissed) {
            boolean full = "full".equals(Edition.name());
            this.renderNotice(
               ctx,
               mouseX,
               mouseY,
               a,
               "Nightshade " + update.version() + " is out",
               "You have v" + NightshadeClient.VERSION + (full ? " (Modrinth has the NO-AUTO build)." : "."),
               com.nightshade.update.LauncherLink.present() ? "The Nightshade Launcher can install it." : "Download it from Modrinth.",
               () -> updateDismissed = true,
               com.nightshade.update.LauncherLink.present() ? new String[]{"Update and close", "Modrinth"} : new String[]{"Get update"},
               com.nightshade.update.LauncherLink.present()
                  ? new Runnable[]{() -> {
                     // the launcher swaps the jar after the game has closed, then the next start uses the new version
                     if (com.nightshade.update.LauncherLink.requestUpdate(update.version())) {
                        this.minecraft.stop();
                     }
                  }, () -> Blaze3D.openUri(URI.create(update.url()))}
                  : new Runnable[]{() -> Blaze3D.openUri(URI.create(update.url()))}
            );
         } else {
            if (!NightshadeClient.client().config().hasFlag("modernMenuHintDone")) {
               this.renderStyleHint(ctx, mouseX, mouseY, a);
            }
         }
      }
   }

   private void renderNotice(
      GuiGraphicsExtractor ctx, int mouseX, int mouseY, float a, String title, String line1, String line2, Runnable close, String[] labels, Runnable[] actions
   ) {
      int w = Math.min(214, (this.panelX1 > 0 ? this.panelX1 - 10 : this.width - this.panelWidth() - 28) - this.left - 12);
      if (w >= 150) {
         int x1 = this.left + 12;
         int h = 66;
         int y1 = this.height - 22 - h;
         if (y1 >= this.greetingBottom + 8) {
            glass(ctx, x1, y1, x1 + w, y1 + h, 6, a);
            RenderUtil.roundedRect(ctx, x1, y1 + 6, x1 + 2, y1 + h - 6, 1, ColorUtil.fade(Theme.accent(), a));
            Fonts.draw(ctx, Fonts.trim(title, w - 30), x1 + 8, y1 + 7, ColorUtil.fade(-1906960, a), false);
            Fonts.draw(ctx, Fonts.trim(line1, w - 16), x1 + 8, y1 + 19, ColorUtil.fade(Theme.TEXT_DIM, a), false);
            Fonts.draw(ctx, Fonts.trim(line2, w - 16), x1 + 8, y1 + 29, ColorUtil.fade(Theme.TEXT_DIM, a), false);
            int cx = x1 + w - 14;
            boolean ch = RenderUtil.isHovered(mouseX, mouseY, cx - 2, y1 + 4, cx + 10, y1 + 16);
            Fonts.draw(ctx, "×", cx + 1, y1 + 6, ColorUtil.fade(ch ? -1906960 : Theme.TEXT_DIM, a), false);
            this.hits.add(0, new NightshadeMenuScreen.Hit(cx - 2, y1 + 4, cx + 10, y1 + 16, close));
            int bx = x1 + 8;

            for (int i = 0; i < labels.length && bx + Fonts.width(labels[i]) + 12 <= x1 + w - 8; i++) {
               bx = this.hintButton(ctx, bx, y1 + h - 22, labels[i], mouseX, mouseY, a, actions[i]);
            }
         }
      }
   }

   public boolean crashNoticeForTest() {
      return this.crashReport != null;
   }

   private int hintButton(GuiGraphicsExtractor ctx, int x, int y, String label, int mouseX, int mouseY, float a, Runnable action) {
      int w = Fonts.width(label) + 12;
      boolean hovered = RenderUtil.isHovered(mouseX, mouseY, x, y, x + w, y + 15);
      float p = this.hover("hint." + label, hovered);
      RenderUtil.roundedRect(ctx, x, y, x + w, y + 15, 4, ColorUtil.fade(ColorUtil.lerp(16777215, ColorUtil.withAlpha(Theme.accent(), 192), p), a));
      Fonts.draw(ctx, label, x + 6, y + 4, ColorUtil.fade(-1906960, a), false);
      this.hits.add(0, new NightshadeMenuScreen.Hit(x, y, x + w, y + 15, action));
      return x + w + 4;
   }

   private void dismissHint() {
      NightshadeClient.client().config().setFlag("modernMenuHintDone");
      NightshadeClient.client().config().saveDirty();
   }

   private void switchStyle(String style) {
      this.dismissHint();
      MainMenuModule module = NightshadeClient.client().modules().get(MainMenuModule.class);
      if (module != null) {
         module.setStyle(style);
         NightshadeClient.client().config().saveDirty();
      }

      this.minecraft.gui.setScreen(MainMenuModule.createMenu());
   }

   private void openVanilla() {
      this.dismissHint();
      vanillaRequested = true;
      this.minecraft.gui.setScreen(new TitleScreen());
   }

   private void selectMode(int newMode) {
      this.mode = newMode;
      this.selectedRow = 0;
      this.lastRowIndex = -1;
   }

   private void clickRow(int index) {
      long now = System.currentTimeMillis();
      if (index == this.lastRowIndex && now - this.lastRowClick < 350L) {
         this.selectedRow = index;
         this.playSelected();
      } else {
         this.selectedRow = index;
         this.lastRowIndex = index;
         this.lastRowClick = now;
      }
   }

   private void playSelected() {
      if (this.mode == 0) {
         if (this.selectedRow < this.worlds.size()) {
            this.minecraft.createWorldOpenFlows().openWorld(this.worlds.get(this.selectedRow).getLevelId(), () -> this.minecraft.gui.setScreen(this));
         }
      } else if (this.selectedRow < this.servers.size()) {
         ServerData data = this.servers.get(this.selectedRow);
         ConnectScreen.startConnecting(this, this.minecraft, ServerAddress.parseString(data.ip), data, false, null);
      }
   }

   private void openWorlds() {
      this.minecraft.gui.setScreen(new WorldsScreen(this));
   }

   private void openServers() {
      this.minecraft.gui.setScreen(new ServersScreen(this));
   }

   private static String capitalise(String s) {
      return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
   }

   private static String ago(long time) {
      if (time <= 0L) {
         return "never";
      } else {
         long mins = Math.max(0L, (System.currentTimeMillis() - time) / 60000L);
         if (mins < 1L) {
            return "just now";
         } else if (mins < 60L) {
            return mins + "m ago";
         } else {
            long hours = mins / 60L;
            if (hours < 24L) {
               return hours + "h ago";
            } else {
               long days = hours / 24L;
               return days == 1L ? "yesterday" : days + " days ago";
            }
         }
      }
   }

   private boolean tourActive() {
      if (this.tourStep < 0 && !NightshadeClient.client().config().hasFlag("tourDone")) {
         this.tourStep = 0;
      }

      return this.tourStep >= 0 && this.tourStep < 5;
   }

   private void nextTourStep() {
      this.tourStep++;
      if (this.tourStep >= 5) {
         this.endTour();
      }
   }

   private void endTour() {
      this.tourStep = 5;
      NightshadeClient.client().config().setFlag("tourDone");
      NightshadeClient.client().config().saveDirty();
   }

   public int tourStepForTest() {
      return this.tourActive() ? this.tourStep : -1;
   }

   public void tourNextForTest() {
      this.nextTourStep();
   }

   public int[] tourNextPointForTest() {
      return this.tourNext.center();
   }

   public int[] tourSkipPointForTest() {
      return this.tourSkip.center();
   }

   private void renderTour(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
      ctx.fill(0, 0, this.width, this.height, Theme.tint(-2012937712));
      switch (this.tourStep) {
         case 1:
            RenderUtil.roundedOutline(ctx, this.panelX1 - 4, this.panelY1 - 4, this.panelX2 + 4, this.panelY2 + 4, 10, Theme.accentLight());
            break;
         case 2:
            RenderUtil.roundedOutline(ctx, this.accountX1 - 3, this.accountY1 - 3, this.accountX2 + 3, this.accountY2 + 3, 10, Theme.accentLight());
            break;
         case 3:
            RenderUtil.roundedOutline(ctx, this.modsX1 - 3, this.modsY1 - 3, this.modsX2 + 3, this.modsY2 + 3, 6, Theme.accentLight());
      }

      int cardW = Math.min(this.width - 40, 250);
      String title = Lang.t("tour.title." + this.tourStep);
      List<FormattedCharSequence> body = this.font.split(Fonts.text(Lang.t("tour.body." + this.tourStep)), cardW - 24);
      int cardH = 44 + body.size() * (Fonts.height() + 2) + 22;

      int cardX = switch (this.tourStep) {
         case 1 -> Math.max(10, this.panelX1 - cardW - 14);
         case 3 -> this.left > 0 ? this.left + 14 : (this.width - cardW) / 2;
         case 2 -> this.left > 0 ? Math.min(this.width - cardW - 10, this.accountX2 + 12) : Math.max(10, this.accountX2 - cardW);
         default -> (this.width - cardW) / 2;
      };

      int cardY = switch (this.tourStep) {
         case 1 -> Math.max(32, Math.min(this.height - cardH - 6, this.panelY1));
         case 2 -> this.left > 0 ? Math.max(32, this.accountY2 - cardH) : 36;
         case 3 -> this.left > 0 ? Math.max(32, this.modsY1) : 36;
         default -> Math.max(10, this.height / 2 - cardH / 2);
      };
      Fx.shadow(ctx, cardX, cardY + 2, cardX + cardW, cardY + cardH + 2, 8, -1610612736);
      RenderUtil.roundedRect(ctx, cardX, cardY, cardX + cardW, cardY + cardH, 8, Theme.BACKGROUND);
      RenderUtil.roundedOutline(ctx, cardX, cardY, cardX + cardW, cardY + cardH, 8, Theme.accent());
      Fonts.draw(ctx, "Tour · " + (this.tourStep + 1) + " of 5", cardX + 12, cardY + 8, Theme.TEXT_DIM, false);
      Fonts.draw(ctx, title, cardX + 12, cardY + 19, -1906960, false);
      int y = cardY + 33;

      for (FormattedCharSequence line : body) {
         ctx.text(this.font, line, cardX + 12, y, Theme.TEXT_MUTED, false);
         y += Fonts.height() + 2;
      }

      this.tourNext.label(this.tourStep == 4 ? Lang.t("tour.done") : Lang.t("tour.next"));
      this.tourSkip.label(Lang.t("tour.skip"));
      int nw = Math.max(60, this.tourNext.preferredWidth());
      this.tourNext.render(ctx, cardX + cardW - 12 - nw, cardY + cardH - 22, nw, 16, mouseX, mouseY);
      if (this.tourStep < 4) {
         int sw = Math.max(50, this.tourSkip.preferredWidth());
         this.tourSkip.render(ctx, cardX + 12, cardY + cardH - 22, sw, 16, mouseX, mouseY);
      }
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      if (this.tourActive()) {
         if (!this.tourNext.click(mouseX, mouseY, button)) {
            this.tourSkip.click(mouseX, mouseY, button);
         }

         return true;
      } else {
         if (button == 0) {
            for (NightshadeMenuScreen.Hit hit : List.copyOf(this.hits)) {
               if (RenderUtil.isHovered(mouseX, mouseY, hit.x1(), hit.y1(), hit.x2(), hit.y2())) {
                  hit.action().run();
                  return true;
               }
            }
         }

         return false;
      }
   }

   public boolean activate(String label) {
      switch (label) {
         case "Singleplayer":
            this.openWorlds();
            break;
         case "Multiplayer":
            this.openServers();
            break;
         case "Mods":
            this.minecraft.gui.setScreen(new ModManagerScreen(this));
            break;
         case "Accounts":
            this.minecraft.gui.setScreen(new AccountsScreen(this));
            break;
         case "Client Settings":
            this.minecraft.gui.setScreen(new ClickGuiScreen(this));
            break;
         case "Options":
            this.minecraft.gui.setScreen(new NightshadeOptionsScreen(this));
            break;
         case "Quit Game":
            this.minecraft.stop();
            break;
         default:
            return false;
      }

      return true;
   }

   public boolean hasContinue() {
      return this.lastPlayed != null;
   }

   private record Hit(int x1, int y1, int x2, int y2, Runnable action) {
   }

   private record Tab(String id, String label, Runnable action) {
   }
}
