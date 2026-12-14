package com.nightshade.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.nightshade.NightshadeClient;
import com.nightshade.gui.menu.NsMenuScreen;
import com.nightshade.gui.mods.ModManagerScreen;
import com.nightshade.gui.settings.SettingComponent;
import com.nightshade.gui.settings.SettingsPanel;
import com.nightshade.hud.HudEditorScreen;
import com.nightshade.input.Keybind;
import com.nightshade.manager.ClientManager;
import com.nightshade.manager.KeybindManager;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.ModuleSetting;
import com.nightshade.module.interfaces.ClickGuiModule;
import com.nightshade.module.interfaces.Notifications;
import com.nightshade.render.Animation;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.Fx;
import com.nightshade.render.PixelIcons;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

public final class ClickGuiScreen extends NsMenuScreen {
   private static final int PAD = 8;
   private static final int GAP = 6;
   private final ClientManager manager = NightshadeClient.client();
   private final ClickGuiModule guiModule = this.manager.modules().get(ClickGuiModule.class);
   private final CategoryPanel sidebar;
   private final Map<Module, ModuleCard> cards = new HashMap<>();
   private final Animation open = new Animation(14.0F, 0.0F);
   private final Animation scroll = new Animation(18.0F, 0.0F);
   private long contentShownAt = System.nanoTime();
   private final Animation categorySwitch;
   private ModuleCategory category;
   private String query = "";
   private boolean searchFocused;
   @Nullable
   private Module binding;
   @Nullable
   private SettingsPanel settings;
   private double scrollTarget;
   private int maxScroll;
   private boolean openKeyHeld;
   private int winX;
   private int winY;
   private int winW;
   private int winH;
   private int mainX1;
   private int mainX2;
   private int contentTop;
   private int contentBottom;
   private int searchX;
   private int searchY;
   private int switchX;
   private int switchY;
   private int footerY;
   private int saveX;
   private int searchX2;
   private int closeX;
   private int hudX;
   private int keysX;
   private int modsX;
   @Nullable
   private final Screen parent;
   private static final int BAR = 26;
   private float uiScale = 1.0F;
   @Nullable
   private ModuleGroups.Group folder;
   private final Map<ModuleGroups.Group, int[]> folderRects = new HashMap<>();
   private final Map<ModuleGroups.Group, Animation> folderHover = new HashMap<>();

   public ClickGuiScreen() {
      this(null);
   }

   public ClickGuiScreen(@Nullable Screen parent) {
      super(Component.literal("Nightshade Client"));
      this.parent = parent;
      this.category = this.manager.config().getLastCategory();
      this.sidebar = new CategoryPanel(this.manager.modules(), this.category);
      this.categorySwitch = new Animation(16.0F, this.manager.modules().isCategoryEnabled(this.category) ? 1.0F : 0.0F);

      for (Module module : this.manager.modules().getModules()) {
         this.cards.put(module, new ModuleCard(module));
      }

      this.open.setTarget(1.0F);
      if (this.guiModule != null && this.guiModule.getKeybind().type() == Keybind.Type.KEY) {
         this.openKeyHeld = KeybindManager.wasJustPressed(this.guiModule.getKeybind().code()) || InputConstants.isKeyDown(this.guiModule.getKeybind().code());
      }
   }

   public boolean isPauseScreen() {
      return false;
   }

   private void layout() {
      float o = this.open.update();
      // a compact window in the middle of the screen, never edge to edge
      this.winW = Math.max(Math.min(this.width - 16, 300), Math.min(Math.round(this.width * 0.7F), 600));
      this.winH = Math.max(Math.min(this.height - 16, 220), Math.min(Math.round(this.height * 0.74F), 340));
      this.winX = (this.width - this.winW) / 2;
      this.winY = (this.height - this.winH) / 2 + Math.round((1.0F - o) * 12.0F);
      this.sidebar.setCompact(this.winW < 420);
      this.mainX1 = this.winX + this.sidebar.width() + 12;
      this.mainX2 = this.winX + this.winW - 12;
      this.closeX = this.winX + this.winW - 22;
      int searchW = Math.max(70, Math.min(140, (this.mainX2 - this.mainX1) / 3));
      this.searchX2 = this.closeX - 6;
      this.searchX = this.searchX2 - searchW;
      this.searchY = this.winY + 9;
      this.switchY = this.winY + 12;
      this.switchX = this.searchX - 30;
      this.contentTop = this.winY + 38;
      this.footerY = this.winY + this.winH - 22;
      this.contentBottom = this.footerY - 6;
   }

   @Override
   protected float inputScale() {
      return this.uiScale;
   }

