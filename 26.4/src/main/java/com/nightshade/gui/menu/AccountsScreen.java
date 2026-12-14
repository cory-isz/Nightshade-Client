package com.nightshade.gui.menu;

import com.mojang.blaze3d.Blaze3D;
import com.nightshade.Edition;
import com.nightshade.NightshadeClient;
import com.nightshade.account.Account;
import com.nightshade.account.AccountManager;
import com.nightshade.account.MicrosoftAuth;
import com.nightshade.gui.GuiDraw;
import com.nightshade.gui.widget.NsButton;
import com.nightshade.module.interfaces.Notifications;
import com.nightshade.net.Http;
import com.nightshade.render.Animation;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import com.nightshade.util.Lang;
import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

public final class AccountsScreen extends NsMenuScreen {
   private static final int ROW_H = 32;
   @Nullable
   private final Screen parent;
   private final Map<Account, Animation> hover = new HashMap<>();
   private AccountsScreen.Mode mode = AccountsScreen.Mode.LIST;
   private EditBox nameField;
   private String offlineError;
   private double scroll;
   private volatile MicrosoftAuth.DeviceCode deviceCode;
   private volatile String msStatus = "";
   private volatile String msError;
   private AtomicBoolean msCancel = new AtomicBoolean();
   private final NsButton addMicrosoft = new NsButton(Lang.t("accounts.add_microsoft"), NsButton.Style.PRIMARY, this::startMicrosoft);
   private final NsButton addOffline = new NsButton(
      Lang.t("accounts.add_offline"), NsButton.Style.SECONDARY, () -> this.setMode(AccountsScreen.Mode.ADD_OFFLINE)
   );
   private final NsButton done = new NsButton(Lang.t("common.done"), NsButton.Style.SECONDARY, this::onClose);
   private final NsButton skin = new NsButton(Lang.t("accounts.skin"), NsButton.Style.SECONDARY, () -> this.minecraft.gui.setScreen(new SkinScreen(this)));
   private final NsButton useLauncher = new NsButton(Lang.t("accounts.use_launcher"), NsButton.Style.SECONDARY, this::fallbackToLauncher);
   private final NsButton confirmOffline = new NsButton(Lang.t("accounts.add"), NsButton.Style.PRIMARY, this::submitOffline);
   private final NsButton cancel = new NsButton(Lang.t("common.cancel"), NsButton.Style.GHOST, this::cancelMode);
   private final NsButton openBrowser = new NsButton(Lang.t("accounts.open_browser"), NsButton.Style.PRIMARY, this::openBrowser);
   private int panelX;
   private int panelY;
   private int panelW;
   private int panelH;
   private int listTop;
   private int listBottom;

   public AccountsScreen(@Nullable Screen parent) {
      super(Component.literal("Accounts"));
      this.parent = parent;
   }

   private AccountManager accounts() {
      return NightshadeClient.client().accounts();
   }

   protected void init() {
      this.layout();
      this.nameField = new EditBox(this.font, this.panelX + 16, this.panelY + this.panelH - 62, this.panelW - 32, 18, Component.literal("Username"));
      this.nameField.setMaxLength(16);
      this.nameField.setBordered(false);
      this.nameField.setTextColor(-1906960);
      this.nameField.setHint(Component.literal("Username (3-16 letters, numbers, _)"));
      this.nameField.setResponder(s -> {
         String clean = s.replaceAll("[^A-Za-z0-9_]", "");
         if (!clean.equals(s)) {
            this.nameField.setValue(clean);
         }
      });
      this.nameField.setVisible(this.mode == AccountsScreen.Mode.ADD_OFFLINE);
      this.addWidget(this.nameField);
   }

   private void layout() {
      this.panelW = Math.min(this.width - 32, 520);
      this.panelH = this.height - 4;
      this.panelX = (this.width - this.panelW) / 2;
      this.panelY = 2;
      this.listTop = this.panelY + 40;
      this.listBottom = this.panelY + this.panelH - (this.mode == AccountsScreen.Mode.LIST ? 64 : 76);
      if (this.nameField != null) {
         this.nameField.setX(this.panelX + 20);
         this.nameField.setY(this.panelY + this.panelH - 64);
         this.nameField.setWidth(this.panelW - 40);
      }
   }

