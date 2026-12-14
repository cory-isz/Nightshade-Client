package com.nightshade.gui.menu;

import com.mojang.blaze3d.Blaze3D;
import com.mojang.blaze3d.platform.NativeImage;
import com.nightshade.NightshadeClient;
import com.nightshade.gui.widget.NsButton;
import com.nightshade.module.interfaces.Notifications;
import com.nightshade.render.Animation;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.Fx;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import com.nightshade.util.Log;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.GuiPipeline;
import com.nightshade.render.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

public final class ScreenshotsScreen extends NsMenuScreen {
   private static final int THUMB_W = 192;
   private static final int THUMB_H = 108;
   private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm").withZone(ZoneId.systemDefault());
   @Nullable
   private final Screen parent;
   private final List<Path> files = new ArrayList<>();
   private final Map<Path, Identifier> thumbs = new HashMap<>();
   private final Set<Path> loading = ConcurrentHashMap.newKeySet();
   private final ConcurrentLinkedQueue<Object[]> ready = new ConcurrentLinkedQueue<>();
   private final ExecutorService decoder = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "Nightshade screenshot thumbnails");
      t.setDaemon(true);
      return t;
   });
   private final Map<Path, Animation> hover = new HashMap<>();
   private final Animation scroll = new Animation(18.0F, 0.0F);
   private double scrollTarget;
   private int selected = -1;
   private long lastClick;
   private boolean viewing;
   @Nullable
   private Identifier full;
   @Nullable
   private Path fullPath;
   private long openedAt = System.nanoTime();
   private int px1;
   private int py1;
   private int px2;
   private int py2;
   private int gridTop;
   private int gridBottom;
   private int cols;
   private int cellW;
   private int cellH;
   private final NsButton view = new NsButton("View", NsButton.Style.PRIMARY, this::openViewer);
   private final NsButton open = new NsButton("Open", NsButton.Style.SECONDARY, this::openFile);
   private final NsButton delete = new NsButton("Delete", NsButton.Style.DANGER, this::deleteSelected);
   private final NsButton folder = new NsButton("Folder", NsButton.Style.SECONDARY, this::openFolder);
   private final NsButton done = new NsButton("Done", NsButton.Style.GHOST, this::onClose);

   public ScreenshotsScreen(@Nullable Screen parent) {
      super(Component.literal("Screenshots"));
      this.parent = parent;
   }

   public static Path folderPath() {
      return FabricLoader.getInstance().getGameDir().resolve("screenshots");
   }

   @Override
   public void added() {
      super.added();
      this.openedAt = System.nanoTime();
   }

   protected void init() {
      this.reload();
   }

   private void reload() {
      this.files.clear();
      Path dir = folderPath();
      if (Files.isDirectory(dir)) {
         try (Stream<Path> list = Files.list(dir)) {
            list.filter(f -> f.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png"))
               .sorted(Comparator.comparingLong(ScreenshotsScreen::modified).reversed())
               .forEach(this.files::add);
         } catch (Exception var7) {
            Log.warn("Could not list screenshots: {}", var7.toString());
         }
      }

      this.selected = this.files.isEmpty() ? -1 : Math.min(Math.max(this.selected, 0), this.files.size() - 1);
   }

   private static long modified(Path f) {
      try {
         return Files.getLastModifiedTime(f).toMillis();
      } catch (Exception var2) {
         return 0L;
      }
   }

   private void requestThumb(Path file) {
      if (!this.thumbs.containsKey(file) && this.loading.add(file)) {
         this.decoder.execute(() -> {
            try (InputStream in = Files.newInputStream(file)) {
               NativeImage image = NativeImage.read(in);
               NativeImage thumb = new NativeImage(192, 108, false);
               int w = image.getWidth();
               int h = image.getHeight();
               int cw = Math.min(w, h * 16 / 9);
               int ch = Math.min(h, w * 9 / 16);
               image.resizeSubRectTo((w - cw) / 2, (h - ch) / 2, cw, ch, thumb);
               image.close();
               this.ready.add(new Object[]{file, thumb, Boolean.FALSE});
            } catch (Exception var11) {
               this.ready.add(new Object[]{file, null, Boolean.FALSE});
            }
         });
      }
   }

   private void requestFull(Path file) {
      this.decoder.execute(() -> {
         try (InputStream in = Files.newInputStream(file)) {
            this.ready.add(new Object[]{file, NativeImage.read(in), Boolean.TRUE});
         } catch (Exception var7) {
            this.ready.add(new Object[]{file, null, Boolean.TRUE});
         }
      });
   }

   private void uploadReady() {
      Object[] item;
      while ((item = this.ready.poll()) != null) {
         Path file = (Path)item[0];
         NativeImage image = (NativeImage)item[1];
         boolean isFull = (Boolean)item[2];
         this.loading.remove(file);
         if (image == null) {
            if (!isFull) {
               this.thumbs.put(file, null);
            }
         } else {
            String key = Integer.toHexString(file.toString().hashCode()) + (isFull ? "_full" : "_thumb");
            Identifier id = Identifier.fromNamespaceAndPath("nightshade", "screenshot/" + key);
            com.nightshade.render.DynamicTexture.register(id, new DynamicTexture(() -> "Nightshade screenshot " + file.getFileName(), image));
            if (isFull) {
               if (this.viewing && file.equals(this.fullPath)) {
                  this.releaseFull();
                  this.full = id;
               } else {
                  com.nightshade.render.DynamicTexture.release(id);
               }
            } else {
               this.thumbs.put(file, id);
            }
         }
      }
   }

   private void releaseFull() {
      if (this.full != null) {
         com.nightshade.render.DynamicTexture.release(this.full);
         this.full = null;
      }
   }

   @Override
   public void removed() {
      this.decoder.shutdownNow();
      this.thumbs.values().forEach(id -> {
         if (id != null) {
            com.nightshade.render.DynamicTexture.release(id);
         }
      });
      this.thumbs.clear();
      this.releaseFull();
      super.removed();
   }

   private void layout() {
      int w = Math.min(this.width - 32, 700);
      int h = this.height - 4;
      this.px1 = (this.width - w) / 2;
      this.px2 = this.px1 + w;
      this.py1 = 2;
      this.py2 = this.py1 + h;
      this.gridTop = this.py1 + 40;
      this.gridBottom = this.py2 - 32;
      int inner = w - 24;
      this.cols = Math.max(2, Math.min(5, inner / 120));
      int gap = 6;
      this.cellW = (inner - gap * (this.cols - 1)) / this.cols;
      this.cellH = this.cellW * 9 / 16 + 14;
   }

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      this.uploadReady();
      this.layout();
      float a = Fx.easeOutCubic((float)(System.nanoTime() - this.openedAt) / 1.0E9F / 0.35F);
      this.renderPage(ctx, this.px1, this.px2);
      Fonts.draw(ctx, "Screenshots", this.px1 + 14, this.py1 + 11, -1906960, false);
      String sub = this.files.isEmpty()
         ? "None yet - press F2 in game to take one"
         : this.files.size() + (this.files.size() == 1 ? " screenshot" : " screenshots");
      Fonts.draw(ctx, sub, this.px1 + 14, this.py1 + 22, Theme.TEXT_DIM, false);
      if (this.selected >= 0 && this.selected < this.files.size()) {
         Path f = this.files.get(this.selected);
         String info = DATE.format(Instant.ofEpochMilli(modified(f)));
         Fonts.draw(ctx, info, this.px2 - 14 - Fonts.width(info), this.py1 + 22, Theme.TEXT_MUTED, false);
      }

      this.renderGrid(ctx, mouseX, mouseY);
      boolean has = this.selected >= 0 && this.selected < this.files.size();
      this.view.enabled(has);
      this.open.enabled(has);
      this.delete.enabled(has);
      NsButton[] buttons = new NsButton[]{this.view, this.open, this.delete, this.folder, this.done};
      int bw = (this.px2 - this.px1 - 24 - 6 * (buttons.length - 1)) / buttons.length;

      for (int i = 0; i < buttons.length; i++) {
         buttons[i].render(ctx, this.px1 + 12 + i * (bw + 6), this.py2 - 25, bw, 17, this.viewing ? -1 : mouseX, this.viewing ? -1 : mouseY);
      }

      if (this.viewing) {
         this.renderViewer(ctx);
      }

      Notifications.renderIfEnabled(ctx);
   }

   private void renderGrid(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
      int x0 = this.px1 + 12;
      int rows = (this.files.size() + this.cols - 1) / this.cols;
      int total = rows * (this.cellH + 6);
      double max = Math.max(0, total - (this.gridBottom - this.gridTop));
      this.scrollTarget = Math.max(0.0, Math.min(max, this.scrollTarget));
      int offset = Math.round(this.scroll.setTarget((float)this.scrollTarget).update());
      ctx.enableScissor(this.px1 + 8, this.gridTop, this.px2 - 8, this.gridBottom);

      for (int i = 0; i < this.files.size(); i++) {
         int col = i % this.cols;
         int row = i / this.cols;
         int x = x0 + col * (this.cellW + 6);
         int y = this.gridTop + row * (this.cellH + 6) - offset;
         if (y + this.cellH >= this.gridTop && y <= this.gridBottom) {
            Path f = this.files.get(i);
            this.requestThumb(f);
            boolean hovered = !this.viewing
               && mouseY >= this.gridTop
               && mouseY < this.gridBottom
               && RenderUtil.isHovered(mouseX, mouseY, x, y, x + this.cellW, y + this.cellH);
            float h = this.hover.computeIfAbsent(f, k -> new Animation(16.0F, 0.0F)).setTarget(hovered ? 1.0F : 0.0F).update();
            boolean sel = i == this.selected;
            int imgH = this.cellH - 14;
            RenderUtil.roundedRect(
               ctx, x, y, x + this.cellW, y + this.cellH, 5, sel ? ColorUtil.withAlpha(Theme.accent(), 80) : ColorUtil.lerp(1073741824, 553648127, h)
            );
            Identifier tex = this.thumbs.get(f);
            if (tex != null) {
               ctx.blit(GuiPipeline.TEXTURED, tex, x + 2, y + 2, 0.0F, 0.0F, this.cellW - 4, imgH - 2, 192, 108, 192, 108);
            } else {
               RenderUtil.rect(ctx, x + 2, y + 2, x + this.cellW - 2, y + imgH, 822083583);
               Fonts.drawCentered(ctx, this.thumbs.containsKey(f) ? "unreadable" : "...", x + this.cellW / 2, y + imgH / 2 - 4, Theme.TEXT_DIM, false);
            }

            String name = f.getFileName().toString().replace(".png", "");
            Fonts.draw(ctx, Fonts.trim(name, this.cellW - 8), x + 4, y + imgH + 3, sel ? -1 : Theme.TEXT_MUTED, false);
            RenderUtil.roundedOutline(
               ctx,
               x,
               y,
               x + this.cellW,
               y + this.cellH,
               5,
               sel ? ColorUtil.withAlpha(Theme.accent(), 224) : ColorUtil.lerp(419430399, ColorUtil.withAlpha(Theme.accent(), 144), h)
            );
         }
      }

      ctx.disableScissor();
      if (max > 0.0) {
         int trackH = this.gridBottom - this.gridTop;
         int thumbH = Math.max(16, (int)(trackH * ((double)trackH / total)));
         int thumbY = this.gridTop + (int)((trackH - thumbH) * (offset / max));
         RenderUtil.roundedRect(ctx, this.px2 - 7, thumbY, this.px2 - 5, thumbY + thumbH, 1, ColorUtil.withAlpha(Theme.accent(), 144));
      }
   }

   private void renderViewer(GuiGraphicsExtractor ctx) {
      ctx.fill(0, 0, this.width, this.height, -536542712);
      int maxW = this.width - 40;
      int maxH = this.height - 50;
      int w = maxW;
      int h = maxW * 9 / 16;
      if (h > maxH) {
         h = maxH;
         w = maxH * 16 / 9;
      }

      int x = (this.width - w) / 2;
      int y = (this.height - h) / 2 - 6;
      if (this.full != null) {
         ctx.blit(GuiPipeline.TEXTURED, this.full, x, y, 0.0F, 0.0F, w, h, w, h, w, h);
      } else {
         Identifier thumb = this.fullPath == null ? null : this.thumbs.get(this.fullPath);
         if (thumb != null) {
            ctx.blit(GuiPipeline.TEXTURED, thumb, x, y, 0.0F, 0.0F, w, h, 192, 108, 192, 108);
         }

         Fonts.drawCentered(ctx, "Loading...", this.width / 2, y + h / 2, -1906960, true);
      }

      RenderUtil.roundedOutline(ctx, x - 1, y - 1, x + w + 1, y + h + 1, 2, 1090519039);
      String caption = (this.fullPath == null ? "" : this.fullPath.getFileName().toString())
         + "   ·   "
         + (this.selected + 1)
         + " / "
         + this.files.size()
         + "   ·   ← → to browse, Esc or click to close";
      Fonts.drawCentered(ctx, caption, this.width / 2, y + h + 8, Theme.TEXT_MUTED, false);
   }

   private void openViewer() {
      if (this.selected >= 0 && this.selected < this.files.size()) {
         this.viewing = true;
         this.releaseFull();
         this.fullPath = this.files.get(this.selected);
         this.requestFull(this.fullPath);
      }
   }

   private void step(int direction) {
      if (!this.files.isEmpty()) {
         this.selected = Math.floorMod(this.selected + direction, this.files.size());
         if (this.viewing) {
            this.openViewer();
         }
      }
   }

   private void openFile() {
      if (this.selected >= 0 && this.selected < this.files.size()) {
         Path file = this.files.get(this.selected);
         Blaze3D.openPath(file);
      }
   }

   private void openFolder() {
      try {
         Files.createDirectories(folderPath());
      } catch (Exception var2) {
      }

      Path dir = folderPath();
      Blaze3D.openPath(dir);
   }

   private void deleteSelected() {
      if (this.selected >= 0 && this.selected < this.files.size()) {
         Path file = this.files.get(this.selected);
         this.minecraft.gui.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed) {
               try {
                  Files.deleteIfExists(file);
                  Identifier id = this.thumbs.remove(file);
                  if (id != null) {
                     com.nightshade.render.DynamicTexture.release(id);
                  }

                  NightshadeClient.client().notifications().info("Screenshots", "Deleted " + file.getFileName());
               } catch (Exception var4) {
                  NightshadeClient.client().notifications().warn("Screenshots", "Could not delete: " + var4.getMessage());
               }

               this.reload();
            }

            this.minecraft.gui.setScreen(this);
         }, Component.literal("Delete this screenshot?"), Component.literal(file.getFileName().toString())));
      }
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      if (this.viewing) {
         this.viewing = false;
         this.releaseFull();
         return true;
      } else {
         for (NsButton b : new NsButton[]{this.view, this.open, this.delete, this.folder, this.done}) {
            if (b.click(mouseX, mouseY, button)) {
               return true;
            }
         }

         if (button == 0 && mouseY >= this.gridTop && mouseY < this.gridBottom) {
            int x0 = this.px1 + 12;
            int col = (int)((mouseX - x0) / (this.cellW + 6));
            int row = (int)((mouseY - this.gridTop + this.scroll.get()) / (this.cellH + 6));
            int index = row * this.cols + col;
            if (col >= 0 && col < this.cols && index >= 0 && index < this.files.size()) {
               long now = System.currentTimeMillis();
               boolean again = index == this.selected && now - this.lastClick < 350L;
               this.selected = index;
               this.lastClick = now;
               if (again) {
                  this.openViewer();
               }

               return true;
            }
         }

         return false;
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      if (this.viewing) {
         this.step(verticalAmount > 0.0 ? -1 : 1);
         return true;
      } else {
         this.scrollTarget -= verticalAmount * 30.0;
         return true;
      }
   }

   @Override
   protected boolean onKeyPressed(int keyCode, int scanCode, int modifiers) {
      if (keyCode == 41 && this.viewing) {
         this.viewing = false;
         this.releaseFull();
         return true;
      } else if (keyCode == 79) {
         this.step(1);
         return true;
      } else if (keyCode == 80) {
         this.step(-1);
         return true;
      } else if (keyCode == 40 || keyCode == 88) {
         this.openViewer();
         return true;
      } else if (keyCode == 76) {
         this.deleteSelected();
         return true;
      } else {
         return false;
      }
   }

   public void onClose() {
      this.minecraft.gui.setScreen(this.parent);
   }

   public int countForTest() {
      return this.files.size();
   }

   public int thumbsLoadedForTest() {
      return (int)this.thumbs.values().stream().filter(Objects::nonNull).count();
   }
}
