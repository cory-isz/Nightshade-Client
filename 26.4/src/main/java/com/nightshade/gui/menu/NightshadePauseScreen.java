package com.nightshade.gui.menu;

import com.nightshade.NightshadeClient;
import com.nightshade.gui.ClickGuiScreen;
import com.nightshade.gui.mods.ModManagerScreen;
import com.nightshade.hud.HudEditorScreen;
import com.nightshade.manager.Friends;
import com.nightshade.module.interfaces.MainMenuModule;
import com.nightshade.module.interfaces.Notifications;
import com.nightshade.module.performance.MenuOptimizer;
import com.nightshade.render.Animation;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.Fx;
import com.nightshade.render.PixelIcons;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.WorldOptionsScreen;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.social.EntityPortraitWidget;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;

public final class NightshadePauseScreen extends NsMenuScreen {
   private static final int MOD_COUNT = (int)FabricLoader.getInstance().getAllMods().stream().filter(m -> m.getContainingMod().isEmpty()).count();
   private static long sessionStart = System.currentTimeMillis();
   private static String sessionKey = "";
   private final Map<String, Animation> hover = new HashMap<>();
   private final List<NightshadePauseScreen.Row> hits = new ArrayList<>();
   private long openedAt = System.nanoTime();

   public NightshadePauseScreen() {
      super(Component.translatable("menu.game"));
   }

   @Override
   public void added() {
      super.added();
      this.openedAt = System.nanoTime();
      String key = this.minecraft == null
         ? ""
         : (this.minecraft.getCurrentServer() != null ? this.minecraft.getCurrentServer().ip : String.valueOf(this.minecraft.getSingleplayerServer()));
      if (!key.equals(sessionKey)) {
         sessionKey = key;
         sessionStart = System.currentTimeMillis();
      }
   }

   public boolean isPauseScreen() {
      return true;
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      if (this.minecraft.level == null) {
         super.extractBackground(ctx);
      } else {
         boolean blur = MenuOptimizer.allowBlur();
         if (blur) {
            this.extractBlurredBackground(ctx);
         }

         RenderUtil.horizontalGradient(
            ctx, 0, 0, this.width, this.height, ColorUtil.withAlpha(Theme.BACKGROUND, blur ? 48 : 152), ColorUtil.withAlpha(Theme.BACKGROUND, 224)
         );
         Fx.vignette(ctx, this.width, this.height, -1878719984);
      }
   }

   private boolean singleplayer() {
      return this.minecraft.hasSingleplayerServer() && this.minecraft.getSingleplayerServer() != null;
   }

   private float appear(int i) {
      return Fx.easeOutCubic(((float)(System.nanoTime() - this.openedAt) / 1.0E9F - 0.035F * i) / 0.35F);
   }