   private void setMode(AccountsScreen.Mode newMode) {
      this.mode = newMode;
      this.offlineError = null;
      this.nameField.setVisible(newMode == AccountsScreen.Mode.ADD_OFFLINE);
      if (newMode == AccountsScreen.Mode.ADD_OFFLINE) {
         this.nameField.setValue("");
         this.setFocused(this.nameField);
         this.nameField.setFocused(true);
      }
   }

   private void cancelMode() {
      if (this.mode == AccountsScreen.Mode.MICROSOFT) {
         this.msCancel.set(true);
      }

      this.setMode(AccountsScreen.Mode.LIST);
   }

   private void submitOffline() {
      String error = this.accounts().addOffline(this.nameField.getValue());
      if (error != null) {
         this.offlineError = error;
      } else {
         String name = this.nameField.getValue().trim();
         this.setMode(AccountsScreen.Mode.LIST);

         for (Account account : this.accounts().accounts()) {
            if (account.type() == Account.Type.OFFLINE && account.name().equalsIgnoreCase(name)) {
               this.use(account);
               break;
            }
         }
      }
   }

   private void startMicrosoft() {
      if (Edition.microsoftSignIn()) {
         this.setMode(AccountsScreen.Mode.MICROSOFT);
         this.deviceCode = null;
         this.msError = null;
         this.msStatus = "Contacting Microsoft...";
         this.msCancel = new AtomicBoolean();
         AtomicBoolean cancelled = this.msCancel;
         MicrosoftAuth auth = this.accounts().auth();
         CompletableFuture.runAsync(() -> {
            try {
               MicrosoftAuth.DeviceCode code = auth.requestDeviceCode();
               this.deviceCode = code;
               this.msStatus = "Waiting for you to sign in...";
               MicrosoftAuth.Result result = auth.pollAndLogin(code, cancelled, status -> this.msStatus = status);
               if (cancelled.get()) {
                  return;
               }

               this.minecraft.execute(() -> {
                  Account account = this.accounts().addMicrosoft(result);
                  this.setMode(AccountsScreen.Mode.LIST);
                  this.use(account);
               });
            } catch (Exception var5) {
               if (!cancelled.get()) {
                  this.msError = Http.describe(var5);
                  this.msStatus = "";
               }
            }
         }, Util.nonCriticalIoPool());
      }
   }

   private void openBrowser() {
      MicrosoftAuth.DeviceCode code = this.deviceCode;
      if (code != null) {
         this.minecraft.keyboardHandler.setClipboard(code.userCode());
         Blaze3D.openUri(URI.create(code.verificationUri()));
         NightshadeClient.client().notifications().info("Microsoft sign-in", "Code copied - paste it in the browser");
      }
   }

   private void fallbackToLauncher() {
      this.msCancel.set(true);
      this.setMode(AccountsScreen.Mode.LIST);
      this.use(this.accounts().launcherAccount());
   }

   private void use(Account account) {
      this.accounts().switchTo(account, success -> {});
   }

   public void onClose() {
      this.msCancel.set(true);
      this.minecraft.gui.setScreen(this.parent);
   }

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      this.layout();
      this.renderPage(ctx, this.panelX, this.panelX + this.panelW);
      RenderUtil.horizontalGradient(ctx, this.panelX + 10, this.panelY, this.panelX + this.panelW / 2, this.panelY + 1, 0, Theme.accent());
      RenderUtil.horizontalGradient(ctx, this.panelX + this.panelW / 2, this.panelY, this.panelX + this.panelW - 10, this.panelY + 1, Theme.accent(), 0);
      Fonts.draw(ctx, Lang.t("accounts.title"), this.panelX + 16, this.panelY + 12, -1906960, false);
      Account active = this.accounts().active();
      String sub = Lang.t("accounts.playing_as", active.name()) + (this.accounts().isSwitching() ? "  (" + Lang.t("menu.switching") + ")" : "");
      Fonts.draw(ctx, Fonts.trim(sub, this.panelW - 32), this.panelX + 16, this.panelY + 24, Theme.TEXT_DIM, false);
      String tooltip = this.mode == AccountsScreen.Mode.MICROSOFT ? null : this.renderList(ctx, mouseX, mouseY);
      if (this.mode == AccountsScreen.Mode.MICROSOFT) {
         this.renderMicrosoft(ctx, mouseX, mouseY);
      } else if (this.mode == AccountsScreen.Mode.ADD_OFFLINE) {
         this.renderOfflineForm(ctx, mouseX, mouseY, delta);
      } else {
         this.renderButtons(ctx, mouseX, mouseY);
      }

