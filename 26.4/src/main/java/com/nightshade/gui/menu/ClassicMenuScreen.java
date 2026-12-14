package com.nightshade.gui.menu;

import com.mojang.realmsclient.RealmsMainScreen;
import com.nightshade.NightshadeClient;
import com.nightshade.account.Account;
import com.nightshade.account.AccountManager;
import com.nightshade.gui.ClickGuiScreen;
import com.nightshade.gui.GuiDraw;
import com.nightshade.gui.NsScreen;
import com.nightshade.gui.mods.ModManagerScreen;
import com.nightshade.gui.widget.NsButton;
import com.nightshade.module.interfaces.MainMenuModule;
import com.nightshade.module.interfaces.Notifications;
import com.nightshade.render.Animation;
import com.nightshade.render.BrandLogo;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import com.nightshade.util.Lang;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

public final class ClassicMenuScreen extends NsScreen {
   private static final int RAIL_W = 168;
   private static final int MAX_ITEM_H = 24;
   private static final int MIN_ITEM_H = 17;
   private final List<ClassicMenuScreen.NavItem> items = new ArrayList<>();
   private final Animation fade = new Animation(6.0F, 0.0F);
   private final Animation accountHover = new Animation(16.0F, 0.0F);
   private final Animation vanillaHover = new Animation(16.0F, 0.0F);
   private final int modCount;
   private int accountX1;
   private int accountY1;
   private int accountX2;
   private int accountY2;
   private int vanillaX;
   private int vanillaY;
   private int vanillaW;
   private static final String TOUR_FLAG = "tourDone";
   private static final int TOUR_STEPS = 5;
   private int tourStep = -1;
   private final NsButton tourNext = new NsButton("", NsButton.Style.PRIMARY, this::nextTourStep);
   private final NsButton tourSkip = new NsButton("", NsButton.Style.GHOST, this::endTour);

   public ClassicMenuScreen() {
      super(Component.literal("Nightshade Client"));
      this.modCount = (int)FabricLoader.getInstance().getAllMods().stream().filter(m -> m.getContainingMod().isEmpty()).count();
      this.fade.setTarget(1.0F);
   }

   private AccountManager accounts() {
      return NightshadeClient.client().accounts();
   }

   protected void init() {
      this.items.clear();
      this.add("Singleplayer", () -> this.minecraft.gui.setScreen(new SelectWorldScreen(this)));
      this.add("Multiplayer", () -> this.minecraft.gui.setScreen(new JoinMultiplayerScreen(this)));
      MainMenuModule module = NightshadeClient.client().modules().get(MainMenuModule.class);
      if (module == null || module.showRealms()) {
         this.items
            .add(
               new ClassicMenuScreen.NavItem(
                  "Realms",
                  () -> this.minecraft.gui.setScreen(new RealmsMainScreen(this)),
                  () -> this.accounts().isPremium(),
                  Lang.t("menu.realms_needs_ms"),
                  new Animation(18.0F, 0.0F)
               )
            );
      }

      this.add("Mods", () -> this.minecraft.gui.setScreen(new ModManagerScreen(this)));
      this.add("Accounts", () -> this.minecraft.gui.setScreen(new AccountsScreen(this)));
      this.add("Client Settings", () -> this.minecraft.gui.setScreen(new ClickGuiScreen(this)));
      this.add("Options", () -> this.minecraft.gui.setScreen(new OptionsScreen(this, this.minecraft.options)));
      this.add("Quit Game", () -> this.minecraft.stop());
   }

   private static String display(String id) {
      return Lang.t("menu." + id.toLowerCase(Locale.ROOT).replace(' ', '_'));
   }

   private void add(String label, Runnable action) {
      this.items.add(new ClassicMenuScreen.NavItem(label, action, () -> true, null, new Animation(18.0F, 0.0F)));
   }

   private int brandScaleTop() {
      return this.height < 300 ? 14 : 26;
   }

