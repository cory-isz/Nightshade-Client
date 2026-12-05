package com.nightshade.gui.menu;

import com.nightshade.NightshadeClient;
import com.nightshade.gui.widget.NsButton;
import com.nightshade.module.interfaces.Notifications;
import com.nightshade.module.utility.HypixelTools;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.PixelIcons;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

public final class QuickPlayScreen extends NsMenuScreen {
   private static final QuickPlayScreen.Section[] SECTIONS = new QuickPlayScreen.Section[]{
      new QuickPlayScreen.Section(
         "Bed Wars",
         new QuickPlayScreen.Mode[]{
            new QuickPlayScreen.Mode("Solo", "bedwars_eight_one"),
            new QuickPlayScreen.Mode("Doubles", "bedwars_eight_two"),
            new QuickPlayScreen.Mode("3v3v3v3", "bedwars_four_three"),
            new QuickPlayScreen.Mode("4v4v4v4", "bedwars_four_four"),
            new QuickPlayScreen.Mode("4v4", "bedwars_two_four")
         }
      ),
      new QuickPlayScreen.Section(
         "SkyWars",
         new QuickPlayScreen.Mode[]{
            new QuickPlayScreen.Mode("Solo Normal", "solo_normal"),
            new QuickPlayScreen.Mode("Solo Insane", "solo_insane"),
            new QuickPlayScreen.Mode("Teams Normal", "teams_normal"),
            new QuickPlayScreen.Mode("Teams Insane", "teams_insane")
         }
      ),
      new QuickPlayScreen.Section(
         "Duels",
         new QuickPlayScreen.Mode[]{
            new QuickPlayScreen.Mode("Classic", "duels_classic_duel"),
            new QuickPlayScreen.Mode("Sumo", "duels_sumo_duel"),
            new QuickPlayScreen.Mode("Bridge", "duels_bridge_duel"),
            new QuickPlayScreen.Mode("UHC", "duels_uhc_duel"),
            new QuickPlayScreen.Mode("OP", "duels_op_duel"),
            new QuickPlayScreen.Mode("Bow", "duels_bow_duel"),
            new QuickPlayScreen.Mode("Combo", "duels_combo_duel"),
            new QuickPlayScreen.Mode("Skywars", "duels_sw_duel")
         }
      ),
      new QuickPlayScreen.Section(
         "More",
         new QuickPlayScreen.Mode[]{
            new QuickPlayScreen.Mode("The Pit", "pit"),
            new QuickPlayScreen.Mode("Murder Mystery", "murder_classic"),
            new QuickPlayScreen.Mode("Build Battle", "build_battle_solo_normal"),
            new QuickPlayScreen.Mode("TNT Run", "tnt_tntrun"),
            new QuickPlayScreen.Mode("SkyBlock", "skyblock")
         }
      )
   };
   @Nullable
   private final Screen parent;
   private final List<Object[]> buttons = new ArrayList<>();
   private final NsButton back = new NsButton("Back", NsButton.Style.GHOST, this::onClose);
   private final NsButton lobby = new NsButton("Lobby", NsButton.Style.SECONDARY, () -> this.send("lobby", "Lobby"));
   private String lastSent;

   public QuickPlayScreen(@Nullable Screen parent) {
      super(Component.literal("Quick Play"));
      this.parent = parent;

      for (QuickPlayScreen.Section section : SECTIONS) {
         for (QuickPlayScreen.Mode mode : section.modes()) {
            NsButton b = new NsButton(mode.label(), NsButton.Style.SECONDARY, () -> this.send("play " + mode.id(), section.title() + " " + mode.label()));
            this.buttons.add(new Object[]{section, mode, b});
         }
      }
   }

   private void send(String command, String what) {
      if (!HypixelTools.onHypixel()) {
         NightshadeClient.client().notifications().info("Quick Play", "Join Hypixel first - it is in Multiplayer > Featured");
      } else {
         this.minecraft.getConnection().sendCommand(command);
         this.lastSent = command;
         NightshadeClient.client().notifications().success("Quick Play", "Joining " + what);
         this.minecraft.gui.setScreen(null);
      }
   }

   public String lastSentForTest() {
      return this.lastSent;
   }

   public void onClose() {
      this.minecraft.gui.setScreen(this.parent);
   }

   private static int contentBottom(int cols) {
      int y = 46;

      for (int s = 0; s < SECTIONS.length; s++) {
         if (s > 0) {
            y += 22;
         }

         y += 13;
         y += ((SECTIONS[s].modes().length + cols - 1) / cols - 1) * 22;
      }

      return y + 18;
   }

   private int x1() {
      return (this.width - Math.min(this.width - 32, 560)) / 2;
   }

   private int x2() {
      return this.x1() + Math.min(this.width - 32, 560);
   }

   public void extractRenderState(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
      int x1 = this.x1();
      int x2 = this.x2();
      this.renderPage(ctx, x1, x2);
      RenderUtil.roundedRect(ctx, x1, 9, x1 + 22, 31, 6, ColorUtil.withAlpha(Theme.accent(), 85));
      PixelIcons.menu(ctx, PixelIcons.MENU_PLAY, x1 + 2, 11, 2, -1448705, Theme.accentLight());
      Fonts.draw(ctx, "Quick Play", x1 + 30, 11, -1, false);
      boolean on = HypixelTools.onHypixel();
      Fonts.draw(
         ctx,
         on ? "Pick a game - you join it right away" : "Hypixel only - join Hypixel first (Multiplayer > Featured)",
         x1 + 30,
         22,
         on ? Theme.TEXT_DIM : -14249,
         false
      );
      int y = 46;
      int cols = 4;

      while (cols < 6 && contentBottom(cols) > this.height - 32) {
         cols++;
      }

      int gap = 6;
      int bw = (x2 - x1 - gap * (cols - 1)) / cols;
      QuickPlayScreen.Section current = null;
      int col = 0;

      for (Object[] entry : this.buttons) {
         QuickPlayScreen.Section section = (QuickPlayScreen.Section)entry[0];
         if (section != current) {
            if (current != null) {
               y += 22;
            }

            current = section;
            col = 0;
            Fonts.draw(ctx, section.title(), x1, y, Theme.accentLight(), false);
            y += 13;
         } else if (col == cols) {
            col = 0;
            y += 22;
         }

         NsButton b = (NsButton)entry[2];
         b.enabled(on);
         b.render(ctx, x1 + col * (bw + gap), y, bw, 18, mouseX, mouseY);
         col++;
      }

      this.lobby.enabled(on);
      int fy = this.height - 26;
      this.back.render(ctx, x1, fy, 70, 18, mouseX, mouseY);
      this.lobby.render(ctx, x2 - 90, fy, 90, 18, mouseX, mouseY);
      Notifications.renderIfEnabled(ctx);
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      if (!this.back.click(mouseX, mouseY, button) && !this.lobby.click(mouseX, mouseY, button)) {
         for (Object[] entry : this.buttons) {
            if (((NsButton)entry[2]).click(mouseX, mouseY, button)) {
               return true;
            }
         }

         return false;
      } else {
         return true;
      }
   }

   private record Mode(String label, String id) {
   }

   private record Section(String title, QuickPlayScreen.Mode[] modes) {
   }
}
