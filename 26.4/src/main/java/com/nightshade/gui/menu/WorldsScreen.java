package com.nightshade.gui.menu;

import com.mojang.blaze3d.platform.NativeImage;
import com.nightshade.NightshadeClient;
import com.nightshade.gui.GuiDraw;
import com.nightshade.gui.widget.NsButton;
import com.nightshade.module.interfaces.Notifications;
import com.nightshade.render.Animation;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.Fx;
import com.nightshade.render.MenuBackground;
import com.nightshade.render.PixelIcons;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import com.nightshade.util.Log;
import java.io.InputStream;
import java.nio.file.Files;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.FaviconTexture;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.EditWorldScreen;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.LevelSummary;
import net.minecraft.world.level.storage.LevelStorageSource.LevelStorageAccess;
import org.jetbrains.annotations.Nullable;

public final class WorldsScreen extends NsMenuScreen {
   private static final int ROW_H = 40;
   private static final int GAP = 4;
   @Nullable
   private final Screen parent;
   private final List<LevelSummary> worlds = new ArrayList<>();
   private final Map<String, FaviconTexture> icons = new HashMap<>();
   private final Map<String, Animation> hover = new HashMap<>();
   private final Animation scroll = new Animation(18.0F, 0.0F);
   private double scrollTarget;
   private LevelSummary selected;
   private boolean loading = true;
   private String error;
   private EditBox search;
   private long lastClick;
   private long openedAt = System.nanoTime();
   private final NsButton play = new NsButton("Play", NsButton.Style.PRIMARY, this::playSelected);
   private final NsButton create = new NsButton("Create New", NsButton.Style.SECONDARY, this::createNew);
   private final NsButton edit = new NsButton("Edit", NsButton.Style.SECONDARY, this::editSelected);
   private final NsButton delete = new NsButton("Delete", NsButton.Style.GHOST, this::deleteSelected);
   private final NsButton back = new NsButton("Back", NsButton.Style.GHOST, this::onClose);
   private int px1;
   private int py1;
   private int px2;
   private int py2;
   private int listTop;
   private int listBottom;

   public WorldsScreen(@Nullable Screen parent) {
      super(Component.literal("Singleplayer"));
      this.parent = parent;
   }

   protected void init() {
      this.layout();
      this.search = new EditBox(this.font, this.px2 - 144, this.py1 + 13, 128, 14, Component.literal("Search"));
      this.search.setBordered(false);
      this.search.setTextColor(-1906960);
      this.search.setHint(Component.literal("Search worlds..."));
      this.search.setResponder(text -> {
         this.scrollTarget = 0.0;
         this.pickFirstVisible();
      });
      this.addWidget(this.search);
      this.reload();
   }

   @Override
   public void added() {
      super.added();
      this.openedAt = System.nanoTime();
   }

   private void layout() {
      int w = Math.min(this.width - 32, 600);
      int h = this.height - 4;
      this.px1 = (this.width - w) / 2;
      this.px2 = this.px1 + w;
      this.py1 = 2;
      this.py2 = this.py1 + h;
      this.listTop = this.py1 + 40;
      this.listBottom = this.py2 - 32;
      if (this.search != null) {
         this.search.setX(this.px2 - 144);
         this.search.setY(this.py1 + 13);
      }
   }

   private void reload() {
      this.loading = true;
      this.error = null;
      LevelStorageSource source = this.minecraft.getLevelSource();

      try {
         source.loadLevelSummaries(source.findLevelCandidates()).whenComplete((list, failure) -> this.minecraft.execute(() -> {
            this.loading = false;
            if (failure != null) {
               this.error = "Could not read your worlds: " + failure.getMessage();
            } else {
               this.worlds.clear();
               this.worlds.addAll(list);
               this.worlds.sort((a, b) -> Long.compare(b.getLastPlayed(), a.getLastPlayed()));
               if (this.selected == null || this.worlds.stream().noneMatch(w -> w.getLevelId().equals(this.selected.getLevelId()))) {
                  this.selected = null;
                  this.pickFirstVisible();
               }
            }
         }));
      } catch (Exception var3) {
         this.loading = false;
         this.error = "Could not read your worlds: " + var3.getMessage();
      }
   }