   private int navTop() {
      int brandBottom = this.brandScaleTop() + 34;
      int itemH = this.itemHeight();
      int total = this.items.size() * itemH;
      int bottomLimit = this.height - 30;
      return Math.max(brandBottom + 8, Math.min(this.height / 2 - total / 2 + 10, bottomLimit - total));
   }

   private int itemHeight() {
      int available = this.height - 30 - (this.brandScaleTop() + 42);
      return Math.max(17, Math.min(24, available / Math.max(1, this.items.size())));
   }

   public boolean shouldCloseOnEsc() {
      return false;
   }

   public void extractBackground(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      this.extractPanorama(ctx);
      int split = Math.min(this.width, 328);

      for (int x = 0; x < split; x += 2) {
         float t = (float)x / split;
         int alpha = (int)(232.0F - t * 192.0F);
         ctx.fill(x, 0, Math.min(x + 2, split), this.height, ColorUtil.withAlpha(919578, Math.max(40, alpha)));
      }

      ctx.fill(split, 0, this.width, this.height, 672008218);
      ctx.fillGradient(0, this.height - 70, this.width, this.height, 0, -1710356454);
   }

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      this.extractBackground(ctx);
      float f = this.fade.update();
      int offset = Math.round((1.0F - f) * 12.0F);
      int brandX = 22 - offset;
      int brandY = this.brandScaleTop();
      BrandLogo.draw(ctx, brandX - 3, brandY - 4, 24, ColorUtil.fade(-1, f));
      ctx.pose().pushMatrix();
      ctx.pose().translate(brandX + 26, brandY - 1);
      ctx.pose().scale(1.6F, 1.6F);
      Fonts.draw(ctx, "Nightshade", 0, 0, ColorUtil.fade(Theme.accentLight(), f), true);
      ctx.pose().popMatrix();
      Fonts.draw(ctx, "C L I E N T", brandX + 27, brandY + 15, ColorUtil.fade(Theme.TEXT_DIM, f), false);
      int top = this.navTop();
      int itemH = this.itemHeight();
      String tooltip = null;

      for (int i = 0; i < this.items.size(); i++) {
         ClassicMenuScreen.NavItem item = this.items.get(i);
         int y = top + i * itemH;
         boolean enabled = item.enabled().getAsBoolean();
         boolean hovered = RenderUtil.isHovered(mouseX, mouseY, 14, y, 168, y + itemH - 2);
         float h = item.hover().setTarget(hovered && enabled ? 1.0F : 0.0F).update();
         if (hovered && !enabled) {
            tooltip = item.disabledReason();
         }

         if (h > 0.01F) {
            RenderUtil.roundedRect(ctx, 14, y, 168, y + itemH - 2, 5, ColorUtil.fade(-1338629536, h));
            RenderUtil.roundedRect(ctx, 14, y + 5, 16, y + itemH - 7, 1, ColorUtil.fade(Theme.accent(), h));
         }

         boolean quit = item.label().equals("Quit Game");
         int color = !enabled ? Theme.TEXT_DIM : (quit ? ColorUtil.lerp(-2529666, -28765, h) : ColorUtil.lerp(Theme.TEXT_MUTED, -1906960, h));
         Fonts.draw(ctx, display(item.label()), 24 + Math.round(h * 4.0F) - offset, y + (itemH - 2 - Fonts.height()) / 2 + 1, ColorUtil.fade(color, f), false);
         if (item.label().equals("Mods")) {
            String count = Integer.toString(this.modCount);
            int cw = Fonts.width(count) + 6;
            int by = y + (itemH - 2 - 11) / 2;
            RenderUtil.roundedRect(ctx, 160 - cw, by, 160, by + 11, 3, ColorUtil.withAlpha(Theme.accent(), 85));
            Fonts.draw(ctx, count, 163 - cw, by + 2, -1906960, false);
         }
      }

