package com.nightshade.gui.menu;

import com.nightshade.NightshadeClient;
import com.nightshade.gui.widget.NsButton;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import com.nightshade.util.Log;
import com.nightshade.util.Screens;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Shown once after an update: the changelog bundled into the jar at build time (assets/nightshade/whats_new.md). */
public final class WhatsNewScreen extends NsMenuScreen {
   private static final int LINE_H = 12;
   private final Screen next;
   private final List<String> source;
   private final List<Line> lines = new ArrayList<>();
   private final NsButton done = new NsButton("Got it", NsButton.Style.PRIMARY, this::onClose);
   private int wrappedFor = -1;
   private double scroll;
   private int maxScroll;

   private record Line(String text, int color, int indent, boolean gapBefore) {
   }

   public WhatsNewScreen(Screen next, List<String> source) {
      super(Component.literal("What's New"));
      this.next = next;
      this.source = source;
   }

   private static Path seenFile() {
      return FabricLoader.getInstance().getConfigDir().resolve("nightshade").resolve("last_version.txt");
   }

   /** Remember this version without showing anything (new installs see the setup wizard instead). */
   public static void markSeen() {
      try {
         Files.createDirectories(seenFile().getParent());
         Files.writeString(seenFile(), NightshadeClient.VERSION, StandardCharsets.UTF_8);
      } catch (Exception e) {
         Log.warn("Could not save the last seen version: {}", e.toString());
      }
   }

   /** The menu to open: What's New first when this version hasn't been seen yet and it has notes. */
   public static Screen orMenu(Screen menu) {
      try {
         if (Files.exists(seenFile()) && Files.readString(seenFile(), StandardCharsets.UTF_8).trim().equals(NightshadeClient.VERSION)) {
            return menu;
         }
      } catch (Exception ignored) {
      }

      markSeen();
      List<String> notes = notes();
      return notes.isEmpty() ? menu : new WhatsNewScreen(menu, notes);
   }

   static List<String> notes() {
      try (InputStream in = WhatsNewScreen.class.getResourceAsStream("/assets/nightshade/whats_new.md")) {
         return in == null ? List.of() : new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
      } catch (Exception e) {
         return List.of();
      }
   }

   public void onClose() {
      Screens.open(this.next);
   }

   private int x1() {
      return (this.width - this.panelW()) / 2;
   }

   private int panelW() {
      return Math.min(this.width - 32, 480);
   }

   private void wrap(int width) {
      this.lines.clear();
      boolean gap = false;

      for (String raw : this.source) {
         String s = raw.strip().replace("**", "");
         if (s.isEmpty()) {
            gap = true;
         } else if (!s.startsWith("# ") && !s.startsWith("For Minecraft")) {
            int color = Theme.TEXT_MUTED;
            int indent = 0;
            String prefix = "";
            if (s.startsWith("## ")) {
               s = s.substring(3);
               color = Theme.accentLight();
               gap = true;
            } else if (s.startsWith("- ")) {
               s = s.substring(2);
               prefix = "• ";
               indent = raw.indexOf('-') >= 2 ? 18 : 6;
               color = -1906960;
            }

            String text = prefix + s;
            int avail = width - indent;
            boolean first = true;

            while (!text.isEmpty()) {
               int cut = text.length();
               while (cut > 1 && Fonts.width(text.substring(0, cut)) > avail) {
                  int space = text.lastIndexOf(' ', cut - 1);
                  cut = space > 0 ? space : cut - 1;
               }

               this.lines.add(new Line(text.substring(0, cut), color, first ? indent : indent + Fonts.width(prefix), gap && first));
               text = text.substring(cut).stripLeading();
               first = false;
               gap = false;
            }
         }
      }
   }

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      int x1 = this.x1();
      int x2 = x1 + this.panelW();
      if (this.wrappedFor != this.panelW()) {
         this.wrappedFor = this.panelW();
         this.wrap(this.panelW() - 24);
      }

      this.renderPage(ctx, x1, x2);
      Fonts.draw(ctx, "What's New in Nightshade " + NightshadeClient.VERSION, x1, 11, -1, false);
      Fonts.draw(ctx, "Everything that changed in this update", x1, 22, Theme.TEXT_DIM, false);
      int top = 46;
      int bottom = this.height - 34;
      int contentH = 0;

      for (Line l : this.lines) {
         contentH += LINE_H + (l.gapBefore() ? 6 : 0);
      }

      this.maxScroll = Math.max(0, contentH - (bottom - top));
      this.scroll = Math.max(0.0, Math.min(this.scroll, this.maxScroll));
      ctx.enableScissor(x1, top, x2, bottom);
      int y = top - (int)this.scroll;

      for (Line l : this.lines) {
         y += l.gapBefore() ? 6 : 0;
         if (y > top - LINE_H && y < bottom) {
            Fonts.draw(ctx, l.text(), x1 + 12 + l.indent(), y, l.color(), false);
         }

         y += LINE_H;
      }

      ctx.disableScissor();
      if (this.maxScroll > 0) {
         int track = bottom - top;
         int thumb = Math.max(20, track * track / (track + this.maxScroll));
         int ty = top + (int)((track - thumb) * (this.scroll / this.maxScroll));
         RenderUtil.roundedRect(ctx, x2 - 3, ty, x2, ty + thumb, 1, Theme.accentLight());
      }

      this.done.render(ctx, x2 - 90, this.height - 26, 90, 18, mouseX, mouseY);
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      return this.done.click(mouseX, mouseY, button);
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      this.scroll -= verticalAmount * LINE_H * 3.0;
      return true;
   }
}
