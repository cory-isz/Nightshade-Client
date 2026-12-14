package com.nightshade.gui.menu;

import com.mojang.blaze3d.Blaze3D;
import com.nightshade.NightshadeClient;
import com.nightshade.gui.widget.NsButton;
import com.nightshade.mods.ModrinthClient;
import com.nightshade.mods.PerformancePack;
import com.nightshade.mods.SmartPreset;
import com.nightshade.module.interfaces.Notifications;
import com.nightshade.net.Http;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import com.nightshade.util.GameRestart;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

public final class PerformancePackScreen extends NsMenuScreen {
   @Nullable
   private final Screen parent;
   private final ModrinthClient modrinth = new ModrinthClient();
   private final Map<PerformancePack.Part, PerformancePack.State> states = new LinkedHashMap<>();
   private final Map<PerformancePack.Part, String> notes = new LinkedHashMap<>();
   private volatile boolean busy;
   private volatile boolean checked;
   private volatile String status = "";
   private volatile int statusColor = Theme.TEXT_DIM;
   private final NsButton boost = new NsButton("Boost FPS", NsButton.Style.PRIMARY, this::installAll);
   private final NsButton test = new NsButton("Test FPS", NsButton.Style.SECONDARY, this::startTest);
   private final NsButton copy = new NsButton("Copy", NsButton.Style.GHOST, this::copyReport);
   private final NsButton saveReport = new NsButton("Save", NsButton.Style.GHOST, this::saveReport);
   private final NsButton applyPreset = new NsButton("Apply", NsButton.Style.PRIMARY, this::applyPreset);
   private final NsButton undoPreset = new NsButton("Undo", NsButton.Style.GHOST, this::undoPreset);
   private final NsButton targetButton = new NsButton("60 fps", NsButton.Style.GHOST, this::nextTarget);
   private int targetIndex;
   private final NsButton restart = new NsButton("Restart now", NsButton.Style.PRIMARY, this::restart);
   private final NsButton remove = new NsButton("Remove pack", NsButton.Style.DANGER, this::removeAll);
   private final NsButton back = new NsButton("Back", NsButton.Style.SECONDARY, this::onClose);
   private int px1;
   private int py1;
   private int px2;
   private int py2;

   public PerformancePackScreen(@Nullable Screen parent) {
      super(Component.literal("Boost FPS"));
      this.parent = parent;

      for (PerformancePack.Part p : PerformancePack.PARTS) {
         this.states.put(p, PerformancePack.State.CHECKING);
      }
   }

   protected void init() {
      if (!this.checked && !this.busy) {
         this.refresh();
      }
   }

   private void refresh() {
      this.busy = true;
      CompletableFuture.<Map<PerformancePack.Part, PerformancePack.State>>supplyAsync(() -> PerformancePack.check(this.modrinth), Util.nonCriticalIoPool())
         .whenComplete((result, failure) -> this.minecraft.execute(() -> {
            this.busy = false;
            this.checked = true;
            if (result != null) {
               this.states.putAll((Map<? extends PerformancePack.Part, ? extends PerformancePack.State>)result);

               for (PerformancePack.Part p : PerformancePack.PARTS) {
                  String c = PerformancePack.conflict(p);
                  if (c != null) {
                     this.notes.put(p, "Can't run with " + c);
                  }
               }
            }

            if (failure != null) {
               this.setStatus("Couldn't reach Modrinth: " + Http.describe(failure), -41862);
            }
         }));
   }

   private void setStatus(String text, int color) {
      this.status = text;
      this.statusColor = color;
   }

   private long count(PerformancePack.State s) {
      return this.states.values().stream().filter(v -> v == s).count();
   }

   private void installAll() {
      if (!this.busy) {
         List<PerformancePack.Part> todo = new ArrayList<>();
         this.states.forEach((p, s) -> {
            if (s == PerformancePack.State.READY || s == PerformancePack.State.FAILED) {
               todo.add(p);
            }
         });
         if (!todo.isEmpty()) {
            this.busy = true;
            CompletableFuture.runAsync(() -> {
               int ok = 0;

               for (PerformancePack.Part p : todo) {
                  this.setStatus("Installing " + p.name() + "...", Theme.accentLight());

                  try {
                     PerformancePack.install(p, this.modrinth, msgx -> this.setStatus(msgx, Theme.accentLight()));
                     this.minecraft.execute(() -> this.states.put(p, PerformancePack.loaded(p) ? PerformancePack.State.LOADED : PerformancePack.State.RESTART));
                     ok++;
                  } catch (Exception var7) {
                     String msg = var7 instanceof IOException && var7.getMessage() != null ? var7.getMessage() : Http.describe(var7);
                     this.minecraft.execute(() -> {
                        this.states.put(p, PerformancePack.State.FAILED);
                        this.notes.put(p, msg);
                     });
                  }
               }

               int done = ok;
               this.minecraft.execute(() -> {
                  this.busy = false;
                  if (done == todo.size()) {
                     this.setStatus("Installed " + done + (done == 1 ? " mod" : " mods") + " - restart Minecraft to start using them", -10754917);
                  } else {
                     this.setStatus("Installed " + done + " of " + todo.size() + " - the others are marked Failed", -14249);
                  }
               });
            }, Util.nonCriticalIoPool());
         }
      }
   }