   private List<LevelSummary> visible() {
      String q = this.search == null ? "" : this.search.getValue().trim().toLowerCase(Locale.ROOT);
      if (q.isEmpty()) {
         return this.worlds;
      } else {
         List<LevelSummary> out = new ArrayList<>();

         for (LevelSummary w : this.worlds) {
            if (w.getLevelName().toLowerCase(Locale.ROOT).contains(q) || w.getLevelId().toLowerCase(Locale.ROOT).contains(q)) {
               out.add(w);
            }
         }

         return out;
      }
   }

   private void pickFirstVisible() {
      List<LevelSummary> v = this.visible();
      this.selected = v.isEmpty() ? null : v.get(0);
   }

   private void playSelected() {
      if (this.selected != null && !this.selected.isDisabled()) {
         this.minecraft.createWorldOpenFlows().openWorld(this.selected.getLevelId(), () -> this.minecraft.gui.setScreen(this));
      }
   }

   private void createNew() {
      CreateWorldScreen.openFresh(this.minecraft, () -> this.minecraft.gui.setScreen(this));
   }

   private void editSelected() {
      if (this.selected != null) {
         String id = this.selected.getLevelId();

         try {
            LevelStorageAccess access = this.minecraft.getLevelSource().createAccess(id);
            this.minecraft.gui.setScreen(EditWorldScreen.create(this.minecraft, access, changed -> {
               try {
                  access.close();
               } catch (Exception var4) {
               }

               this.reload();
               this.minecraft.gui.setScreen(this);
            }));
         } catch (Exception var3) {
            Log.warn("Cannot edit world {}: {}", id, var3.toString());
            NightshadeClient.client().notifications().error("Worlds", "Cannot edit " + this.selected.getLevelName() + ": " + var3.getMessage());
         }
      }
   }

   private void deleteSelected() {
      if (this.selected != null) {
         LevelSummary world = this.selected;
         this.minecraft
            .gui
            .setScreen(
               new ConfirmScreen(
                  confirmed -> {
                     if (confirmed) {
                        try {
                           LevelStorageAccess access = this.minecraft.getLevelSource().createAccess(world.getLevelId());

                           try {
                              access.deleteLevel();
                              NightshadeClient.client().notifications().info("Worlds", "Deleted " + world.getLevelName());
                           } catch (Throwable var7) {
                              if (access != null) {
                                 try {
                                    access.close();
                                 } catch (Throwable var6) {
                                    var7.addSuppressed(var6);
                                 }
                              }

                              throw var7;
                           }

                           if (access != null) {
                              access.close();
                           }
                        } catch (Exception var8) {
                           NightshadeClient.client().notifications().error("Worlds", "Could not delete: " + var8.getMessage());
                        }

                        this.selected = null;
                        this.reload();
                     }

                     this.minecraft.gui.setScreen(this);
                  },
                  Component.literal("Delete \"" + world.getLevelName() + "\"?"),
                  Component.literal("This world will be lost forever (a long time!)"),
                  Component.literal("Delete"),
                  Component.literal("Cancel")
               )
            );
      }
   }

   public void onClose() {
      this.minecraft.gui.setScreen(this.parent);
   }

   @Override
   public void removed() {
      this.icons.values().forEach(icon -> {
         if (!icon.isClosed()) {
            icon.close();
         }
      });
      this.icons.clear();
      super.removed();
   }

