package com.nightshade.gui.menu;

import com.nightshade.NightshadeClient;
import com.nightshade.account.LocalSkin;
import com.nightshade.cosmetic.Catalog;
import com.nightshade.cosmetic.Challenges;
import com.nightshade.cosmetic.CloudSync;
import com.nightshade.cosmetic.CosmeticLayer;
import com.nightshade.cosmetic.FlatCape;
import com.nightshade.cosmetic.OwnerKey;
import com.nightshade.cosmetic.Shop;
import com.nightshade.cosmetic.Thumbnails;
import com.nightshade.cosmetic.Wardrobe;
import com.nightshade.gui.widget.NsButton;
import com.nightshade.module.interfaces.Notifications;
import com.nightshade.module.visual.Cosmetics;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.ClientAsset.ResourceTexture;
import net.minecraft.core.ClientAsset.Texture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class WardrobeScreen extends NsMenuScreen {
   @Nullable
   private final Screen parent;
   private Catalog.Category tab = Catalog.Category.WINGS;
   private boolean ownerTab;
   private boolean shopTab;
   private final List<Object[]> shopHits = new ArrayList<>();
   private int shopContent;
   private boolean bundlePicked;
   private boolean confirmBundle;
   private boolean pointsPage;
   private double pointsScroll;
   private int pointsMaxScroll;
   private Catalog.Item selected;
   private Catalog.Item confirm;
   private float yaw = 25.0F;
   private float pitch = -6.0F;
   private float autoSpin = 1.0F;
   private boolean dragging;
   private float zoom = 1.0F;
   private static final String[] FILTERS = new String[]{"All", "Favourites"};
   private static final String[] SORTS = new String[]{"Rarity", "Price", "Name"};
   private int filter;
   private int sort;
   private float scroll;
   private float scrollTarget;
   private final Random rnd = new Random();
   private final NsButton wingsMode = new NsButton("", NsButton.Style.GHOST, () -> Wardrobe.previewWings = (Wardrobe.previewWings + 1) % 3);
   private final NsButton resetView = new NsButton("Reset view", NsButton.Style.GHOST, () -> {
      this.yaw = 25.0F;
      this.pitch = -6.0F;
      this.zoom = 1.0F;
      this.autoSpin = 1.0F;
   });
   private final NsButton random = new NsButton("Random", NsButton.Style.GHOST, this::randomOutfit);
   private final NsButton[] outfits = new NsButton[3];
   private final NsButton sortButton = new NsButton("", NsButton.Style.GHOST, () -> {
      this.sort = (this.sort + 1) % SORTS.length;
      this.scrollTarget = this.scroll = 0.0F;
   });
   private final NsButton close = new NsButton("Done", NsButton.Style.PRIMARY, this::onClose);
   private final NsButton action = new NsButton("Equip", NsButton.Style.PRIMARY, this::act);
   private final NsButton confirmYes = new NsButton("Unlock and equip", NsButton.Style.PRIMARY, this::confirmUnlock);
   private final NsButton confirmNo = new NsButton("Cancel", NsButton.Style.GHOST, () -> {
      this.confirm = null;
      this.confirmBundle = false;
   });
   private final NsButton points = new NsButton("Points", NsButton.Style.GHOST, () -> this.pointsPage = !this.pointsPage);
   private final NsButton hide = new NsButton("", NsButton.Style.GHOST, () -> Wardrobe.setHidden(!Wardrobe.hidden()));
   private EditBox codeField;
   private EditBox inviteField;
   private final NsButton redeemButton = new NsButton("Redeem", NsButton.Style.PRIMARY, this::redeemCode);
   private final NsButton webButton = new NsButton("See your points on the website", NsButton.Style.SECONDARY, this::webCode);
   private volatile String webCode;
   private final NsButton inviteButton = new NsButton("Save", NsButton.Style.SECONDARY, this::saveInviter);
   private volatile String pointsMessage;
   private volatile int pointsMessageColor = Theme.TEXT_DIM;
   private volatile boolean pointsBusy;
   private int codeBoxY = -100;
   private int inviteBoxY = -100;
   private final NsButton[] owner = new NsButton[]{
      new NsButton("+1,000", NsButton.Style.SECONDARY, () -> Wardrobe.ownerAdd(1000)),
      new NsButton("+10,000", NsButton.Style.SECONDARY, () -> Wardrobe.ownerAdd(10000)),
      new NsButton("+100,000", NsButton.Style.SECONDARY, () -> Wardrobe.ownerAdd(100000)),
      new NsButton("Set to 0", NsButton.Style.GHOST, () -> Wardrobe.ownerSet(0)),
      new NsButton("Unlock all", NsButton.Style.SECONDARY, Wardrobe::ownerUnlockAll)
   };
   private static final int POINTS_FIELD_TOP = 11;
   private static final int POINTS_BUTTON_W = 60;
   private static final int GRID_TOP = 122;
   private static final String[][] FILTER_LABELS = new String[][]{{"All", "Favourites"}, {"All", "Faves"}, {"All", "Fav"}};
   private static final int GOLD = -14249;

   public WardrobeScreen(@Nullable Screen parent) {
      super(Component.literal("Wardrobe"));
      this.parent = parent;
      Wardrobe.ensureLoaded();

      for (int i = 0; i < this.outfits.length; i++) {
         int slot = i;
         this.outfits[i] = new NsButton("Outfit " + (i + 1), NsButton.Style.SECONDARY, () -> this.wearOutfit(slot));
      }

      this.selectFirst();
   }

   private void selectFirst() {
      if (this.shopTab) {
         List<Catalog.Item> shop = Shop.listing();
         this.selected = shop.isEmpty() ? Catalog.listed(this.tab).get(0) : shop.get(0);
         Wardrobe.clearPreview();
         Wardrobe.setPreview(this.selected.category, this.selected.id);
         this.scrollTarget = this.scroll = 0.0F;
      } else {
         String eq = Wardrobe.equipped(this.tab);
         this.selected = eq != null ? Catalog.byId(eq) : null;
         if (this.selected == null || this.selected.category != this.tab) {
            List<Catalog.Item> mine = this.visibleItems();
            this.selected = mine.isEmpty() ? Catalog.listed(this.tab).get(0) : mine.get(0);
         }

         Wardrobe.clearPreview();
         Wardrobe.setPreview(this.tab, this.selected.id);
         this.scrollTarget = this.scroll = 0.0F;
      }
   }

   private List<Catalog.Item> visibleItems() {
      List<Catalog.Item> out = new ArrayList<>();

      for (Catalog.Item it : this.shopTab ? Shop.listing() : Catalog.listed(this.tab)) {
         boolean owned = Wardrobe.owns(it);
         if ((this.shopTab || owned) && (this.filter != 1 || Wardrobe.favourite(it))) {
            out.add(it);
         }
      }

      if (this.shopTab) {
         return out;
      } else {
         if (this.sort == 1) {
            out.sort(Comparator.<Catalog.Item>comparingInt(i -> i.price).thenComparing(i -> i.name));
         } else if (this.sort == 2) {
            out.sort(Comparator.comparing(i -> i.name));
         } else {
            out.sort(Comparator.comparingInt(i -> i.tier.ordinal()));
         }

         return out;
      }
   }

   private void wearOutfit(int slot) {
      if (Wardrobe.wearOutfit(slot)) {
         Wardrobe.clearPreview();
         this.selectFirst();
         NightshadeClient.client().notifications().info("Outfit " + (slot + 1), Wardrobe.outfitSummary(slot));
      } else {
         NightshadeClient.client().notifications().info("Outfit " + (slot + 1) + " is empty", "Right-click it to save what you're wearing");
      }
   }

   private void randomOutfit() {
      Wardrobe.randomOutfit(this.rnd);
      Wardrobe.clearPreview();
      this.selectFirst();
   }

   protected void init() {
      super.init();
      this.codeField = this.pointsField("Code from the Discord", 24);
      this.inviteField = this.pointsField("Friend's Minecraft name", 16);
   }

   private EditBox pointsField(String hint, int max) {
      EditBox f = new EditBox(this.font, 0, 0, 100, 12, Component.literal(hint));
      f.setMaxLength(max);
      f.setBordered(false);
      f.setTextColor(-1906960);
      f.setHint(Component.literal(hint));
      this.addWidget(f);
      return f;
   }

   private void webCode() {
      if (!this.pointsBusy) {
         this.pointsBusy = true;
         this.pointsMessage = "Getting a code...";
         this.pointsMessageColor = Theme.TEXT_DIM;
         Thread th = new Thread(() -> {
            String code = CloudSync.webCode();
            this.pointsBusy = false;
            this.webCode = code;
            if (code != null) {
               String shown = code.substring(0, 4) + " " + code.substring(4);
               this.minecraft.execute(() -> this.minecraft.keyboardHandler.setClipboard(code));
               this.pointsMessage = "Code " + shown + " (copied) - enter it at nightshade.vercel.app/account within 10 minutes";
               this.pointsMessageColor = -6301520;
            } else {
               this.pointsMessage = "Couldn't get a code - try again in a moment";
               this.pointsMessageColor = -28765;
            }
         }, "Nightshade web code");
         th.setDaemon(true);
         th.start();
      }
   }

   private void redeemCode() {
      String code = this.codeField == null ? "" : this.codeField.getValue().trim();
      if (!code.isEmpty() && !this.pointsBusy) {
         this.pointsBusy = true;
         this.pointsMessage = "Checking the code...";
         this.pointsMessageColor = Theme.TEXT_DIM;
         Thread th = new Thread(() -> {
            String error = CloudSync.redeemCode(code);
            this.pointsBusy = false;
            this.pointsMessage = error == null ? "Code redeemed - enjoy the points!" : error;
            this.pointsMessageColor = error == null ? -6301520 : -28765;
            if (error == null) {
               this.minecraft.execute(() -> this.codeField.setValue(""));
            }
         }, "Nightshade code");
         th.setDaemon(true);
         th.start();
      }
   }

   private void saveInviter() {
      String name = this.inviteField == null ? "" : this.inviteField.getValue().trim();
      if (!name.isEmpty() && !this.pointsBusy) {
         this.pointsBusy = true;
         this.pointsMessage = "Saving...";
         this.pointsMessageColor = Theme.TEXT_DIM;
         Thread th = new Thread(() -> {
            String error = CloudSync.setInviter(name);
            this.pointsBusy = false;
            this.pointsMessage = error == null ? "Saved! You both get points once you've played 2 hours" : error;
            this.pointsMessageColor = error == null ? -6301520 : -28765;
         }, "Nightshade invite");
         th.setDaemon(true);
         th.start();
      }
   }

   private int pointsClipBottom() {
      return this.height - 36;
   }

   private boolean pointsClick(double mx, double my, int button) {
      if (my < 40.0 || my >= this.pointsClipBottom()) {
         return false;
      } else if (this.webButton.click(mx, my, button)) {
         return true;
      } else if (this.redeemButton.click(mx, my, button)) {
         return true;
      } else if (CloudSync.canBeInvited() && this.inviteButton.click(mx, my, button)) {
         return true;
      } else {
         int fieldRight = this.gx2() - 60 - 6;
         boolean onCode = this.codeField != null && my >= this.codeBoxY + 11 && my < this.codeBoxY + 11 + 18 && mx >= this.gx1() && mx < fieldRight;
         boolean onInvite = this.inviteField != null
            && CloudSync.canBeInvited()
            && my >= this.inviteBoxY + 11
            && my < this.inviteBoxY + 11 + 18
            && mx >= this.gx1()
            && mx < fieldRight;
         if (this.codeField != null) {
            this.codeField.setFocused(onCode);
         }

         if (this.inviteField != null) {
            this.inviteField.setFocused(onInvite);
         }

         if (onCode) {
            this.setFocused(this.codeField);
         } else if (onInvite) {
            this.setFocused(this.inviteField);
         }

         return onCode || onInvite;
      }
   }

   private static List<String> wrap(String text, int width) {
      List<String> out = new ArrayList<>();
      StringBuilder line = new StringBuilder();

      for (String word : text.split(" ")) {
         String next = line.length() == 0 ? word : line + " " + word;
         if (Fonts.width(next) > width && line.length() > 0) {
            out.add(line.toString());
            line = new StringBuilder(word);
         } else {
            line = new StringBuilder(next);
         }
      }

      if (line.length() > 0) {
         out.add(line.toString());
      }

      return out;
   }

   private int pointsInput(GuiGraphicsExtractor ctx, String label, EditBox field, NsButton button, int y, int mx, int my, float delta) {
      int x1 = this.gx1();
      int fx2 = this.gx2() - 60 - 6;
      Fonts.draw(ctx, label, x1, y, Theme.TEXT_DIM, false);
      y += 11;
      RenderUtil.roundedOutline(ctx, x1, y, fx2, y + 18, 4, field.isFocused() ? Theme.accent() : 654311423);
      field.setX(x1 + 6);
      field.setY(y + 5);
      field.setWidth(fx2 - x1 - 12);
      field.extractRenderState(ctx);
      button.render(ctx, this.gx2() - 60, y, 60, 18, mx, my);
      return y + 25;
   }

   public void onClose() {
      Wardrobe.clearPreview();
      Wardrobe.save();
      this.minecraft.gui.setScreen(this.parent);
   }

   public void webCodeForTest() {
      this.webCode();
   }

   public String pointsMessageForTest() {
      return this.pointsMessage;
   }

   public void selectForTest(Catalog.Category c, String id) {
      this.tab = c;
      this.ownerTab = false;
      this.shopTab = false;
      this.pointsPage = false;
      this.selected = Catalog.byId(id);
      Wardrobe.setPreview(c, id);
   }

   public void setYawForTest(float y) {
      this.yaw = y;
      this.autoSpin = 0.0F;
   }

   public boolean pointsInputsShownForTest(boolean invite) {
      return invite ? this.inviteBoxY >= 0 : this.codeBoxY >= 0;
   }

   public void typeCodeForTest(String text) {
      this.codeField.setValue(text);
   }

   public String codeForTest() {
      return this.codeField.getValue();
   }

   public void openPointsForTest() {
      this.pointsPage = true;
   }

   public void openShopForTest() {
      this.shopTab = true;
      this.ownerTab = false;
      this.pointsPage = false;
      this.selectFirst();
   }

   public void pickBundleForTest() {
      this.bundlePicked = true;
      Wardrobe.clearPreview();

      for (Catalog.Item b : Shop.bundle()) {
         Wardrobe.setPreview(b.category, b.id);
      }
   }

   public Catalog.Item selectedForTest() {
      return this.selected;
   }

   public void openOwnerForTest() {
      this.ownerTab = true;
      this.pointsPage = false;
   }

   public void askUnlockForTest() {
      this.confirm = this.selected;
   }

   public void filterForTest(int f, int sortMode) {
      this.filter = f;
      this.sort = sortMode;
      this.scrollTarget = this.scroll = 0.0F;
   }

   public int visibleCountForTest() {
      return this.visibleItems().size();
   }

   public float scrollForTest(float px) {
      this.scrollTarget = this.scroll = Math.max(0.0F, Math.min((float)this.maxScroll(), px));
      return this.scroll;
   }

   public int maxScrollForTest() {
      return this.maxScroll();
   }

   private int split() {
      return Math.max(220, (int)(this.width * 0.42F));
   }

   private int gx1() {
      return this.split() + 18;
   }

   private int gx2() {
      return this.width - 18;
   }

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      this.renderPage(ctx, 14, this.width - 14);
      this.drawHeader(ctx, mouseX, mouseY);
      this.drawPreview(ctx, mouseX, mouseY);
      if (this.pointsPage) {
         this.drawPoints(ctx, mouseX, mouseY, delta);
      } else if (this.ownerTab) {
         this.drawOwner(ctx, mouseX, mouseY);
      } else {
         this.drawItems(ctx, mouseX, mouseY);
      }

      this.close.render(ctx, this.width - 92, this.height - 28, 76, 18, mouseX, mouseY);
      if (this.confirm != null) {
         this.drawConfirm(ctx, mouseX, mouseY);
      }

      Notifications.renderIfEnabled(ctx);
   }

   private void drawHeader(GuiGraphicsExtractor ctx, int mx, int my) {
      Fonts.draw(ctx, "Wardrobe", 18, 13, -1, false);
      String got = Wardrobe.ownedCount() + " / " + (Catalog.all().size() + Catalog.remote().size()) + " collected" + (CloudSync.online() ? "  ·  online" : "");
      Fonts.draw(ctx, got, 26 + Fonts.width("Wardrobe"), 13, Theme.TEXT_DIM, false);
      String pts = String.format("%,d", Wardrobe.points());
      int pw = Fonts.width(pts) + 52;
      int px = this.width - 18 - pw;
      RenderUtil.roundedRect(ctx, px, 9, px + pw, 29, 10, ColorUtil.withAlpha(Theme.PANEL, 224));
      RenderUtil.roundedOutline(ctx, px, 9, px + pw, 29, 10, 1090519039);
      star(ctx, px + 8, 14, -14249);
      Fonts.draw(ctx, pts, px + 22, 14, -1, false);
      Fonts.draw(ctx, "pts", px + 26 + Fonts.width(pts), 14, Theme.TEXT_DIM, false);
      this.points.label(this.pointsPage ? "Back to items" : "How to earn");
      this.points.render(ctx, px - 92, 10, 86, 18, mx, my);
   }

   private static void star(GuiGraphicsExtractor ctx, int x, int y, int c) {
      ctx.fill(x + 4, y, x + 6, y + 10, c);
      ctx.fill(x, y + 4, x + 10, y + 6, c);
      ctx.fill(x + 2, y + 2, x + 8, y + 8, c);
   }

   private void drawPreview(GuiGraphicsExtractor ctx, int mx, int my) {
      int x1 = 14;
      int y1 = 40;
      int x2 = this.split();
      int y2 = this.height - 36;
      RenderUtil.roundedRect(ctx, x1, y1, x2, y2, 10, ColorUtil.withAlpha(Theme.BACKGROUND, 144));
      int cx = (x1 + x2) / 2;
      int floor = y2 - 54;
      ctx.fill(cx - (x2 - x1) / 4, floor - 4, cx + (x2 - x1) / 4, floor, ColorUtil.withAlpha(Theme.accent(), 48));
      if (!this.dragging) {
         this.yaw = this.yaw + this.autoSpin * 0.35F;
      }

      AvatarRenderState s = this.previewState();
      int size = (int)(Math.min((x2 - x1) / 2.9F, (floor - y1 - 26) / 2.35F) * this.zoom);
      Quaternionf rot = new Quaternionf().rotateZ((float) Math.PI);
      Quaternionf cam = new Quaternionf().rotateX((float)Math.toRadians(this.pitch));
      rot.mul(cam);
      ctx.entity(s, size, new Vector3f(0.0F, s.boundingBoxHeight / 2.0F + 0.0625F, 0.0F), rot, cam, x1 + 2, y1 + 24, x2 - 2, floor + 4);
      this.hide.label(Wardrobe.hidden() ? "Hidden in game (click to show)" : "Hide my cosmetics in game");
      this.hide.render(ctx, x1 + 6, y1 + 6, Math.min(x2 - x1 - 12, Fonts.width(this.hide.label()) + 16), 16, mx, my);
      String hint = "Drag to spin  -  scroll to zoom";
      Fonts.draw(ctx, hint, x1 + 10, y1 + 27, Theme.TEXT_DIM, false);
      int bw = (x2 - x1 - 12 - 8) / 3;
      int oy = y2 - 46;

      for (int i = 0; i < this.outfits.length; i++) {
         this.outfits[i].label((Wardrobe.hasOutfit(i) ? "" : "+ ") + "Outfit " + (i + 1));
         this.outfits[i].render(ctx, x1 + 6 + i * (bw + 4), oy, bw, 18, mx, my);
         if (this.outfits[i].isHovered(mx, my)) {
            String sum = Wardrobe.hasOutfit(i) ? Wardrobe.outfitSummary(i) : "Right-click to save what you're wearing";
            Fonts.drawCentered(ctx, Fonts.trim(sum, x2 - x1 - 16), cx, oy - 12, -1906960, false);
         }
      }

      int cw = (x2 - x1 - 12 - 8) / 3;
      String mode = new String[]{"Moving", "Folded", "Spread"}[Wardrobe.previewWings];
      // narrow panel: drop the "Wings:" prefix rather than cutting the mode off
      this.wingsMode.label(Fonts.width("Wings: " + mode) + 10 > cw ? mode + " wings" : "Wings: " + mode);
      this.wingsMode.render(ctx, x1 + 6, y2 - 24, cw, 18, mx, my);
      this.resetView.render(ctx, x1 + 10 + cw, y2 - 24, cw, 18, mx, my);
      this.random.render(ctx, x1 + 14 + cw * 2, y2 - 24, cw, 18, mx, my);
   }

   private AvatarRenderState previewState() {
      AvatarRenderState s = new AvatarRenderState();
      s.entityType = EntityTypes.PLAYER;
      s.id = -735412;
      s.skin = this.skin();
      s.ageInTicks = (float)(System.currentTimeMillis() % 3600000L) / 50.0F;
      s.bodyRot = 180.0F + this.yaw;
      s.yRot = 0.0F;
      s.xRot = 0.0F;
      s.scale = 1.0F;
      s.ageScale = 1.0F;
      s.boundingBoxWidth = 0.6F;
      s.boundingBoxHeight = 1.8F;
      s.eyeHeight = 1.62F;
      s.pose = Pose.STANDING;
      s.lightCoords = 15728880;
      s.showHat = s.showJacket = s.showLeftPants = s.showRightPants = s.showLeftSleeve = s.showRightSleeve = true;
      String cape = Wardrobe.shown(Catalog.Category.CAPES, true);
      Catalog.Item capeItem = Catalog.byId(cape);
      if (capeItem != null && capeItem.classicCape != null) {
         Texture tex = new ResourceTexture(
            Identifier.fromNamespaceAndPath("nightshade", "cape/" + capeItem.classicCape.toLowerCase(Locale.ROOT)), Cosmetics.capeTexture(capeItem.classicCape)
         );
         s.skin = new PlayerSkin(s.skin.body(), tex, s.skin.elytra(), s.skin.model(), s.skin.secure());
         s.showCape = true;
         s.capeLean = 6.0F;
      }

      return s;
   }

   private PlayerSkin skin() {
      if (this.minecraft.player != null) {
         return LocalSkin.apply(this.minecraft.player.getSkin());
      } else {
         try {
            return LocalSkin.apply(NightshadeClient.client().accounts().skin(NightshadeClient.client().accounts().active()));
         } catch (RuntimeException var2) {
            return DefaultPlayerSkin.get(this.minecraft.getUser().getProfileId());
         }
      }
   }

   private int cols() {
      return Math.max(3, (this.gx2() - this.gx1()) / 80);
   }

   private int maxScroll() {
      if (this.shopTab) {
         return Math.max(0, this.shopContent - (this.height - 36 - 102));
      } else {
         int cols = this.cols();
         int rows = (this.visibleItems().size() + cols - 1) / cols;
         return Math.max(0, rows * 70 - 6 - (this.height - 36 - 122));
      }
   }

   private int tabPad() {
      int n = Catalog.Category.values().length + 2 + (OwnerKey.present() ? 1 : 0);
      int text = Fonts.width("Shop") + Fonts.width("Skins") + (OwnerKey.present() ? Fonts.width("Owner") : 0);

      for (Catalog.Category c : Catalog.Category.values()) {
         text += Fonts.width(c.title);
      }

      return Math.max(6, Math.min(20, (this.gx2() - this.gx1() - text - 4 * (n - 1)) / n));
   }

   private int filterTier() {
      int room = this.gx2() - this.gx1();

      for (int tier = 0; tier < FILTER_LABELS.length; tier++) {
         int need = Fonts.width(tier == 0 ? "Sort: " + SORTS[this.sort] : SORTS[this.sort]) + 16 + 6;

         for (String f : FILTER_LABELS[tier]) {
            need += Fonts.width(f) + (tier == 0 ? 18 : 6) + 4;
         }

         if (need <= room) {
            return tier;
         }
      }

      return FILTER_LABELS.length - 1;
   }

   private boolean compactFilters() {
      return this.filterTier() > 0;
   }

   private int chipPad() {
      int text = 0;

      for (int i = 0; i < FILTERS.length; i++) {
         text += Fonts.width(this.filterLabel(i));
      }

      int avail = this.gx2() - this.gx1() - (Fonts.width(this.sortLabel()) + 16) - 6 - 4 * (FILTERS.length - 1);
      return Math.max(4, Math.min(14, (avail - text) / FILTERS.length));
   }

   private String filterLabel(int i) {
      int tier = this.filterTier();
      return tier == 0 ? FILTERS[i] : FILTER_LABELS[tier][i];
   }

   private String sortLabel() {
      return this.compactFilters() ? SORTS[this.sort] : "Sort: " + SORTS[this.sort];
   }

   private void drawItems(GuiGraphicsExtractor ctx, int mx, int my) {
      int x1 = this.gx1();
      int x2 = this.gx2();
      int y = 40;
      int w = Fonts.width("Shop") + this.tabPad();
      boolean hov = mx >= x1 && mx < x1 + w && my >= y && my < y + 18;
      RenderUtil.roundedRect(ctx, x1, y, x1 + w, y + 18, 6, this.shopTab ? -14249 : (hov ? -11913454 : -12965360));
      Fonts.draw(ctx, "Shop", x1 + this.tabPad() / 2, y + 5, this.shopTab ? -15594206 : -14249, false);
      int tx = x1 + w + 4;

      for (Catalog.Category c : Catalog.Category.values()) {
         int wx = Fonts.width(c.title) + this.tabPad();
         boolean on = !this.shopTab && c == this.tab;
         boolean hovx = mx >= tx && mx < tx + wx && my >= y && my < y + 18;
         RenderUtil.roundedRect(ctx, tx, y, tx + wx, y + 18, 6, on ? -1251081 : (hovx ? Theme.PANEL_HOVER : Theme.PANEL));
         Fonts.draw(ctx, c.title, tx + this.tabPad() / 2, y + 5, on ? -15594206 : -1906960, false);
         tx += wx + 4;
      }

      w = Fonts.width("Skins") + this.tabPad();
      hov = mx >= tx && mx < tx + w && my >= y && my < y + 18;
      RenderUtil.roundedRect(ctx, tx, y, tx + w, y + 18, 6, hov ? Theme.PANEL_HOVER : Theme.PANEL);
      RenderUtil.roundedOutline(ctx, tx, y, tx + w, y + 18, 6, ColorUtil.withAlpha(Theme.accent(), 144));
      Fonts.draw(ctx, "Skins", tx + this.tabPad() / 2, y + 5, Theme.accentLight(), false);
      tx += w + 4;
      if (OwnerKey.present()) {
         w = Fonts.width("Owner") + this.tabPad();
         RenderUtil.roundedRect(ctx, tx, y, tx + w, y + 18, 6, -12965360);
         Fonts.draw(ctx, "Owner", tx + this.tabPad() / 2, y + 5, -14249, false);
      }

      y += 28;
      Catalog.Item s = this.selected;
      if (this.shopTab && this.bundlePicked) {
         this.drawBundleDetail(ctx, mx, my, x1, x2, y);
         this.drawShop(ctx, mx, my, x1, x2);
      } else {
         int avail = x2 - 112 - x1;
         int tw = Fonts.width(s.tier.title) + 12;
         boolean tag = Fonts.width(s.name) + 8 + tw <= avail;
         String name = Fonts.trim(s.name, tag ? avail - tw - 8 : avail);
         Fonts.draw(ctx, name, x1, y, -1, true);
         if (tag) {
            int tagX = x1 + Fonts.width(name) + 8;
            RenderUtil.roundedRect(ctx, tagX, y - 2, tagX + tw, y + 10, 5, ColorUtil.withAlpha(Theme.PANEL, 255));
            Fonts.draw(ctx, s.tier.title, tagX + 6, y, tierColor(s.tier), false);
         }

         Fonts.draw(ctx, Fonts.trim(s.description, x2 - x1 - 120), x1, y + 13, Theme.TEXT_DIM, false);
         boolean owned = Wardrobe.owns(s);
         boolean worn = s.id.equals(Wardrobe.equipped(s.category));
         if (worn) {
            this.action.label("Take off");
         } else if (owned) {
            this.action.label("Equip");
         } else if (!Shop.available(s)) {
            this.action.label("Not in shop");
         } else {
            this.action.label("Unlock " + String.format("%,d", Shop.price(s)));
         }

         this.action.enabled(owned || Shop.available(s));
         this.action.render(ctx, x2 - 104, y - 2, 104, 20, mx, my);
         if (!owned && !Shop.available(s)) {
            int dd = Shop.daysUntilBack(s);
            String when = s.limited()
               ? "Limited - no longer available"
               : (dd == 1 ? "Back tomorrow" : (dd > 1 ? "Back in " + dd + " days" : "Not in the shop"));
            Fonts.draw(ctx, Fonts.trim(when, x2 - x1), x2 - Math.min(Fonts.width(when), x2 - x1), y + 22, Theme.TEXT_DIM, false);
         } else if (s.limited()) {
            String lim = owned ? "Limited  ·  " + s.limitedTag : "Limited  ·  ends in " + Shop.format(Shop.millisLeft(s));
            Fonts.draw(ctx, Fonts.trim(lim, x2 - x1), x2 - Math.min(Fonts.width(lim), x2 - x1), y + 22, -8399873, false);
         } else if (!owned && Shop.discount(s) > 0) {
            String deal = Shop.discount(s) + "% off - was " + String.format("%,d", s.price);
            Fonts.draw(ctx, deal, x2 - Fonts.width(deal), y + 22, -6301520, false);
         } else if (!owned && Wardrobe.points() < Shop.price(s)) {
            String need = String.format("About %.0f more hours of play", Math.ceil(Wardrobe.hoursNeeded(s)));
            Fonts.draw(ctx, need, x2 - Fonts.width(need), y + 22, Theme.TEXT_DIM, false);
         }

         if (this.shopTab) {
            this.drawShop(ctx, mx, my, x1, x2);
         } else {
            int fy = 102;
            int fx = x1;

            for (int i = 0; i < FILTERS.length; i++) {
               int wx = Fonts.width(this.filterLabel(i)) + this.chipPad();
               boolean on = i == this.filter;
               boolean hovx = mx >= fx && mx < fx + wx && my >= fy && my < fy + 14;
               RenderUtil.roundedRect(
                  ctx, fx, fy, fx + wx, fy + 14, 6, on ? ColorUtil.withAlpha(Theme.accent(), 192) : (hovx ? Theme.PANEL_HOVER : Theme.PANEL)
               );
               Fonts.draw(ctx, this.filterLabel(i), fx + this.chipPad() / 2, fy + 3, on ? -1 : Theme.TEXT_DIM, false);
               fx += wx + 4;
            }

            if (this.shopTab) {
               String reset = "New in " + Shop.format(Shop.millisToDailyReset());
               Fonts.draw(ctx, reset, x2 - Fonts.width(reset), fy + 3, -14249, false);
            } else {
               this.sortButton.label(this.sortLabel());
               int sw = Fonts.width(this.sortButton.label()) + 16;
               this.sortButton.render(ctx, x2 - sw, fy - 1, sw, 16, mx, my);
            }

            List<Catalog.Item> items = this.visibleItems();
            int cols = this.cols();
            int gap = 6;
            int cw = (x2 - x1 - gap * (cols - 1)) / cols;
            int ch = 64;
            this.scrollTarget = Math.max(0.0F, Math.min((float)this.maxScroll(), this.scrollTarget));
            this.scroll = this.scroll + (this.scrollTarget - this.scroll) * 0.35F;
            int top = 122;
            int bottom = this.height - 36;
            if (items.isEmpty()) {
               String msg = this.shopTab
                  ? "You own everything in the shop today - check back tomorrow"
                  : (this.filter == 1 ? "No favourites yet - click the star on an item" : "No " + this.tab.title.toLowerCase(Locale.ROOT) + " yet");
               Fonts.drawCentered(ctx, Fonts.trim(msg, x2 - x1 - 8), (x1 + x2) / 2, top + 30, Theme.TEXT_DIM, false);
               if (!this.shopTab && this.filter == 0) {
                  Fonts.drawCentered(ctx, Fonts.trim("Get them in the Shop", x2 - x1 - 8), (x1 + x2) / 2, top + 30 + Fonts.height() + 3, Theme.TEXT_DIM, false);
               }
            } else {
               ctx.enableScissor(x1 - 2, top, x2 + 2, bottom);
               long now = System.currentTimeMillis();

               for (int i = 0; i < items.size(); i++) {
                  Catalog.Item it = items.get(i);
                  int cx = x1 + i % cols * (cw + gap);
                  int cy = top + i / cols * (ch + gap) - Math.round(this.scroll);
                  if (cy + ch >= top && cy <= bottom) {
                     boolean sel = it == this.selected;
                     boolean hovx = mx >= cx && mx < cx + cw && my >= Math.max(cy, top) && my < Math.min(cy + ch, bottom);
                     RenderUtil.roundedRect(ctx, cx, cy, cx + cw, cy + ch, 8, sel ? Theme.SELECTED : (hovx ? Theme.PANEL_HOVER : Theme.PANEL));
                     int outline = sel ? Theme.accentLight() : (it.tier == Catalog.Tier.MYTHIC ? mythic(now, i) : 654311423);
                     RenderUtil.roundedOutline(ctx, cx, cy, cx + cw, cy + ch, 8, outline);
                     this.thumbnail(ctx, it, cx + 4, cy + 4, cw - 8, ch - 28);
                     ctx.fill(cx + 8, cy + ch - 3, cx + cw - 8, cy + ch - 1, tierColor(it.tier));
                     Fonts.drawCentered(ctx, Fonts.trim(it.name, cw - 6), cx + cw / 2, cy + ch - 24, -1906960, false);
                     String label;
                     int lc;
                     if (it.id.equals(Wardrobe.equipped(it.category))) {
                        label = "Equipped";
                        lc = Theme.accentLight();
                     } else if (Wardrobe.owns(it)) {
                        label = it.free() ? "Free" : "Owned";
                        lc = -6301520;
                     } else if (!Shop.available(it)) {
                        label = backShort(it);
                        lc = Theme.TEXT_DIM;
                     } else {
                        label = String.format("%,d", Shop.price(it));
                        lc = -14249;
                     }

                     int off = Wardrobe.owns(it) ? 0 : Shop.discount(it);
                     String badge = off > 0 ? "-" + off + "%" : (this.shopTab && Shop.weeklyPick(it) ? "Weekly" : null);
                     if (badge != null) {
                        int bw = Fonts.width(badge) + 6;
                        RenderUtil.roundedRect(ctx, cx + 3, cy + 3, cx + 3 + bw, cy + 14, 4, off >= 40 ? -14249 : (off > 0 ? -13722262 : -9811264));
                        Fonts.draw(ctx, badge, cx + 6, cy + 5, off >= 40 ? -15594206 : -1, false);
                     }

                     Fonts.drawCentered(ctx, label, cx + cw / 2, cy + ch - 6 - Fonts.height(), lc, false);
                     boolean fav = Wardrobe.favourite(it);
                     if (fav || hovx) {
                        star(ctx, cx + cw - 14, cy + 4, fav ? -14249 : -2130706433);
                     }
                  }
               }

               ctx.disableScissor();
               int max = this.maxScroll();
               if (max > 0) {
                  int track = bottom - top;
                  int bar = Math.max(20, track * track / (track + max));
                  int by = top + Math.round((track - bar) * (this.scroll / max));
                  ctx.fill(x2 + 4, by, x2 + 6, by + bar, ColorUtil.withAlpha(Theme.accentLight(), 160));
               }
            }
         }
      }
   }

   private void drawShop(GuiGraphicsExtractor ctx, int mx, int my, int x1, int x2) {
      this.shopHits.clear();
      int top = 102;
      int bottom = this.height - 36;
      this.scrollTarget = Math.max(0.0F, Math.min((float)this.maxScroll(), this.scrollTarget));
      this.scroll = this.scroll + (this.scrollTarget - this.scroll) * 0.35F;
      long now = System.currentTimeMillis();
      ctx.enableScissor(x1 - 2, top, x2 + 4, bottom);
      int y = top - Math.round(this.scroll);
      Fonts.draw(ctx, "Today's shop", x1, y + 3, -14249, false);
      String when = "Daily items " + Shop.format(Shop.millisToDailyReset()) + "  ·  Weekly " + Shop.format(Shop.millisToWeeklyReset());
      int room = x2 - x1 - Fonts.width("Today's shop") - 10;
      String shown = Fonts.width(when) <= room ? when : Fonts.trim("New items in " + Shop.format(Shop.millisToDailyReset()), room);
      Fonts.draw(ctx, shown, x2 - Fonts.width(shown), y + 3, Theme.TEXT_DIM, false);
      y += 16;
      List<Catalog.Item> lim = Shop.limitedAndNew();
      if (!lim.isEmpty()) {
         Catalog.Item first = lim.get(0);
         String head = first.limited() ? "LIMITED  ·  " + first.limitedTag : "NEW";
         Fonts.draw(ctx, head, x1, y, -8399873, false);
         if (first.limited()) {
            String ends = "ends in " + Shop.format(Shop.millisLeft(first));
            Fonts.draw(ctx, ends, x2 - Fonts.width(ends), y, Theme.TEXT_DIM, false);
         }

         y += 12;
         int gap = 6;
         int cols = Math.max(2, Math.min(lim.size(), (x2 - x1 + gap) / (96 + gap)));
         int cw = (x2 - x1 - gap * (cols - 1)) / cols;
         int ch = 96;

         for (int i = 0; i < lim.size(); i++) {
            int cx = x1 + i % cols * (cw + gap);
            int cy = y + i / cols * (ch + gap);
            this.shopCard(ctx, lim.get(i), cx, cy, cx + cw, cy + ch, mx, my, top, bottom, null, now);
         }

         y += (lim.size() + cols - 1) / cols * (ch + gap) + 8;
      }

      Catalog.Item featured = Shop.featured();
      if (featured != null) {
         this.shopCard(ctx, featured, x1, y, x2, y + 80, mx, my, top, bottom, "FEATURED DEAL", now);
         y += 88;
      }

      Catalog.Item flash = Shop.flash();
      if (flash != null) {
         String ends = "FLASH DEAL  ·  ends in " + Shop.format(Shop.millisToFlashEnd());
         this.shopCard(ctx, flash, x1, y, x2, y + 62, mx, my, top, bottom, ends, now);
         y += 74;
      }

      List<Catalog.Item> daily = Shop.daily();
      if (daily.size() > 1) {
         Fonts.draw(ctx, "Today", x1, y, -1906960, false);
         y += 12;
         int n = daily.size() - 1;
         int gap = 6;
         int cols = Math.max(2, Math.min(n, (x2 - x1 + gap) / (96 + gap)));
         int cw = (x2 - x1 - gap * (cols - 1)) / cols;
         int ch = 96;

         for (int i = 0; i < n; i++) {
            int cx = x1 + i % cols * (cw + gap);
            int cy = y + i / cols * (ch + gap);
            this.shopCard(ctx, daily.get(i + 1), cx, cy, cx + cw, cy + ch, mx, my, top, bottom, null, now);
         }

         y += (n + cols - 1) / cols * (ch + gap) + 6;
      }

      List<Catalog.Item> weekly = Shop.weekly();
      if (!weekly.isEmpty()) {
         Fonts.draw(ctx, "This week", x1, y, -1906960, false);
         y += 12;
         boolean side = x2 - x1 >= 300;
         int gap = 6;
         int cw = side ? (x2 - x1 - gap) / 2 : x2 - x1;
         int ch = 68;

         for (int i = 0; i < weekly.size(); i++) {
            int cx = side ? x1 + i % 2 * (cw + gap) : x1;
            int cy = side ? y + i / 2 * (ch + gap) : y + i * (ch + gap);
            this.shopCard(ctx, weekly.get(i), cx, cy, cx + cw, cy + ch, mx, my, top, bottom, "WEEKLY PICK", now);
         }

         y += (side ? (weekly.size() + 1) / 2 : weekly.size()) * (ch + gap);
      }

      List<Catalog.Item> bundle = Shop.bundle();
      if (!bundle.isEmpty()) {
         y += 6;
         Fonts.draw(ctx, "Weekly bundle", x1, y, -1906960, false);
         y += 12;
         this.bundleCard(ctx, bundle, x1, y, x2, y + 60, mx, my, top, bottom);
         y += 70;
      }

      Catalog.Item next = Shop.tomorrowsFeatured();
      if (next != null) {
         String tease = "Tomorrow's deal: a " + next.tier.title + " item from " + next.category.title + " - 40% off";
         Fonts.draw(ctx, Fonts.trim(tease, x2 - x1), x1, y, Theme.TEXT_DIM, false);
         y += 14;
      }

      ctx.disableScissor();
      this.shopContent = y + Math.round(this.scroll) - top;
      int max = this.maxScroll();
      if (max > 0) {
         int track = bottom - top;
         int bar = Math.max(20, track * track / (track + max));
         int by = top + Math.round((track - bar) * (this.scroll / max));
         ctx.fill(x2 + 4, by, x2 + 6, by + bar, ColorUtil.withAlpha(Theme.accentLight(), 160));
      }
   }

   private void shopCard(GuiGraphicsExtractor ctx, Catalog.Item it, int x1, int y1, int x2, int y2, int mx, int my, int top, int bottom, String label, long now) {
      if (y2 >= top && y1 <= bottom) {
         boolean owned = Wardrobe.owns(it);
         boolean sel = it == this.selected;
         boolean hov = mx >= x1 && mx < x2 && my >= Math.max(y1, top) && my < Math.min(y2, bottom);
         boolean featured = it == Shop.featured();
         int bg = featured ? (hov ? -12964334 : -13884656) : (sel ? Theme.SELECTED : (hov ? Theme.PANEL_HOVER : Theme.PANEL));
         RenderUtil.roundedRect(ctx, x1, y1, x2, y2, 9, bg);
         if (featured) {
            RenderUtil.horizontalGradient(ctx, x1 + 8, y1 + 1, x2 - 8, y1 + 2, 16762967, -1593849769);
         }

         int outline = sel
            ? Theme.accentLight()
            : (
               featured
                  ? -14249
                  : (
                     it.limited()
                        ? -8399873
                        : (it.tier == Catalog.Tier.MYTHIC ? mythic(now, 3) : (it.tier == Catalog.Tier.LEGENDARY ? -1056978857 : 654311423))
                  )
            );
         RenderUtil.roundedOutline(ctx, x1, y1, x2, y2, 9, outline);
         int w = x2 - x1;
         int h = y2 - y1;
         boolean wide = w > h * 2;
         if (wide) {
            int ts = h - 10;
            int tsw = ts * 4 / 3; // the icons are 4:3, so the preview gets the width it needs
            RenderUtil.roundedRect(ctx, x1 + 5, y1 + 5, x1 + 5 + tsw, y1 + 5 + ts, 6, 1073741824);
            this.thumbnail(ctx, it, x1 + 7, y1 + 7, tsw - 4, ts - 4);
            int tx = x1 + tsw + 14;
            int tw = x2 - 8 - tx;
            int ty = y1 + 7;
            if (label != null) {
               Fonts.draw(ctx, label, tx, ty, featured ? -14249 : -4745985, false);
               ty += 11;
            }

            Fonts.draw(ctx, Fonts.trim(it.name, tw - 46), tx, ty, -1, true);
            String tier = it.tier.title;
            Fonts.draw(ctx, tier, Math.min(tx + Fonts.width(it.name) + 6, x2 - 8 - Fonts.width(tier)), ty, tierColor(it.tier), false);
            ty += 11;
            if (featured && h >= 60) {
               Fonts.draw(ctx, Fonts.trim(it.description, tw), tx, ty, Theme.TEXT_DIM, false);
            }

            price(ctx, it, tx, y2 - 14, false);
         } else {
            this.thumbnail(ctx, it, x1 + 3, y1 + 3, w - 6, h - 30);
            Fonts.drawCentered(ctx, Fonts.trim(it.name, w - 6), (x1 + x2) / 2, y2 - 26, -1906960, false);
            price(ctx, it, (x1 + x2) / 2, y2 - 14, true);
            ctx.fill(x1 + 9, y2 - 3, x2 - 9, y2 - 1, tierColor(it.tier));
         }

         int off = owned ? 0 : Shop.discount(it);
         if (off > 0) {
            String r = "-" + off + "%";
            int rw = Fonts.width(r) + 8;
            RenderUtil.roundedRect(ctx, x2 - rw - 4, y1 + 4, x2 - 4, y1 + 15, 5, off >= 40 ? -14249 : -13722262);
            Fonts.draw(ctx, r, x2 - rw, y1 + 6, off >= 40 ? -15594206 : -1, false);
         }

         if (it.limited() || it.remote && it.added > 0L && now - it.added < 604800000L) {
            String r = it.limited() ? "LIMITED" : "NEW";
            int rw = Fonts.width(r) + 8;
            RenderUtil.roundedRect(ctx, x2 - rw - 4, y1 + 4, x2 - 4, y1 + 15, 5, -8399873);
            Fonts.draw(ctx, r, x2 - rw, y1 + 6, -16049618, false);
         }

         if (Wardrobe.favourite(it)) {
            star(ctx, x1 + 5, y1 + 5, -14249);
         }

         this.shopHits.add(new Object[]{new int[]{x1, Math.max(y1, top), x2, Math.min(y2, bottom)}, it});
      }
   }

   private void drawBundleDetail(GuiGraphicsExtractor ctx, int mx, int my, int x1, int x2, int y) {
      List<Catalog.Item> items = Shop.bundle();
      Fonts.draw(ctx, "Weekly bundle", x1, y, -1, true);
      int tagX = x1 + Fonts.width("Weekly bundle") + 8;
      String tag = "30% off";
      RenderUtil.roundedRect(ctx, tagX, y - 2, tagX + Fonts.width(tag) + 12, y + 10, 5, -13722262);
      Fonts.draw(ctx, tag, tagX + 6, y, -1, false);
      StringBuilder names = new StringBuilder();

      for (Catalog.Item i : items) {
         names.append(names.length() == 0 ? "" : ", ").append(i.name).append(Wardrobe.owns(i) ? " (owned)" : "");
      }

      Fonts.draw(ctx, Fonts.trim(names.toString(), x2 - x1 - 120), x1, y + 13, Theme.TEXT_DIM, false);
      boolean all = items.stream().allMatch(Wardrobe::owns);
      int price = Shop.bundlePrice(Wardrobe::owns);
      this.action.label(all ? "Bundle owned" : "Buy bundle " + String.format("%,d", price));
      this.action.enabled(!all);
      this.action.render(ctx, x2 - 104, y - 2, 104, 20, mx, my);
      if (!all) {
         String was = "Ends in " + Shop.format(Shop.millisToWeeklyReset()) + " - was " + String.format("%,d", Shop.bundleFullPrice(Wardrobe::owns));
         Fonts.draw(ctx, was, x2 - Fonts.width(was), y + 22, -6301520, false);
      }
   }

   private void bundleCard(GuiGraphicsExtractor ctx, List<Catalog.Item> items, int x1, int y1, int x2, int y2, int mx, int my, int top, int bottom) {
      if (y2 >= top && y1 <= bottom) {
         boolean hov = mx >= x1 && mx < x2 && my >= Math.max(y1, top) && my < Math.min(y2, bottom);
         RenderUtil.roundedRect(ctx, x1, y1, x2, y2, 9, this.bundlePicked ? Theme.SELECTED : (hov ? Theme.PANEL_HOVER : Theme.PANEL));
         RenderUtil.roundedOutline(ctx, x1, y1, x2, y2, 9, this.bundlePicked ? Theme.accentLight() : -1070686870);
         int ts = y2 - y1 - 12;

         for (int i = 0; i < items.size(); i++) {
            int tx = x1 + 6 + i * (ts + 4);
            RenderUtil.roundedRect(ctx, tx, y1 + 6, tx + ts, y1 + 6 + ts, 6, 1073741824);
            this.thumbnail(ctx, items.get(i), tx + 2, y1 + 8, ts - 4, ts - 4);
            if (Wardrobe.owns(items.get(i))) {
               Fonts.draw(ctx, "✔", tx + ts - 9, y1 + 8, -6301520, true);
            }
         }

         int tx = x1 + 6 + items.size() * (ts + 4) + 4;
         Fonts.draw(ctx, "BUNDLE  ·  30% OFF", tx, y1 + 8, -8396624, false);
         Fonts.draw(
            ctx,
            Fonts.trim(
               items.size()
                  + " items: "
                  + items.get(0).category.title
                  + ", "
                  + (items.size() > 1 ? items.get(1).category.title : "")
                  + (items.size() > 2 ? ", " + items.get(2).category.title : ""),
               x2 - 8 - tx
            ),
            tx,
            y1 + 20,
            -1906960,
            false
         );
         if (items.stream().allMatch(Wardrobe::owns)) {
            Fonts.draw(ctx, "Owned", tx, y2 - 14, -6301520, false);
         } else {
            String was = String.format("%,d", Shop.bundleFullPrice(Wardrobe::owns));
            Fonts.draw(ctx, was, tx, y2 - 14, Theme.TEXT_DIM, false);
            ctx.fill(tx - 1, y2 - 11, tx + Fonts.width(was), y2 - 10, Theme.TEXT_DIM);
            Fonts.draw(ctx, String.format("%,d", Shop.bundlePrice(Wardrobe::owns)), tx + Fonts.width(was) + 5, y2 - 14, -14249, false);
         }

         this.shopHits.add(new Object[]{new int[]{x1, Math.max(y1, top), x2, Math.min(y2, bottom)}, null});
      }
   }

   private static String backIn(Catalog.Item it) {
      if (it.limited()) {
         return "it was a limited item and is no longer available";
      } else {
         int d = Shop.daysUntilBack(it);
         return d == 1 ? "it's back in the shop tomorrow" : (d > 1 ? "it's back in the shop in " + d + " days" : "it comes back in a later rotation");
      }
   }

   private static String backShort(Catalog.Item it) {
      if (it.limited()) {
         return "Ended";
      } else {
         int d = Shop.daysUntilBack(it);
         return d == 1 ? "Back tomorrow" : (d > 1 ? "Back in " + d + "d" : "Not in shop");
      }
   }

   private static void price(GuiGraphicsExtractor ctx, Catalog.Item it, int x, int y, boolean centred) {
      if (Wardrobe.owns(it)) {
         String o = it.id.equals(Wardrobe.equipped(it.category)) ? "Equipped" : "Owned";
         int ox = centred ? x - Fonts.width(o) / 2 : x;
         Fonts.draw(ctx, o, ox, y, o.equals("Equipped") ? Theme.accentLight() : -6301520, false);
      } else {
         String now = String.format("%,d", Shop.price(it));
         String was = Shop.discount(it) > 0 ? String.format("%,d", it.price) : null;
         int total = Fonts.width(now) + (was == null ? 0 : Fonts.width(was) + 5);
         int px = centred ? x - total / 2 : x;
         if (was != null) {
            Fonts.draw(ctx, was, px, y, Theme.TEXT_DIM, false);
            ctx.fill(px - 1, y + 3, px + Fonts.width(was), y + 4, Theme.TEXT_DIM);
            px += Fonts.width(was) + 5;
         }

         Fonts.draw(ctx, now, px, y, -14249, false);
      }
   }

   private static int mythic(long now, int i) {
      float h = ((float)(now % 4000L) / 4000.0F + i * 0.07F) % 1.0F;
      return 0xFF000000 | Color.HSBtoRGB(h, 0.55F, 1.0F) & 16777215;
   }

   private static int tierColor(Catalog.Tier t) {
      return t == Catalog.Tier.MYTHIC ? mythic(System.currentTimeMillis(), 0) : t.color;
   }

   private void thumbnail(GuiGraphicsExtractor ctx, Catalog.Item it, int x, int y, int w, int h) {
      if (it.id.startsWith("cape_") && FlatCape.has(it.id.substring(5))) {
         int cw = Math.min(w, h * 10 / 17);
         int ch2 = cw * 17 / 10;
         int cx = x + (w - cw) / 2;
         int cy = y + (h - ch2) / 2;
         ctx.blit(GuiPipeline.TEXTURED, FlatCape.texture(it.id.substring(5)), cx, cy, 0.0F, 0.0F, cw, ch2, 240, 408, 320, 416);
      } else {
         Identifier thumb = Thumbnails.get(it);
         if (thumb != null) {
            int tw = 128;
            int th = 96;
            float sc = Math.min((float)w / tw, (float)h / th);
            int dw = Math.round(tw * sc);
            int dh = Math.round(th * sc);
            ctx.blit(GuiPipeline.TEXTURED, thumb, x + (w - dw) / 2, y + (h - dh) / 2, 0.0F, 0.0F, dw, dh, tw, th, tw, th);
         } else {
            if (it.classicCape != null) {
               int cw = Math.min(w, h * 10 / 16);
               int ch2 = cw * 16 / 10;
               int cx = x + (w - cw) / 2;
               int cy = y + (h - ch2) / 2;
               ctx.blit(GuiPipeline.TEXTURED, Cosmetics.capeTexture(it.classicCape), cx, cy, 1.0F, 1.0F, cw, ch2, 10, 16, 64, 32);
            } else {
               int[] cols = CosmeticLayer.auraColors(it.id);
               double t = System.currentTimeMillis() / 900.0;

               for (int i = 0; i < 12; i++) {
                  double a = i * 0.52 + t * (i % 2 == 0 ? 1.0 : -0.7);
                  int sx = x + w / 2 + (int)(Math.cos(a) * w * 0.3);
                  int sy = y + h / 2 + (int)(Math.sin(a * 1.3) * h * 0.32);
                  int sz = 2 + (i % 3 == 0 ? 1 : 0);
                  ctx.fill(sx, sy, sx + sz, sy + sz, cols[i % cols.length]);
               }
            }
         }
      }
   }

   private void drawPoints(GuiGraphicsExtractor ctx, int mx, int my, float delta) {
      int x1 = this.gx1();
      this.pointsScroll = Math.max(0.0, Math.min((double)this.pointsMaxScroll, this.pointsScroll));
      int clipTop = 40;
      int clipBottom = this.pointsClipBottom();
      ctx.enableScissor(x1 - 4, clipTop, this.width, clipBottom);
      int y = 44 - (int)this.pointsScroll;
      Fonts.draw(ctx, "Points", x1, y, -1, true);
      y += 16;
      long mins = Wardrobe.activeMinutes();
      String[][] stats = new String[][]{
         {"Your points", String.format("%,d", Wardrobe.points())},
         {"Played with Nightshade", mins / 60L + "h " + mins % 60L + "m"},
         {"Daily streak", "Day " + Wardrobe.streak() + " of 7  (+" + Wardrobe.dailyBonus(Wardrobe.streak() + 1) + " tomorrow)"},
         {"Weekly goal", Wardrobe.weekGoalDone() ? "Done! +250 earned" : Wardrobe.weekMinutes() / 60 + "h " + Wardrobe.weekMinutes() % 60 + "m of 5h  (+250)"},
         {"Playing together today", "+" + CloudSync.togetherToday() + " of " + CloudSync.togetherMax()},
         {"Friends invited", CloudSync.invitesJoined() + "  (" + CloudSync.invitesPaid() + " of " + CloudSync.invitesMax() + " paid)"}
      };

      for (String[] st : stats) {
         Fonts.draw(ctx, Fonts.trim(st[0], this.gx2() - x1 - Fonts.width(st[1]) - 8), x1, y, Theme.TEXT_DIM, false);
         Fonts.draw(ctx, st[1], this.gx2() - Fonts.width(st[1]), y, -1, false);
         y += 12;
      }

      y += 8;
      Fonts.draw(ctx, "This week's challenges", x1, y, -1, false);
      String reset = "New in " + Shop.format(Shop.millisToWeeklyReset());
      Fonts.draw(ctx, reset, this.gx2() - Fonts.width(reset), y, Theme.TEXT_DIM, false);
      y += 13;

      for (Challenges.Challenge c : Challenges.thisWeek()) {
         int have = Challenges.progress(c);
         boolean done = Challenges.claimed(c);
         String right = done ? "Done  +" + c.points() : String.format("%,d / %,d", have, c.target()) + (c.unit().isEmpty() ? "" : " " + c.unit()) + "  (+" + c.points() + ")";
         Fonts.draw(ctx, Fonts.trim(c.name(), this.gx2() - x1 - Fonts.width(right) - 8), x1, y, done ? Theme.TEXT_DIM : -1906960, false);
         Fonts.draw(ctx, right, this.gx2() - Fonts.width(right), y, done ? -6301520 : -1, false);
         int bw = this.gx2() - x1;
         RenderUtil.roundedRect(ctx, x1, y + 11, x1 + bw, y + 13, 1, ColorUtil.withAlpha(-1, 30));
         RenderUtil.roundedRect(ctx, x1, y + 11, x1 + Math.max(2, (int)((long)bw * have / c.target())), y + 13, 1, done ? -6301520 : Theme.accent());
         y += 18;
      }

      Catalog.Item gift = Challenges.gift();
      if (gift != null) {
         int have = Challenges.giftMinutes();
         boolean done = Challenges.giftClaimed();
         String right = done ? "Yours" : have + " / " + Challenges.GIFT_MINUTES + " min";
         String name = "Free gift: " + gift.name + (done ? "" : " - play " + Challenges.GIFT_MINUTES + " minutes this week");
         Fonts.draw(ctx, Fonts.trim(name, this.gx2() - x1 - Fonts.width(right) - 8), x1, y, done ? Theme.TEXT_DIM : Theme.accentLight(), false);
         Fonts.draw(ctx, right, this.gx2() - Fonts.width(right), y, done ? -6301520 : -1, false);
         int bw = this.gx2() - x1;
         RenderUtil.roundedRect(ctx, x1, y + 11, x1 + bw, y + 13, 1, ColorUtil.withAlpha(-1, 30));
         RenderUtil.roundedRect(ctx, x1, y + 11, x1 + Math.max(2, bw * have / Challenges.GIFT_MINUTES), y + 13, 1, done ? -6301520 : Theme.accentLight());
         y += 18;
      }

      y += 4;
      Fonts.draw(ctx, Fonts.trim(CloudSync.status(), this.gx2() - x1), x1, y, CloudSync.online() ? -6301520 : Theme.TEXT_DIM, false);
      y += 14;
      if (CloudSync.online() && this.codeField != null) {
         this.codeBoxY = y;
         y = this.pointsInput(ctx, "Code", this.codeField, this.redeemButton, y, mx, my, delta);
         if (CloudSync.canBeInvited()) {
            this.inviteBoxY = y;
            y = this.pointsInput(ctx, "Invited by", this.inviteField, this.inviteButton, y, mx, my, delta);
         } else {
            this.inviteBoxY = -100;
            String by = CloudSync.invitedBy();
            if (by != null) {
               Fonts.draw(ctx, "Invited by " + by, x1, y, Theme.TEXT_DIM, false);
               y += 12;
            }
         }

         this.webButton.render(ctx, x1, y, Math.min(this.gx2() - x1, Fonts.width("See your points on the website") + 24), 16, mx, my);
         y += 20;
         String msg = this.pointsMessage;
         if (msg != null) {
            for (String line : wrap(msg, this.gx2() - x1)) {
               Fonts.draw(ctx, line, x1, y, this.pointsMessageColor, false);
               y += 11;
            }

            y++;
         }

         y += 4;
      } else {
         this.codeBoxY = this.inviteBoxY = -100;
         for (String line : wrap("Sign in with a Microsoft account to use codes and friend invites", this.gx2() - x1)) {
            Fonts.draw(ctx, line, x1, y, Theme.TEXT_DIM, false);
            y += 11;
         }

         y += 3;
      }

      String[] rules = new String[]{
         "1 point for every minute you play (60 an hour)",
         "Daily bonus for your first game each day: +25, growing +5 a day of your streak up to +60",
         "+200 for every 7-day streak, +250 for playing 5 hours in a week (Monday to Sunday)",
         "3 new weekly challenges every Monday (UTC), worth 150 to 200 points each - they pay out as soon as you finish",
         "+10 for every 30 minutes on a server with another Nightshade player (up to +60 a day)",
         "Invite friends: when they've played 2 hours you get +300 and they get +150 (up to 10 friends)",
         "Codes: watch the Nightshade Discord for codes worth extra points",
         "Limited items are only for sale until their end date, at their own special price - then they are gone",
         "No points in menus, while paused or after 5 minutes AFK",
         "Common 300 (5 h)  -  Rare 900 (15 h)  -  Legendary 2,500 (40 h)  -  Mythic 6,000 (100 h)",
         "Only what is in the Shop can be bought: new daily items every day (UTC), Legendary and Mythic picks every Monday",
         "Unlocks are yours for good; equipping is free"
      };

      for (String r : rules) {
         for (String line : wrap(r, this.gx2() - x1)) {
            Fonts.draw(ctx, line, x1, y, -1906960, false);
            y += 10;
         }

         y += 2;
      }

      y += 8;
      Fonts.draw(ctx, "Recent", x1, y, -1, false);
      y += 12;
      int shown = 0;

      for (String[] h : Wardrobe.history()) {
         if (++shown > 15) {
            break;
         }

         String amount = "+0".equals(h[1]) ? "" : h[1];
         int dateX = this.gx2() - Fonts.width("-0,000") - 8 - Fonts.width(h[2]);
         boolean dates = dateX - x1 > 110;
         int nameW = (dates ? dateX : this.gx2() - Fonts.width(amount)) - x1 - 8;
         Fonts.draw(ctx, Fonts.trim(Wardrobe.historyLabel(h[0]), nameW), x1, y, -1906960, false);
         if (dates) {
            Fonts.draw(ctx, h[2], dateX, y, Theme.TEXT_DIM, false);
         }

         Fonts.draw(ctx, amount, this.gx2() - Fonts.width(amount), y, h[1].startsWith("+") ? -6301520 : -28765, false);
         y += 11;
      }

      ctx.disableScissor();
      this.pointsMaxScroll = Math.max(0, y + (int)this.pointsScroll + 8 - clipBottom);
      if (this.pointsMaxScroll > 0) {
         int track = clipBottom - clipTop;
         int bar = Math.max(20, track * track / (track + this.pointsMaxScroll));
         int by = clipTop + (int)((track - bar) * (this.pointsScroll / this.pointsMaxScroll));
         RenderUtil.roundedRect(ctx, this.width - 6, by, this.width - 3, by + bar, 1, ColorUtil.withAlpha(Theme.accent(), 144));
      }
   }

   private void drawOwner(GuiGraphicsExtractor ctx, int mx, int my) {
      int x1 = this.gx1();
      int y = 44;
      Fonts.draw(ctx, "Owner tools", x1, y, -14249, true);
      Fonts.draw(ctx, "Only shown because your owner key file is installed.", x1, y + 13, Theme.TEXT_DIM, false);
      y += 32;
      int bw = (this.gx2() - x1 - 12) / 3;

      for (int i = 0; i < this.owner.length; i++) {
         this.owner[i].render(ctx, x1 + i % 3 * (bw + 6), y + i / 3 * 26, bw, 20, mx, my);
      }

      y += 60;
      Fonts.draw(ctx, "Chat commands (never sent to the server):", x1, y, -1906960, false);
      Fonts.draw(ctx, ".ns points add <n>   .ns points set <n>   .ns unlock all", x1, y + 12, Theme.TEXT_DIM, false);
   }

   private void drawConfirm(GuiGraphicsExtractor ctx, int mx, int my) {
      ctx.fill(0, 0, this.width, this.height, -1341849072);
      int w = 230;
      int h = 128;
      int x = (this.width - w) / 2;
      int y = (this.height - h) / 2;
      RenderUtil.roundedRect(ctx, x, y, x + w, y + h, 10, Theme.BACKGROUND | 0xFF000000);
      RenderUtil.roundedOutline(ctx, x, y, x + w, y + h, 10, 1090519039);
      Fonts.drawCentered(ctx, this.confirmBundle ? "Buy the weekly bundle?" : "Unlock " + this.confirm.name + "?", x + w / 2, y + 12, -1, true);
      int cost = this.confirmBundle ? Shop.bundlePrice(Wardrobe::owns) : Shop.price(this.confirm);
      int left = Wardrobe.points() - cost;
      Fonts.draw(ctx, "Your points", x + 16, y + 34, Theme.TEXT_DIM, false);
      Fonts.draw(ctx, String.format("%,d", Wardrobe.points()), x + w - 16 - Fonts.width(String.format("%,d", Wardrobe.points())), y + 34, -1, false);
      Fonts.draw(ctx, "Price", x + 16, y + 46, Theme.TEXT_DIM, false);
      String pr = "- "
         + String.format("%,d", cost)
         + (this.confirmBundle ? "  (30% off)" : (cost < this.confirm.price ? "  (" + Shop.discount(this.confirm) + "% off)" : ""));
      Fonts.draw(ctx, pr, x + w - 16 - Fonts.width(pr), y + 46, -14249, false);
      ctx.fill(x + 16, y + 58, x + w - 16, y + 59, 1090519039);
      Fonts.draw(ctx, "Left after", x + 16, y + 64, -1, false);
      Fonts.draw(ctx, String.format("%,d", left), x + w - 16 - Fonts.width(String.format("%,d", left)), y + 64, -1, false);
      this.confirmNo.render(ctx, x + 14, y + h - 30, 80, 20, mx, my);
      this.confirmYes.render(ctx, x + w - 14 - 120, y + h - 30, 120, 20, mx, my);
   }

   private void act() {
      if (this.shopTab && this.bundlePicked) {
         int price = Shop.bundlePrice(Wardrobe::owns);
         if (!Shop.bundle().stream().allMatch(Wardrobe::owns)) {
            if (Wardrobe.points() >= price) {
               this.confirm = Shop.bundle().get(0);
               this.confirmBundle = true;
            } else {
               NightshadeClient.client().notifications().info("Not enough points", String.format("You need %,d more", price - Wardrobe.points()));
            }
         }
      } else {
         Catalog.Item s = this.selected;
         if (s.id.equals(Wardrobe.equipped(s.category))) {
            Wardrobe.unequip(s.category);
         } else if (Wardrobe.owns(s)) {
            Wardrobe.equip(s);
         } else if (!Shop.available(s)) {
            NightshadeClient.client()
               .notifications()
               .info("Not in the shop", s.name + (s.limited() ? " was limited and is no longer available" : " comes back in a later rotation"));
         } else if (Wardrobe.points() >= Shop.price(s)) {
            this.confirm = s;
            this.confirmBundle = false;
         } else {
            NightshadeClient.client().notifications().info("Not enough points", String.format("You need %,d more", Shop.price(s) - Wardrobe.points()));
         }
      }
   }

   private void confirmUnlock() {
      if (this.confirmBundle) {
         this.confirmBundle = false;
         this.confirm = null;
         if (Wardrobe.unlockBundle()) {
            NightshadeClient.client().notifications().success("Bundle unlocked", "All three items are yours for good");
         }
      } else {
         Catalog.Item c = this.confirm;
         this.confirm = null;
         if (c != null && Wardrobe.unlock(c)) {
            Wardrobe.equip(c);
            NightshadeClient.client().notifications().success("Unlocked " + c.name, "It's yours for good and is now equipped");
         }
      }
   }

   @Override
   protected boolean onMouseClicked(double mx, double my, int button) {
      if (this.confirm != null) {
         if (!this.confirmYes.click(mx, my, button) && !this.confirmNo.click(mx, my, button)) {
         }

         return true;
      } else if (!this.close.click(mx, my, button)
         && !this.points.click(mx, my, button)
         && !this.hide.click(mx, my, button)
         && !this.wingsMode.click(mx, my, button)
         && !this.resetView.click(mx, my, button)
         && !this.random.click(mx, my, button)) {
         for (int i = 0; i < this.outfits.length; i++) {
            if (button == 1 && this.outfits[i].isHovered(mx, my)) {
               Wardrobe.saveOutfit(i);
               NightshadeClient.client().notifications().success("Saved outfit " + (i + 1), Wardrobe.outfitSummary(i));
               return true;
            }

            if (this.outfits[i].click(mx, my, button)) {
               return true;
            }
         }

         if (mx < this.split() && my > 40.0 && my < this.height - 56) {
            this.dragging = true;
            this.autoSpin = 0.0F;
            return true;
         } else {
            int x1 = this.gx1();
            int x2 = this.gx2();
            int w = Fonts.width("Shop") + this.tabPad();
            if (mx >= x1 && mx < x1 + w && my >= 40.0 && my < 58.0) {
               this.shopTab = true;
               this.bundlePicked = false;
               this.ownerTab = false;
               this.pointsPage = false;
               this.selectFirst();
               return true;
            } else {
               int tx = x1 + w + 4;

               for (Catalog.Category c : Catalog.Category.values()) {
                  int wx = Fonts.width(c.title) + this.tabPad();
                  if (mx >= tx && mx < tx + wx && my >= 40.0 && my < 58.0) {
                     this.tab = c;
                     this.ownerTab = false;
                     this.shopTab = false;
                     this.pointsPage = false;
                     this.selectFirst();
                     return true;
                  }

                  tx += wx + 4;
               }

               w = Fonts.width("Skins") + this.tabPad();
               if (mx >= tx && mx < tx + w && my >= 40.0 && my < 58.0) {
                  this.minecraft.gui.setScreen(new SkinScreen(this));
                  return true;
               } else {
                  tx += w + 4;
                  if (OwnerKey.present() && mx >= tx && mx < tx + Fonts.width("Owner") + this.tabPad() && my >= 40.0 && my < 58.0) {
                     this.ownerTab = true;
                     this.shopTab = false;
                     this.pointsPage = false;
                     return true;
                  } else if (this.pointsPage) {
                     return this.pointsClick(mx, my, button);
                  } else if (this.ownerTab) {
                     for (NsButton b : this.owner) {
                        if (b.click(mx, my, button)) {
                           return true;
                        }
                     }

                     return false;
                  } else if (!this.action.click(mx, my, button) && (this.shopTab || !this.sortButton.click(mx, my, button))) {
                     if (!this.shopTab) {
                        w = x1;

                        for (int i = 0; i < FILTERS.length; i++) {
                           int wx = Fonts.width(this.filterLabel(i)) + this.chipPad();
                           if (mx >= w && mx < w + wx && my >= 102.0 && my < 116.0) {
                              this.filter = i;
                              this.scrollTarget = this.scroll = 0.0F;
                              return true;
                           }

                           w += wx + 4;
                        }

                        if (!(my < 122.0) && !(my >= this.height - 36)) {
                           List<Catalog.Item> items = this.visibleItems();
                           int cols = this.cols();
                           int gap = 6;
                           int cw = (x2 - x1 - gap * (cols - 1)) / cols;
                           int ch = 64;

                           for (int i = 0; i < items.size(); i++) {
                              int cx = x1 + i % cols * (cw + gap);
                              int cy = 122 + i / cols * (ch + gap) - Math.round(this.scroll);
                              if (mx >= cx && mx < cx + cw && my >= cy && my < cy + ch) {
                                 Catalog.Item it = items.get(i);
                                 if (mx >= cx + cw - 18 && my < cy + 16) {
                                    Wardrobe.toggleFavourite(it);
                                    return true;
                                 }

                                 this.selected = it;
                                 Wardrobe.setPreview(this.selected.category, this.selected.id);
                                 if (button == 0 && Wardrobe.owns(this.selected) && !this.selected.id.equals(Wardrobe.equipped(this.selected.category))) {
                                    Wardrobe.equip(this.selected);
                                 }

                                 return true;
                              }
                           }

                           return false;
                        } else {
                           return false;
                        }
                     } else if (!(my < 102.0) && !(my >= this.height - 36)) {
                        for (Object[] hit : this.shopHits) {
                           int[] r = (int[])hit[0];
                           if (mx >= r[0] && mx < r[2] && my >= r[1] && my < r[3]) {
                              if (hit[1] != null) {
                                 this.bundlePicked = false;
                                 this.selected = (Catalog.Item)hit[1];
                                 Wardrobe.setPreview(this.selected.category, this.selected.id);
                                 if (button == 0 && Wardrobe.owns(this.selected) && !this.selected.id.equals(Wardrobe.equipped(this.selected.category))) {
                                    Wardrobe.equip(this.selected);
                                 }

                                 return true;
                              }

                              this.bundlePicked = true;
                              Wardrobe.clearPreview();

                              for (Catalog.Item bx : Shop.bundle()) {
                                 Wardrobe.setPreview(bx.category, bx.id);
                              }

                              return true;
                           }
                        }

                        return false;
                     } else {
                        return false;
                     }
                  } else {
                     return true;
                  }
               }
            }
         }
      } else {
         return true;
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      if (this.confirm != null) {
         return true;
      } else if (mouseX < this.split()) {
         this.zoom = Math.max(0.7F, Math.min(1.6F, this.zoom + (float)verticalAmount * 0.08F));
         return true;
      } else if (this.pointsPage && !this.ownerTab) {
         this.pointsScroll = Math.max(0.0, Math.min((double)this.pointsMaxScroll, this.pointsScroll - verticalAmount * 20.0));
         return true;
      } else if (!this.pointsPage && !this.ownerTab && mouseY >= (this.shopTab ? 102.0 : 122.0)) {
         this.scrollTarget = Math.max(0.0F, Math.min((float)this.maxScroll(), this.scrollTarget - (float)verticalAmount * 30.0F));
         return true;
      } else {
         return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
      }
   }

   @Override
   protected boolean onMouseDragged(double mx, double my, int button, double dx, double dy) {
      if (this.dragging) {
         this.yaw += (float)dx * 1.6F;
         this.pitch = Math.max(-35.0F, Math.min(35.0F, this.pitch + (float)dy * 0.6F));
         return true;
      } else {
         return false;
      }
   }

   @Override
   protected boolean onMouseReleased(double mx, double my, int button) {
      this.dragging = false;
      return false;
   }

   @Override
   protected boolean onKeyPressed(int keyCode, int scanCode, int modifiers) {
      if (this.pointsPage && (keyCode == 40 || keyCode == 88)) {
         if (this.codeField != null && this.codeField.isFocused()) {
            this.redeemCode();
            return true;
         }

         if (this.inviteField != null && this.inviteField.isFocused()) {
            this.saveInviter();
            return true;
         }
      }

      if (keyCode == 256 && this.confirm != null) {
         this.confirm = null;
         return true;
      } else {
         return false;
      }
   }
}