   private void removeAll() {
      if (!this.busy) {
         int n = PerformancePack.uninstall();

         for (PerformancePack.Part p : PerformancePack.PARTS) {
            if (this.states.get(p) == PerformancePack.State.RESTART) {
               this.states.put(p, PerformancePack.State.READY);
            }
         }

         this.setStatus(n == 0 ? "Nothing to remove" : "Removed " + n + (n == 1 ? " mod" : " mods") + " - restart Minecraft to finish", Theme.TEXT_MUTED);
      }
   }

   private void restart() {
      if (!GameRestart.restart()) {
         NightshadeClient.client().notifications().error("Restart", "Couldn't restart automatically - please close and reopen Minecraft");
      }
   }

   private void startTest() {
      if (this.minecraft.level != null && !PerformancePack.testing()) {
         PerformancePack.startTest(
            r -> {
               if (r == null) {
                  NightshadeClient.client().notifications().warn("FPS test", "Not enough frames - stay in the game for the whole test");
               } else {
                  Integer gain = r.packMods() > 0 ? PerformancePack.gainPercent() : null;
                  String text = Math.round(r.fps())
                     + " fps on average, 1% low "
                     + Math.round(r.low())
                     + (gain != null ? " (" + (gain >= 0 ? "+" : "") + gain + "% vs before)" : (r.packMods() == 0 ? " - saved as your 'before' result" : ""))
                     + (SmartPreset.beforeFps > 0.0 ? " - was " + Math.round(SmartPreset.beforeFps) + " fps before the preset" : "");
                  SmartPreset.beforeFps = 0.0;
                  NightshadeClient.client().notifications().success("FPS test", text);
               }
            }
         );
         NightshadeClient.client().notifications().info("FPS test", "Testing for 15 seconds - play or look around normally");
         this.minecraft.gui.setScreen(null);
      }
   }

   private int target() {
      return SmartPreset.TARGETS[this.targetIndex];
   }

   private void nextTarget() {
      this.targetIndex = (this.targetIndex + 1) % SmartPreset.TARGETS.length;
   }

   private void applyPreset() {
      SmartPreset.Tier t = SmartPreset.suggestion(this.target());
      if (t != null) {
         if (SmartPreset.apply(t)) {
            NightshadeClient.client().notifications().success("Smart preset", t.label + " applied - run Test FPS again to check it");
         } else {
            NightshadeClient.client().notifications().error("Smart preset", "Couldn't save your settings, nothing changed");
         }
      }
   }

   private void undoPreset() {
      if (SmartPreset.undo()) {
         NightshadeClient.client().notifications().success("Smart preset", "Your video settings are back");
      }
   }

   private void copyReport() {
      PerformancePack.Bench b = PerformancePack.latest();
      if (b != null) {
         this.minecraft.keyboardHandler.setClipboard(PerformancePack.report(b));
         NightshadeClient.client().notifications().success("FPS test", "Result copied - paste it anywhere");
      }
   }

   private void saveReport() {
      PerformancePack.Bench b = PerformancePack.latest();
      if (b != null) {
         Path f = PerformancePack.saveReport(b);
         if (f != null) {
            NightshadeClient.client().notifications().success("FPS test", "Saved " + f.getFileName() + " - opening the folder");
            Blaze3D.openPath(f.getParent());
         } else {
            NightshadeClient.client().notifications().error("FPS test", "Couldn't save the result");
         }
      }
   }

