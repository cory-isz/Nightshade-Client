package com.nightshade.gui.mods;

import com.nightshade.NightshadeClient;
import com.nightshade.gui.GuiDraw;
import com.nightshade.gui.menu.NsMenuScreen;
import com.nightshade.gui.widget.NsButton;
import com.nightshade.mods.ModIcons;
import com.nightshade.mods.ModrinthClient;
import com.nightshade.mods.RemoteIcons;
import com.nightshade.module.interfaces.Notifications;
import com.nightshade.net.Http;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.PixelIcons;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import com.nightshade.util.GameRestart;
import java.net.URI;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

public final class ModrinthScreen extends NsMenuScreen {
   private static final int ROW_H = 30;
   @Nullable
   private final Screen parent;
   private final ModrinthClient modrinth = new ModrinthClient();
   private final RemoteIcons icons = new RemoteIcons();
   private EditBox query;
   private volatile List<ModrinthClient.SearchHit> hits = new ArrayList<>();
   private volatile boolean loading;
   private volatile String error;
   private ModrinthClient.SearchHit selected;
   private final Map<String, String> installState = new HashMap<>();
   private double scroll;
   private int requestId;
   private final NsButton search = new NsButton("Search", NsButton.Style.SECONDARY, this::runSearch);
   private final NsButton install = new NsButton("Install", NsButton.Style.PRIMARY, this::installSelected);
   private final NsButton page = new NsButton("Open page", NsButton.Style.GHOST, this::openPage);
   private final NsButton back = new NsButton("Back", NsButton.Style.SECONDARY, this::onClose);
   private final NsButton enablePack = new NsButton("Enable", NsButton.Style.SECONDARY, this::enableSelectedPack);
   private final NsButton restartNow = new NsButton("Restart now", NsButton.Style.PRIMARY, () -> {
      if (!GameRestart.restart()) {
         NightshadeClient.client().notifications().error("Restart", "Couldn't restart automatically - please close and reopen Minecraft");
      }
   });
   private final NsButton sortButton = new NsButton("", NsButton.Style.GHOST, this::cycleSort);
   private static final String[][] CATEGORIES = new String[][]{
      {"Recommended", ""},
      {"All", null},
      {"Optimization", "optimization"},
      {"Utility", "utility"},
      {"Social", "social"},
      {"Decoration", "decoration"},
      {"Game Mechanics", "game-mechanics"},
      {"Library", "library"}
   };
   private static final List<String> RECOMMENDED = List.of(
      "sodium",
      "lithium",
      "ferrite-core",
      "immediatelyfast",
      "iris",
      "modernfix",
      "moreculling",
      "krypton",
      "continuity",
      "lambdynamiclights",
      "sodium-extra",
      "reeses-sodium-options",
      "modmenu",
      "fabric-api",
      "indium",
      "entity-model-features",
      "entitytexturefeatures",
      "cit-resewn"
   );
   private static final Map<String, String> BUILT_IN = Map.ofEntries(
      Map.entry("zoomify", "Zoom"),
      Map.entry("ok-zoomer", "Zoom"),
      Map.entry("logical-zoom", "Zoom"),
      Map.entry("wi-zoom", "Zoom"),
      Map.entry("freelook", "Freelook"),
      Map.entry("entityculling", "Entity Culling"),
      Map.entry("dynamic-fps", "Dynamic FPS"),
      Map.entry("appleskin", "the Saturation HUD"),
      Map.entry("itemphysic-lite", "Item Physics"),
      Map.entry("togglesprint", "Toggle Sprint"),
      Map.entry("better-ping-display-fabric", "the FPS & Ping HUD"),
      Map.entry("fullbright", "Fullbright"),
      Map.entry("gamma-utils", "Fullbright"),
      Map.entry("keystrokes", "Keystrokes"),
      Map.entry("cps-display", "the CPS Counter"),
      Map.entry("armor-hud", "Armor Status"),
      Map.entry("replaymod", "Fight Replay (short clips)")
   );
   private int category;
   private int sort;
   private final int[][] chipRects = new int[CATEGORIES.length][4];
   private final Map<String, ModrinthClient.ProjectDetails> details = new ConcurrentHashMap<>();
   private final Set<String> detailsRequested = ConcurrentHashMap.newKeySet();
   private String detailsFor;
   private double detailsScroll;
   private int detailsTextTop;
   private int detailsTextBottom;
   private ModrinthScreen.Kind kind = ModrinthScreen.Kind.MODS;
   private final Map<String, String> packFiles = new HashMap<>();
   private int tabsX;
   private int tabModsW;
   private int tabPacksW;
   private int winX;
   private int winY;
   private int winW;
   private int winH;
   private int listX2;
   private int listTop;
   private int listBottom;

