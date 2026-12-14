package com.nightshade.gui.menu;

import com.mojang.realmsclient.RealmsMainScreen;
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
import com.nightshade.render.MenuBackground;
import com.nightshade.render.PixelIcons;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import com.nightshade.util.Lang;
import com.nightshade.util.LastPlayed;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerData.Type;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

public final class PreviousMenuScreen extends NsMenuScreen {
   private final List<PreviousMenuScreen.NavItem> items = new ArrayList<>();
   private final List<PreviousMenuScreen.Hit> hits = new ArrayList<>();
   private final Animation accountHover = new Animation(16.0F, 0.0F);
   private final Animation continueHover = new Animation(16.0F, 0.0F);
   private final Animation quitHover = new Animation(16.0F, 0.0F);
   private final Animation vanillaHover = new Animation(16.0F, 0.0F);
   private final int modCount;
   private long openedAt = System.nanoTime();
   private int accountX1;
   private int accountY1;
   private int accountX2;
   private int accountY2;
   private int areaX1;
   private int areaY1;
   private int areaX2;
   private int areaY2;
   private int modsX1;
   private int modsY1;
   private int modsX2;
   private int modsY2;
   private LastPlayed.Entry lastPlayed;
   private static final String TOUR_FLAG = "tourDone";
   private static final int TOUR_STEPS = 5;
   private int tourStep = -1;
   private final NsButton tourNext = new NsButton("", NsButton.Style.PRIMARY, this::nextTourStep);
   private final NsButton tourSkip = new NsButton("", NsButton.Style.GHOST, this::endTour);

   public PreviousMenuScreen() {
      super(Component.literal("Nightshade Client"));
      this.modCount = (int)FabricLoader.getInstance().getAllMods().stream().filter(m -> m.getContainingMod().isEmpty()).count();
   }

   private AccountManager accounts() {
      return NightshadeClient.client().accounts();
   }

   protected void init() {
      this.items.clear();
      this.add("Singleplayer", PixelIcons.MENU_SINGLEPLAYER, () -> this.minecraft.gui.setScreen(new WorldsScreen(this)));
      this.add("Multiplayer", PixelIcons.MENU_MULTIPLAYER, () -> this.minecraft.gui.setScreen(new ServersScreen(this)));
      MainMenuModule module = NightshadeClient.client().modules().get(MainMenuModule.class);
      if (module == null || module.showRealms()) {
         this.items
            .add(
               new PreviousMenuScreen.NavItem(
                  "Realms",
                  () -> this.minecraft.gui.setScreen(new RealmsMainScreen(this)),
                  () -> this.accounts().isPremium(),
                  Lang.t("menu.realms_needs_ms"),
                  new Animation(16.0F, 0.0F),
                  PixelIcons.MENU_REALMS
               )
            );
      }

      this.add("Mods", PixelIcons.MENU_MODS, () -> this.minecraft.gui.setScreen(new ModManagerScreen(this)));
      this.add("Accounts", PixelIcons.MENU_ACCOUNTS, () -> this.minecraft.gui.setScreen(new AccountsScreen(this)));
      this.add("Client Settings", PixelIcons.MENU_SETTINGS, () -> this.minecraft.gui.setScreen(new ClickGuiScreen(this)));
      this.add("Options", PixelIcons.MENU_OPTIONS, () -> this.minecraft.gui.setScreen(new NightshadeOptionsScreen(this)));
      this.add("Quit Game", PixelIcons.MENU_QUIT, () -> this.minecraft.stop());
      this.lastPlayed = LastPlayed.get();
   }

   @Override
   public void added() {
      super.added();
      this.openedAt = System.nanoTime();
   }

   private void add(String label, String[] icon, Runnable action) {
      this.items.add(new PreviousMenuScreen.NavItem(label, action, () -> true, null, new Animation(16.0F, 0.0F), icon));
   }

   private PreviousMenuScreen.NavItem item(String label) {
      for (PreviousMenuScreen.NavItem item : this.items) {
         if (item.label().equals(label)) {
            return item;
         }
      }

      return null;
   }

   private static String display(String id) {
      return Lang.t("menu." + id.toLowerCase(Locale.ROOT).replace(' ', '_'));
   }