   public void onClose() {
      this.minecraft.gui.setScreen(this.parent);
   }

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      int w = Math.min(this.width - 20, 460);
      int h = Math.min(this.height - 20, 330);
      this.px1 = (this.width - w) / 2;
      this.py1 = (this.height - h) / 2;
      this.px2 = this.px1 + w;
      this.py2 = this.py1 + h;
      RenderUtil.roundedRect(ctx, this.px1, this.py1, this.px2, this.py2, 8, Theme.BACKGROUND);
      RenderUtil.roundedOutline(ctx, this.px1, this.py1, this.px2, this.py2, 8, 654311423);
      Fonts.draw(ctx, "Boost FPS", this.px1 + 14, this.py1 + 11, -1906960, false);
      Fonts.draw(
         ctx,
         Fonts.trim("The best performance mods for Minecraft " + PerformancePack.gameVersion() + ", from Modrinth", w - 28),
         this.px1 + 14,
         this.py1 + 23,
         Theme.TEXT_DIM,
         false
      );
      // short windows (GUI scale 3 at 1080p) get one-line rows so the Smart preset row still fits
      boolean compact = h < 300;
      int rowH = compact ? 16 : 25;
      int y = this.py1 + 40;

      for (PerformancePack.Part p : PerformancePack.PARTS) {
         PerformancePack.State s = this.states.get(p);
         RenderUtil.roundedRect(ctx, this.px1 + 10, y, this.px2 - 10, y + rowH - 2, 5, ColorUtil.withAlpha(Theme.PANEL, 176));
         Fonts.draw(ctx, p.name(), this.px1 + 18, compact ? y + 4 : y + 3, -1906960, false);
         String note = this.notes.getOrDefault(p, p.what());
         String label = s == PerformancePack.State.UNAVAILABLE ? "Not out for " + PerformancePack.gameVersion() + " yet" : s.label;
         int pillW = Fonts.width(label) + 12;
         int noteX = compact ? this.px1 + 26 + Fonts.width(p.name()) : this.px1 + 18;
         Fonts.draw(ctx, Fonts.trim(note, this.px2 - noteX - pillW - 28), noteX, compact ? y + 4 : y + 13, Theme.TEXT_DIM, false);

         int color = switch (s) {
            case LOADED -> -10754917;
            case RESTART, READY -> Theme.accentLight();
            case FAILED -> -41862;
            case CONFLICT, UNAVAILABLE -> -14249;
            default -> Theme.TEXT_DIM;
         };
         int pillX = this.px2 - 16 - pillW;
         int pillY = compact ? y + 1 : y + 5;
         RenderUtil.roundedRect(ctx, pillX, pillY, pillX + pillW, pillY + 12, 4, ColorUtil.withAlpha(color, 48));
         Fonts.drawCentered(ctx, label, pillX + pillW / 2, pillY + 3, color, false);
         y += rowH;
      }

      int cy = y + 4;
      RenderUtil.roundedRect(ctx, this.px1 + 10, cy, this.px2 - 10, cy + 40, 6, ColorUtil.withAlpha(Theme.PANEL, 208));
      Fonts.draw(ctx, "FPS test", this.px1 + 18, cy + 6, -1906960, false);
      PerformancePack.Result before = PerformancePack.before();
      PerformancePack.Result after = PerformancePack.after();
      Integer gain = PerformancePack.gainPercent();
      String b = before == null ? "Before: not tested" : "Before: " + Math.round(before.fps()) + " fps (1% low " + Math.round(before.low()) + ")";
      String a = after == null
         ? "After: not tested"
         : "After: "
            + Math.round(after.fps())
            + " fps (1% low "
            + Math.round(after.low())
            + ")"
            + (gain != null ? "  " + (gain >= 0 ? "+" : "") + gain + "%" : "");
      Fonts.draw(ctx, Fonts.trim(b, this.px2 - this.px1 - 130), this.px1 + 18, cy + 17, Theme.TEXT_MUTED, false);
      Fonts.draw(ctx, Fonts.trim(a, this.px2 - this.px1 - 130), this.px1 + 18, cy + 27, gain != null && gain > 0 ? -10754917 : Theme.TEXT_MUTED, false);
      boolean inWorld = this.minecraft.level != null;
      this.test
         .label(PerformancePack.testing() ? "Testing " + PerformancePack.secondsLeft() + "s" : (inWorld ? "Test FPS" : "Join a world"))
         .enabled(inWorld && !PerformancePack.testing())
         .render(ctx, this.px2 - 104, cy + 3, 86, 16, mouseX, mouseY);
      boolean hasResult = PerformancePack.latest() != null;
      this.copy.enabled(hasResult).render(ctx, this.px2 - 104, cy + 21, 41, 16, mouseX, mouseY);
      this.saveReport.enabled(hasResult).render(ctx, this.px2 - 59, cy + 21, 41, 16, mouseX, mouseY);
      List<PerformancePack.Bench> hist = PerformancePack.history();
      if (hist.size() > 1) {
         StringBuilder earlier = new StringBuilder("Earlier: ");

         for (int i = 1; i < Math.min(5, hist.size()); i++) {
            earlier.append(i > 1 ? ", " : "").append(Math.round(hist.get(i).fps()));
         }

         Fonts.draw(ctx, Fonts.trim(earlier.append(" fps").toString(), this.px2 - this.px1 - 260), this.px1 + 120, cy + 6, Theme.TEXT_DIM, false);
      }