   public ModrinthScreen(@Nullable Screen parent) {
      this(parent, ModrinthScreen.Kind.MODS);
   }

   public ModrinthScreen(@Nullable Screen parent, ModrinthScreen.Kind kind) {
      super(Component.literal("Browse Modrinth"));
      this.parent = parent;
      this.kind = kind;
   }

   private void switchKind(ModrinthScreen.Kind newKind) {
      if (newKind != this.kind) {
         this.kind = newKind;
         this.hits = new ArrayList<>();
         this.selected = null;
         this.scroll = 0.0;
         this.query.setHint(Component.literal(this.kind == ModrinthScreen.Kind.MODS ? "Search mods..." : "Search resource packs..."));
         this.runSearch();
      }
   }

   protected void init() {
      this.layout();
      this.query = new EditBox(this.font, this.winX + 26, this.winY + 34, this.listX2 - this.winX - 104, 14, Component.literal("Search"));
      this.query.setBordered(false);
      this.query.setTextColor(-1906960);
      this.query.setHint(Component.literal(this.kind == ModrinthScreen.Kind.MODS ? "Search mods..." : "Search resource packs..."));
      this.addWidget(this.query);
      if (this.hits.isEmpty()) {
         this.runSearch();
      }
   }

   private void layout() {
      this.winW = Math.min(this.width - 16, 700);
      this.winH = Math.min(this.height - 16, 400);
      this.winX = (this.width - this.winW) / 2;
      this.winY = (this.height - this.winH) / 2;
      this.listX2 = this.winX + Math.max(170, (int)(this.winW * 0.46));
      this.listTop = this.winY + (this.kind == ModrinthScreen.Kind.MODS ? 72 : 54);
      this.listBottom = this.winY + this.winH - 30;
      if (this.query != null) {
         this.query.setX(this.winX + 26);
         this.query.setY(this.winY + 34);
         this.query.setWidth(this.listX2 - this.winX - 104);
      }
   }

   private void runSearch() {
      String text = this.query == null ? "" : this.query.getValue().trim();
      int id = ++this.requestId;
      this.loading = true;
      this.error = null;
      ModrinthScreen.Kind searching = this.kind;
      if (this.kind == ModrinthScreen.Kind.MODS && "".equals(CATEGORIES[this.category][1]) && !text.isEmpty()) {
         this.category = 1;
      }

      int cat0 = this.category;
      int sort0 = !text.isEmpty() && this.sort == 1 ? 1 : this.sort;
      CompletableFuture.<List<ModrinthClient.SearchHit>>supplyAsync(() -> {
         try {
            if (searching == ModrinthScreen.Kind.RESOURCE_PACKS) {
               return this.modrinth.searchResourcePacks(text, 0);
            } else {
               String cat = CATEGORIES[cat0][1];
               if ("".equals(cat)) {
                  return text.isEmpty() ? this.modrinth.projects(RECOMMENDED) : this.modrinth.search(text, 0, null, sort0);
               } else {
                  return this.modrinth.search(text, 0, cat, sort0);
               }
            }
         } catch (Exception var6) {
            throw new RuntimeException(Http.describe(var6));
         }
      }, Util.nonCriticalIoPool()).whenComplete((result, failure) -> this.minecraft.execute(() -> {
         if (id == this.requestId) {
            this.loading = false;
            if (failure != null) {
               this.error = "Could not reach Modrinth: " + (failure.getCause() != null ? failure.getCause().getMessage() : failure.getMessage());
            } else {
               this.hits = result;
               this.scroll = 0.0;
               this.selected = result.isEmpty() ? null : (ModrinthClient.SearchHit)result.get(0);
            }
         }
      }));
   }

   private void cycleSort() {
      this.sort = (this.sort + 1) % ModrinthClient.SORTS.length;
      if ("".equals(CATEGORIES[this.category][1])) {
         this.category = 1;
      }

      this.runSearch();
   }

   private void selectCategory(int index) {
      if (index != this.category) {
         this.category = index;
         this.scroll = 0.0;
         this.runSearch();
      }
   }

   private void requestDetails(ModrinthClient.SearchHit hit) {
      if (this.kind == ModrinthScreen.Kind.MODS && this.detailsRequested.add(hit.projectId())) {
         CompletableFuture.runAsync(() -> {
            try {
               this.details.put(hit.projectId(), this.modrinth.details(hit.projectId()));
            } catch (Exception var3) {
               this.detailsRequested.remove(hit.projectId());
            }
         }, Util.nonCriticalIoPool());
      }
   }

   @Nullable
   public static String builtIn(String slug) {
      return BUILT_IN.get(slug);
   }