   private List<NightshadePauseScreen.Row> rows() {
      List<NightshadePauseScreen.Row> list = new ArrayList<>();
      list.add(
         new NightshadePauseScreen.Row(
            "options", "Options", "", PixelIcons.MENU_OPTIONS, () -> this.minecraft.gui.setScreen(new NightshadeOptionsScreen(this)), true, false
         )
      );
      list.add(
         new NightshadePauseScreen.Row(
            "client", "Client Settings", "Modules", PixelIcons.MENU_SETTINGS, () -> this.minecraft.gui.setScreen(new ClickGuiScreen(this)), true, false
         )
      );
      list.add(
         new NightshadePauseScreen.Row("hud", "Edit HUD", "", PixelIcons.ICON_HUD, () -> this.minecraft.gui.setScreen(new HudEditorScreen(this)), true, false)
      );
      String profile = NightshadeClient.client().profiles().activeServerProfile();
      list.add(
         new NightshadePauseScreen.Row(
            "profiles",
            "Profiles",
            profile == null ? "" : profile,
            PixelIcons.ICON_STAR,
            () -> this.minecraft.gui.setScreen(new ProfilesScreen(this)),
            true,
            false
         )
      );
      list.add(
         new NightshadePauseScreen.Row(
            "cosmetics", "Wardrobe", "", PixelIcons.ICON_SKIN, () -> this.minecraft.gui.setScreen(new WardrobeScreen(this)), true, false
         )
      );
      list.add(
         new NightshadePauseScreen.Row("replays", "Replays", "", PixelIcons.MENU_PLAY, () -> this.minecraft.gui.setScreen(new ReplaysScreen(this)), true, false)
      );
      list.add(
         new NightshadePauseScreen.Row(
            "shots", "Screenshots", "", PixelIcons.ICON_EYE, () -> this.minecraft.gui.setScreen(new ScreenshotsScreen(this)), true, false
         )
      );
      list.add(
         new NightshadePauseScreen.Row("packs", "Resource Packs", "", PixelIcons.MENU_MODS, () -> this.minecraft.gui.setScreen(new PacksScreen(this)), true, false)
      );
      list.add(
         new NightshadePauseScreen.Row(
            "mods", "Mods", MOD_COUNT + " installed", PixelIcons.MENU_MODS, () -> this.minecraft.gui.setScreen(new ModManagerScreen(this)), true, false
         )
      );
      list.add(
         new NightshadePauseScreen.Row(
            "adv",
            "Advancements",
            "",
            PixelIcons.ICON_TROPHY,
            () -> this.minecraft.gui.setScreen(new AdvancementsScreen(this.minecraft.player.connection.getAdvancements(), this)),
            this.minecraft.player != null,
            false
         )
      );
      list.add(
         new NightshadePauseScreen.Row(
            "stats",
            "Statistics",
            "",
            PixelIcons.ICON_STATS,
            () -> this.minecraft.gui.setScreen(new StatsScreen(this, this.minecraft.player.getStats())),
            this.minecraft.player != null,
            false
         )
      );
      if (this.singleplayer()) {
         boolean published = this.minecraft.getSingleplayerServer().isPublished();
         list.add(
            new NightshadePauseScreen.Row(
               "lan",
               "World Options",
               published ? "Port " + this.minecraft.getSingleplayerServer().getPort() : "Difficulty, LAN",
               PixelIcons.ICON_LAN,
               () -> this.minecraft.gui.setScreen(new WorldOptionsScreen(this, this.minecraft.level)),
               true,
               false
            )
         );
      } else {
         int online = this.minecraft.getConnection() == null ? 0 : this.minecraft.getConnection().getOnlinePlayers().size();
         int friendsHere = Friends.online().size();
         list.add(
            new NightshadePauseScreen.Row(
               "social",
               "Friends",
               online + " online" + (friendsHere > 0 ? ", " + friendsHere + " friend" + (friendsHere == 1 ? "" : "s") : ""),
               PixelIcons.MENU_MULTIPLAYER,
               () -> this.minecraft.gui.setScreen(new FriendsScreen(this)),
               true,
               false
            )
         );
      }

      return list;
   }

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      this.hits.clear();
      int colW = Math.min(220, Math.max(170, (int)(this.width * 0.36F)));
      int x2 = this.width - Math.max(16, (int)(this.width * 0.08F));
      int x1 = x2 - colW;
      boolean compact = this.height < 300;
      int rowH = compact ? 15 : 18;
      int resumeH = compact ? 22 : 26;
      List<NightshadePauseScreen.Row> rows = this.rows();
      int headerH = 46;
      int total = headerH + resumeH + 8 + rows.size() * rowH + 9 + rowH;
      if (total > this.height - 16) {
         rowH = Math.max(11, (this.height - 16 - headerH - resumeH - 17) / (rows.size() + 1));
         total = headerH + resumeH + 8 + rows.size() * rowH + 9 + rowH;
      }

      int top = Math.max(8, (this.height - total) / 2);
      if (this.minecraft.player != null && MainMenuModule.pausePlayer() && x1 > 140) {
         int area = Math.min(x1 - 20, (int)(this.width * 0.45F));
         int px1 = (x1 - area) / 2;
         int size = Math.min(area / 2, (int)(this.height * 0.28F));
         float pa = this.appear(0);
         Fx.glow(ctx, px1 + area / 2.0F, this.height * 0.62F, size * 1.6F, ColorUtil.fade(ColorUtil.withAlpha(Theme.accent(), 64), pa));
         EntityPortraitWidget.extractEntityInInventoryFollowsMouse(ctx, px1, (int)(this.height * 0.18F), px1 + area, (int)(this.height * 0.92F), size, 0.0625F, this.minecraft.player);
         String name = this.minecraft.player.getGameProfile().name();
         int nw = Fonts.width(name) + 12;
         int ny = (int)(this.height * 0.18F) - 6;
         RenderUtil.roundedRect(ctx, px1 + area / 2 - nw / 2, ny, px1 + area / 2 + nw / 2, ny + 13, 4, ColorUtil.fade(-1879048192, pa));
         Fonts.drawCentered(ctx, name, px1 + area / 2, ny + 3, ColorUtil.fade(-1906960, pa), false);
      }