   public boolean shouldCloseOnEsc() {
      return false;
   }

   private float elapsed() {
      return (float)(System.nanoTime() - this.openedAt) / 1.0E9F;
   }

   private float appear(int i) {
      return Fx.easeOutCubic((this.elapsed() - 0.06F * i) / 0.5F);
   }

   private boolean compact() {
      return this.height < 290 || this.width < 380;
   }

   private int contentWidth() {
      return this.compact() ? Math.min(300, this.width - 20) : Math.min(316, this.width - 28);
   }

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      this.hits.clear();
      boolean compact = this.compact();
      float t = Fx.time();
      int cw = this.contentWidth();
      int cx1 = (this.width - cw) / 2;
      int logo = compact ? 26 : 36;
      float titleScale = compact ? 1.9F : 2.6F;
      int titleH = Math.round(Fonts.height() * titleScale);
      int heroH = Math.max(logo, titleH) + 14;
      int primaryH = compact ? 36 : 46;
      int secondaryH = compact ? 30 : 42;
      int gap = compact ? 6 : 8;
      boolean showContinue = this.lastPlayed != null;
      int continueH = 20;
      int total = heroH + (compact ? 12 : 22) + primaryH + gap + secondaryH + (showContinue ? gap + 4 + continueH : 0);
      int top = Math.max(compact ? 10 : 18, (this.height - total) / 2 - (compact ? 0 : 10));
      if (this.width < cw + 344) {
         top = Math.max(top, 52);
      }

      top = Math.min(top, Math.max(4, this.height - 26 - total));
      this.renderHero(ctx, t, top, logo, titleScale, titleH, this.appear(0));
      int py = top + heroH + (compact ? 12 : 22);
      int pw = (cw - gap) / 2;
      String tooltip = null;
      PreviousMenuScreen.NavItem sp = this.item("Singleplayer");
      PreviousMenuScreen.NavItem mp = this.item("Multiplayer");
      tooltip = this.primaryTile(ctx, sp, cx1, py, pw, primaryH, Lang.t("menu.sub.singleplayer"), mouseX, mouseY, this.appear(2), tooltip);
      tooltip = this.primaryTile(ctx, mp, cx1 + cw - pw, py, pw, primaryH, Lang.t("menu.sub.multiplayer"), mouseX, mouseY, this.appear(3), tooltip);
      List<PreviousMenuScreen.NavItem> row = new ArrayList<>();

      for (String id : new String[]{"Realms", "Mods", "Accounts", "Client Settings", "Options"}) {
         PreviousMenuScreen.NavItem item = this.item(id);
         if (item != null) {
            row.add(item);
         }
      }

      int sy = py + primaryH + gap;
      int n = row.size();
      int sw = (cw - gap * (n - 1)) / n;

      for (int i = 0; i < n; i++) {
         PreviousMenuScreen.NavItem item = row.get(i);
         int sx = cx1 + i * (sw + gap);
         int w = i == n - 1 ? cx1 + cw - sx : sw;
         tooltip = this.secondaryTile(ctx, item, sx, sy, w, secondaryH, mouseX, mouseY, this.appear(4 + i), tooltip);
         if (item.label().equals("Mods")) {
            this.modsX1 = sx;
            this.modsY1 = sy;
            this.modsX2 = sx + w;
            this.modsY2 = sy + secondaryH;
         }
      }

      this.areaX1 = cx1;
      this.areaY1 = py;
      this.areaX2 = cx1 + cw;
      this.areaY2 = sy + secondaryH;
      if (showContinue) {
         this.renderContinue(ctx, cx1, sy + secondaryH + gap + 4, cw, continueH, mouseX, mouseY, this.appear(4 + n));
      }

      this.renderAccountCard(ctx, mouseX, mouseY, this.appear(1));
      this.renderGreeting(ctx, this.appear(1));
      this.renderFooter(ctx, mouseX, mouseY, this.appear(5 + n));
      if (this.tourActive()) {
         this.renderTour(ctx, mouseX, mouseY);
      }