      int sy = cy + 46;
      int by = this.py2 - 44;
      if (sy + 18 <= by - 4) {
         SmartPreset.Tier now = SmartPreset.current(this.minecraft.options);
         SmartPreset.Tier sug = SmartPreset.suggestion(this.target());
         PerformancePack.Bench latest = PerformancePack.latest();
         String line = sug != null && latest != null
            ? "Suggested: " + sug.label + " - " + SmartPreset.reason(now, sug, latest.low(), this.target())
            : "Smart preset: run Test FPS and we'll suggest settings for your PC";
         Fonts.draw(
            ctx, Fonts.trim(line, this.px2 - this.px1 - 210), this.px1 + 18, sy + 5, sug != null && sug != now ? Theme.accentLight() : Theme.TEXT_MUTED, false
         );
         this.targetButton.label(this.target() + " fps").render(ctx, this.px2 - 186, sy, 56, 16, mouseX, mouseY);
         this.applyPreset.enabled(sug != null && sug != now).render(ctx, this.px2 - 126, sy, 52, 16, mouseX, mouseY);
         this.undoPreset.enabled(SmartPreset.canUndo()).render(ctx, this.px2 - 70, sy, 52, 16, mouseX, mouseY);
      }

      int bw = (this.px2 - this.px1 - 20 - 12) / 3;
      long ready = this.count(PerformancePack.State.READY) + this.count(PerformancePack.State.FAILED);
      this.boost
         .label(this.busy && this.checked ? "Installing..." : (ready > 0L ? "Boost FPS (" + ready + ")" : "Boost FPS"))
         .enabled(!this.busy && ready > 0L)
         .render(ctx, this.px1 + 10, by, bw, 18, mouseX, mouseY);
      this.restart.enabled(!this.busy && this.count(PerformancePack.State.RESTART) > 0L).render(ctx, this.px1 + 16 + bw, by, bw, 18, mouseX, mouseY);
      this.remove.enabled(!this.busy && PerformancePack.anyInstalledByUs()).render(ctx, this.px1 + 22 + bw * 2, by, bw, 18, mouseX, mouseY);
      String hint = !this.checked
         ? "Checking Modrinth..."
         : (
            ready > 0L
               ? "Tip: run Test FPS in a world first, so you can see the difference after"
               : (this.count(PerformancePack.State.RESTART) > 0L ? "Restart Minecraft to start using the new mods" : "You have everything that's available")
         );
      Fonts.draw(
         ctx,
         Fonts.trim(this.status.isEmpty() ? hint : this.status, this.px2 - this.px1 - 110),
         this.px1 + 14,
         this.py2 - 18,
         this.status.isEmpty() ? Theme.TEXT_DIM : this.statusColor,
         false
      );
      this.back.render(ctx, this.px2 - 82, this.py2 - 22, 70, 16, mouseX, mouseY);
      Notifications.renderIfEnabled(ctx);
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      return this.boost.click(mouseX, mouseY, button)
         || this.test.click(mouseX, mouseY, button)
         || this.copy.click(mouseX, mouseY, button)
         || this.saveReport.click(mouseX, mouseY, button)
         || this.targetButton.click(mouseX, mouseY, button)
         || this.applyPreset.click(mouseX, mouseY, button)
         || this.undoPreset.click(mouseX, mouseY, button)
         || this.restart.click(mouseX, mouseY, button)
         || this.remove.click(mouseX, mouseY, button)
         || this.back.click(mouseX, mouseY, button);
   }

   public void copyReportForTest() {
      this.copyReport();
   }

   public boolean busyForTest() {
      return this.busy || !this.checked;
   }

   public Map<PerformancePack.Part, PerformancePack.State> statesForTest() {
      return Map.copyOf(this.states);
   }

   public void installForTest() {
      this.installAll();
   }

   public void removeForTest() {
      this.removeAll();
   }

   public String statusForTest() {
      return this.status;
   }
}
