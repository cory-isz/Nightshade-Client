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
import com.nightshade.util.RecentGames;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

public final class QuickPlayScreen extends NsMenuScreen {
   static final String HYPIXEL = "mc.hypixel.net";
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
   private static final QuickPlayScreen.Server[] SERVERS = new QuickPlayScreen.Server[]{
      new QuickPlayScreen.Server("Hypixel", "mc.hypixel.net", "Bed Wars, SkyWars, Duels, SkyBlock"),
      new QuickPlayScreen.Server("CubeCraft", "play.cubecraft.net", "EggWars, SkyWars, Parkour"),
      new QuickPlayScreen.Server("Hoplite", "hoplite.gg", "Battle royale and practice PvP"),
      new QuickPlayScreen.Server("Minemen Club", "minemen.club", "Practice PvP and ranked duels"),
      new QuickPlayScreen.Server("PvP Land", "pvp.land", "Practice PvP, duels and FFA"),
      new QuickPlayScreen.Server("MCC Island", "play.mccisland.net", "MCC-style minigames"),
      new QuickPlayScreen.Server("Wynncraft", "play.wynncraft.com", "A huge MMORPG world")
   };
   @Nullable
   private final Screen parent;
   private final List<Object[]> buttons = new ArrayList<>();
   private final List<Object[]> serverButtons = new ArrayList<>();
   private final List<Object[]> recentButtons = new ArrayList<>();
   private final NsButton back = new NsButton("Back", NsButton.Style.GHOST, this::onClose);
   private final NsButton lobby = new NsButton("Lobby", NsButton.Style.SECONDARY, () -> this.send("lobby", "Lobby"));
   private final NsButton hypixelTab = new NsButton("Hypixel", NsButton.Style.SECONDARY, () -> this.tab = 0);
   private final NsButton serversTab = new NsButton("Other servers", NsButton.Style.SECONDARY, () -> this.tab = 1);
   private int tab;
   private String lastSent;

   public QuickPlayScreen(@Nullable Screen parent) {
      super(Component.literal("Quick Play"));
      this.parent = parent;

      for (QuickPlayScreen.Section section : SECTIONS) {
         for (QuickPlayScreen.Mode mode : section.modes()) {
            String label = section.title() + " " + mode.label();
            NsButton b = new NsButton(mode.label(), NsButton.Style.SECONDARY, () -> this.play(label, "play " + mode.id()));
            this.buttons.add(new Object[]{section, mode, b});
         }
      }

      for (QuickPlayScreen.Server s : SERVERS) {
         this.serverButtons.add(new Object[]{s, new NsButton("Join", NsButton.Style.SECONDARY, () -> this.join(s))});
      }

      this.refreshRecent();
   }

   private void refreshRecent() {
      this.recentButtons.clear();

      for (RecentGames.Game g : RecentGames.list()) {
         if (this.recentButtons.size() >= 4) {
            break;
         }

         this.recentButtons.add(new Object[]{g, new NsButton(g.label(), NsButton.Style.PRIMARY, () -> RecentGames.play(g, this))});
      }
   }

   private boolean onHypixel() {
      return HypixelTools.onHypixel();
   }

   private void play(String label, String command) {
      this.lastSent = command;
      RecentGames.play(new RecentGames.Game(label, command, "mc.hypixel.net", "Hypixel", System.currentTimeMillis()), this);
   }

   private void send(String command, String what) {
      if (!this.onHypixel()) {
         NightshadeClient.client().notifications().info("Quick Play", "You're not on Hypixel");
      } else {
         this.minecraft.getConnection().sendCommand(command);
         this.lastSent = command;
         NightshadeClient.client().notifications().success("Quick Play", "Joining " + what);
         this.minecraft.gui.setScreen(null);
      }
   }

   private void join(QuickPlayScreen.Server s) {
      RecentGames.connect(this.minecraft, this, s.name(), s.address());
   }

   public String lastSentForTest() {
      return this.lastSent;
   }

   public void tabForTest(int t) {
      this.tab = t;
   }

   public int serverCountForTest() {
      return SERVERS.length;
   }

   public int recentCountForTest() {
      return this.recentButtons.size();
   }

   public void onClose() {
      this.minecraft.gui.setScreen(this.parent);
   }

   private int top() {
      return this.recentButtons.isEmpty() ? 62 : 105;
   }