      Notifications.renderIfEnabled(ctx);
      if (tooltip != null) {
         GuiDraw.tooltip(ctx, tooltip, mouseX, mouseY, this.width, this.height);
      }
   }

   private String renderList(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
      List<Account> list = this.accounts().accounts();
      int maxScroll = Math.max(0, list.size() * 36 - (this.listBottom - this.listTop));
      this.scroll = Math.max(0.0, Math.min((double)maxScroll, this.scroll));
      String tooltip = null;
      ctx.enableScissor(this.panelX + 8, this.listTop, this.panelX + this.panelW - 8, this.listBottom);

      for (int i = 0; i < list.size(); i++) {
         Account account = list.get(i);
         int y = this.listTop + i * 36 - (int)this.scroll;
         if (y + 32 >= this.listTop && y <= this.listBottom) {
            int x1 = this.panelX + 12;
            int x2 = this.panelX + this.panelW - 12;
            boolean inside = mouseY >= this.listTop && mouseY < this.listBottom;
            boolean hovered = inside && this.mode == AccountsScreen.Mode.LIST && RenderUtil.isHovered(mouseX, mouseY, x1, y, x2, y + 32);
            float h = this.hover.computeIfAbsent(account, a -> new Animation(16.0F, 0.0F)).setTarget(hovered ? 1.0F : 0.0F).update();
            boolean isActive = account == this.accounts().active();
            RenderUtil.roundedRect(ctx, x1, y, x2, y + 32, 5, ColorUtil.lerp(Theme.PANEL, Theme.PANEL_HOVER, h));
            RenderUtil.roundedOutline(ctx, x1, y, x2, y + 32, 5, isActive ? ColorUtil.withAlpha(Theme.accent(), 192) : 654311423);
            PlayerFaceExtractor.extractRenderState(ctx, this.accounts().skin(account), x1 + 7, y + 6, 20);
            Fonts.draw(ctx, Fonts.trim(account.name(), x2 - x1 - 130), x1 + 34, y + 6, -1906960, false);
            String badge = account.type().label();
            int bw = Fonts.width(badge) + 8;
            RenderUtil.roundedRect(ctx, x1 + 34, y + 18, x1 + 34 + bw, y + 28, 3, ColorUtil.withAlpha(account.type().color(), 85));
            Fonts.draw(ctx, badge, x1 + 38, y + 19, -1906960, false);
            int rightEdge = x2 - (account.type() == Account.Type.LAUNCHER ? 8 : 30);
            if (isActive) {
               String label = Lang.t("accounts.active");
               Fonts.draw(ctx, label, rightEdge - Fonts.width(label), y + 12, -10754917, false);
            } else {
               String label = Lang.t("accounts.use");
               int lw = Fonts.width(label) + 12;
               int lx = rightEdge - lw;
               RenderUtil.roundedRect(ctx, lx, y + 9, lx + lw, y + 23, 3, ColorUtil.lerp(Theme.SELECTED, Theme.accent(), h * 0.6F));
               Fonts.draw(ctx, label, lx + 6, y + 12, -1906960, false);
            }

            if (account.type() != Account.Type.LAUNCHER) {
               int rx = x2 - 22;
               boolean removeHover = hovered && RenderUtil.isHovered(mouseX, mouseY, rx, y + 9, rx + 14, y + 23);
               RenderUtil.roundedRect(ctx, rx, y + 9, rx + 14, y + 23, 3, removeHover ? -10871244 : 0);
               Fonts.drawCentered(ctx, "x", rx + 7, y + 12, removeHover ? -25938 : Theme.TEXT_DIM, false);
               if (removeHover) {
                  tooltip = "Remove " + account.name();
               }
            }

            if (hovered && tooltip == null) {
               tooltip = switch (account.type()) {
                  case OFFLINE -> "Offline: singleplayer and offline-mode servers only";
                  case MICROSOFT -> "Microsoft account (premium) - sign-in saved using " + account.tokenProtection().label();
                  case LAUNCHER -> "The account your launcher started the game with";
               };
            }
         }
      }

      ctx.disableScissor();
      return tooltip;
   }

   private void renderButtons(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
      int y = this.panelY + this.panelH - 54;
      Fonts.drawCentered(ctx, Fonts.trim(Lang.t("accounts.offline_note"), this.panelW - 24), this.width / 2, y, Theme.TEXT_DIM, false);
      int by = this.panelY + this.panelH - 34;
      int gap = 6;
      if (Edition.microsoftSignIn()) {
         int w = (this.panelW - 32 - gap * 3) / 4;
         this.addMicrosoft.render(ctx, this.panelX + 16, by, w, 20, mouseX, mouseY);
         this.addOffline.render(ctx, this.panelX + 16 + w + gap, by, w, 20, mouseX, mouseY);
         this.skin.render(ctx, this.panelX + 16 + (w + gap) * 2, by, w, 20, mouseX, mouseY);
         this.done.render(ctx, this.panelX + 16 + (w + gap) * 3, by, w, 20, mouseX, mouseY);
      } else {
         int w = (this.panelW - 32 - gap * 2) / 3;
         this.addOffline.render(ctx, this.panelX + 16, by, w, 20, mouseX, mouseY);
         this.skin.render(ctx, this.panelX + 16 + w + gap, by, w, 20, mouseX, mouseY);
         this.done.render(ctx, this.panelX + 16 + (w + gap) * 2, by, w, 20, mouseX, mouseY);
      }
   }

   private void renderOfflineForm(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
      int fy = this.panelY + this.panelH - 70;
      Fonts.draw(ctx, "New offline account", this.panelX + 16, fy - 2, Theme.TEXT_MUTED, false);
      RenderUtil.roundedRect(ctx, this.panelX + 16, fy + 8, this.panelX + this.panelW - 16, fy + 26, 4, Theme.SELECTED);
      RenderUtil.roundedOutline(ctx, this.panelX + 16, fy + 8, this.panelX + this.panelW - 16, fy + 26, 4, Theme.accent());
      this.nameField.setY(fy + 13);
      this.nameField.extractRenderState(ctx);
      if (this.offlineError != null) {
         Fonts.draw(ctx, this.offlineError, this.panelX + 16, fy + 29, -41862, false);
      }

      int by = this.panelY + this.panelH - 30;
      int w = (this.panelW - 32 - 6) / 2;
      this.confirmOffline.render(ctx, this.panelX + 16, by, w, 20, mouseX, mouseY);
      this.cancel.render(ctx, this.panelX + 22 + w, by, w, 20, mouseX, mouseY);
   }

   private void renderMicrosoft(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
      int cx = this.width / 2;
      int y = this.listTop + 6;
      Fonts.drawCentered(ctx, Lang.t("accounts.ms_title"), cx, y, -1906960, false);
      y += 16;
      MicrosoftAuth.DeviceCode code = this.deviceCode;
      if (code != null) {
         Fonts.drawCentered(ctx, "1. Open " + code.verificationUri(), cx, y, Theme.TEXT_MUTED, false);
         Fonts.drawCentered(ctx, "2. Enter this code:", cx, y + 11, Theme.TEXT_MUTED, false);
         String userCode = code.userCode();
         int cw = Fonts.width(userCode) * 2 + 24;
         RenderUtil.roundedRect(ctx, cx - cw / 2, y + 26, cx + cw / 2, y + 52, 6, Theme.SELECTED);
         RenderUtil.roundedOutline(ctx, cx - cw / 2, y + 26, cx + cw / 2, y + 52, 6, Theme.accent());
         ctx.pose().pushMatrix();
         ctx.pose().translate(cx, y + 31);
         ctx.pose().scale(2.0F, 2.0F);
         Fonts.drawCentered(ctx, userCode, 0, 0, Theme.accentLight(), false);
         ctx.pose().popMatrix();
         long seconds = Math.max(0L, (code.expiresAtMillis() - System.currentTimeMillis()) / 1000L);
         Fonts.drawCentered(ctx, "Code expires in " + seconds / 60L + ":" + String.format("%02d", seconds % 60L), cx, y + 57, Theme.TEXT_DIM, false);
      }

      int statusY = code != null ? y + 72 : y + 10;
      if (this.msError != null) {
         Fonts.drawCentered(ctx, Fonts.trim(this.msError, this.panelW - 24), cx, statusY, -41862, false);
      } else {
         Fonts.drawCentered(ctx, this.msStatus, cx, statusY, Theme.accentLight(), false);
      }

      Fonts.drawCentered(ctx, Fonts.trim(Lang.t("accounts.ms_password_note"), this.panelW - 24), cx, this.panelY + this.panelH - 48, Theme.TEXT_DIM, false);
      int by = this.panelY + this.panelH - 30;
      int w = (this.panelW - 32 - 6) / 2;
      if (this.msError != null) {
         this.useLauncher.render(ctx, this.panelX + 16, by, w + 30, 20, mouseX, mouseY);
      } else {
         this.openBrowser.enabled(code != null);
         this.openBrowser.render(ctx, this.panelX + 16, by, w + 30, 20, mouseX, mouseY);
      }

      this.cancel.render(ctx, this.panelX + 22 + w + 30, by, w - 30, 20, mouseX, mouseY);
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      if (this.mode == AccountsScreen.Mode.LIST) {
         if (Edition.microsoftSignIn() && this.addMicrosoft.click(mouseX, mouseY, button)
            || this.addOffline.click(mouseX, mouseY, button)
            || this.done.click(mouseX, mouseY, button)
            || this.skin.click(mouseX, mouseY, button)) {
            return true;
         }

         if (button == 0 && mouseY >= this.listTop && mouseY < this.listBottom) {
            List<Account> list = this.accounts().accounts();

            for (int i = 0; i < list.size(); i++) {
               Account account = list.get(i);
               int y = this.listTop + i * 36 - (int)this.scroll;
               int x1 = this.panelX + 12;
               int x2 = this.panelX + this.panelW - 12;
               if (RenderUtil.isHovered(mouseX, mouseY, x1, y, x2, y + 32)) {
                  if (account.type() != Account.Type.LAUNCHER && RenderUtil.isHovered(mouseX, mouseY, x2 - 22, y + 9, x2 - 8, y + 23)) {
                     this.accounts().remove(account);
                  } else if (account != this.accounts().active()) {
                     this.use(account);
                  }

                  return true;
               }
            }
         }
      } else if (this.mode == AccountsScreen.Mode.ADD_OFFLINE) {
         if (this.confirmOffline.click(mouseX, mouseY, button) || this.cancel.click(mouseX, mouseY, button)) {
            return true;
         }
      } else if ((this.msError != null ? this.useLauncher.click(mouseX, mouseY, button) : this.openBrowser.click(mouseX, mouseY, button))
         || this.cancel.click(mouseX, mouseY, button)) {
         return true;
      }

      return false;
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      this.scroll -= verticalAmount * 18.0;
      return true;
   }

   @Override
   protected boolean onKeyPressed(int keyCode, int scanCode, int modifiers) {
      if (this.mode == AccountsScreen.Mode.ADD_OFFLINE) {
         if (keyCode == 40 || keyCode == 88) {
            this.submitOffline();
            return true;
         }

         if (keyCode == 41) {
            this.setMode(AccountsScreen.Mode.LIST);
            return true;
         }
      }

      if (this.mode == AccountsScreen.Mode.MICROSOFT && keyCode == 41) {
         this.cancelMode();
         return true;
      } else {
         return false;
      }
   }

   public String submitOfflineForTest(String name) {
      this.setMode(AccountsScreen.Mode.ADD_OFFLINE);
      this.nameField.setValue(name);
      this.submitOffline();
      return this.offlineError;
   }

   public void startMicrosoftForTest() {
      this.startMicrosoft();
   }

   @Nullable
   public MicrosoftAuth.DeviceCode deviceCodeForTest() {
      return this.deviceCode;
   }

   public void cancelForTest() {
      this.cancelMode();
   }

   private static enum Mode {
      LIST,
      ADD_OFFLINE,
      MICROSOFT;
   }
}
