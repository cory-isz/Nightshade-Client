package com.nightshade.gui.menu;

import com.mojang.blaze3d.Blaze3D;
import com.nightshade.NightshadeClient;
import com.nightshade.gui.GuiDraw;
import com.nightshade.gui.widget.NsButton;
import com.nightshade.module.interfaces.Notifications;
import com.nightshade.module.utility.FightReplay;
import com.nightshade.render.Animation;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.PixelIcons;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import com.nightshade.replay.ReplayClip;
import com.nightshade.replay.ReplayPlayer;
import com.nightshade.replay.ReplayRecorder;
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
import java.util.stream.Stream;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

public final class ReplaysScreen extends NsMenuScreen {
   private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM, HH:mm:ss").withZone(ZoneId.systemDefault());
   @Nullable
   private final Screen parent;
   private final List<Path> files = new ArrayList<>();
   private final Map<Path, ReplayClip> headers = new HashMap<>();
   private final Map<Path, Animation> hover = new HashMap<>();
   private int selected = -1;
   private long lastClick;
   private int px1;
   private int py1;
   private int px2;
   private int py2;
   private int listTop;
   private int listBottom;
   private double scroll;
   private final NsButton watch = new NsButton("Watch", NsButton.Style.PRIMARY, this::watchSelected);
   private final NsButton saveNow = new NsButton("Save last 30s", NsButton.Style.SECONDARY, this::saveNow);
   private final NsButton delete = new NsButton("Delete", NsButton.Style.DANGER, this::deleteSelected);
   private final NsButton folder = new NsButton("Folder", NsButton.Style.SECONDARY, this::openFolder);
   private final NsButton done = new NsButton("Done", NsButton.Style.GHOST, this::onClose);

   public ReplaysScreen(@Nullable Screen parent) {
      super(Component.literal("Replays"));
      this.parent = parent;
   }

   protected void init() {
      this.reload();
   }

   private void reload() {
      this.files.clear();
      Path dir = ReplayRecorder.folder();
      if (Files.isDirectory(dir)) {
         try (Stream<Path> list = Files.list(dir)) {
            list.filter(f -> f.getFileName().toString().endsWith(".nsr"))
               .sorted(Comparator.<Path, String>comparing(f -> f.getFileName().toString()).reversed())
               .forEach(this.files::add);
         } catch (Exception var7) {
         }
      }

      this.selected = this.files.isEmpty() ? -1 : Math.max(0, Math.min(this.selected, this.files.size() - 1));
   }

   @Nullable
   private ReplayClip header(Path f) {
      return this.headers.computeIfAbsent(f, k -> {
         try {
            return ReplayClip.read(k);
         } catch (Exception var2) {
            return null;
         }
      });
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
   }

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      this.layout();
      this.renderPage(ctx, this.px1, this.px2);
      Fonts.draw(ctx, "Replays", this.px1 + 14, this.py1 + 11, -1906960, false);
      boolean recording = NightshadeClient.client().modules().get(FightReplay.class) != null
         && NightshadeClient.client().modules().get(FightReplay.class).isEnabled();
      String sub = recording
         ? "Fight Replay is recording - " + ReplayRecorder.bufferedTicks() / 20 + "s buffered"
         : "Turn on Fight Replay (Utility) to record fights";
      Fonts.draw(ctx, sub, this.px1 + 14, this.py1 + 22, recording ? -10754917 : Theme.TEXT_DIM, false);
      int x1 = this.px1 + 12;
      int x2 = this.px2 - 12;
      int rowH = 30;
      ctx.enableScissor(x1 - 2, this.listTop, x2 + 2, this.listBottom);

      for (int i = 0; i < this.files.size(); i++) {
         int y = this.listTop + i * (rowH + 4) - (int)this.scroll;
         if (y + rowH >= this.listTop && y <= this.listBottom) {
            Path f = this.files.get(i);
            ReplayClip c = this.header(f);
            boolean hovered = mouseY >= this.listTop && mouseY < this.listBottom && RenderUtil.isHovered(mouseX, mouseY, x1, y, x2, y + rowH);
            float h = this.hover.computeIfAbsent(f, k -> new Animation(16.0F, 0.0F)).setTarget(hovered ? 1.0F : 0.0F).update();
            boolean sel = i == this.selected;
            RenderUtil.roundedRect(ctx, x1, y, x2, y + rowH, 5, sel ? ColorUtil.withAlpha(Theme.accent(), 80) : ColorUtil.lerp(1073741824, 822083583, h));
            if (sel) {
               RenderUtil.roundedOutline(ctx, x1, y, x2, y + rowH, 5, ColorUtil.withAlpha(Theme.accent(), 192));
            }

            PixelIcons.menu(ctx, PixelIcons.MENU_PLAY, x1 + 8, y + (rowH - 9) / 2, 1, sel ? -1 : Theme.TEXT_MUTED, 0);
            String title = c == null ? f.getFileName().toString() + " (unreadable)" : DATE.format(Instant.ofEpochMilli(c.recordedAt)) + "   " + c.server;
            String info = c == null
               ? ""
               : String.format(Locale.ROOT, "%.0fs  ·  %d players  ·  %s", c.seconds(), c.names.size(), String.join(", ", c.names.values()));
            Fonts.draw(ctx, Fonts.trim(title, x2 - x1 - 30), x1 + 22, y + 5, -1906960, false);
            Fonts.draw(ctx, Fonts.trim(info, x2 - x1 - 30), x1 + 22, y + 16, Theme.TEXT_DIM, false);
         }
      }