   @Nullable
   private FaviconTexture icon(LevelSummary world) {
      FaviconTexture icon = this.icons.get(world.getLevelId());
      if (icon != null) {
         return icon.isClosed() ? null : icon;
      } else {
         icon = FaviconTexture.forWorld(this.minecraft.getTextureManager(), world.getLevelId());
         this.icons.put(world.getLevelId(), icon);

         try {
            if (world.getIcon() != null && Files.isRegularFile(world.getIcon())) {
               try (InputStream in = Files.newInputStream(world.getIcon())) {
                  icon.upload(NativeImage.read(in));
               }

               return icon;
            }
         } catch (Exception var8) {
            Log.warn("World icon of {} unreadable: {}", world.getLevelId(), var8.toString());
         }

         icon.close();
         return null;
      }
   }

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      this.layout();
      float a = Fx.easeOutCubic((float)(System.nanoTime() - this.openedAt) / 1.0E9F / 0.35F);
      int lift = Math.round((1.0F - a) * 12.0F);
      ctx.pose().pushMatrix();
      ctx.pose().translate(0.0F, lift);
      int accent = MenuBackground.accent();
      this.renderPage(ctx, this.px1, this.px2);
      RenderUtil.roundedRect(ctx, this.px1 + 12, this.py1 + 9, this.px1 + 34, this.py1 + 31, 5, ColorUtil.withAlpha(accent, 96));
      PixelIcons.menu(ctx, PixelIcons.MENU_SINGLEPLAYER, this.px1 + 14, this.py1 + 11, 2, -1448705, MenuBackground.accentLight());
      Fonts.draw(ctx, "Singleplayer", this.px1 + 42, this.py1 + 11, -1906960, false);
      Fonts.draw(
         ctx,
         this.loading ? "Loading worlds..." : this.worlds.size() + (this.worlds.size() == 1 ? " world" : " worlds"),
         this.px1 + 42,
         this.py1 + 22,
         Theme.TEXT_DIM,
         false
      );
      RenderUtil.roundedRect(
         ctx, this.px2 - 160, this.py1 + 9, this.px2 - 12, this.py1 + 27, 5, this.search.isFocused() ? Theme.tint(-534374328) : Theme.tint(-2146170076)
      );
      RenderUtil.roundedOutline(
         ctx, this.px2 - 160, this.py1 + 9, this.px2 - 12, this.py1 + 27, 5, this.search.isFocused() ? ColorUtil.withAlpha(accent, 208) : 822083583
      );
      PixelIcons.search(ctx, this.px2 - 156, this.py1 + 14, Theme.TEXT_DIM);
      this.search.extractRenderState(ctx);
      String tooltip = this.renderList(ctx, mouseX, mouseY - lift, accent);
      boolean has = this.selected != null;
      this.play.enabled(has && !this.selected.isDisabled());
      this.edit.enabled(has);
      this.delete.enabled(has);
      int by = this.py2 - 25;
      int bw = (this.px2 - this.px1 - 24 - 24) / 5;
      this.play.render(ctx, this.px1 + 12, by, bw, 17, mouseX, mouseY - lift);
      this.create.render(ctx, this.px1 + 12 + bw + 6, by, bw, 17, mouseX, mouseY - lift);
      this.edit.render(ctx, this.px1 + 12 + 2 * (bw + 6), by, bw, 17, mouseX, mouseY - lift);
      this.delete.render(ctx, this.px1 + 12 + 3 * (bw + 6), by, bw, 17, mouseX, mouseY - lift);
      this.back.render(ctx, this.px2 - 12 - bw, by, bw, 17, mouseX, mouseY - lift);
      ctx.pose().popMatrix();
      Notifications.renderIfEnabled(ctx);
      if (tooltip != null) {
         GuiDraw.tooltip(ctx, tooltip, mouseX, mouseY, this.width, this.height);
      }
   }

   private String renderList(GuiGraphicsExtractor ctx, int mouseX, int mouseY, int accent) {
      List<LevelSummary> list = this.visible();
      int x1 = this.px1 + 12;
      int x2 = this.px2 - 12;
      int total = list.size() * 44;
      double max = Math.max(0, total - (this.listBottom - this.listTop));
      this.scrollTarget = Math.max(0.0, Math.min(max, this.scrollTarget));
      int offset = Math.round(this.scroll.setTarget((float)this.scrollTarget).update());
      String tooltip = null;
      ctx.enableScissor(x1 - 2, this.listTop, x2 + 2, this.listBottom);
      DateFormat format = DateFormat.getDateTimeInstance(2, 3);

      for (int i = 0; i < list.size(); i++) {
         LevelSummary w = list.get(i);
         int y = this.listTop + i * 44 - offset;
         if (y + 40 >= this.listTop && y <= this.listBottom) {
            boolean inside = mouseY >= this.listTop && mouseY < this.listBottom;
            boolean hovered = inside && RenderUtil.isHovered(mouseX, mouseY, x1, y, x2, y + 40);
            float h = this.hover.computeIfAbsent(w.getLevelId(), k -> new Animation(16.0F, 0.0F)).setTarget(hovered ? 1.0F : 0.0F).update();
            boolean sel = this.selected != null && this.selected.getLevelId().equals(w.getLevelId());
            int fill = sel ? Theme.tint(-534111668) : ColorUtil.lerp(-2146170076, Theme.tint(-1071442112), h);
            RenderUtil.roundedRect(ctx, x1, y, x2, y + 40, 6, fill);
            RenderUtil.roundedOutline(
               ctx, x1, y, x2, y + 40, 6, sel ? ColorUtil.withAlpha(accent, 224) : ColorUtil.lerp(553648127, ColorUtil.withAlpha(accent, 144), h)
            );
            if (sel) {
               RenderUtil.roundedRect(ctx, x1 + 2, y + 8, x1 + 4, y + 40 - 8, 1, accent);
            }

            FaviconTexture icon = this.icon(w);
            int ix = x1 + 6;
            int iy = y + 4;
            if (icon != null) {
               ctx.blit(GuiPipeline.TEXTURED, icon.textureLocation(), ix, iy, 0.0F, 0.0F, 32, 32, 32, 32);
            } else {
               RenderUtil.roundedRect(ctx, ix, iy, ix + 32, iy + 32, 4, ColorUtil.withAlpha(accent, 64));
               PixelIcons.menu(ctx, PixelIcons.MENU_SINGLEPLAYER, ix + 7, iy + 7, 2, -1448705, MenuBackground.accentLight());
            }

            int tx = ix + 40;
            Fonts.draw(ctx, Fonts.trim(w.getLevelName(), x2 - tx - 80), tx, y + 6, -1906960, false);
            String when = w.getLastPlayed() > 0L ? format.format(new Date(w.getLastPlayed())) : "never played";
            Fonts.draw(ctx, Fonts.trim(w.getLevelId() + "  ·  " + when, x2 - tx - 8), tx, y + 17, Theme.TEXT_DIM, false);
            String mode = w.isHardcore() ? "Hardcore" : capitalise(w.getGameMode().getName());
            int bx = this.badge(ctx, tx, y + 27, mode, w.isHardcore() ? -41862 : accent);
            if (w.hasCommands()) {
               bx = this.badge(ctx, bx, y + 27, "Cheats", -14249);
            }

            this.badge(ctx, bx, y + 27, w.getWorldVersionName().getString(), Theme.tint(-7696472));
            if (w.isDisabled() || !w.isCompatible() || w.requiresManualConversion()) {
               String info = w.getInfo().getString();
               if (hovered) {
                  tooltip = info;
               }

               Fonts.draw(ctx, "!", x2 - 12, y + 6, -14249, false);
            }

            if (hovered || sel) {
               PixelIcons.menu(
                  ctx,
                  PixelIcons.MENU_PLAY,
                  x2 - 16,
                  y + 15,
                  1,
                  ColorUtil.withAlpha(MenuBackground.accentLight(), Math.round(255.0F * Math.max(h, sel ? 1.0F : 0.0F))),
                  0
               );
            }
         }
      }

      ctx.disableScissor();
      if (this.loading) {
         Fonts.drawCentered(ctx, "Loading worlds...", (x1 + x2) / 2, this.listTop + 20, Theme.TEXT_DIM, false);
      } else if (this.error != null) {
         Fonts.drawCentered(ctx, Fonts.trim(this.error, x2 - x1 - 10), (x1 + x2) / 2, this.listTop + 20, -41862, false);
      } else if (list.isEmpty()) {
         Fonts.drawCentered(
            ctx, this.worlds.isEmpty() ? "No worlds yet - press Create New" : "No worlds match", (x1 + x2) / 2, this.listTop + 20, Theme.TEXT_DIM, false
         );
      }

      if (max > 0.0) {
         int trackH = this.listBottom - this.listTop;
         int thumbH = Math.max(16, (int)(trackH * ((double)trackH / total)));
         int thumbY = this.listTop + (int)((trackH - thumbH) * (offset / max));
         RenderUtil.roundedRect(ctx, x2 + 4, thumbY, x2 + 6, thumbY + thumbH, 1, ColorUtil.withAlpha(accent, 144));
      }

      return tooltip;
   }

   private int badge(GuiGraphicsExtractor ctx, int x, int y, String text, int color) {
      int w = Fonts.width(text) + 6;
      RenderUtil.roundedRect(ctx, x, y - 1, x + w, y + 9, 3, ColorUtil.withAlpha(color, 69));
      Fonts.draw(ctx, text, x + 3, y, ColorUtil.lerp(color, -1, 0.55F), false);
      return x + w + 4;
   }

   private static String capitalise(String s) {
      return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      float a = Fx.easeOutCubic((float)(System.nanoTime() - this.openedAt) / 1.0E9F / 0.35F);
      mouseY -= Math.round((1.0F - a) * 12.0F);
      if (!this.play.click(mouseX, mouseY, button)
         && !this.create.click(mouseX, mouseY, button)
         && !this.edit.click(mouseX, mouseY, button)
         && !this.delete.click(mouseX, mouseY, button)
         && !this.back.click(mouseX, mouseY, button)) {
         if (RenderUtil.isHovered(mouseX, mouseY, this.px2 - 160, this.py1 + 9, this.px2 - 12, this.py1 + 27)) {
            this.setFocused(this.search);
            this.search.setFocused(true);
            return true;
         } else {
            this.search.setFocused(false);
            if (button == 0 && mouseY >= this.listTop && mouseY < this.listBottom && mouseX >= this.px1 + 12 && mouseX < this.px2 - 12) {
               int index = (int)((mouseY - this.listTop + this.scroll.get()) / 44.0);
               List<LevelSummary> list = this.visible();
               if (index >= 0 && index < list.size()) {
                  LevelSummary clicked = list.get(index);
                  long now = System.currentTimeMillis();
                  boolean again = this.selected != null && this.selected.getLevelId().equals(clicked.getLevelId()) && now - this.lastClick < 350L;
                  this.selected = clicked;
                  this.lastClick = now;
                  if (again) {
                     this.playSelected();
                  }

                  return true;
               }
            }

            return false;
         }
      } else {
         return true;
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      this.scrollTarget -= verticalAmount * 30.0;
      return true;
   }

   @Override
   protected boolean onKeyPressed(int keyCode, int scanCode, int modifiers) {
      if (keyCode != 40 && keyCode != 88) {
         if (!this.search.isFocused() && (keyCode == 81 || keyCode == 82)) {
            List<LevelSummary> list = this.visible();
            int i = this.selected == null ? -1 : list.indexOf(this.selected);
            i = Math.max(0, Math.min(list.size() - 1, i + (keyCode == 81 ? 1 : -1)));
            if (!list.isEmpty()) {
               this.selected = list.get(i);
            }

            return true;
         } else {
            return false;
         }
      } else {
         this.playSelected();
         return true;
      }
   }

   public boolean loadingForTest() {
      return this.loading;
   }

   public List<LevelSummary> worldsForTest() {
      return this.worlds;
   }

   public void selectForTest(String levelId) {
      for (LevelSummary w : this.worlds) {
         if (w.getLevelId().equals(levelId)) {
            this.selected = w;
         }
      }
   }

   public void playForTest() {
      this.playSelected();
   }
}