      float a0 = this.appear(0);
      int lift = Math.round((1.0F - a0) * 8.0F);
      String kind = this.singleplayer() ? "SINGLEPLAYER" : "MULTIPLAYER";
      drawSpaced(ctx, kind, x1, top + lift, ColorUtil.fade(Theme.accentLight(), a0));
      String name = this.singleplayer()
         ? this.minecraft.getSingleplayerServer().getWorldData().getLevelName()
         : (this.minecraft.getCurrentServer() != null ? this.minecraft.getCurrentServer().name : "Multiplayer");
      ctx.pose().pushMatrix();
      ctx.pose().translate(x1, top + 11 + lift);
      ctx.pose().scale(1.5F, 1.5F);
      Fonts.draw(ctx, Fonts.trim(name, (int)(colW / 1.5F)), 0, 0, ColorUtil.fade(-1, a0), true);
      ctx.pose().popMatrix();
      String sub;
      if (this.singleplayer() && this.minecraft.level != null && this.minecraft.gameMode != null) {
         String gm = this.minecraft.level.getLevelData().isHardcore() ? "Hardcore" : capitalise(this.minecraft.gameMode.getPlayerMode().getName());
         sub = gm + "  ·  " + capitalise(this.minecraft.level.getDifficulty().getSerializedName());
      } else {
         sub = this.minecraft.getCurrentServer() != null ? this.minecraft.getCurrentServer().ip : "";
      }

      Fonts.draw(ctx, Fonts.trim(sub, colW), x1, top + 26 + lift, ColorUtil.fade(Theme.TEXT_MUTED, a0), false);
      long secs = (System.currentTimeMillis() - sessionStart) / 1000L;
      String played = secs >= 3600L
         ? String.format("%d:%02d:%02d", secs / 3600L, secs / 60L % 60L, secs % 60L)
         : String.format("%d:%02d", secs / 60L, secs % 60L);
      ctx.fill(x1, top + 37 + lift, x1 + 1, top + 44 + lift, ColorUtil.fade(Theme.TEXT_DIM, a0));
      ctx.fill(x1 + 3, top + 37 + lift, x1 + 4, top + 44 + lift, ColorUtil.fade(Theme.TEXT_DIM, a0));
      Fonts.draw(ctx, "Game paused  ·  " + played + " played", x1 + 8, top + 37 + lift, ColorUtil.fade(Theme.TEXT_DIM, a0), false);
      int y = top + headerH;
      float a1 = this.appear(1);
      boolean rh = RenderUtil.isHovered(mouseX, mouseY, x1, y, x2, y + resumeH);
      float rp = this.hover("resume", rh);
      int ry = y + Math.round((1.0F - a1) * 8.0F);
      if (rp > 0.01F) {
         Fx.glowRect(ctx, x1 - 20, ry - 12, x2 + 20, ry + resumeH + 12, ColorUtil.fade(ColorUtil.withAlpha(Theme.accent(), Math.round(80.0F * rp)), a1));
      }

      RenderUtil.roundedRect(ctx, x1, ry, x2, ry + resumeH, 6, ColorUtil.fade(ColorUtil.lerp(Theme.accent(), Theme.accentLight(), rp * 0.35F), a1));
      ctx.fill(x1 + 6, ry + 1, x2 - 6, ry + 2, ColorUtil.fade(822083583, a1));
      Fonts.drawCentered(ctx, "Back to Game", (x1 + x2) / 2, ry + resumeH / 2 - (compact ? 4 : 7), ColorUtil.fade(-1, a1), false);
      if (!compact) {
         Fonts.drawCentered(ctx, "Esc", (x1 + x2) / 2, ry + resumeH / 2 + 3, ColorUtil.fade(-1325400065, a1), false);
      }

      this.hits.add(new NightshadePauseScreen.Row("resume", "", "", null, this::onClose, true, false, new int[]{x1, y, x2, y + resumeH}));
      y += resumeH + 8;

      for (int i = 0; i < rows.size(); i++) {
         this.drawRow(ctx, rows.get(i), x1, y, x2, rowH, mouseX, mouseY, this.appear(2 + i));
         y += rowH;
      }