      Notifications.renderIfEnabled(ctx);
      if (tooltip != null && !this.tourActive()) {
         GuiDraw.tooltip(ctx, tooltip, mouseX, mouseY, this.width, this.height);
      }
   }

   private void renderHero(GuiGraphicsExtractor ctx, float t, int top, int logo, float titleScale, int titleH, float a) {
      String title = "Nightshade";
      int titleW = Math.round(Fonts.width(title) * titleScale);
      int groupW = logo + 10 + titleW;
      int gx = (this.width - groupW) / 2;
      int lift = Math.round((1.0F - a) * 10.0F);
      int rowH = Math.max(logo, titleH);
      int ly = top + (rowH - logo) / 2 + lift;
      float pulse = 0.5F + 0.5F * (float)Math.sin(t * 1.3F);
      Fx.glowRect(
         ctx,
         gx - 40,
         top - 26 + lift,
         gx + groupW + 40,
         top + rowH + 30 + lift,
         ColorUtil.fade(ColorUtil.withAlpha(MenuBackground.accent(), 48 + Math.round(20.0F * pulse)), a)
      );
      Fx.glow(
         ctx, gx + logo / 2.0F, ly + logo / 2.0F, logo * (1.25F + 0.12F * pulse), ColorUtil.fade(ColorUtil.withAlpha(MenuBackground.accentLight(), 112), a)
      );
      BrandLogo.draw(ctx, gx, ly, logo, ColorUtil.fade(-1, a));
      int tx = gx + logo + 10;
      int ty = top + (rowH - titleH) / 2 + lift + 1;
      ctx.pose().pushMatrix();
      ctx.pose().translate(tx, ty);
      ctx.pose().scale(titleScale, titleScale);
      float sweep = t * 0.45F % 1.6F * (title.length() + 6) - 3.0F;
      int x = 0;

      for (int i = 0; i < title.length(); i++) {
         String ch = String.valueOf(title.charAt(i));
         float s = Math.max(0.0F, 1.0F - Math.abs(i - sweep) / 2.5F);
         int color = ColorUtil.lerp(MenuBackground.accentLight(), -1, s * 0.85F);
         Fonts.draw(ctx, ch, x, 0, ColorUtil.fade(color, a), true);
         x += Fonts.width(ch);
      }

      ctx.pose().popMatrix();
      String sub = "C L I E N T   ·   v" + NightshadeClient.VERSION;
      int subY = top + rowH + 5 + lift;
      Fonts.drawCentered(ctx, sub, this.width / 2, subY, ColorUtil.fade(Theme.TEXT_MUTED, a * 0.9F), false);
   }

   private float card(GuiGraphicsExtractor ctx, int x1, int y1, int x2, int y2, float h, float a, boolean danger) {
      int accent = danger ? -38008 : MenuBackground.accent();
      Fx.shadow(ctx, x1, y1 + 2, x2, y2 + 2, 7, ColorUtil.fade(-1711276032, a));
      if (h > 0.01F) {
         Fx.glowRect(ctx, x1 - 26, y1 - 18, x2 + 26, y2 + 18, ColorUtil.fade(ColorUtil.withAlpha(accent, Math.round(70.0F * h)), a));
      }

      RenderUtil.roundedRect(ctx, x1, y1, x2, y2, 6, ColorUtil.fade(ColorUtil.lerp(-1340995038, Theme.tint(-601614529), h), a));
      ctx.fill(x1 + 6, y1 + 1, x2 - 6, y1 + 2, ColorUtil.fade(ColorUtil.withAlpha(16777215, 22 + Math.round(34.0F * h)), a));
      RenderUtil.roundedOutline(ctx, x1, y1, x2, y2, 6, ColorUtil.fade(ColorUtil.lerp(788529151, ColorUtil.withAlpha(accent, 208), h), a));
      if (h > 0.05F) {
         float t = Fx.time() * 0.55F % 1.0F;
         int w = x2 - x1 - 12;
         int seg = Math.max(18, w / 4);
         int sx = x1 + 6 + Math.round(t * (w + seg)) - seg;
         int light = ColorUtil.fade(ColorUtil.withAlpha(MenuBackground.accentLight(), Math.round(224.0F * h)), a);
         int c1 = Math.max(x1 + 6, sx);
         int c2 = Math.min(x2 - 6, sx + seg);
         if (c2 > c1) {
            RenderUtil.horizontalGradient(ctx, c1, y1, (c1 + c2) / 2, y1 + 1, light & 16777215, light);
            RenderUtil.horizontalGradient(ctx, (c1 + c2) / 2, y1, c2, y1 + 1, light, light & 16777215);
         }

         int bx = x2 - 6 - (sx - x1 - 6) - seg;
         int d1 = Math.max(x1 + 6, bx);
         int d2 = Math.min(x2 - 6, bx + seg);
         if (d2 > d1) {
            RenderUtil.horizontalGradient(ctx, d1, y2 - 1, (d1 + d2) / 2, y2, light & 16777215, light);
            RenderUtil.horizontalGradient(ctx, (d1 + d2) / 2, y2 - 1, d2, y2, light, light & 16777215);
         }
      }

      return h;
   }

   private String primaryTile(
      GuiGraphicsExtractor ctx, PreviousMenuScreen.NavItem item, int x, int y, int w, int h, String subtitle, int mouseX, int mouseY, float a, String tooltip
   ) {
      boolean hovered = !this.tourActive() && RenderUtil.isHovered(mouseX, mouseY, x, y, x + w, y + h);
      float p = item.hover().setTarget(hovered ? 1.0F : 0.0F).update();
      int lift = Math.round((1.0F - a) * 14.0F) - Math.round(p * 2.0F);
      int y1 = y + lift;
      this.card(ctx, x, y1, x + w, y1 + h, p, a, false);
      int chip = h >= 40 ? 26 : 20;
      int chipX = x + 10;
      int chipY = y1 + (h - chip) / 2;
      RenderUtil.roundedRect(
         ctx, chipX, chipY, chipX + chip, chipY + chip, 5, ColorUtil.fade(ColorUtil.withAlpha(MenuBackground.accent(), 72 + Math.round(64.0F * p)), a)
      );
      int scale = chip >= 26 ? 2 : 2;
      int iconSize = 9 * scale;
      PixelIcons.menu(
         ctx,
         item.icon(),
         chipX + (chip - iconSize) / 2,
         chipY + (chip - iconSize) / 2,
         scale,
         ColorUtil.fade(-1448705, a),
         ColorUtil.fade(ColorUtil.lerp(MenuBackground.accentLight(), -1, p * 0.6F), a)
      );
      int textX = chipX + chip + 10 + Math.round(p * 2.0F);
      int textY = h >= 40 ? y1 + h / 2 - Fonts.height() : y1 + (h - Fonts.height()) / 2 + 1;
      Fonts.draw(ctx, display(item.label()), textX, textY, ColorUtil.fade(ColorUtil.lerp(-1514250, -1, p), a), false);
      if (h >= 40) {
         Fonts.draw(
            ctx,
            Fonts.trim(subtitle, x + w - textX - 18),
            textX,
            textY + Fonts.height() + 3,
            ColorUtil.fade(ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT_MUTED, p), a),
            false
         );
      }

      if (p > 0.02F) {
         PixelIcons.menu(
            ctx,
            PixelIcons.MENU_PLAY,
            x + w - 16 + Math.round((1.0F - p) * -6.0F),
            y1 + (h - 9) / 2,
            1,
            ColorUtil.fade(ColorUtil.withAlpha(MenuBackground.accentLight(), Math.round(255.0F * p)), a),
            0
         );
      }

      this.hits.add(new PreviousMenuScreen.Hit(x, y, x + w, y + h, item.action()));
      return tooltip;
   }

   private String secondaryTile(
      GuiGraphicsExtractor ctx, PreviousMenuScreen.NavItem item, int x, int y, int w, int h, int mouseX, int mouseY, float a, String tooltip
   ) {
      boolean enabled = item.enabled().getAsBoolean();
      boolean hovered = !this.tourActive() && RenderUtil.isHovered(mouseX, mouseY, x, y, x + w, y + h);
      float p = item.hover().setTarget(hovered && enabled ? 1.0F : 0.0F).update();
      if (hovered && !enabled) {
         tooltip = item.disabledReason();
      }

      float alpha = enabled ? a : a * 0.55F;
      int lift = Math.round((1.0F - a) * 14.0F) - Math.round(p * 2.0F);
      int y1 = y + lift;
      this.card(ctx, x, y1, x + w, y1 + h, p, alpha, false);
      String label = item.label().equals("Client Settings") ? Lang.t("menu.settings") : display(item.label());
      label = Fonts.trim(label, w - 6);
      boolean tall = h >= 28;
      int scale = h >= 38 ? 2 : 1;
      int iconSize = 9 * scale;
      int iconGap = scale == 2 ? 4 : 3;
      int contentH = iconSize + iconGap + Fonts.height();
      if (tall) {
         int iy = y1 + (h - contentH) / 2 + 1;
         PixelIcons.menu(
            ctx,
            item.icon(),
            x + (w - iconSize) / 2,
            iy,
            scale,
            ColorUtil.fade(ColorUtil.lerp(-4608293, -1, p), alpha),
            ColorUtil.fade(MenuBackground.accentLight(), alpha)
         );
         Fonts.drawCentered(ctx, label, x + w / 2, iy + iconSize + iconGap, ColorUtil.fade(ColorUtil.lerp(Theme.TEXT_MUTED, -1906960, p), alpha), false);
      } else {
         int rowW = iconSize + 5 + Fonts.width(label);
         int ix = x + (w - rowW) / 2;
         if (rowW > w - 6) {
            Fonts.drawCentered(
               ctx, label, x + w / 2, y1 + (h - Fonts.height()) / 2 + 1, ColorUtil.fade(ColorUtil.lerp(Theme.TEXT_MUTED, -1906960, p), alpha), false
            );
         } else {
            PixelIcons.menu(
               ctx,
               item.icon(),
               ix,
               y1 + (h - iconSize) / 2,
               scale,
               ColorUtil.fade(ColorUtil.lerp(-4608293, -1, p), alpha),
               ColorUtil.fade(MenuBackground.accentLight(), alpha)
            );
            Fonts.draw(
               ctx, label, ix + iconSize + 5, y1 + (h - Fonts.height()) / 2 + 1, ColorUtil.fade(ColorUtil.lerp(Theme.TEXT_MUTED, -1906960, p), alpha), false
            );
         }
      }

      if (item.label().equals("Mods")) {
         String count = Integer.toString(this.modCount);
         int bw = Fonts.width(count) + 6;
         int bx = x + w - bw + 3;
         int by = y1 - 4;
         RenderUtil.roundedRect(ctx, bx, by, bx + bw, by + 11, 5, ColorUtil.fade(MenuBackground.accent(), alpha));
         RenderUtil.roundedOutline(ctx, bx, by, bx + bw, by + 11, 5, ColorUtil.fade(1090519039, alpha));
         Fonts.draw(ctx, count, bx + 3, by + 2, ColorUtil.fade(-1, alpha), false);
      }

      if (enabled) {
         this.hits.add(new PreviousMenuScreen.Hit(x, y, x + w, y + h, item.action()));
      }

      return tooltip;
   }

   private void renderContinue(GuiGraphicsExtractor ctx, int x, int y, int w, int h, int mouseX, int mouseY, float a) {
      LastPlayed.Entry entry = this.lastPlayed;
      String kind = Lang.t(entry.kind() == LastPlayed.Kind.WORLD ? "menu.continue.world" : "menu.continue.server");
      String head = Lang.t("menu.continue");
      int maxName = w - Fonts.width(head) - Fonts.width(kind) - 52;
      String name = Fonts.trim(entry.name(), Math.max(30, maxName));
      int rowW = 15 + Fonts.width(head) + 8 + Fonts.width(name) + 10 + Fonts.width(kind) + 8;
      int pw = Math.min(w, rowW + 20);
      int px = x + (w - pw) / 2;
      boolean hovered = !this.tourActive() && RenderUtil.isHovered(mouseX, mouseY, px, y, px + pw, y + h);
      float p = this.continueHover.setTarget(hovered ? 1.0F : 0.0F).update();
      int lift = Math.round((1.0F - a) * 10.0F);
      int y1 = y + lift;
      Fx.shadow(ctx, px, y1 + 1, px + pw, y1 + h + 1, 5, ColorUtil.fade(Integer.MIN_VALUE, a));
      if (p > 0.01F) {
         Fx.glowRect(ctx, px - 20, y1 - 12, px + pw + 20, y1 + h + 12, ColorUtil.fade(ColorUtil.withAlpha(MenuBackground.accent(), Math.round(64.0F * p)), a));
      }

      RenderUtil.roundedRect(ctx, px, y1, px + pw, y1 + h, h / 2, ColorUtil.fade(ColorUtil.lerp(-1609430494, Theme.tint(-668329396), p), a));
      RenderUtil.roundedOutline(
         ctx, px, y1, px + pw, y1 + h, h / 2, ColorUtil.fade(ColorUtil.lerp(721420287, ColorUtil.withAlpha(MenuBackground.accent(), 192), p), a)
      );
      int cx = px + 10;
      int ty = y1 + (h - Fonts.height()) / 2 + 1;
      PixelIcons.menu(ctx, PixelIcons.MENU_PLAY, cx + Math.round(p * 2.0F), y1 + (h - 9) / 2, 1, ColorUtil.fade(MenuBackground.accentLight(), a), 0);
      cx += 15;
      Fonts.draw(ctx, head, cx, ty, ColorUtil.fade(-1906960, a), false);
      cx += Fonts.width(head) + 8;
      Fonts.draw(ctx, name, cx, ty, ColorUtil.fade(ColorUtil.lerp(Theme.TEXT_MUTED, -1906960, p), a), false);
      cx += Fonts.width(name) + 10;
      int bw = Fonts.width(kind) + 8;
      RenderUtil.roundedRect(ctx, cx, y1 + 4, cx + bw, y1 + h - 4, 3, ColorUtil.fade(ColorUtil.withAlpha(MenuBackground.accent(), 80), a));
      Fonts.draw(ctx, kind, cx + 4, ty, ColorUtil.fade(-1906960, a), false);
      this.hits.add(new PreviousMenuScreen.Hit(px, y, px + pw, y + h, this::continueLast));
   }

   private void continueLast() {
      LastPlayed.Entry entry = this.lastPlayed;
      if (entry != null) {
         if (entry.kind() == LastPlayed.Kind.WORLD) {
            this.minecraft.createWorldOpenFlows().openWorld(entry.id(), () -> this.minecraft.gui.setScreen(this));
         } else {
            ServerData data = new ServerData(entry.name(), entry.id(), Type.OTHER);
            ConnectScreen.startConnecting(this, this.minecraft, ServerAddress.parseString(entry.id()), data, false, null);
         }
      }
   }

   private void renderGreeting(GuiGraphicsExtractor ctx, float a) {
      LocalTime now = LocalTime.now();
      int hour = now.getHour();
      String key = hour < 5 ? "night" : (hour < 12 ? "morning" : (hour < 18 ? "afternoon" : (hour < 22 ? "evening" : "night")));
      String greeting = Lang.t("menu.greeting." + key);
      String time = String.format("%02d:%02d", hour, now.getMinute());
      int x = 12 - Math.round((1.0F - a) * 10.0F);
      Fonts.draw(ctx, time, x, 10, ColorUtil.fade(-1906960, a), true);
      Fonts.draw(ctx, greeting, x, 22, ColorUtil.fade(Theme.TEXT_MUTED, a), true);
   }

   private void renderAccountCard(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float a) {
      Account account = this.accounts().active();
      this.accountX2 = this.width - 10 + Math.round((1.0F - a) * 12.0F);
      this.accountX1 = this.accountX2 - Math.min(156, Math.max(120, this.width / 3));
      this.accountY1 = 10;
      this.accountY2 = this.accountY1 + 36;
      boolean hovered = !this.tourActive() && RenderUtil.isHovered(mouseX, mouseY, this.accountX1, this.accountY1, this.accountX2, this.accountY2);
      float h = this.accountHover.setTarget(hovered ? 1.0F : 0.0F).update();
      this.card(ctx, this.accountX1, this.accountY1, this.accountX2, this.accountY2, h, a, false);
      int face = 22;
      int fx = this.accountX1 + 7;
      int fy = this.accountY1 + 7;
      RenderUtil.roundedRect(ctx, fx - 1, fy - 1, fx + face + 1, fy + face + 1, 3, ColorUtil.fade(ColorUtil.withAlpha(MenuBackground.accent(), 144), a));
      PlayerFaceExtractor.extractRenderState(ctx, this.accounts().skin(account), fx, fy, face);
      int textX = fx + face + 8;
      Fonts.draw(ctx, Fonts.trim(account.name(), this.accountX2 - textX - 8), textX, this.accountY1 + 7, ColorUtil.fade(-1906960, a), false);
      String badge = account.type().label();
      int bw = Fonts.width(badge) + 8;
      RenderUtil.roundedRect(
         ctx, textX, this.accountY1 + 19, textX + bw, this.accountY1 + 30, 3, ColorUtil.fade(ColorUtil.withAlpha(account.type().color(), 96), a)
      );
      Fonts.draw(ctx, badge, textX + 4, this.accountY1 + 21, ColorUtil.fade(-1906960, a), false);
      String hint = this.accounts().isSwitching() ? Lang.t("menu.switching") : Lang.t("menu.switch");
      int hx = this.accountX2 - Fonts.width(hint) - 8;
      if (hx > textX + bw + 6) {
         Fonts.draw(ctx, hint, hx, this.accountY1 + 21, ColorUtil.fade(ColorUtil.lerp(Theme.TEXT_DIM, MenuBackground.accentLight(), h), a), false);
      }

      this.hits
         .add(
            new PreviousMenuScreen.Hit(
               this.accountX1, this.accountY1, this.accountX2, this.accountY2, () -> this.minecraft.gui.setScreen(new AccountsScreen(this))
            )
         );
   }

   private void renderFooter(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float a) {
      String version = "Minecraft " + SharedConstants.getCurrentVersion().name() + "  ·  Fabric  ·  " + this.modCount + " mods";
      Fonts.draw(ctx, version, this.width - Fonts.width(version) - 10, this.height - 22, ColorUtil.fade(Theme.TEXT_MUTED, a), true);
      String copyright = "Copyright Mojang AB. Do not distribute!";
      Fonts.draw(ctx, copyright, this.width - Fonts.width(copyright) - 10, this.height - 11, ColorUtil.fade(Theme.TEXT_DIM, a), true);
      int y = this.height - 24;
      int x = 10;
      PreviousMenuScreen.NavItem quit = this.item("Quit Game");
      String quitLabel = Lang.t("menu.quit");
      int qw = 14 + Fonts.width(quitLabel) + 14;
      boolean qh = !this.tourActive() && RenderUtil.isHovered(mouseX, mouseY, x, y, x + qw, y + 16);
      float qp = this.quitHover.setTarget(qh ? 1.0F : 0.0F).update();
      this.pill(ctx, x, y, qw, 16, qp, a, true);
      PixelIcons.menu(ctx, PixelIcons.MENU_QUIT, x + 6, y + 4, 1, ColorUtil.fade(ColorUtil.lerp(-2529666, -25168, qp), a), 0);
      Fonts.draw(ctx, quitLabel, x + 20, y + 4, ColorUtil.fade(ColorUtil.lerp(-1597008, -1, qp), a), false);
      this.hits.add(new PreviousMenuScreen.Hit(x, y, x + qw, y + 16, quit.action()));
      String vanilla = Lang.t("menu.vanilla");
      int vx = x + qw + 6;
      int vw = Fonts.width(vanilla) + 14;
      boolean vh = !this.tourActive() && RenderUtil.isHovered(mouseX, mouseY, vx, y, vx + vw, y + 16);
      float vp = this.vanillaHover.setTarget(vh ? 1.0F : 0.0F).update();
      this.pill(ctx, vx, y, vw, 16, vp, a, false);
      Fonts.draw(ctx, vanilla, vx + 7, y + 4, ColorUtil.fade(ColorUtil.lerp(Theme.TEXT_MUTED, -1906960, vp), a), false);
      this.hits.add(new PreviousMenuScreen.Hit(vx, y, vx + vw, y + 16, () -> {
         NightshadeMenuScreen.vanillaRequested = true;
         this.minecraft.gui.setScreen(new TitleScreen());
      }));
   }

   private void pill(GuiGraphicsExtractor ctx, int x, int y, int w, int h, float p, float a, boolean danger) {
      int accent = danger ? -38008 : MenuBackground.accent();
      RenderUtil.roundedRect(ctx, x, y, x + w, y + h, h / 2, ColorUtil.fade(ColorUtil.lerp(-1878128614, danger ? -801500122 : Theme.tint(-803006656), p), a));
      RenderUtil.roundedOutline(ctx, x, y, x + w, y + h, h / 2, ColorUtil.fade(ColorUtil.lerp(654311423, ColorUtil.withAlpha(accent, 176), p), a));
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

   private void renderTour(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
      ctx.fill(0, 0, this.width, this.height, Theme.tint(-2012937712));
      switch (this.tourStep) {
         case 1:
            RenderUtil.roundedOutline(ctx, this.areaX1 - 4, this.areaY1 - 4, this.areaX2 + 4, this.areaY2 + 4, 8, MenuBackground.accentLight());
            break;
         case 2:
            RenderUtil.roundedOutline(ctx, this.accountX1 - 3, this.accountY1 - 3, this.accountX2 + 3, this.accountY2 + 3, 8, MenuBackground.accentLight());
            break;
         case 3:
            RenderUtil.roundedOutline(ctx, this.modsX1 - 3, this.modsY1 - 3, this.modsX2 + 3, this.modsY2 + 3, 8, MenuBackground.accentLight());
      }

      int cardW = Math.min(this.width - 40, 260);
      int cardX = (this.width - cardW) / 2;
      String title = Lang.t("tour.title." + this.tourStep);
      List<FormattedCharSequence> body = this.font.split(Fonts.text(Lang.t("tour.body." + this.tourStep)), cardW - 24);
      int cardH = 44 + body.size() * (Fonts.height() + 2) + 22;

      int cardY = switch (this.tourStep) {
         case 1, 3 -> this.areaY1 - cardH - 10 >= 4 ? this.areaY1 - cardH - 10 : Math.min(this.height - cardH - 4, this.areaY2 + 10);
         case 2 -> Math.min(this.height - cardH - 4, this.accountY2 + 12);
         default -> Math.max(10, this.height / 2 - cardH / 2);
      };
      Fx.shadow(ctx, cardX, cardY + 2, cardX + cardW, cardY + cardH + 2, 8, -1610612736);
      RenderUtil.roundedRect(ctx, cardX, cardY, cardX + cardW, cardY + cardH, 8, Theme.BACKGROUND);
      RenderUtil.roundedOutline(ctx, cardX, cardY, cardX + cardW, cardY + cardH, 8, MenuBackground.accent());
      Fonts.draw(ctx, title, cardX + 12, cardY + 12, -1906960, false);
      int y = cardY + 28;

      for (FormattedCharSequence line : body) {
         ctx.text(this.font, line, cardX + 12, y, Theme.TEXT_MUTED, false);
         y += Fonts.height() + 2;
      }

      for (int i = 0; i < 5; i++) {
         int dx = cardX + 12 + i * 9;
         RenderUtil.roundedRect(ctx, dx, cardY + cardH - 16, dx + 6, cardY + cardH - 10, 2, i == this.tourStep ? MenuBackground.accent() : Theme.SWITCH_OFF);
      }

      this.tourNext.label(this.tourStep == 4 ? Lang.t("tour.done") : Lang.t("tour.next"));
      this.tourSkip.label(Lang.t("tour.skip"));
      int nw = Math.max(60, this.tourNext.preferredWidth());
      this.tourNext.render(ctx, cardX + cardW - 12 - nw, cardY + cardH - 22, nw, 16, mouseX, mouseY);
      if (this.tourStep < 4) {
         int sw = Math.max(50, this.tourSkip.preferredWidth());
         this.tourSkip.render(ctx, cardX + cardW - 18 - nw - sw, cardY + cardH - 22, sw, 16, mouseX, mouseY);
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
            for (PreviousMenuScreen.Hit hit : List.copyOf(this.hits)) {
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
      for (PreviousMenuScreen.NavItem item : this.items) {
         if (item.label().equals(label) && item.enabled().getAsBoolean()) {
            item.action().run();
            return true;
         }
      }

      return false;
   }

   public boolean hasContinue() {
      return this.lastPlayed != null;
   }

   private record Hit(int x1, int y1, int x2, int y2, Runnable action) {
   }

   private record NavItem(String label, Runnable action, BooleanSupplier enabled, String disabledReason, Animation hover, String[] icon) {
   }
}
