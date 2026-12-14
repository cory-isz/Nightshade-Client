package com.nightshade.gui.mods;

import com.nightshade.NightshadeClient;
import com.nightshade.gui.GuiDraw;
import com.nightshade.gui.menu.NsMenuScreen;
import com.nightshade.gui.widget.NsButton;
import com.nightshade.mods.ModConfigScreens;
import com.nightshade.mods.ModEntry;
import com.nightshade.mods.ModFileManager;
import com.nightshade.mods.ModIcons;
import com.nightshade.mods.ModrinthClient;
import com.nightshade.module.interfaces.Notifications;
import com.nightshade.net.Http;
import com.nightshade.render.Animation;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.PixelIcons;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import com.nightshade.util.GameRestart;
import com.nightshade.util.Lang;
import java.net.URI;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

public final class ModManagerScreen extends NsMenuScreen {
   private static final int ROW_H = 28;
   @Nullable
   private final Screen parent;
   private final ModFileManager files = NightshadeClient.client().mods();
   private final ModIcons icons = new ModIcons(this.files);
   private final ModConfigScreens configs = new ModConfigScreens();
   private final Map<String, Animation> hover = new HashMap<>();
   private List<ModEntry> all = new ArrayList<>();
   private List<ModEntry> filtered = new ArrayList<>();
   @Nullable
   private ModEntry selected;
   private boolean showLibraries;
   private double listScroll;
   private double detailScroll;
   private EditBox search;
   private List<Path> selectedConfigFiles = List.of();
   private final NsButton done = new NsButton(Lang.t("common.done"), NsButton.Style.PRIMARY, this::onClose);
   private final NsButton openFolder = new NsButton(Lang.t("mods.open_folder"), NsButton.Style.SECONDARY, () -> this.files.openModsFolder());
   private final NsButton libraries = new NsButton("Libraries: Off", NsButton.Style.GHOST, this::toggleLibraries);
   private final NsButton configure = new NsButton("Configure", NsButton.Style.PRIMARY, this::configureSelected);
   private final NsButton toggle = new NsButton("Disable", NsButton.Style.SECONDARY, this::toggleSelected);
   private final NsButton delete = new NsButton("Delete", NsButton.Style.DANGER, this::deleteSelected);
   private final NsButton browse = new NsButton(Lang.t("mods.browse"), NsButton.Style.PRIMARY, () -> this.minecraft.gui.setScreen(new ModrinthScreen(this)));
   private int updatesDownloaded;
   private final NsButton restartNow = new NsButton("Restart now", NsButton.Style.PRIMARY, () -> {
      if (!GameRestart.restart()) {
         NightshadeClient.client().notifications().error("Restart", "Couldn't restart automatically - please close and reopen Minecraft");
      }
   });
   private final NsButton checkUpdates = new NsButton("Check updates", NsButton.Style.SECONDARY, this::checkUpdates);
   private final NsButton update = new NsButton("Update", NsButton.Style.PRIMARY, this::updateSelected);
   private final ModrinthClient modrinth = new ModrinthClient();
   private final Map<Path, ModrinthClient.Version> updates = new ConcurrentHashMap<>();
   private final Set<Path> updating = ConcurrentHashMap.newKeySet();
   private volatile String updateStatus;
   private final List<NsButton> linkButtons = new ArrayList<>();
   private final List<NsButton> fileButtons = new ArrayList<>();
   private int winX;
   private int winY;
   private int winW;
   private int winH;
   private int listX2;
   private int listTop;
   private int listBottom;
   private int detailX1;
   private int maxDetailScroll;

   public ModManagerScreen(@Nullable Screen parent) {
      super(Component.literal("Mods"));
      this.parent = parent;
   }

   protected void init() {
      this.layout();
      this.search = new EditBox(this.font, this.winX + 26, this.winY + 33, this.listX2 - this.winX - 36, 14, Component.literal("Search"));
      this.search.setBordered(false);
      this.search.setTextColor(-1906960);
      this.search.setHint(Component.literal("Search mods..."));
      this.search.setResponder(text -> this.applyFilter());
      this.addWidget(this.search);
      this.refresh();
   }