      float ad = this.appear(2 + rows.size());
      ctx.fill(x1, y + 4, x2, y + 5, ColorUtil.fade(654311423, ad));
      y += 9;
      String quit = this.singleplayer() ? "Save and Quit to Title" : "Disconnect";
      this.drawRow(
         ctx,
         new NightshadePauseScreen.Row("quit", quit, "", PixelIcons.MENU_QUIT, this::quit, true, true),
         x1,
         y,
         x2,
         rowH,
         mouseX,
         mouseY,
         this.appear(3 + rows.size())
      );
      this.renderStats(ctx, this.appear(4 + rows.size()));
      Notifications.renderIfEnabled(ctx);
   }

   private void drawRow(GuiGraphicsExtractor ctx, NightshadePauseScreen.Row row, int x1, int y, int x2, int h, int mouseX, int mouseY, float a) {
      boolean hovered = row.enabled() && RenderUtil.isHovered(mouseX, mouseY, x1, y, x2, y + h);
      float p = this.hover(row.id(), hovered);
      float alpha = row.enabled() ? a : a * 0.5F;
      int shift = Math.round((1.0F - a) * 10.0F);
      if (p > 0.01F) {
         RenderUtil.roundedRect(
            ctx, x1 - 4, y, x2 + 4, y + h, 4, ColorUtil.fade(ColorUtil.withAlpha(row.danger() ? -41862 : Theme.accent(), Math.round(56.0F * p)), alpha)
         );
      }

      int iconColor = ColorUtil.fade(ColorUtil.lerp(row.danger() ? -1597008 : Theme.TEXT_MUTED, -1, p), alpha);
      PixelIcons.menu(
         ctx,
         row.icon(),
         x1 + 2 + shift + Math.round(p * 2.0F),
         y + (h - 9) / 2,
         1,
         iconColor,
         ColorUtil.fade(row.danger() ? -25168 : Theme.accentLight(), alpha)
      );
      int textColor = ColorUtil.fade(ColorUtil.lerp(row.danger() ? -1597008 : -1906960, -1, p), alpha);
      Fonts.draw(ctx, row.label(), x1 + 17 + shift + Math.round(p * 2.0F), y + (h - Fonts.height()) / 2 + 1, textColor, false);
      if (!row.detail().isEmpty()) {
         Fonts.draw(ctx, row.detail(), x2 - Fonts.width(row.detail()), y + (h - Fonts.height()) / 2 + 1, ColorUtil.fade(Theme.TEXT_DIM, alpha), false);
      }

      if (row.enabled()) {
         row.box()[0] = x1 - 4;
         row.box()[1] = y;
         row.box()[2] = x2 + 4;
         row.box()[3] = y + h;
         this.hits.add(row);
      }
   }

   private void renderStats(GuiGraphicsExtractor ctx, float a) {
      if (MainMenuModule.pauseStats()) {
         StringBuilder stats = new StringBuilder(this.minecraft.getFps() + " FPS");
         if (!this.singleplayer() && this.minecraft.getConnection() != null && this.minecraft.player != null) {
            PlayerInfo info = this.minecraft.getConnection().getPlayerInfo(this.minecraft.player.getUUID());
            if (info != null) {
               stats.append("  ·  ").append(info.getLatency()).append(" ms");
            }
         }

         if (this.minecraft.player != null && MainMenuModule.pauseCoordinates()) {
            stats.append(
               String.format("  ·  %d, %d, %d", this.minecraft.player.getBlockX(), this.minecraft.player.getBlockY(), this.minecraft.player.getBlockZ())
            );
         }

         String s = stats.toString();
         int w = Fonts.width(s) + 16;
         int x = 12;
         int y = this.height - 26;
         RenderUtil.roundedRect(ctx, x, y, x + w, y + 16, 5, ColorUtil.fade(ColorUtil.withAlpha(Theme.BACKGROUND, 192), a));
         RenderUtil.roundedOutline(ctx, x, y, x + w, y + 16, 5, ColorUtil.fade(654311423, a));
         Fonts.draw(ctx, s, x + 8, y + 4, ColorUtil.fade(Theme.TEXT_MUTED, a), false);
      }
   }

   private float hover(String id, boolean hovered) {
      return this.hover.computeIfAbsent(id, k -> new Animation(16.0F, 0.0F)).setTarget(hovered ? 1.0F : 0.0F).update();
   }

   private static void drawSpaced(GuiGraphicsExtractor ctx, String s, int x, int y, int color) {
      for (int i = 0; i < s.length(); i++) {
         Fonts.draw(ctx, String.valueOf(s.charAt(i)), x + Fonts.width(s.substring(0, i)) + i * 2, y, color, false);
      }
   }

   private static String capitalise(String s) {
      return s != null && !s.isEmpty() ? Character.toUpperCase(s.charAt(0)) + s.substring(1) : "";
   }

   private void quit() {
      this.minecraft.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE);
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      if (button != 0) {
         return false;
      } else {
         for (NightshadePauseScreen.Row row : List.copyOf(this.hits)) {
            int[] b = row.box();
            if (RenderUtil.isHovered(mouseX, mouseY, b[0], b[1], b[2], b[3])) {
               row.action().run();
               return true;
            }
         }

         return false;
      }
   }

   private record Row(String id, String label, String detail, String[] icon, Runnable action, boolean enabled, boolean danger, int[] box) {
      Row(String id, String label, String detail, String[] icon, Runnable action, boolean enabled, boolean danger) {
         this(id, label, detail, icon, action, enabled, danger, new int[4]);
      }
   }
}