      this.renderAccountCard(ctx, mouseX, mouseY);
      String version = "Minecraft " + SharedConstants.getCurrentVersion().name() + "  |  Fabric  |  " + this.modCount + " mods";
      Fonts.draw(ctx, version, this.width - Fonts.width(version) - 8, this.height - 22, Theme.TEXT_MUTED, true);
      String copyright = "Copyright Mojang AB. Do not distribute!";
      Fonts.draw(ctx, copyright, this.width - Fonts.width(copyright) - 8, this.height - 11, Theme.TEXT_DIM, true);
      String vanilla = Lang.t("menu.vanilla");
      this.vanillaW = Fonts.width(vanilla) + 12;
      this.vanillaX = 14;
      this.vanillaY = this.height - 21;
      boolean vh = RenderUtil.isHovered(mouseX, mouseY, this.vanillaX, this.vanillaY, this.vanillaX + this.vanillaW, this.vanillaY + 15);
      float vp = this.vanillaHover.setTarget(vh ? 1.0F : 0.0F).update();
      RenderUtil.roundedRect(
         ctx, this.vanillaX, this.vanillaY, this.vanillaX + this.vanillaW, this.vanillaY + 15, 4, ColorUtil.lerp(-1878128614, -803006656, vp)
      );
      RenderUtil.roundedOutline(ctx, this.vanillaX, this.vanillaY, this.vanillaX + this.vanillaW, this.vanillaY + 15, 4, 654311423);
      Fonts.draw(ctx, vanilla, this.vanillaX + 6, this.vanillaY + 4, ColorUtil.lerp(Theme.TEXT_MUTED, -1906960, vp), false);
      if (this.tourActive()) {
         this.renderTour(ctx, mouseX, mouseY);
      }