      ctx.disableScissor();
      if (this.files.isEmpty()) {
         Fonts.drawCentered(
            ctx,
            "No replays yet - turn on Fight Replay and press Save Replay after a fight",
            (this.px1 + this.px2) / 2,
            this.listTop + 20,
            Theme.TEXT_DIM,
            false
         );
      }

      boolean has = this.selected >= 0 && this.selected < this.files.size();
      this.watch.enabled(has && this.minecraft.level != null);
      this.delete.enabled(has);
      this.saveNow.enabled(this.minecraft.level != null && ReplayRecorder.bufferedTicks() > 0);
      NsButton[] buttons = new NsButton[]{this.watch, this.saveNow, this.delete, this.folder, this.done};
      int bw = (this.px2 - this.px1 - 24 - 6 * (buttons.length - 1)) / buttons.length;

      for (int ix = 0; ix < buttons.length; ix++) {
         buttons[ix].render(ctx, this.px1 + 12 + ix * (bw + 6), this.py2 - 25, bw, 17, mouseX, mouseY);
      }

      if (has && this.minecraft.level == null && RenderUtil.isHovered(mouseX, mouseY, this.px1 + 12, this.py2 - 25, this.px1 + 12 + bw, this.py2 - 8)) {
         GuiDraw.tooltip(ctx, "Join a world first - replays play back in the world you are in", mouseX, mouseY, this.width, this.height);
      }

      Notifications.renderIfEnabled(ctx);
   }

   private void watchSelected() {
      if (this.selected >= 0 && this.selected < this.files.size() && this.minecraft.level != null) {
         ReplayClip clip = this.header(this.files.get(this.selected));
         if (clip == null) {
            NightshadeClient.client().notifications().warn("Replays", "That file could not be read");
         } else {
            String server = this.minecraft.getCurrentServer() != null ? this.minecraft.getCurrentServer().ip : "singleplayer";
            boolean samePlace = server.equals(clip.server) && this.minecraft.level.dimension().toString().equals(clip.dimension);
            ReplayPlayer.start(clip, !samePlace);
            if (ReplayPlayer.active()) {
               if (!samePlace) {
                  NightshadeClient.client().notifications().info("Replays", "Recorded elsewhere - playing it around you");
               }

               this.minecraft.gui.setScreen(new ReplayControlsScreen());
            }
         }
      }
   }

   private void saveNow() {
      FightReplay.saveClip();
      this.reload();
   }

   private void deleteSelected() {
      if (this.selected >= 0 && this.selected < this.files.size()) {
         Path f = this.files.get(this.selected);
         this.minecraft.gui.setScreen(new ConfirmScreen(ok -> {
            if (ok) {
               try {
                  Files.deleteIfExists(f);
               } catch (Exception var4) {
               }

               this.headers.remove(f);
               this.reload();
            }

            this.minecraft.gui.setScreen(this);
         }, Component.literal("Delete this replay?"), Component.literal(f.getFileName().toString())));
      }
   }

   private void openFolder() {
      try {
         Files.createDirectories(ReplayRecorder.folder());
      } catch (Exception var2) {
      }

      Path dir = ReplayRecorder.folder();
      Blaze3D.openPath(dir);
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      for (NsButton b : new NsButton[]{this.watch, this.saveNow, this.delete, this.folder, this.done}) {
         if (b.click(mouseX, mouseY, button)) {
            return true;
         }
      }

      if (button == 0 && mouseY >= this.listTop && mouseY < this.listBottom) {
         int index = (int)((mouseY - this.listTop + this.scroll) / 34.0);
         if (index >= 0 && index < this.files.size()) {
            long now = System.currentTimeMillis();
            boolean again = index == this.selected && now - this.lastClick < 350L;
            this.selected = index;
            this.lastClick = now;
            if (again) {
               this.watchSelected();
            }

            return true;
         }
      }

      return false;
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      this.scroll = Math.max(0.0, Math.min((double)Math.max(0, this.files.size() * 34 - (this.listBottom - this.listTop)), this.scroll - verticalAmount * 24.0));
      return true;
   }

   public void onClose() {
      this.minecraft.gui.setScreen(this.parent);
   }

   public int countForTest() {
      return this.files.size();
   }

   public void watchFirstForTest() {
      this.selected = this.files.isEmpty() ? -1 : 0;
      this.watchSelected();
   }
}