   public static String plainText(String markdown) {
      if (markdown == null) {
         return "";
      } else {
         String s = markdown.replace("\r", "");
         s = s.replaceAll("(?s)<!--.*?-->", "");
         s = s.replaceAll("!\\[[^\\]]*]\\([^)]*\\)", "");
         s = s.replaceAll("\\[([^\\]]*)]\\([^)]*\\)", "$1");
         s = s.replaceAll("(?i)<br\\s*/?>", "\n");
         s = s.replaceAll("(?i)</(p|div|h[1-6]|li|tr)>", "\n");
         s = s.replaceAll("(?i)<li[^>]*>", "- ");
         s = s.replaceAll("<[^>]+>", "");
         s = s.replaceAll("(?m)^\\s{0,3}#{1,6}\\s*", "");
         s = s.replaceAll("(?m)^\\s*>\\s?", "");
         s = s.replaceAll("(?m)^\\s*[-*_]{3,}\\s*$", "");
         s = s.replaceAll("(?m)^\\s*[*+]\\s+", "- ");
         s = s.replaceAll("(?m)^\\|?\\s*:?-{2,}.*$", "");
         s = s.replaceAll("(?<![\\w*])\\*(?=\\S)([^*\\n]+?)(?<=\\S)\\*(?![\\w*])", "$1");
         s = s.replace("|", "  ").replace("**", "").replace("__", "").replace("`", "").replace("~~", "");
         s = s.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ").replace("&quot;", "\"");
         s = s.replaceAll("[ \t]+\n", "\n").replaceAll("\n{3,}", "\n\n");
         return s.strip();
      }
   }

   private void installSelected() {
      if (this.kind == ModrinthScreen.Kind.RESOURCE_PACKS) {
         this.installSelectedPack();
      } else {
         ModrinthClient.SearchHit hit = this.selected;
         if (hit != null && !this.installState.containsKey(hit.projectId())) {
            this.installState.put(hit.projectId(), "Installing...");
            CompletableFuture.<List<String>>supplyAsync(
                  () -> {
                     try {
                        return this.modrinth
                           .install(
                              hit.projectId(),
                              NightshadeClient.client().mods().modsDir(),
                              message -> this.minecraft.execute(() -> this.installState.put(hit.projectId(), message))
                           );
                     } catch (Exception var3) {
                        throw new RuntimeException(Http.describe(var3));
                     }
                  },
                  Util.nonCriticalIoPool()
               )
               .whenComplete(
                  (files, failure) -> this.minecraft
                     .execute(
                        () -> {
                           if (failure != null) {
                              String message = failure.getCause() != null ? failure.getCause().getMessage() : failure.getMessage();
                              this.installState.put(hit.projectId(), "Failed: " + message);
                              NightshadeClient.client().notifications().error("Modrinth", hit.title() + ": " + message);
                           } else {
                              String summary = files.isEmpty() ? "Already installed" : "Installed - restart to load";
                              this.installState.put(hit.projectId(), summary);
                              NightshadeClient.client()
                                 .notifications()
                                 .success(
                                    "Modrinth",
                                    files.isEmpty()
                                       ? hit.title() + " is already installed"
                                       : "Installed " + String.join(", ", files) + ". Restart Minecraft to load " + (files.size() == 1 ? "it" : "them") + "."
                                 );
                           }
                        }
                     )
               );
         }
      }
   }

   private void installSelectedPack() {
      ModrinthClient.SearchHit hit = this.selected;
      if (hit != null && (!this.installState.containsKey(hit.projectId()) || this.installState.get(hit.projectId()).startsWith("Failed"))) {
         this.installState.put(hit.projectId(), "Installing...");
         Path packsDir = this.minecraft.getResourcePackDirectory();
         CompletableFuture.<String>supplyAsync(
               () -> {
                  try {
                     String name = this.modrinth
                        .installResourcePack(
                           hit.projectId(), packsDir, message -> this.minecraft.execute(() -> this.installState.put(hit.projectId(), message))
                        );
                     if (name == null) {
                        ModrinthClient.Version version = this.modrinth.latestResourcePackVersion(hit.projectId());
                        return version == null ? "" : "=" + ModrinthClient.safeFileName(version.file().filename());
                     } else {
                        return name;
                     }
                  } catch (Exception var5) {
                     throw new RuntimeException(Http.describe(var5));
                  }
               },
               Util.nonCriticalIoPool()
            )
            .whenComplete(
               (name, failure) -> this.minecraft
                  .execute(
                     () -> {
                        if (failure != null) {
                           String message = failure.getCause() != null ? failure.getCause().getMessage() : failure.getMessage();
                           this.installState.put(hit.projectId(), "Failed: " + message);
                           NightshadeClient.client().notifications().error("Modrinth", hit.title() + ": " + message);
                        } else {
                           boolean already = name.startsWith("=");
                           String file = already ? name.substring(1) : name;
                           if (!file.isEmpty()) {
                              this.packFiles.put(hit.projectId(), file);
                           }

                           this.installState.put(hit.projectId(), already ? "Already installed" : "Installed");
                           NightshadeClient.client()
                              .notifications()
                              .success("Modrinth", already ? hit.title() + " is already installed" : "Installed " + file + ". Press Enable to use it now.");
                        }
                     }
                  )
            );
      }
   }

   private void enableSelectedPack() {
      ModrinthClient.SearchHit hit = this.selected;
      String file = hit == null ? null : this.packFiles.get(hit.projectId());
      if (file != null) {
         PackRepository repository = this.minecraft.getResourcePackRepository();
         repository.reload();
         String id = "file/" + file;
         if (!repository.getAvailableIds().contains(id)) {
            NightshadeClient.client().notifications().error("Modrinth", "Minecraft did not recognise " + file + " as a resource pack");
         } else {
            List<String> selectedIds = new ArrayList<>(repository.getSelectedIds());
            if (selectedIds.contains(id)) {
               this.installState.put(hit.projectId(), "Enabled");
            } else {
               selectedIds.add(id);
               repository.setSelected(selectedIds);
               this.minecraft.options.updateResourcePacks(repository);
               this.installState.put(hit.projectId(), "Enabled");
               NightshadeClient.client().notifications().success("Modrinth", hit.title() + " enabled");
            }
         }
      }
   }

   private void openPage() {
      if (this.selected != null) {
         ConfirmLinkScreen.confirmLinkNow(
            this, URI.create("https://modrinth.com/" + (this.kind == ModrinthScreen.Kind.MODS ? "mod/" : "resourcepack/") + this.selected.slug())
         );
      }
   }

   public void onClose() {
      this.minecraft.gui.setScreen(this.parent);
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
      RenderUtil.horizontalGradient(ctx, this.winX + 10, this.winY, this.winX + this.winW / 2, this.winY + 1, 0, -14952086);
      RenderUtil.horizontalGradient(ctx, this.winX + this.winW / 2, this.winY, this.winX + this.winW - 10, this.winY + 1, -14952086, 0);
      Fonts.draw(ctx, "Browse Modrinth", this.winX + 14, this.winY + 12, -1906960, false);
      this.tabsX = this.winX + 14 + Fonts.width("Browse Modrinth") + 12;
      this.tabModsW = GuiDraw.pillWidth("Mods");
      this.tabPacksW = GuiDraw.pillWidth("Resource Packs");
      int tabY = this.winY + 8;
      GuiDraw.pill(
         ctx,
         this.tabsX,
         tabY,
         "Mods",
         15,
         RenderUtil.isHovered(mouseX, mouseY, this.tabsX, tabY, this.tabsX + this.tabModsW, tabY + 15),
         this.kind == ModrinthScreen.Kind.MODS ? -1906960 : Theme.TEXT_MUTED,
         this.kind == ModrinthScreen.Kind.MODS ? -14708910 : Theme.PANEL
      );
      int px = this.tabsX + this.tabModsW + 4;
      GuiDraw.pill(
         ctx,
         px,
         tabY,
         "Resource Packs",
         15,
         RenderUtil.isHovered(mouseX, mouseY, px, tabY, px + this.tabPacksW, tabY + 15),
         this.kind == ModrinthScreen.Kind.RESOURCE_PACKS ? -1906960 : Theme.TEXT_MUTED,
         this.kind == ModrinthScreen.Kind.RESOURCE_PACKS ? -14708910 : Theme.PANEL
      );
      String sub = (this.kind == ModrinthScreen.Kind.MODS ? "Fabric" : "Resource packs") + "  |  Minecraft " + SharedConstants.getCurrentVersion().name();
      int subX = px + this.tabPacksW + 10;
      if (subX + Fonts.width(sub) < this.winX + this.winW - 12) {
         Fonts.draw(ctx, sub, subX, this.winY + 12, Theme.TEXT_DIM, false);
      }

      RenderUtil.roundedRect(ctx, this.winX + 12, this.winY + 29, this.listX2 - 70, this.winY + 46, 4, this.query.isFocused() ? Theme.SELECTED : Theme.PANEL);
      RenderUtil.roundedOutline(ctx, this.winX + 12, this.winY + 29, this.listX2 - 70, this.winY + 46, 4, this.query.isFocused() ? Theme.accent() : 654311423);
      PixelIcons.search(ctx, this.winX + 16, this.winY + 34, Theme.TEXT_DIM);
      this.query.extractRenderState(ctx);
      this.search.render(ctx, this.listX2 - 64, this.winY + 29, 64, 17, mouseX, mouseY);
      if (this.kind == ModrinthScreen.Kind.MODS) {
         this.renderChips(ctx, mouseX, mouseY);
      }

      this.renderList(ctx, mouseX, mouseY);
      this.renderDetails(ctx, mouseX, mouseY);
      this.back.render(ctx, this.winX + this.winW - 82, this.winY + this.winH - 24, 70, 16, mouseX, mouseY);
      Fonts.draw(
         ctx,
         Fonts.trim("Data from modrinth.com  -  downloads are checked against Modrinth's SHA-512", this.winW - 110),
         this.winX + 14,
         this.winY + this.winH - 20,
         Theme.TEXT_DIM,
         false
      );
      Notifications.renderIfEnabled(ctx);
   }

   private void renderChips(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
      int y = this.winY + 51;
      String sortLabel = "Sort: "
         + (!"".equals(CATEGORIES[this.category][1]) || this.query != null && !this.query.getValue().isBlank() ? ModrinthClient.SORTS[this.sort] : "Curated");
      this.sortButton.label(sortLabel);
      int sw = this.sortButton.preferredWidth();
      int limit = this.winX + this.winW - 12 - sw - 8;
      int x = this.winX + 12;

      for (int i = 0; i < CATEGORIES.length; i++) {
         String label = CATEGORIES[i][0];
         int w = GuiDraw.pillWidth(label);
         if (x + w > limit) {
            this.chipRects[i] = new int[]{0, 0, 0, 0};
         } else {
            this.chipRects[i] = new int[]{x, y, x + w, y + 15};
            boolean active = i == this.category;
            boolean hovered = RenderUtil.isHovered(mouseX, mouseY, x, y, x + w, y + 15);
            GuiDraw.pill(ctx, x, y, label, 15, hovered, active ? -1906960 : Theme.TEXT_MUTED, active ? -14708910 : (hovered ? Theme.PANEL_HOVER : Theme.PANEL));
            x += w + 4;
         }
      }

      this.sortButton.render(ctx, this.winX + this.winW - 12 - sw, y, sw, 15, mouseX, mouseY);
   }

   private void renderList(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
      int x1 = this.winX + 12;
      int x2 = this.listX2;
      List<ModrinthClient.SearchHit> list = this.hits;
      int maxScroll = Math.max(0, list.size() * 33 - (this.listBottom - this.listTop));
      this.scroll = Math.max(0.0, Math.min((double)maxScroll, this.scroll));
      ctx.enableScissor(x1, this.listTop, x2 + 1, this.listBottom);

      for (int i = 0; i < list.size(); i++) {
         ModrinthClient.SearchHit hit = list.get(i);
         int y = this.listTop + i * 33 - (int)this.scroll;
         if (y + 30 >= this.listTop && y <= this.listBottom) {
            boolean hovered = mouseY >= this.listTop && mouseY < this.listBottom && RenderUtil.isHovered(mouseX, mouseY, x1, y, x2, y + 30);
            RenderUtil.roundedRect(ctx, x1, y, x2, y + 30, 5, hit == this.selected ? Theme.SELECTED : (hovered ? Theme.PANEL_HOVER : Theme.PANEL));
            this.drawIcon(ctx, hit, x1 + 5, y + 4, 22);
            String feature = this.kind == ModrinthScreen.Kind.MODS ? builtIn(hit.slug()) : null;
            int tagW = feature == null ? 0 : Fonts.width("Built in") + 8;
            Fonts.draw(ctx, Fonts.trim(hit.title(), x2 - x1 - 40 - tagW), x1 + 32, y + 5, -1906960, false);
            if (feature != null) {
               RenderUtil.roundedRect(ctx, x2 - 6 - tagW, y + 4, x2 - 6, y + 14, 3, ColorUtil.withAlpha(-14249, 64));
               Fonts.draw(ctx, "Built in", x2 - 2 - tagW, y + 5, -14249, false);
            }

            String sub = this.installState
               .getOrDefault(hit.projectId(), (hit.author().isEmpty() ? "" : "by " + hit.author() + "  |  ") + compact(hit.downloads()) + " downloads");
            Fonts.draw(
               ctx,
               Fonts.trim(sub, x2 - x1 - 40),
               x1 + 32,
               y + 17,
               this.installState.containsKey(hit.projectId()) ? Theme.accentLight() : Theme.TEXT_DIM,
               false
            );
         }
      }

      ctx.disableScissor();
      if (this.loading) {
         Fonts.drawCentered(ctx, "Searching Modrinth...", (x1 + x2) / 2, this.listTop + 16, Theme.TEXT_DIM, false);
      } else if (this.error != null) {
         int ly = this.listTop + 10;

         for (FormattedCharSequence line : this.font.split(Fonts.text(this.error), x2 - x1 - 10)) {
            ctx.text(this.font, line, x1 + 5, ly, -41862, false);
            ly += 9 + 2;
         }
      } else if (list.isEmpty()) {
         Fonts.drawCentered(
            ctx, this.kind == ModrinthScreen.Kind.MODS ? "No mods found" : "No resource packs found", (x1 + x2) / 2, this.listTop + 16, Theme.TEXT_DIM, false
         );
      }
   }

   private void renderDetails(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
      int x1 = this.listX2 + 10;
      int x2 = this.winX + this.winW - 12;
      int top = this.kind == ModrinthScreen.Kind.MODS ? this.winY + 72 : this.winY + 29;
      RenderUtil.roundedRect(ctx, x1, top, x2, this.listBottom, 6, Theme.tint(1611926308));
      ModrinthClient.SearchHit hit = this.selected;
      if (hit != null) {
         if (!hit.projectId().equals(this.detailsFor)) {
            this.detailsFor = hit.projectId();
            this.detailsScroll = 0.0;
         }

         this.requestDetails(hit);
         ModrinthClient.ProjectDetails info = this.kind == ModrinthScreen.Kind.MODS ? this.details.get(hit.projectId()) : null;
         int y = top + 10;
         this.drawIcon(ctx, hit, x1 + 10, y, 36);
         int tx = x1 + 54;
         Fonts.draw(ctx, Fonts.trim(hit.title(), x2 - tx - 8), tx, y + 2, -1906960, false);
         String byline = hit.author().isEmpty() ? (info == null ? "" : String.join(", ", info.categories())) : "by " + hit.author();
         Fonts.draw(ctx, Fonts.trim(byline, x2 - tx - 8), tx, y + 13, Theme.TEXT_DIM, false);
         String stats = compact(hit.downloads()) + " downloads" + (info == null ? "" : "  |  " + compact(info.followers()) + " followers");
         Fonts.draw(ctx, Fonts.trim(stats, x2 - tx - 8), tx, y + 24, -14952086, false);
         y += 46;
         String feature = this.kind == ModrinthScreen.Kind.MODS ? builtIn(hit.slug()) : null;
         if (feature != null) {
            List<FormattedCharSequence> warn = this.font
               .split(Fonts.text("Nightshade already has " + feature + " built in - you may not need this mod."), x2 - x1 - 32);
            int wh = warn.size() * (Fonts.height() + 2) + 8;
            RenderUtil.roundedRect(ctx, x1 + 10, y, x2 - 10, y + wh, 4, ColorUtil.withAlpha(-14249, 48));
            RenderUtil.rect(ctx, x1 + 10, y, x1 + 12, y + wh, -14249);
            int wy = y + 5;

            for (FormattedCharSequence line : warn) {
               ctx.text(this.font, line, x1 + 18, wy, -14249, false);
               wy += Fonts.height() + 2;
            }

            y += wh + 6;
         }

         String state = this.installState.get(hit.projectId());
         int bw = (x2 - x1 - 26) / 2;
         if (this.kind == ModrinthScreen.Kind.RESOURCE_PACKS) {
            boolean failed = state != null && state.startsWith("Failed");
            boolean downloaded = this.packFiles.containsKey(hit.projectId());
            if (downloaded) {
               boolean enabled = "Enabled".equals(state);
               this.enablePack.label(enabled ? "Enabled" : "Enable");
               this.enablePack.enabled(!enabled);
               this.enablePack.render(ctx, x1 + 10, y, bw, 18, mouseX, mouseY);
            } else {
               this.install.label(state == null ? "Install" : (failed ? "Retry" : state));
               this.install.enabled(state == null || failed);
               this.install.render(ctx, x1 + 10, y, bw, 18, mouseX, mouseY);
            }

            this.page.render(ctx, x1 + 16 + bw, y, bw, 18, mouseX, mouseY);
         } else {
            boolean alreadyLoaded = FabricLoader.getInstance().isModLoaded(hit.slug()) || FabricLoader.getInstance().isModLoaded(hit.slug().replace('-', '_'));
            this.install.label(state != null ? (state.startsWith("Failed") ? "Retry" : state) : (alreadyLoaded ? "Installed" : "Install"));
            this.install.enabled(state == null && !alreadyLoaded || state != null && state.startsWith("Failed"));
            this.install.render(ctx, x1 + 10, y, bw, 18, mouseX, mouseY);
            this.page.render(ctx, x1 + 16 + bw, y, bw, 18, mouseX, mouseY);
         }

         y += 26;
         if (info != null) {
            String facts = (info.license().isEmpty() ? "" : info.license() + "  |  ")
               + "Updated "
               + info.updated()
               + "  |  "
               + sides(info.clientSide(), info.serverSide());
            Fonts.draw(ctx, Fonts.trim(facts, x2 - x1 - 20), x1 + 10, y, Theme.TEXT_DIM, false);
            y += Fonts.height() + 4;
            if (!info.dependencyNames().isEmpty()) {
               Fonts.draw(ctx, Fonts.trim("Also installs: " + String.join(", ", info.dependencyNames()), x2 - x1 - 20), x1 + 10, y, Theme.accentLight(), false);
               y += Fonts.height() + 4;
            }
         } else if (this.kind == ModrinthScreen.Kind.MODS) {
            Fonts.draw(ctx, "Loading details...", x1 + 10, y, Theme.TEXT_DIM, false);
            y += Fonts.height() + 4;
         }

         y += 2;
         Fonts.draw(ctx, "Description", x1 + 10, y, Theme.accentLight(), false);
         y += Fonts.height() + 4;
         String text = info != null && !info.body().isBlank() ? plainText(info.body()) : (hit.description().isBlank() ? "No description." : hit.description());
         int bottom = this.listBottom - 16;
         this.detailsTextTop = y;
         this.detailsTextBottom = bottom;
         List<FormattedCharSequence> lines = new ArrayList<>();

         for (String paragraph : text.split("\n")) {
            if (paragraph.isBlank()) {
               lines.add(FormattedCharSequence.EMPTY);
            } else {
               lines.addAll(this.font.split(Fonts.text(paragraph), x2 - x1 - 20));
            }
         }

         int lineH = Fonts.height() + 2;
         double maxScroll = Math.max(0, lines.size() * lineH - (bottom - y));
         this.detailsScroll = Math.max(0.0, Math.min(maxScroll, this.detailsScroll));
         ctx.enableScissor(x1 + 4, y, x2 - 4, bottom);
         int ly = y - (int)this.detailsScroll;

         for (FormattedCharSequence line : lines) {
            if (ly + lineH >= y && ly <= bottom) {
               ctx.text(this.font, line, x1 + 10, ly, Theme.TEXT_MUTED, false);
            }

            ly += lineH;
         }

         ctx.disableScissor();
         if (maxScroll > 0.0) {
            int trackH = bottom - y;
            int thumbH = Math.max(12, (int)((double)trackH * trackH / (lines.size() * lineH)));
            int thumbY = y + (int)((trackH - thumbH) * (this.detailsScroll / maxScroll));
            RenderUtil.roundedRect(ctx, x2 - 7, thumbY, x2 - 4, thumbY + thumbH, 1, 1358954495);
         }

         if (state != null && state.startsWith("Failed")) {
            Fonts.draw(ctx, Fonts.trim(state, x2 - x1 - 20), x1 + 10, this.listBottom - 14, -41862, false);
         } else if (this.kind == ModrinthScreen.Kind.MODS && state != null && state.startsWith("Installed")) {
            Fonts.draw(ctx, "Restart Minecraft to load it", x1 + 10, this.listBottom - 14, -14249, false);
            int rw = this.restartNow.preferredWidth();
            this.restartNow.render(ctx, x2 - 10 - rw, this.listBottom - 18, rw, 15, mouseX, mouseY);
         } else if (this.kind == ModrinthScreen.Kind.RESOURCE_PACKS && this.packFiles.containsKey(hit.projectId()) && !"Enabled".equals(state)) {
            Fonts.draw(ctx, "Downloaded to resourcepacks - Enable turns it on now", x1 + 10, this.listBottom - 14, Theme.accentLight(), false);
         }
      }
   }

   private static String sides(String client, String server) {
      boolean c = !"unsupported".equals(client);
      boolean sv = !"unsupported".equals(server) && !server.isEmpty();
      return c && sv ? "Client and server" : (sv ? "Server only" : "Client side");
   }

   private void drawIcon(GuiGraphicsExtractor ctx, ModrinthClient.SearchHit hit, int x, int y, int size) {
      ModIcons.Icon icon = this.icons.get(hit.iconUrl());
      if (icon != null) {
         ctx.blit(GuiPipeline.TEXTURED, icon.id(), x, y, 0.0F, 0.0F, size, size, icon.width(), icon.height(), icon.width(), icon.height());
      } else {
         RenderUtil.roundedRect(ctx, x, y, x + size, y + size, 4, ColorUtil.withAlpha(-14952086, 64));
         Fonts.drawCentered(
            ctx,
            hit.title().isEmpty() ? "?" : hit.title().substring(0, 1).toUpperCase(Locale.ROOT),
            x + size / 2,
            y + (size - Fonts.height()) / 2 + 1,
            -14952086,
            false
         );
      }
   }

   private static String compact(long value) {
      if (value >= 1000000L) {
         return String.format(Locale.ROOT, "%.1fM", value / 1000000.0);
      } else {
         return value >= 1000L ? String.format(Locale.ROOT, "%.1fk", value / 1000.0) : Long.toString(value);
      }
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      if (button == 0 && RenderUtil.isHovered(mouseX, mouseY, this.tabsX, this.winY + 8, this.tabsX + this.tabModsW, this.winY + 23)) {
         this.switchKind(ModrinthScreen.Kind.MODS);
         return true;
      } else {
         int packsTabX = this.tabsX + this.tabModsW + 4;
         if (button == 0 && RenderUtil.isHovered(mouseX, mouseY, packsTabX, this.winY + 8, packsTabX + this.tabPacksW, this.winY + 23)) {
            this.switchKind(ModrinthScreen.Kind.RESOURCE_PACKS);
            return true;
         } else if (this.kind == ModrinthScreen.Kind.MODS
            && this.selected != null
            && this.installState.getOrDefault(this.selected.projectId(), "").startsWith("Installed")
            && this.restartNow.click(mouseX, mouseY, button)) {
            return true;
         } else {
            if (this.kind == ModrinthScreen.Kind.MODS && button == 0) {
               if (this.sortButton.click(mouseX, mouseY, button)) {
                  return true;
               }

               for (int i = 0; i < CATEGORIES.length; i++) {
                  int[] r = this.chipRects[i];
                  if (r[2] > r[0] && RenderUtil.isHovered(mouseX, mouseY, r[0], r[1], r[2], r[3])) {
                     this.selectCategory(i);
                     return true;
                  }
               }
            }

            boolean packReady = this.kind == ModrinthScreen.Kind.RESOURCE_PACKS
               && this.selected != null
               && this.packFiles.containsKey(this.selected.projectId());
            if (!this.search.click(mouseX, mouseY, button)
               && (packReady ? !this.enablePack.click(mouseX, mouseY, button) : !this.install.click(mouseX, mouseY, button))
               && !this.page.click(mouseX, mouseY, button)
               && !this.back.click(mouseX, mouseY, button)) {
               if (RenderUtil.isHovered(mouseX, mouseY, this.winX + 12, this.winY + 29, this.listX2 - 70, this.winY + 46)) {
                  this.setFocused(this.query);
                  this.query.setFocused(true);
                  return true;
               } else {
                  this.query.setFocused(false);
                  if (button == 0 && mouseY >= this.listTop && mouseY < this.listBottom && mouseX >= this.winX + 12 && mouseX < this.listX2) {
                     int index = (int)((mouseY - this.listTop + this.scroll) / 33.0);
                     if (index >= 0 && index < this.hits.size()) {
                        this.selected = this.hits.get(index);
                        return true;
                     }
                  }

                  return false;
               }
            } else {
               return true;
            }
         }
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      if (mouseX < this.listX2) {
         this.scroll -= verticalAmount * 24.0;
      } else if (mouseY >= this.detailsTextTop && mouseY <= this.detailsTextBottom) {
         this.detailsScroll -= verticalAmount * 24.0;
      }

      return true;
   }

   @Override
   protected boolean onKeyPressed(int keyCode, int scanCode, int modifiers) {
      if (!this.query.isFocused() || keyCode != 40 && keyCode != 88) {
         return false;
      } else {
         this.runSearch();
         return true;
      }
   }

   public boolean isLoadingForTest() {
      return this.loading;
   }

   public List<ModrinthClient.SearchHit> hitsForTest() {
      return this.hits;
   }

   @Nullable
   public String errorForTest() {
      return this.error;
   }

   public void searchForTest(String text) {
      this.query.setValue(text);
      this.runSearch();
   }

   public void selectForTest(ModrinthClient.SearchHit hit) {
      this.selected = hit;
   }

   public void installForTest() {
      this.installSelected();
   }

   public Map<String, String> installStateForTest() {
      return this.installState;
   }

   public void categoryForTest(int index) {
      this.selectCategory(index);
   }

   @Nullable
   public ModrinthClient.ProjectDetails detailsForTest(String projectId) {
      return this.details.get(projectId);
   }

   public void switchKindForTest(ModrinthScreen.Kind newKind) {
      this.switchKind(newKind);
   }

   public void enablePackForTest() {
      this.enableSelectedPack();
   }

   public Map<String, String> packFilesForTest() {
      return this.packFiles;
   }

   public static enum Kind {
      MODS,
      RESOURCE_PACKS;
   }
}