      Notifications.renderIfEnabled(ctx);
      if (tooltip != null && !this.tourActive()) {
         GuiDraw.tooltip(ctx, tooltip, mouseX, mouseY, this.width, this.height);
      }
   }

   private void renderAccountCard(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
      Account account = this.accounts().active();
      this.accountX2 = this.width - 8;
      this.accountX1 = Math.max(188, this.accountX2 - 160);
      this.accountY1 = 8;
      this.accountY2 = this.accountY1 + 38;
      boolean hovered = RenderUtil.isHovered(mouseX, mouseY, this.accountX1, this.accountY1, this.accountX2, this.accountY2);
      float h = this.accountHover.setTarget(hovered ? 1.0F : 0.0F).update();
      RenderUtil.roundedRect(ctx, this.accountX1, this.accountY1, this.accountX2, this.accountY2, 6, ColorUtil.lerp(-1072428252, -534571200, h));
      RenderUtil.roundedOutline(
         ctx, this.accountX1, this.accountY1, this.accountX2, this.accountY2, 6, ColorUtil.lerp(654311423, ColorUtil.withAlpha(Theme.accent(), 192), h)
      );
      PlayerFaceExtractor.extractRenderState(ctx, this.accounts().skin(account), this.accountX1 + 8, this.accountY1 + 7, 24);
      int textX = this.accountX1 + 40;
      Fonts.draw(ctx, Fonts.trim(account.name(), this.accountX2 - textX - 8), textX, this.accountY1 + 8, -1906960, false);
      String badge = account.type().label();
      int bw = Fonts.width(badge) + 8;
      RenderUtil.roundedRect(ctx, textX, this.accountY1 + 20, textX + bw, this.accountY1 + 31, 3, ColorUtil.withAlpha(account.type().color(), 85));
      Fonts.draw(ctx, badge, textX + 4, this.accountY1 + 22, -1906960, false);
      String hint = this.accounts().isSwitching() ? Lang.t("menu.switching") : Lang.t("menu.switch");
      Fonts.draw(ctx, hint, this.accountX2 - Fonts.width(hint) - 8, this.accountY1 + 22, ColorUtil.lerp(Theme.TEXT_DIM, Theme.accentLight(), h), false);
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
      ctx.fill(0, 0, this.width, this.height, -2012937712);
      int top = this.navTop();
      int itemH = this.itemHeight();
      switch (this.tourStep) {
         case 1:
            RenderUtil.roundedOutline(ctx, 10, top - 4, 172, top + this.items.size() * itemH + 2, 6, Theme.accentLight());
            break;
         case 2:
            RenderUtil.roundedOutline(ctx, this.accountX1 - 3, this.accountY1 - 3, this.accountX2 + 3, this.accountY2 + 3, 7, Theme.accentLight());
            break;
         case 3:
            for (int i = 0; i < this.items.size(); i++) {
               if (this.items.get(i).label().equals("Mods")) {
                  int y = top + i * itemH;
                  RenderUtil.roundedOutline(ctx, 10, y - 2, 172, y + itemH, 6, Theme.accentLight());
               }
            }
      }

      int cardW = Math.min(this.width - 40, 260);
      int cardX = Math.max(192, (this.width - cardW) / 2 + 60);
      if (cardX + cardW > this.width - 10) {
         cardX = Math.max(10, (this.width - cardW) / 2);
      }

      String title = Lang.t("tour.title." + this.tourStep);
      List<FormattedCharSequence> body = this.font.split(Fonts.text(Lang.t("tour.body." + this.tourStep)), cardW - 24);
      int cardH = 44 + body.size() * (Fonts.height() + 2) + 22;
      int cardY = Math.max(56, this.height / 2 - cardH / 2);
      RenderUtil.roundedRect(ctx, cardX, cardY, cardX + cardW, cardY + cardH, 8, Theme.BACKGROUND);
      RenderUtil.roundedOutline(ctx, cardX, cardY, cardX + cardW, cardY + cardH, 8, Theme.accent());
      Fonts.draw(ctx, title, cardX + 12, cardY + 12, -1906960, false);
      int y = cardY + 28;

      for (FormattedCharSequence line : body) {
         ctx.text(this.font, line, cardX + 12, y, Theme.TEXT_MUTED, false);
         y += Fonts.height() + 2;
      }

      for (int ix = 0; ix < 5; ix++) {
         int dx = cardX + 12 + ix * 9;
         RenderUtil.roundedRect(ctx, dx, cardY + cardH - 16, dx + 6, cardY + cardH - 10, 2, ix == this.tourStep ? Theme.accent() : Theme.SWITCH_OFF);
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
      } else if (button == 0 && RenderUtil.isHovered(mouseX, mouseY, this.accountX1, this.accountY1, this.accountX2, this.accountY2)) {
         this.minecraft.gui.setScreen(new AccountsScreen(this));
         return true;
      } else if (button == 0 && RenderUtil.isHovered(mouseX, mouseY, this.vanillaX, this.vanillaY, this.vanillaX + this.vanillaW, this.vanillaY + 15)) {
         NightshadeMenuScreen.vanillaRequested = true;
         this.minecraft.gui.setScreen(new TitleScreen());
         return true;
      } else {
         if (button == 0) {
            int top = this.navTop();
            int itemH = this.itemHeight();

            for (int i = 0; i < this.items.size(); i++) {
               int y = top + i * itemH;
               ClassicMenuScreen.NavItem item = this.items.get(i);
               if (RenderUtil.isHovered(mouseX, mouseY, 14, y, 168, y + itemH - 2) && item.enabled().getAsBoolean()) {
                  item.action().run();
                  return true;
               }
            }
         }

         return false;
      }
   }

   public boolean activate(String label) {
      for (ClassicMenuScreen.NavItem item : this.items) {
         if (item.label().equals(label) && item.enabled().getAsBoolean()) {
            item.action().run();
            return true;
         }
      }

      return false;
   }

   private record NavItem(String label, Runnable action, BooleanSupplier enabled, String disabledReason, Animation hover) {
   }
}