   private void updateScale() {
      this.uiScale = this.guiModule == null ? 1.0F : this.guiModule.guiScale();
      if (this.minecraft != null) {
         this.width = Math.round(this.minecraft.getWindow().getGuiScaledWidth() / this.uiScale);
         this.height = Math.round(this.minecraft.getWindow().getGuiScaledHeight() / this.uiScale);
      }
   }

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      this.updateScale();
      ctx.pose().pushMatrix();
      ctx.pose().scale(this.uiScale, this.uiScale);
      this.renderScaled(ctx, Math.round(mouseX / this.uiScale), Math.round(mouseY / this.uiScale), delta);
      ctx.pose().popMatrix();
      Notifications.renderIfEnabled(ctx);
   }

   private void renderScaled(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
      this.layout();
      float o = this.open.get();
      boolean interactive = this.binding == null;
      Fx.shadow(ctx, this.winX, this.winY, this.winX + this.winW, this.winY + this.winH, 14, ColorUtil.fade(1711276032, o));
      RenderUtil.roundedRect(ctx, this.winX, this.winY, this.winX + this.winW, this.winY + this.winH, 9, ColorUtil.fade(ColorUtil.withAlpha(Theme.BACKGROUND, this.minecraft != null && this.minecraft.level != null ? 205 : 236), o));
      RenderUtil.roundedOutline(ctx, this.winX, this.winY, this.winX + this.winW, this.winY + this.winH, 9, ColorUtil.fade(ColorUtil.withAlpha(Theme.accent(), 90), o));
      this.sidebar.render(ctx, this.winX, this.winY, this.winH, this.category, interactive ? mouseX : -1, interactive ? mouseY : -1);
      this.renderSideButtons(ctx, mouseX, mouseY);
      this.sidebar.renderFooter(ctx, this.winY + this.winH);
      this.renderSearch(ctx, mouseX, mouseY);
      this.renderHeader(ctx, mouseX, mouseY);
      String tooltip = this.settings != null ? this.renderSettings(ctx, mouseX, mouseY) : this.renderCards(ctx, mouseX, mouseY);
      this.renderFooter(ctx, mouseX, mouseY);
      if (this.sidebar.compact() && tooltip == null && this.binding == null) {
         ModuleCategory hoveredTab = this.sidebar.categoryAt(mouseX, mouseY);
         if (hoveredTab != null) {
            tooltip = hoveredTab.displayName();
         }
      }

      if (tooltip != null && this.binding == null) {
         GuiDraw.tooltip(ctx, tooltip, mouseX, mouseY, this.width, this.height);
      }
   }

   private static final String[] SIDE_BUTTONS = new String[]{"Edit HUD", "Keybinds", "Mods"};
   private static final net.minecraft.world.item.Item[] SIDE_ICONS = new net.minecraft.world.item.Item[]{
      net.minecraft.world.item.Items.PAINTING, net.minecraft.world.item.Items.TRIPWIRE_HOOK, net.minecraft.world.item.Items.BOOKSHELF};

   private int sideButtonY(int i) {
      return this.winY + this.winH - 30 - (SIDE_BUTTONS.length - i) * 19;
   }

   private int sideButtonAt(double mouseX, double mouseY) {
      for (int i = 0; i < SIDE_BUTTONS.length; i++) {
         int y = this.sideButtonY(i);
         if (RenderUtil.isHovered(mouseX, mouseY, this.winX + 6, y, this.winX + this.sidebar.width() - 7, y + 16)) {
            return i;
         }
      }

      return -1;
   }

   private void renderSideButtons(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
      int hovered = this.binding == null ? this.sideButtonAt(mouseX, mouseY) : -1;

      for (int i = 0; i < SIDE_BUTTONS.length; i++) {
         int y = this.sideButtonY(i);
         int x1 = this.winX + 6;
         int x2 = this.winX + this.sidebar.width() - 7;
         boolean h = hovered == i;
         RenderUtil.roundedRect(ctx, x1, y, x2, y + 16, 4, h ? ColorUtil.withAlpha(Theme.accent(), 110) : 822083583);
         RenderUtil.roundedOutline(ctx, x1, y, x2, y + 16, 4, h ? ColorUtil.withAlpha(Theme.accent(), 200) : 452984831);
         if (this.sidebar.compact()) {
            // compact rail: an item icon instead of the label's first letter
            net.minecraft.world.item.ItemStack st = ModuleIcons.stack(SIDE_ICONS[i]);
            if (st != null) {
               ctx.pose().pushMatrix();
               // full size: some versions ignore a scale on GUI items, which pushed the icon out of its box
               ctx.pose().translate((x1 + x2) / 2.0F - 8.0F, y);
               ctx.item(st, 0, 0);
               ctx.pose().popMatrix();
               continue;
            }
         }

         String label = this.sidebar.compact() ? SIDE_BUTTONS[i].substring(0, 1) : SIDE_BUTTONS[i];
         Fonts.drawCentered(ctx, label, (x1 + x2) / 2, y + 4, h ? -1 : -1906960, false);
      }
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      int w = this.width;
      int h = this.height;
      if (this.minecraft != null) {
         this.width = this.minecraft.getWindow().getGuiScaledWidth();
         this.height = this.minecraft.getWindow().getGuiScaledHeight();
      }

      if (this.minecraft != null && this.minecraft.level != null) {
         // in game: keep the world in view behind the window, just dimmed
         ctx.fill(0, 0, this.width, this.height, 1711276032);
      } else {
         super.extractBackground(ctx);
      }
      this.width = w;
      this.height = h;
   }

   private void renderSearch(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
      boolean hovered = RenderUtil.isHovered(mouseX, mouseY, this.searchX, this.searchY, this.searchX2, this.searchY + 16);
      RenderUtil.roundedRect(
         ctx,
         this.searchX,
         this.searchY,
         this.searchX2,
         this.searchY + 16,
         8,
         this.searchFocused ? ColorUtil.withAlpha(Theme.accent(), 64) : (hovered ? 16777215 : 1342177280)
      );
      RenderUtil.roundedOutline(ctx, this.searchX, this.searchY, this.searchX2, this.searchY + 16, 8, this.searchFocused ? Theme.accent() : 654311423);
      PixelIcons.search(ctx, this.searchX + 6, this.searchY + 5, this.searchFocused ? Theme.accentLight() : Theme.TEXT_DIM);
      String text;
      int color;
      if (this.query.isEmpty() && !this.searchFocused) {
         text = "Search";
         color = Theme.TEXT_DIM;
      } else {
         boolean caret = this.searchFocused && System.currentTimeMillis() / 500L % 2L == 0L;
         text = Fonts.trim(this.query, this.searchX2 - this.searchX - 26) + (caret ? "_" : "");
         color = -1906960;
      }

      Fonts.draw(ctx, text, this.searchX + 17, this.searchY + 4, color, false);
      boolean ch = RenderUtil.isHovered(mouseX, mouseY, this.closeX, this.winY + 9, this.closeX + 16, this.winY + 25);
      if (ch) {
         RenderUtil.roundedRect(ctx, this.closeX, this.winY + 9, this.closeX + 16, this.winY + 25, 4, ColorUtil.withAlpha(-41862, 80));
      }

      Fonts.drawCentered(ctx, "×", this.closeX + 8, this.winY + 13, ch ? -1 : Theme.TEXT_MUTED, false);
   }

   private float contentAppear(int index) {
      float t = (float)(System.nanoTime() - this.contentShownAt) / 1.0E9F;
      return Fx.easeOutCubic((t - 0.025F * Math.min(index, 12)) / 0.28F);
   }

   private void restartContentAnimation() {
      this.contentShownAt = System.nanoTime();
   }

   private void renderHeader(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
      int hy = this.winY + 10;
      int tx = this.mainX1;
      if (this.folder != null && !this.isSearching() && this.settings == null) {
         boolean bh = this.binding == null && RenderUtil.isHovered(mouseX, mouseY, tx, hy - 1, tx + 16, hy + 15);
         RenderUtil.roundedRect(ctx, tx, hy - 1, tx + 16, hy + 15, 4, bh ? ColorUtil.withAlpha(Theme.accent(), 120) : 822083583);
         Fonts.drawCentered(ctx, "‹", tx + 8, hy + 3, -1, false);
         tx += 22;
      }

      String title = this.isSearching() ? "Search" : (this.folder != null ? this.folder.name() : this.category.displayName());
      ctx.pose().pushMatrix();
      ctx.pose().translate(tx, hy);
      ctx.pose().scale(1.5F, 1.5F);
      Fonts.draw(ctx, title, 0, 0, -1, false);
      ctx.pose().popMatrix();
      int titleW = Math.round(Fonts.width(title) * 1.5F);
      String count;
      if (this.isSearching()) {
         count = this.visibleModules().size() + " found";
      } else if (this.folder != null) {
         List<Module> members = this.folder.modules(this.manager.modules().getModules());
         count = members.stream().filter(Module::isEnabled).count() + " of " + members.size() + " on";
      } else {
         count = this.manager.modules().countEnabled(this.category) + " of " + this.manager.modules().search("", this.category).size() + " on";
      }

      Fonts.draw(ctx, count, tx + titleW + 7, hy + 3, Theme.accentLight(), false);
      String desc = this.isSearching() ? "Results from all categories" : (this.folder != null ? this.folder.description() : this.category.description());
      Fonts.draw(ctx, Fonts.trim(desc, this.switchX - tx - 8), tx, hy + 16, Theme.TEXT_DIM, false);
      if (!this.isSearching() && this.folder == null) {
         boolean categoryOn = this.manager.modules().isCategoryEnabled(this.category);
         GuiDraw.toggle(
            ctx,
            this.switchX,
            this.switchY,
            this.categorySwitch.setTarget(categoryOn ? 1.0F : 0.0F).update(),
            RenderUtil.isHovered(mouseX, mouseY, this.switchX, this.switchY, this.switchX + 22, this.switchY + 11)
         );
      }
   }

   private List<Module> visibleModules() {
      List<Module> list;
      if (this.isSearching()) {
         list = new ArrayList<>(this.manager.modules().search(this.query, null));
         String needle = this.query.trim().toLowerCase(Locale.ROOT);

         for (Module module : this.manager.modules().getModules()) {
            String hint = null;

            for (ModuleSetting<?> setting : module.getSettings()) {
               // words may be split between the module and the setting: "zoom speed"
               if (SettingsPanel.settingMatches(module, setting, needle)) {
                  hint = setting.getName();
                  break;
               }
            }

            ModuleCard card = this.cards.get(module);
            boolean nameMatch = list.contains(module);
            if (card != null) {
               card.setMatchHint(nameMatch ? null : hint);
            }

            if (hint != null && !nameMatch) {
               list.add(module);
            }
         }
      } else {
         list = this.folder != null
            ? this.folder.modules(this.manager.modules().getModules())
            : new ArrayList<>(this.manager.modules().search("", this.category));

         for (Module module : list) {
            ModuleCard cardx = this.cards.get(module);
            if (cardx != null) {
               cardx.setMatchHint(null);
            }
         }
      }

      list.sort(Comparator.comparing(m -> !ModuleCard.isFavourite(m)));
      return list;
   }

   /** What the grid shows: modules, with related ones folded into a folder tile when browsing a category. */
   private List<Object> entries() {
      List<Module> modules = this.visibleModules();
      if (this.isSearching() || this.folder != null) {
         return new ArrayList<>(modules);
      } else {
         List<Module> all = this.manager.modules().getModules();
         List<Object> out = new ArrayList<>();
         List<ModuleGroups.Group> seen = new ArrayList<>();

         for (Module m : modules) {
            ModuleGroups.Group g = ModuleGroups.of(m);
            List<Module> members = g == null ? List.of() : g.modules(all);
            if (g == null || members.size() < 2 || ModuleCard.isFavourite(m)) {
               out.add(m);
            } else if (!seen.contains(g) && members.get(0).getCategory() == this.category) {
               seen.add(g);
               out.add(g);
            }
         }

         out.sort(Comparator.comparing((Object e) -> !(e instanceof Module mm && ModuleCard.isFavourite(mm))).thenComparing(e -> e instanceof Module mm ? mm.getName() : ((ModuleGroups.Group)e).name(), String.CASE_INSENSITIVE_ORDER));
         return out;
      }
   }

   private boolean isSearching() {
      return !this.query.isBlank();
   }

   private boolean showTags() {
      return this.isSearching();
   }

   private int columns() {
      int width = this.mainX2 - this.mainX1;
      return Math.max(2, (width + 6) / 86);
   }

   private int cardHeight() {
      return 76;
   }

   private String renderCards(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
      List<Object> entries = this.entries();
      int cols = this.columns();
      int cardW = (this.mainX2 - this.mainX1 - 6 * (cols - 1)) / cols;
      int cardH = this.cardHeight();
      int rows = (entries.size() + cols - 1) / cols;
      int totalHeight = rows * (cardH + 6);
      this.maxScroll = Math.max(0, totalHeight - (this.contentBottom - this.contentTop));
      this.scrollTarget = Math.max(0.0, Math.min((double)this.maxScroll, this.scrollTarget));
      int offset = Math.round(this.scroll.setTarget((float)this.scrollTarget).update());
      if (entries.isEmpty()) {
         String message = this.query.isEmpty() ? "No modules in this category" : "No modules match \"" + this.query + "\"";
         Fonts.drawCentered(ctx, message, (this.mainX1 + this.mainX2) / 2, this.contentTop + 30, Theme.TEXT_DIM, false);
         return null;
      } else {
         boolean insideContent = mouseY >= this.contentTop && mouseY < this.contentBottom;
         boolean interactive = this.binding == null && insideContent;
         String tooltip = null;
         ctx.enableScissor(this.mainX1 - 12, this.contentTop - 4, this.mainX2 + 12, this.contentBottom);

         for (int i = 0; i < entries.size(); i++) {
            int col = i % cols;
            int row = i / cols;
            int x = this.mainX1 + col * (cardW + 6);
            int y = this.contentTop + row * (cardH + 6) - offset;
            if (y + cardH >= this.contentTop && y <= this.contentBottom) {
               float appear = this.contentAppear(i);
               int slide = Math.round((1.0F - appear) * 10.0F);
               if (slide != 0) {
                  ctx.pose().pushMatrix();
                  ctx.pose().translate(0.0F, slide);
               }

               if (entries.get(i) instanceof Module module) {
                  ModuleCard card = this.cards.get(module);
                  card.setSearchMode(this.isSearching());
                  boolean isBinding = this.binding == module;
                  card.render(ctx, x, y, cardW, cardH, mouseX, mouseY - slide, isBinding, interactive || isBinding);
                  if (interactive && tooltip == null) {
                     tooltip = card.tooltip(mouseX, mouseY);
                  }
               } else {
                  ModuleGroups.Group g = (ModuleGroups.Group)entries.get(i);
                  this.renderFolder(ctx, g, x, y, cardW, cardH, mouseX, mouseY - slide, interactive);
                  this.folderRects.put(g, new int[]{x, y, x + cardW, y + cardH});
                  if (interactive && tooltip == null && RenderUtil.isHovered(mouseX, mouseY, x, y + 18, x + cardW, y + 46)) {
                     tooltip = g.description();
                  }
               }

               if (slide != 0) {
                  ctx.pose().popMatrix();
               }
            } else if (!(entries.get(i) instanceof Module)) {
               this.folderRects.remove(entries.get(i));
            }
         }

         ctx.disableScissor();
         this.drawScrollbar(ctx, totalHeight, offset);
         return tooltip;
      }
   }

   private void renderFolder(GuiGraphicsExtractor ctx, ModuleGroups.Group g, int x, int y, int w, int h, int mouseX, int mouseY, boolean interactive) {
      List<Module> members = g.modules(this.manager.modules().getModules());
      int on = (int)members.stream().filter(Module::isEnabled).count();
      boolean hovered = interactive && RenderUtil.isHovered(mouseX, mouseY, x, y, x + w, y + h);
      float hp = this.folderHover.computeIfAbsent(g, k -> new Animation(16.0F, 0.0F)).setTarget(hovered ? 1.0F : 0.0F).update();
      // a second card peeking out behind, so it reads as a folder
      RenderUtil.roundedRect(ctx, x + 5, y - 3, x + w - 5, y + 6, 5, ColorUtil.withAlpha(Theme.PANEL_HOVER, 150 + Math.round(60.0F * hp)));
      ModuleCard.tileBackground(ctx, x, y, w, h, hp, on > 0 ? 0.6F : 0.0F);
      ModuleCard.icon(ctx, ModuleIcons.stack(g.icon()), members.get(0).getCategory(), x + w / 2, y + 7, hp);
      Fonts.drawCentered(ctx, Fonts.trim(g.name(), w - 8), x + w / 2, y + 32, -1, false);
      Fonts.drawCentered(ctx, members.size() + " modules", x + w / 2, y + 45, Theme.TEXT_DIM, false);
      int barY = y + h - 18;
      boolean barHover = interactive && RenderUtil.isHovered(mouseX, mouseY, x + 5, barY, x + w - 5, barY + 13);
      ModuleCard.bar(ctx, x + 5, barY, x + w - 5, barY + 13, on > 0 ? Theme.accent() : -12961222, on + " / " + members.size() + " ON", barHover || hovered);
   }

   private String renderSettings(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
      SettingsPanel panel = this.settings;
      int width = this.mainX2 - this.mainX1;
      int slideX = Math.round((1.0F - this.contentAppear(0)) * 14.0F);
      if (slideX != 0) {
         ctx.pose().pushMatrix();
         ctx.pose().translate(slideX, 0.0F);
         mouseX -= slideX;
      }

      String var7;
      try {
         var7 = this.renderSettingsInner(ctx, panel, width, mouseX, mouseY);
      } finally {
         if (slideX != 0) {
            ctx.pose().popMatrix();
         }
      }

      return var7;
   }

   private String renderSettingsInner(GuiGraphicsExtractor ctx, SettingsPanel panel, int width, int mouseX, int mouseY) {
      panel.renderHeader(ctx, this.mainX1, this.contentTop, width, this.binding == null ? mouseX : -1, mouseY);
      int rowsTop = this.contentTop + SettingsPanel.headerHeight();
      int totalHeight = panel.contentHeight();
      this.maxScroll = Math.max(0, totalHeight - (this.contentBottom - rowsTop));
      this.scrollTarget = Math.max(0.0, Math.min((double)this.maxScroll, this.scrollTarget));
      int offset = Math.round(this.scroll.setTarget((float)this.scrollTarget).update());
      boolean inside = mouseY >= rowsTop && mouseY < this.contentBottom && this.binding == null;
      ctx.enableScissor(this.mainX1 - 2, rowsTop, this.mainX2 + 2, this.contentBottom);
      panel.renderContent(ctx, rowsTop - offset, inside ? mouseX : -1, inside ? mouseY : -1, this.binding == panel.module());
      ctx.disableScissor();
      this.drawScrollbar(ctx, totalHeight, offset);
      return inside ? panel.tooltip(mouseX, mouseY) : null;
   }

   private void drawScrollbar(GuiGraphicsExtractor ctx, int totalHeight, int offset) {
      if (this.maxScroll > 0) {
         int top = this.settings != null ? this.contentTop + SettingsPanel.headerHeight() : this.contentTop;
         int trackH = this.contentBottom - top;
         int thumbH = Math.max(16, trackH * trackH / Math.max(1, totalHeight));
         int thumbY = top + Math.round((trackH - thumbH) * ((float)offset / this.maxScroll));
         RenderUtil.roundedRect(ctx, this.mainX2 + 3, thumbY, this.mainX2 + 5, thumbY + thumbH, 1, ColorUtil.withAlpha(Theme.accent(), 153));
      }
   }

   private static int buttonWidth(String label) {
      return Fonts.width(label) + 14;
   }

   private void button(GuiGraphicsExtractor ctx, int x, int y, String label, boolean primary, boolean hovered) {
      int w = buttonWidth(label);
      if (primary) {
         RenderUtil.roundedRect(ctx, x, y, x + w, y + 15, 5, hovered ? Theme.accentLight() : Theme.accent());
      } else {
         RenderUtil.roundedRect(ctx, x, y, x + w, y + 15, 5, hovered ? ColorUtil.withAlpha(Theme.accent(), 96) : 1073741824);
         RenderUtil.roundedOutline(ctx, x, y, x + w, y + 15, 5, hovered ? ColorUtil.withAlpha(Theme.accent(), 192) : 654311423);
      }

      Fonts.draw(ctx, label, x + 7, y + 4, !primary && !hovered ? -1906960 : -1, false);
   }

   private void renderFooter(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
      RenderUtil.rect(ctx, this.mainX1, this.footerY - 5, this.mainX2, this.footerY - 4, 352321535);
      int enabled = this.manager.modules().countEnabled(null);
      String status = enabled + " modules on  ·  " + (this.manager.config().hasPendingChanges() ? "saving..." : "all changes saved");
      if (this.binding != null) {
         status = "Binding " + this.binding.getName() + ": press a key or mouse button (Esc cancel, Del clear)";
      }

      int saveW = buttonWidth("Save");
      this.saveX = this.mainX2 - saveW;
      boolean free = this.binding == null;
      this.button(ctx, this.saveX, this.footerY, "Save", true, free && RenderUtil.isHovered(mouseX, mouseY, this.saveX, this.footerY, this.saveX + saveW, this.footerY + 15));
      Fonts.draw(ctx, Fonts.trim(status, this.saveX - this.mainX1 - 10), this.mainX1, this.footerY + 4, this.binding != null ? Theme.accentLight() : Theme.TEXT_DIM, false);
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      if (this.binding != null) {
         if (button >= 2) {
            this.assignBind(Keybind.mouse(button));
         } else {
            this.binding = null;
         }

         return true;
      } else {
         this.layout();
         ModuleCategory clicked = this.sidebar.categoryAt(mouseX, mouseY);
         if (clicked != null && button == 0) {
            this.selectCategory(clicked);
            return true;
         } else {
            boolean wasSearch = this.searchFocused;
            if (button == 0 && RenderUtil.isHovered(mouseX, mouseY, this.closeX, this.winY + 9, this.closeX + 16, this.winY + 25)) {
               this.onClose();
               return true;
            } else {
               this.searchFocused = RenderUtil.isHovered(mouseX, mouseY, this.searchX, this.searchY, this.searchX2, this.searchY + 16);
               int side = button == 0 ? this.sideButtonAt(mouseX, mouseY) : -1;
               if (this.searchFocused) {
                  if (button == 1) {
                     this.query = "";
                  }

                  if (this.settings != null) {
                     this.settings.unfocusAll();
                  }

                  return true;
               } else if (side == 0) {
                  this.manager.config().setGuiState(this.category);
                  if (this.minecraft != null) {
                     this.minecraft.gui.setScreen(new HudEditorScreen(this));
                  }

                  return true;
               } else if (side == 1) {
                  if (this.minecraft != null) {
                     this.minecraft.gui.setScreen(new KeybindsScreen(this));
                  }

                  return true;
               } else if (side == 2) {
                  if (this.minecraft != null) {
                     this.minecraft.gui.setScreen(new ModManagerScreen(this));
                  }

                  return true;
               } else if (button == 0
                  && this.folder != null
                  && this.settings == null
                  && !this.isSearching()
                  && RenderUtil.isHovered(mouseX, mouseY, this.mainX1, this.winY + 9, this.mainX1 + 16, this.winY + 25)) {
                  this.closeFolder();
                  return true;
               } else if (button == 0
                  && this.folder == null
                  && !this.isSearching()
                  && this.settings == null
                  && RenderUtil.isHovered(mouseX, mouseY, this.switchX, this.switchY, this.switchX + 22, this.switchY + 11)) {
                  this.manager.modules().setCategoryEnabled(this.category, !this.manager.modules().isCategoryEnabled(this.category));
                  this.manager
                     .notifications()
                     .info(this.category.displayName(), this.manager.modules().isCategoryEnabled(this.category) ? "Category enabled" : "Category disabled");
                  return true;
               } else if (button == 0 && RenderUtil.isHovered(mouseX, mouseY, this.saveX, this.footerY, this.saveX + buttonWidth("Save"), this.footerY + 15)) {
                  this.manager.config().saveAll();
                  this.manager.notifications().success("Configuration", "Saved to " + this.manager.config().getRoot().getFileName());
                  return true;
               } else if (this.settings == null) {
                  if (!(mouseY < this.contentTop) && !(mouseY >= this.contentBottom)) {
                     for (Object entry : this.entries()) {
                        if (entry instanceof ModuleGroups.Group g) {
                           int[] r = this.folderRects.get(g);
                           if (r != null && (button == 0 || button == 1) && RenderUtil.isHovered(mouseX, mouseY, r[0], r[1], r[2], r[3])) {
                              this.openFolder(g);
                              return true;
                           }
                           continue;
                        }

                        Module module = (Module)entry;
                        ModuleCard card = this.cards.get(module);
                        switch (card.click(mouseX, mouseY, button)) {
                           case TOGGLE:
                              if (module.isToggleable()) {
                                 this.manager.modules().toggle(module);
                              } else {
                                 this.runAction(module);
                              }

                              return true;
                           case OPEN_SETTINGS:
                              this.openSettings(module);
                              return true;
                           case BIND:
                              this.binding = module;
                              return true;
                           case FAVOURITE:
                              ModuleCard.toggleFavourite(module);
                              return true;
                        }
                     }

                     return wasSearch;
                  } else {
                     return wasSearch;
                  }
               } else {
                  return this.clickSettings(mouseX, mouseY, button) || wasSearch;
               }
            }
         }
      }
   }

   private void openFolder(ModuleGroups.Group g) {
      this.restartContentAnimation();
      this.folder = g;
      this.scrollTarget = 0.0;
      this.scroll.snap(0.0F);
   }

   private void closeFolder() {
      this.restartContentAnimation();
      this.folder = null;
      this.scrollTarget = 0.0;
      this.scroll.snap(0.0F);
   }

   private void runAction(Module module) {
      try {
         if (module instanceof ClickGuiModule) {
            this.openSettings(module);
         } else {
            module.onAction();
         }
      } catch (Throwable var3) {
         this.manager.modules().handleModuleFailure(module, var3);
      }
   }

   private boolean clickSettings(double mouseX, double mouseY, int button) {
      SettingsPanel panel = this.settings;
      SettingsPanel.Action action = panel.clickHeader(mouseX, mouseY, button);
      if (action == SettingsPanel.Action.NONE && mouseY >= this.contentTop + SettingsPanel.headerHeight() && mouseY < this.contentBottom) {
         action = panel.clickContent(mouseX, mouseY, button);
      }

      switch (action) {
         case BACK:
            this.closeSettings();
            break;
         case TOGGLE:
            this.manager.modules().toggle(panel.module());
            break;
         case BIND:
            this.binding = panel.module();
            break;
         case CLEAR_BIND:
            this.manager.keybinds().clear(panel.module());
            break;
         case RESET:
            panel.module().resetSettings();
            panel.module().setBindMode(panel.module().getDefaultBindMode());
            this.manager.keybinds().assign(panel.module(), panel.module().getDefaultKeybind());
            this.manager.notifications().info(panel.module().getName(), "Settings reset to defaults");
            this.settings = new SettingsPanel(panel.module());
            break;
         case NONE:
            return false;
      }

      return true;
   }

   @Override
   protected boolean onMouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
      if (this.settings != null && this.binding == null) {
         this.settings.mouseDragged(mouseX, mouseY);
         return true;
      } else {
         return false;
      }
   }

   @Override
   protected boolean onMouseReleased(double mouseX, double mouseY, int button) {
      if (this.settings != null) {
         this.settings.mouseReleased();
      }

      return false;
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      if (this.binding == null) {
         this.scrollTarget = Math.max(0.0, Math.min((double)this.maxScroll, this.scrollTarget - verticalAmount * 24.0));
      }

      return true;
   }

   @Override
   protected boolean onKeyPressed(int keyCode, int scanCode, int modifiers) {
      if (this.binding != null) {
         switch (keyCode) {
            case 41:
               this.binding = null;
               break;
            case 42:
            case 76:
               this.assignBind(Keybind.NONE);
               break;
            default:
               this.assignBind(Keybind.key(keyCode));
         }

         return true;
      } else {
         SettingComponent.modifiers = modifiers;
         if (this.settings != null && this.settings.keyPressed(keyCode)) {
            return true;
         } else if (this.searchFocused) {
            switch (keyCode) {
               case 40:
               case 43:
               case 88:
                  this.searchFocused = false;
                  break;
               case 41:
                  if (this.query.isEmpty()) {
                     this.searchFocused = false;
                  } else {
                     this.query = "";
                  }
                  break;
               case 42:
                  if (!this.query.isEmpty()) {
                     this.query = (modifiers & 192) != 0 ? "" : this.query.substring(0, this.query.length() - 1);
                     this.scrollTarget = 0.0;
                  }
            }

            return true;
         } else if (keyCode == 9 && (modifiers & 192) != 0) {
            this.searchFocused = true;
            return true;
         } else if (keyCode == 41) {
            if (this.settings != null) {
               this.closeSettings();
            } else if (this.folder != null) {
               this.closeFolder();
            } else {
               this.onClose();
            }

            return true;
         } else if (this.guiModule != null && this.guiModule.getKeybind().matchesKey(keyCode)) {
            if (this.openKeyHeld) {
               this.openKeyHeld = false;
            } else {
               this.onClose();
            }

            return true;
         } else {
            return false;
         }
      }
   }

   @Override
   protected boolean onKeyReleased(int keyCode, int scanCode, int modifiers) {
      if (this.guiModule != null && this.guiModule.getKeybind().matchesKey(keyCode)) {
         this.openKeyHeld = false;
      }

      return false;
   }

   @Override
   protected boolean onCharTyped(char chr, int modifiers) {
      if (this.binding != null) {
         return true;
      } else if (this.settings != null && this.settings.charTyped(chr)) {
         return true;
      } else {
         if (!this.searchFocused && (this.settings == null || !this.settings.hasFocus()) && Character.isLetterOrDigit(chr)) {
            this.searchFocused = true;
         }

         if (this.searchFocused && chr >= ' ' && chr != 127 && this.query.length() < 32) {
            this.query = this.query + chr;
            this.scrollTarget = 0.0;
            if (this.settings != null) {
               this.closeSettings();
            }

            return true;
         } else {
            return false;
         }
      }
   }

   private void assignBind(Keybind bind) {
      Module module = this.binding;
      this.binding = null;
      if (module != null) {
         if (bind.type() != Keybind.Type.MOUSE || bind.code() > 3) {
            this.manager.keybinds().assign(module, bind);
         }
      }
   }

   private void selectCategory(ModuleCategory newCategory) {
      this.restartContentAnimation();
      if (newCategory != this.category) {
         this.category = newCategory;
         this.categorySwitch.snap(this.manager.modules().isCategoryEnabled(this.category) ? 1.0F : 0.0F);
      }

      this.folder = null;
      this.settings = null;
      this.scrollTarget = 0.0;
      this.scroll.snap(0.0F);
      this.manager.config().setGuiState(this.category);
   }

   private void openSettings(Module module) {
      this.restartContentAnimation();
      this.settings = new SettingsPanel(module, this.isSearching() ? this.query : null);
      this.searchFocused = false;
      this.scrollTarget = Math.max(0, this.settings.firstHighlightY() - 4);
      this.scroll.snap((float)this.scrollTarget);
   }

   private void closeSettings() {
      this.restartContentAnimation();
      this.settings = null;
      this.scrollTarget = 0.0;
      this.scroll.snap(0.0F);
   }

   public void onClose() {
      if (this.minecraft != null) {
         this.minecraft.gui.setScreen(this.parent);
      }
   }

   @Override
   public void removed() {
      this.manager.config().setGuiState(this.category);
      this.manager.config().saveDirty();
      super.removed();
   }

   public void searchForTest(String text) {
      this.query = text;
      this.settings = null;
   }

   public List<Module> visibleForTest() {
      return this.visibleModules();
   }

   public void openSettingsForTest(Module module) {
      this.openSettings(module);
   }

   public double[] tabPointForTest(ModuleCategory c) {
      int[] r = this.sidebar.tabRect(c);
      return new double[]{(r[0] + r[2]) / 2.0 * this.uiScale, (r[1] + r[3]) / 2.0 * this.uiScale};
   }

   public double[] firstCardPointForTest() {
      return new double[]{(this.mainX1 + 40) * this.uiScale, (this.contentTop + 30) * this.uiScale};
   }
}