   private int contentBottom(int cols) {
      int y = this.top();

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

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      int x1 = this.x1();
      int x2 = this.x2();
      this.renderPage(ctx, x1, x2);
      RenderUtil.roundedRect(ctx, x1, 9, x1 + 22, 31, 6, ColorUtil.withAlpha(Theme.accent(), 85));
      PixelIcons.menu(ctx, PixelIcons.MENU_PLAY, x1 + 2, 11, 2, -1448705, Theme.accentLight());
      Fonts.draw(ctx, "Quick Play", x1 + 30, 11, -1, false);
      boolean on = this.onHypixel();
      String sub = this.tab == 1
         ? "Popular servers - one click to join"
         : (on ? "Pick a game - you join it right away" : "Pick a game - we'll join Hypixel and start it for you");
      Fonts.draw(ctx, sub, x1 + 30, 22, Theme.TEXT_DIM, false);
      int tw = 96;
      this.hypixelTab.style(this.tab == 0 ? NsButton.Style.PRIMARY : NsButton.Style.SECONDARY);
      this.serversTab.style(this.tab == 1 ? NsButton.Style.PRIMARY : NsButton.Style.SECONDARY);
      this.hypixelTab.render(ctx, x1, 38, tw, 16, mouseX, mouseY);
      this.serversTab.render(ctx, x1 + tw + 6, 38, tw, 16, mouseX, mouseY);
      int y = 62;
      if (!this.recentButtons.isEmpty()) {
         Fonts.draw(ctx, "Play again", x1, y, Theme.accentLight(), false);
         y += 13;
         int n = this.recentButtons.size();
         int gap = 6;
         int bw = (x2 - x1 - gap * (n - 1)) / n;

         for (int i = 0; i < n; i++) {
            NsButton b = (NsButton)this.recentButtons.get(i)[1];
            RecentGames.Game g = (RecentGames.Game)this.recentButtons.get(i)[0];
            b.label(Fonts.trim(g.label(), bw - 10));
            b.render(ctx, x1 + i * (bw + gap), y, bw, 18, mouseX, mouseY);
         }

         y += 30;
      }

      if (this.tab == 0) {
         this.renderModes(ctx, x1, x2, y, mouseX, mouseY);
      } else {
         this.renderServers(ctx, x1, x2, y, mouseX, mouseY);
      }

      this.lobby.enabled(on);
      int fy = this.height - 26;
      this.back.render(ctx, x1, fy, 70, 18, mouseX, mouseY);
      if (this.tab == 0) {
         this.lobby.render(ctx, x2 - 90, fy, 90, 18, mouseX, mouseY);
      }

      Notifications.renderIfEnabled(ctx);
   }

   private void renderModes(GuiGraphicsExtractor ctx, int x1, int x2, int y, int mouseX, int mouseY) {
      int cols = 4;

      while (cols < 6 && this.contentBottom(cols) > this.height - 32) {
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
         b.render(ctx, x1 + col * (bw + gap), y, bw, 18, mouseX, mouseY);
         col++;
      }
   }

   private void renderServers(GuiGraphicsExtractor ctx, int x1, int x2, int y, int mouseX, int mouseY) {
      int rowH = 24;
      int avail = this.height - 34 - y;
      int rows = Math.max(1, avail / (rowH + 4));

      for (int i = 0; i < this.serverButtons.size() && i < rows; i++) {
         QuickPlayScreen.Server s = (QuickPlayScreen.Server)this.serverButtons.get(i)[0];
         NsButton b = (NsButton)this.serverButtons.get(i)[1];
         int ry = y + i * (rowH + 4);
         boolean here = this.minecraft.getCurrentServer() != null
            && this.minecraft.getConnection() != null
            && this.minecraft.getCurrentServer().ip != null
            && this.minecraft.getCurrentServer().ip.equalsIgnoreCase(s.address());
         RenderUtil.roundedRect(ctx, x1, ry, x2, ry + rowH, 5, Theme.PANEL);
         RenderUtil.roundedOutline(ctx, x1, ry, x2, ry + rowH, 5, here ? Theme.accent() : 654311423);
         Fonts.draw(ctx, s.name(), x1 + 8, ry + 4, -1, false);
         Fonts.draw(ctx, Fonts.trim(s.about() + "  -  " + s.address(), x2 - x1 - 90), x1 + 8, ry + 14, Theme.TEXT_DIM, false);
         b.label(here ? "You're here" : "Join");
         b.enabled(!here);
         b.render(ctx, x2 - 76, ry + 3, 70, 18, mouseX, mouseY);
      }

      Fonts.draw(
         ctx,
         "Some servers don't support the newest Minecraft versions right away.",
         x1,
         Math.min(this.height - 44, y + this.serverButtons.size() * (rowH + 4) + 4),
         Theme.TEXT_MUTED,
         false
      );
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      if (!this.back.click(mouseX, mouseY, button) && !this.hypixelTab.click(mouseX, mouseY, button) && !this.serversTab.click(mouseX, mouseY, button)) {
         for (Object[] entry : this.recentButtons) {
            if (((NsButton)entry[1]).click(mouseX, mouseY, button)) {
               return true;
            }
         }

         if (this.tab == 0) {
            if (this.lobby.click(mouseX, mouseY, button)) {
               return true;
            }

            for (Object[] entryx : this.buttons) {
               if (((NsButton)entryx[2]).click(mouseX, mouseY, button)) {
                  return true;
               }
            }
         } else {
            for (Object[] entryxx : this.serverButtons) {
               if (((NsButton)entryxx[1]).click(mouseX, mouseY, button)) {
                  return true;
               }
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

   private record Server(String name, String address, String about) {
   }
}