   private void layout() {
      this.winW = Math.min(this.width - 16, 680);
      this.winH = Math.min(this.height - 16, 400);
      this.winX = (this.width - this.winW) / 2;
      this.winY = (this.height - this.winH) / 2;
      this.listX2 = this.winX + Math.max(150, (int)(this.winW * 0.42));
      this.listTop = this.winY + 54;
      this.listBottom = this.winY + this.winH - 30;
      this.detailX1 = this.listX2 + 10;
      if (this.search != null) {
         this.search.setX(this.winX + 26);
         this.search.setY(this.winY + 34);
         this.search.setWidth(this.listX2 - this.winX - 36);
      }
   }

   private void refresh() {
      String selectedKey = this.selected == null ? null : key(this.selected);
      this.all = this.files.scan(this.showLibraries);
      this.applyFilter();
      this.selected = null;

      for (ModEntry entry : this.all) {
         if (key(entry).equals(selectedKey)) {
            this.select(entry);
         }
      }

      if (this.selected == null && !this.filtered.isEmpty()) {
         this.select(this.filtered.get(0));
      }
   }

   private static String key(ModEntry entry) {
      return entry.id() + "|" + entry.loaded();
   }

   private void applyFilter() {
      String query = this.search == null ? "" : this.search.getValue().trim().toLowerCase(Locale.ROOT);
      this.filtered = new ArrayList<>();

      for (ModEntry entry : this.all) {
         if (query.isEmpty()
            || entry.name().toLowerCase(Locale.ROOT).contains(query)
            || entry.id().toLowerCase(Locale.ROOT).contains(query)
            || String.join(" ", entry.authors()).toLowerCase(Locale.ROOT).contains(query)) {
            this.filtered.add(entry);
         }
      }

      this.listScroll = 0.0;
   }

   private void select(ModEntry entry) {
      this.selected = entry;
      this.detailScroll = 0.0;
      this.selectedConfigFiles = this.configs.configFiles(entry.id());
      this.linkButtons.clear();

      for (Entry<String, String> contact : entry.contact().entrySet()) {
         String url = contact.getValue();
         if (url.startsWith("http://") || url.startsWith("https://")) {
            this.linkButtons.add(new NsButton(contact.getKey(), NsButton.Style.GHOST, () -> ConfirmLinkScreen.confirmLinkNow(this, URI.create(url))));
         }
      }

      this.fileButtons.clear();

      for (Path file : this.selectedConfigFiles) {
         Path relative = FabricLoader.getInstance().getConfigDir().relativize(file);
         this.fileButtons
            .add(
               new NsButton(
                  "Edit " + relative.toString().replace('\\', '/'),
                  NsButton.Style.SECONDARY,
                  () -> this.minecraft.gui.setScreen(new ConfigEditorScreen(this, file))
               )
            );
      }
   }

   private void toggleLibraries() {
      this.showLibraries = !this.showLibraries;
      this.libraries.label(this.showLibraries ? "Libraries: On" : "Libraries: Off");
      this.refresh();
   }

   private void configureSelected() {
      if (this.selected != null) {
         Function<Screen, Screen> factory = this.configs.factory(this.selected.id());
         Screen screen = factory == null ? null : factory.apply(this);
         if (screen != null) {
            this.minecraft.gui.setScreen(screen);
         } else {
            NightshadeClient.client().notifications().warn(this.selected.name(), "Its config screen could not be opened");
         }
      }
   }

   private void toggleSelected() {
      ModEntry entry = this.selected;
      if (entry != null) {
         if (entry.state() != ModEntry.State.ENABLED) {
            this.files.enable(entry);
            this.refresh();
         } else if (!entry.dependents().isEmpty()) {
            this.minecraft
               .gui
               .setScreen(
                  new ConfirmScreen(
                     confirmed -> {
                        if (confirmed) {
                           this.files.disable(entry);
                        }

                        this.minecraft.gui.setScreen(this);
                        this.refresh();
                     },
                     Component.literal("Disable " + entry.name() + "?"),
                     Component.literal("These mods depend on it and may stop the game from starting: " + String.join(", ", entry.dependents()))
                  )
               );
         } else {
            this.files.disable(entry);
            this.refresh();
         }
      }
   }

   private void deleteSelected() {
      ModEntry entry = this.selected;
      if (entry != null) {
         String warning = entry.dependents().isEmpty()
            ? "The jar file is removed from your mods folder. This cannot be undone."
            : "These mods depend on it: " + String.join(", ", entry.dependents()) + ". This cannot be undone.";
         this.minecraft.gui.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed) {
               this.files.delete(entry);
            }

            this.minecraft.gui.setScreen(this);
            this.refresh();
         }, Component.literal("Delete " + entry.name() + "?"), Component.literal(warning)));
      }
   }

   public void onClose() {
      this.minecraft.gui.setScreen(this.parent);
   }

   private void checkUpdates() {
      if (this.updates.isEmpty()) {
         this.updateStatus = "Checking...";
         CompletableFuture.<Map<Path, ModrinthClient.Version>>supplyAsync(() -> {
               try {
                  Map<String, Path> hashes = ModrinthClient.hashModsFolder(this.files.modsDir());
                  hashes.entrySet().removeIf(ex -> ((Path)ex.getValue()).getFileName().toString().endsWith(".disabled"));
                  Map<String, ModrinthClient.Version> byHash = this.modrinth.findUpdates(hashes);
                  Map<Path, ModrinthClient.Version> result = new HashMap<>();
                  byHash.forEach((hash, version) -> result.put(hashes.get(hash).toAbsolutePath().normalize(), version));
                  return result;
               } catch (Exception var4) {
                  throw new RuntimeException(Http.describe(var4));
               }
            }, Util.nonCriticalIoPool())
            .whenComplete(
               (result, failure) -> this.minecraft
                  .execute(
                     () -> {
                        if (failure != null) {
                           this.updateStatus = null;
                           NightshadeClient.client()
                              .notifications()
                              .error(
                                 "Updates",
                                 "Could not check Modrinth: " + (failure.getCause() != null ? failure.getCause().getMessage() : failure.getMessage())
                              );
                        } else {
                           this.updates.clear();
                           this.updates.putAll(result);
                           this.updateStatus = result.isEmpty() ? "All up to date" : null;
                           NightshadeClient.client()
                              .notifications()
                              .info(
                                 "Updates",
                                 result.isEmpty()
                                    ? "Every Modrinth mod is up to date"
                                    : result.size() + " update" + (result.size() == 1 ? "" : "s") + " available"
                              );
                        }
                     }
                  )
            );
      } else {
         for (Path jar : new ArrayList<>(this.updates.keySet())) {
            this.startUpdate(jar);
         }
      }
   }

   private void updateSelected() {
      if (this.selected != null && this.selected.jar() != null) {
         this.startUpdate(this.selected.jar().toAbsolutePath().normalize());
      }
   }

   private void startUpdate(Path jar) {
      ModrinthClient.Version version = this.updates.get(jar);
      if (version != null && this.updating.add(jar)) {
         CompletableFuture.<Path>supplyAsync(() -> {
               try {
                  return this.modrinth.download(version.file(), this.files.modsDir());
               } catch (Exception var3) {
                  throw new RuntimeException(Http.describe(var3));
               }
            }, Util.nonCriticalIoPool())
            .whenComplete(
               (path, failure) -> this.minecraft
                  .execute(
                     () -> {
                        this.updating.remove(jar);
                        if (failure != null) {
                           NightshadeClient.client()
                              .notifications()
                              .error("Updates", "Update failed: " + (failure.getCause() != null ? failure.getCause().getMessage() : failure.getMessage()));
                        } else {
                           for (ModEntry entry : this.files.scan(true)) {
                              if (entry.jar() != null && entry.jar().toAbsolutePath().normalize().equals(jar) && !path.equals(jar)) {
                                 this.files.delete(entry);
                              }
                           }

                           this.updates.remove(jar);
                           this.updatesDownloaded++;
                           NightshadeClient.client().notifications().success("Updates", "Downloaded " + version.file().filename() + " - restart to apply");
                           this.refresh();
                        }
                     }
                  )
            );
      }
   }

   public Map<Path, ModrinthClient.Version> updatesForTest() {
      return this.updates;
   }

   public void checkUpdatesForTest() {
      this.checkUpdates();
   }

   public String updateStatusForTest() {
      return this.updateStatus;
   }

   @Override
   public void removed() {
      this.icons.release();
      super.removed();
   }

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      this.layout();
      RenderUtil.roundedRect(ctx, this.winX, this.winY, this.winX + this.winW, this.winY + this.winH, 8, Theme.BACKGROUND);
      RenderUtil.roundedOutline(ctx, this.winX, this.winY, this.winX + this.winW, this.winY + this.winH, 8, 654311423);
      RenderUtil.horizontalGradient(ctx, this.winX + 10, this.winY, this.winX + this.winW / 2, this.winY + 1, 0, Theme.accent());
      RenderUtil.horizontalGradient(ctx, this.winX + this.winW / 2, this.winY, this.winX + this.winW - 10, this.winY + 1, Theme.accent(), 0);
      int loaded = (int)this.all.stream().filter(e -> e.loaded() && !e.library()).count();
      Fonts.draw(ctx, Lang.t("mods.title"), this.winX + 14, this.winY + 12, -1906960, false);
      Fonts.draw(ctx, Lang.t("mods.loaded", loaded), this.winX + 14 + Fonts.width(Lang.t("mods.title")) + 8, this.winY + 12, Theme.TEXT_DIM, false);
      int pending = this.files.pendingChanges() + this.updatesDownloaded;
      if (pending > 0) {
         String banner = pending + (pending == 1 ? " change applies" : " changes apply") + " after a restart";
         int rw = this.restartNow.preferredWidth();
         int bw = Fonts.width(banner) + 14;
         int rx = this.winX + this.winW - rw - 12;
         int bx = rx - 4 - bw;
         RenderUtil.roundedRect(ctx, bx, this.winY + 9, bx + bw, this.winY + 22, 4, 1442826327);
         Fonts.draw(ctx, banner, bx + 7, this.winY + 12, -14249, false);
         this.restartNow.render(ctx, rx, this.winY + 8, rw, 15, mouseX, mouseY);
      }

      RenderUtil.roundedRect(ctx, this.winX + 12, this.winY + 29, this.listX2, this.winY + 46, 4, this.search.isFocused() ? Theme.SELECTED : Theme.PANEL);
      RenderUtil.roundedOutline(ctx, this.winX + 12, this.winY + 29, this.listX2, this.winY + 46, 4, this.search.isFocused() ? Theme.accent() : 654311423);
      PixelIcons.search(ctx, this.winX + 16, this.winY + 34, Theme.TEXT_DIM);
      this.search.extractRenderState(ctx);
      String tooltip = this.renderList(ctx, mouseX, mouseY);
      this.renderDetails(ctx, mouseX, mouseY);
      int fy = this.winY + this.winH - 24;
      this.checkUpdates
         .label(
            this.updateStatus != null
               ? this.updateStatus
               : (this.updates.isEmpty() ? Lang.t("mods.check_updates") : Lang.t("mods.update_all", this.updates.size()))
         );
      this.checkUpdates.enabled(this.updateStatus == null || !this.updateStatus.endsWith("..."));
      NsButton[] left = new NsButton[]{this.libraries, this.openFolder};
      NsButton[] right = new NsButton[]{this.browse, this.checkUpdates, this.done};
      this.openFolder.label(Lang.t("mods.open_folder"));
      this.browse.label(Lang.t("mods.browse"));
      this.libraries.label(this.showLibraries ? "Libraries: On" : "Libraries: Off");
      int total = 0;

      for (NsButton b : left) {
         total += b.preferredWidth() + 6;
      }

      for (NsButton b : right) {
         total += Math.max(60, b.preferredWidth()) + 6;
      }

      boolean compactFooter = total > this.winW - 24;
      if (compactFooter) {
         this.openFolder.label("Folder");
         this.browse.label("Modrinth");
         this.libraries.label(this.showLibraries ? "Libs: On" : "Libs: Off");
      } else {
         this.openFolder.label(Lang.t("mods.open_folder"));
         this.browse.label(Lang.t("mods.browse"));
         this.libraries.label(this.showLibraries ? "Libraries: On" : "Libraries: Off");
      }

      int x = this.winX + 12;

      for (NsButton b : left) {
         int w = b.preferredWidth();
         b.render(ctx, x, fy, w, 16, mouseX, mouseY);
         x += w + 6;
      }

      int rx = this.winX + this.winW - 12;

      for (int i = right.length - 1; i >= 0; i--) {
         int w = Math.max(60, right[i].preferredWidth());
         rx -= w;
         right[i].render(ctx, rx, fy, w, 16, mouseX, mouseY);
         rx -= 6;
      }

      Notifications.renderIfEnabled(ctx);
      if (tooltip != null) {
         GuiDraw.tooltip(ctx, tooltip, mouseX, mouseY, this.width, this.height);
      }
   }

   private String renderList(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
      int x1 = this.winX + 12;
      int x2 = this.listX2;
      int maxScroll = Math.max(0, this.filtered.size() * 31 - (this.listBottom - this.listTop));
      this.listScroll = Math.max(0.0, Math.min((double)maxScroll, this.listScroll));
      String tooltip = null;
      ctx.enableScissor(x1, this.listTop, x2 + 1, this.listBottom);

      for (int i = 0; i < this.filtered.size(); i++) {
         ModEntry entry = this.filtered.get(i);
         int y = this.listTop + i * 31 - (int)this.listScroll;
         if (y + 28 >= this.listTop && y <= this.listBottom) {
            boolean hovered = mouseY >= this.listTop && mouseY < this.listBottom && RenderUtil.isHovered(mouseX, mouseY, x1, y, x2, y + 28);
            float h = this.hover.computeIfAbsent(key(entry), k -> new Animation(16.0F, 0.0F)).setTarget(hovered ? 1.0F : 0.0F).update();
            boolean isSelected = entry == this.selected;
            int fill = isSelected ? Theme.SELECTED : ColorUtil.lerp(Theme.PANEL, Theme.PANEL_HOVER, h);
            RenderUtil.roundedRect(ctx, x1, y, x2, y + 28, 5, fill);
            if (isSelected) {
               RenderUtil.roundedRect(ctx, x1, y + 6, x1 + 2, y + 28 - 6, 1, Theme.accent());
            }

            this.drawIcon(ctx, entry, x1 + 6, y + 4, 20);
            boolean dim = entry.state() != ModEntry.State.ENABLED;
            int textMax = x2 - x1 - 40;
            Fonts.draw(ctx, Fonts.trim(entry.name(), textMax), x1 + 32, y + 5, dim ? Theme.TEXT_MUTED : -1906960, false);
            String sub = entry.version();
            int subColor = Theme.TEXT_DIM;
            ModrinthClient.Version available = entry.jar() == null ? null : this.updates.get(entry.jar().toAbsolutePath().normalize());
            if (available != null && entry.state() == ModEntry.State.ENABLED) {
               sub = entry.version() + "  ->  " + available.versionNumber();
               subColor = -14952086;
            } else if (entry.state() != ModEntry.State.ENABLED) {
               sub = entry.state().label();
               subColor = entry.state().color();
            } else if (entry.builtin()) {
               sub = entry.version() + "  -  built-in";
            } else if (entry.library()) {
               sub = entry.version() + "  -  library";
            }

            Fonts.draw(ctx, Fonts.trim(sub, textMax), x1 + 32, y + 16, subColor, false);
            if (hovered && Fonts.width(entry.name()) > textMax) {
               tooltip = entry.name();
            }
         }
      }

      if (this.filtered.isEmpty()) {
         Fonts.drawCentered(ctx, "No mods match", (x1 + x2) / 2, this.listTop + 20, Theme.TEXT_DIM, false);
      }

      ctx.disableScissor();
      return tooltip;
   }

   private void drawIcon(GuiGraphicsExtractor ctx, ModEntry entry, int x, int y, int size) {
      ModIcons.Icon icon = this.icons.get(entry);
      if (icon != null) {
         ctx.blit(GuiPipeline.TEXTURED, icon.id(), x, y, 0.0F, 0.0F, size, size, icon.width(), icon.height(), icon.width(), icon.height());
      } else {
         RenderUtil.roundedRect(ctx, x, y, x + size, y + size, 4, ColorUtil.withAlpha(Theme.accent(), 64));
         String letter = entry.name().isEmpty() ? "?" : entry.name().substring(0, 1).toUpperCase(Locale.ROOT);
         Fonts.drawCentered(ctx, letter, x + size / 2, y + (size - Fonts.height()) / 2 + 1, Theme.accentLight(), false);
      }
   }

   private void renderDetails(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
      int x1 = this.detailX1;
      int x2 = this.winX + this.winW - 12;
      RenderUtil.roundedRect(ctx, x1, this.winY + 29, x2, this.listBottom, 6, Theme.tint(1611926308));
      ModEntry entry = this.selected;
      if (entry == null) {
         Fonts.drawCentered(ctx, "Select a mod", (x1 + x2) / 2, this.winY + 80, Theme.TEXT_DIM, false);
      } else {
         int top = this.winY + 29;
         ctx.enableScissor(x1, top, x2, this.listBottom);
         int y = top + 10 - (int)this.detailScroll;
         int pad = 10;
         this.drawIcon(ctx, entry, x1 + pad, y, 36);
         int tx = x1 + pad + 44;
         Fonts.draw(ctx, Fonts.trim(entry.name(), x2 - tx - 8), tx, y + 2, -1906960, false);
         Fonts.draw(ctx, Fonts.trim(entry.version() + "   " + entry.id(), x2 - tx - 8), tx, y + 13, Theme.TEXT_DIM, false);
         String state = entry.state().label();
         int sw = Fonts.width(state) + 8;
         RenderUtil.roundedRect(ctx, tx, y + 24, tx + sw, y + 35, 3, ColorUtil.withAlpha(entry.state().color(), 69));
         Fonts.draw(ctx, state, tx + 4, y + 26, entry.state().color(), false);
         y += 46;
         int ax = x1 + pad;
         int aw = x2 - x1 - pad * 2;
         Function<Screen, Screen> factory = entry.loaded() ? this.configs.factory(entry.id()) : null;
         List<NsButton> actions = new ArrayList<>();
         if (factory != null) {
            actions.add(this.configure);
         }

         Path jarKey = entry.jar() == null ? null : entry.jar().toAbsolutePath().normalize();
         if (jarKey != null && this.updates.containsKey(jarKey) && entry.state() == ModEntry.State.ENABLED) {
            this.update.label(this.updating.contains(jarKey) ? "Updating..." : "Update").enabled(!this.updating.contains(jarKey));
            actions.add(this.update);
         }

         if (entry.editable() || entry.jar() != null && !entry.loaded()) {
            this.toggle.label(switch (entry.state()) {
               case ENABLED -> "Disable";
               case DISABLED -> "Enable";
               case PENDING_DISABLE -> "Keep enabled";
               case PENDING_ENABLE -> "Keep disabled";
               case PENDING_DELETE -> "Deleted";
            }).enabled(entry.state() != ModEntry.State.PENDING_DELETE);
            this.delete.enabled(entry.state() != ModEntry.State.PENDING_DELETE);
            actions.add(this.toggle);
            actions.add(this.delete);
         }

         if (!actions.isEmpty()) {
            int gap = 6;
            int bw = (aw - gap * (actions.size() - 1)) / actions.size();

            for (int i = 0; i < actions.size(); i++) {
               actions.get(i).render(ctx, ax + i * (bw + gap), y, bw, 18, mouseX, mouseY);
            }

            y += 26;
         } else {
            String why = entry.builtin()
               ? "Built-in component - cannot be changed here."
               : (
                  entry.library()
                     ? "Bundled inside another mod - manage the parent mod instead."
                     : (
                        "nightshade".equals(entry.id())
                           ? "This is Nightshade Client itself."
                           : "Not loaded from the mods folder (e.g. a development environment)."
                     )
               );
            Fonts.draw(ctx, Fonts.trim(why, aw), ax, y + 2, Theme.TEXT_DIM, false);
            y += 16;
         }

         y = this.section(ctx, "Description", ax, y);
         String description = entry.description().isBlank() ? "No description provided." : entry.description();

         for (FormattedCharSequence line : this.font.split(Fonts.text(description), aw)) {
            ctx.text(this.font, line, ax, y, Theme.TEXT_MUTED, false);
            y += Fonts.height() + 2;
         }

         y += 6;
         y = this.section(ctx, "Information", ax, y);
         y = this.infoRow(ctx, "Authors", entry.authors().isEmpty() ? "Unknown" : String.join(", ", entry.authors()), ax, aw, y);
         if (!entry.licenses().isEmpty()) {
            y = this.infoRow(ctx, "License", String.join(", ", entry.licenses()), ax, aw, y);
         }

         String var36 = entry.environment();

         y = this.infoRow(ctx, "Environment", switch (var36) {
            case "client" -> "Client only";
            case "server" -> "Server only";
            default -> "Client and server";
         }, ax, aw, y);
         if (entry.jar() != null) {
            y = this.infoRow(ctx, "File", entry.jar().getFileName().toString(), ax, aw, y);
         }

         if (!entry.dependents().isEmpty()) {
            y = this.infoRow(ctx, "Required by", String.join(", ", entry.dependents()), ax, aw, y);
         }

         y += 6;
         if (!this.fileButtons.isEmpty()) {
            y = this.section(ctx, "Config files", ax, y);

            for (NsButton button : this.fileButtons) {
               button.render(ctx, ax, y, aw, 16, mouseX, mouseY);
               y += 20;
            }

            y += 4;
         }

         if (!this.linkButtons.isEmpty()) {
            y = this.section(ctx, "Links", ax, y);
            int lx = ax;

            for (NsButton button : this.linkButtons) {
               int lw = button.preferredWidth();
               button.render(ctx, lx, y, lw, 16, mouseX, mouseY);
               lx += lw + 6;
            }

            y += 22;
         }

         ctx.disableScissor();
         int contentHeight = y + (int)this.detailScroll - top;
         this.maxDetailScroll = Math.max(0, contentHeight - (this.listBottom - top) + 8);
      }
   }

   private int section(GuiGraphicsExtractor ctx, String title, int x, int y) {
      Fonts.draw(ctx, title, x, y, Theme.accentLight(), false);
      return y + Fonts.height() + 4;
   }

   private int infoRow(GuiGraphicsExtractor ctx, String label, String value, int x, int width, int y) {
      Fonts.draw(ctx, label, x, y, Theme.TEXT_DIM, false);
      int vx = x + 70;
      Fonts.draw(ctx, Fonts.trim(value, width - 70), vx, y, -1906960, false);
      return y + Fonts.height() + 3;
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      if (this.files.pendingChanges() + this.updatesDownloaded > 0 && this.restartNow.click(mouseX, mouseY, button)) {
         return true;
      } else if (this.done.click(mouseX, mouseY, button)
         || this.openFolder.click(mouseX, mouseY, button)
         || this.libraries.click(mouseX, mouseY, button)
         || this.browse.click(mouseX, mouseY, button)
         || this.checkUpdates.click(mouseX, mouseY, button)) {
         return true;
      } else if (mouseY >= this.winY + 29 && mouseY < this.listBottom && mouseX >= this.detailX1 && this.update.click(mouseX, mouseY, button)) {
         return true;
      } else {
         if (mouseY >= this.winY + 29 && mouseY < this.listBottom && mouseX >= this.detailX1) {
            if (this.configure.click(mouseX, mouseY, button) || this.toggle.click(mouseX, mouseY, button) || this.delete.click(mouseX, mouseY, button)) {
               return true;
            }

            for (NsButton b : this.fileButtons) {
               if (b.click(mouseX, mouseY, button)) {
                  return true;
               }
            }

            for (NsButton bx : this.linkButtons) {
               if (bx.click(mouseX, mouseY, button)) {
                  return true;
               }
            }
         }

         if (button == 0 && mouseY >= this.listTop && mouseY < this.listBottom && mouseX >= this.winX + 12 && mouseX < this.listX2) {
            int index = (int)((mouseY - this.listTop + this.listScroll) / 31.0);
            if (index >= 0 && index < this.filtered.size()) {
               this.select(this.filtered.get(index));
               this.search.setFocused(false);
               return true;
            }
         }

         boolean handled = false;
         if (!RenderUtil.isHovered(mouseX, mouseY, this.winX + 12, this.winY + 29, this.listX2, this.winY + 46)) {
            this.search.setFocused(false);
         } else {
            this.setFocused(this.search);
            this.search.setFocused(true);
         }

         return handled;
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      if (mouseX < this.listX2) {
         this.listScroll -= verticalAmount * 20.0;
      } else {
         this.detailScroll = Math.max(0.0, Math.min((double)this.maxDetailScroll, this.detailScroll - verticalAmount * 20.0));
      }

      return true;
   }

   @Override
   protected boolean onCharTyped(char chr, int modifiers) {
      if (!this.search.isFocused() && Character.isLetterOrDigit(chr)) {
         this.setFocused(this.search);
         this.search.setFocused(true);
      }

      return false;
   }

   public List<ModEntry> entriesForTest() {
      return this.filtered;
   }

   public boolean configureForTest(String id) {
      for (ModEntry entry : this.entriesForTest()) {
         if (id.equals(entry.id())) {
            this.selectForTest(entry);
            this.configureSelected();
            return true;
         }
      }

      return false;
   }

   public void selectForTest(ModEntry entry) {
      this.select(entry);
   }

   @Nullable
   public ModEntry selectedForTest() {
      return this.selected;
   }

   public void refreshForTest() {
      this.refresh();
   }

   public void setSearchForTest(String text) {
      this.search.setValue(text);
   }
}
