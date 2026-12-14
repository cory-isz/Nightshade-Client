package com.nightshade.gui.menu;

import com.nightshade.NightshadeClient;
import com.nightshade.cosmetic.CloudSync;
import com.nightshade.gui.GuiDraw;
import com.nightshade.gui.widget.NsButton;
import com.nightshade.manager.Friends;
import com.nightshade.module.interfaces.Notifications;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

public final class FriendsScreen extends NsMenuScreen {
   private static final int ROW_H = 24;
   private static final int HEADER_H = 16;
   @Nullable
   private final Screen parent;
   private EditBox search;
   private double scroll;
   private List<FriendsScreen.Row> rows = List.of();
   private final NsButton players = new NsButton("Player list", NsButton.Style.SECONDARY, this::openVanilla);
   private final NsButton done = new NsButton("Done", NsButton.Style.SECONDARY, this::onClose);
   private final NsButton share = new NsButton("", NsButton.Style.SECONDARY, () -> Friends.setShareServer(!Friends.shareServer()));
   private int panelX;
   private int panelY;
   private int panelW;
   private int panelH;
   private int listTop;
   private int listBottom;

   public FriendsScreen(@Nullable Screen parent) {
      super(Component.literal("Friends"));
      this.parent = parent;
   }

   protected void init() {
      this.layout();
      this.search = new EditBox(this.font, this.searchX() + 6, this.panelY + 15, 138, 12, Component.literal("Search"));
      this.search.setMaxLength(16);
      this.search.setBordered(false);
      this.search.setTextColor(-1906960);
      this.search.setHint(Component.literal("Search players"));
      this.search.setResponder(s -> this.scroll = 0.0);
      this.addWidget(this.search);
   }

   private int searchX() {
      return this.panelX + this.panelW - 16 - 150;
   }

   private void layout() {
      this.panelW = Math.min(this.width - 32, 560);
      this.panelH = this.height - 4;
      this.panelX = (this.width - this.panelW) / 2;
      this.panelY = 2;
      this.listTop = this.panelY + 44;
      this.listBottom = this.panelY + this.panelH - 34;
      if (this.search != null) {
         this.search.setX(this.searchX() + 6);
         this.search.setY(this.panelY + 15);
      }
   }

   private boolean connected() {
      return this.minecraft != null && this.minecraft.getConnection() != null;
   }

   private String selfName() {
      return this.minecraft.player == null ? "" : this.minecraft.player.getGameProfile().name();
   }

   private List<FriendsScreen.Row> buildRows() {
      String q = this.search == null ? "" : this.search.getValue().trim().toLowerCase(Locale.ROOT);
      List<PlayerInfo> here = new ArrayList<>();
      if (this.connected()) {
         here.addAll(this.minecraft.getConnection().getOnlinePlayers());
      }

      here.sort((a, b) -> String.CASE_INSENSITIVE_ORDER.compare(Friends.nameOf(a), Friends.nameOf(b)));
      List<FriendsScreen.Row> friendsHere = new ArrayList<>();
      List<FriendsScreen.Row> others = new ArrayList<>();
      Set<String> hereNames = new HashSet<>();

      for (PlayerInfo info : here) {
         String name = Friends.nameOf(info);
         hereNames.add(name.toLowerCase(Locale.ROOT));
         if (q.isEmpty() || name.toLowerCase(Locale.ROOT).contains(q)) {
            boolean friend = Friends.isFriend(name);
            (friend ? friendsHere : others).add(new FriendsScreen.Row(name, info, friend, false));
         }
      }

      List<FriendsScreen.Row> away = new ArrayList<>();

      for (String name : Friends.all()) {
         if (!hereNames.contains(name.toLowerCase(Locale.ROOT)) && (q.isEmpty() || name.toLowerCase(Locale.ROOT).contains(q))) {
            away.add(new FriendsScreen.Row(name, null, true, false));
         }
      }

      List<FriendsScreen.Row> out = new ArrayList<>();
      List<Friends.Invite> invites = Friends.invites();
      if (!invites.isEmpty()) {
         out.add(new FriendsScreen.Row("Invites (" + invites.size() + ")", null, false, true));
         for (Friends.Invite i : invites) {
            out.add(new FriendsScreen.Row(i.from(), null, true, false, i.address()));
         }
      }

      if (!friendsHere.isEmpty()) {
         out.add(new FriendsScreen.Row("Friends here (" + friendsHere.size() + ")", null, false, true));
         out.addAll(friendsHere);
      }

      if (!others.isEmpty()) {
         out.add(new FriendsScreen.Row((friendsHere.isEmpty() ? "On this server" : "Everyone else") + " (" + others.size() + ")", null, false, true));
         out.addAll(others);
      }

      if (!away.isEmpty()) {
         out.add(new FriendsScreen.Row("Friends not here (" + away.size() + ")", null, false, true));
         out.addAll(away);
      }

      return out;
   }

   private int rowHeight(FriendsScreen.Row r) {
      return r.header() ? 16 : 27;
   }

   private int contentHeight() {
      int h = 0;

      for (FriendsScreen.Row r : this.rows) {
         h += this.rowHeight(r);
      }

      return h;
   }

   private List<String> actions(FriendsScreen.Row r) {
      List<String> out = new ArrayList<>();
      if (r.invite() != null) {
         out.add("Join");
         out.add("Dismiss");
         return out;
      }

      boolean self = r.name().equalsIgnoreCase(this.selfName());
      Friends.Status st = r.friend() && r.info() == null ? Friends.status(r.name()) : null;
      if (st != null && st.online() && !st.address().isEmpty() && !Friends.sameServer(st.address())) {
         out.add("Join");
      }

      if (st != null && st.online() && !Friends.myAddress().isEmpty()) {
         out.add("Invite");
      }

      if (!self) {
         out.add(r.friend() ? "Unfriend" : "Add friend");
      }

      out.add("Copy");
      if (r.info() != null && !self) {
         out.add("Party");
         out.add("Message");
      }

      return out;
   }

   private void act(FriendsScreen.Row r, String action) {
      switch (action) {
         case "Add friend":
            if (Friends.setFriend(r.name(), true)) {
               NightshadeClient.client().notifications().success("Friends", r.name() + " added to your friends");
            } else {
               NightshadeClient.client().notifications().warn("Friends", "Your friends list is full (200)");
            }
            break;
         case "Unfriend":
            Friends.setFriend(r.name(), false);
            NightshadeClient.client().notifications().info("Friends", r.name() + " removed from your friends");
            break;
         case "Copy":
            this.minecraft.keyboardHandler.setClipboard(r.name());
            NightshadeClient.client().notifications().info("Friends", "Copied " + r.name());
            break;
         case "Party":
            if (this.connected()) {
               this.minecraft.getConnection().sendCommand("party invite " + r.name());
               NightshadeClient.client().notifications().info("Friends", "Sent /party invite " + r.name());
            }
            break;
         case "Message":
            this.openChat("/msg " + r.name() + " ");
            break;
         case "Join":
            String address = this.joinAddress(r);
            Friends.dismissInvite(r.name());
            if (address.isEmpty()) {
               break;
            }

            com.nightshade.util.RecentGames.connect(this.minecraft, this.parent, r.name() + "'s server", address);
            break;
         case "Invite":
            CloudSync.inviteFriend(r.name(), Friends.myAddress(), error -> {
               if (error == null) {
                  NightshadeClient.client().notifications().success("Friends", "Invited " + r.name());
               } else {
                  NightshadeClient.client().notifications().warn("Friends", error);
               }
            });
            break;
         case "Dismiss":
            Friends.dismissInvite(r.name());
      }
   }

   private String joinAddress(FriendsScreen.Row r) {
      Friends.Status st = Friends.status(r.name());
      return r.invite() != null ? r.invite() : (st == null ? "" : st.address());
   }

   private void openChat(String text) {
      this.minecraft.gui.setScreen(new ChatScreen(text, false));
   }

   private void openVanilla() {
      if (this.connected()) {
         this.minecraft.gui.setScreen(new SocialInteractionsScreen(this));
      }
   }

   public void onClose() {
      this.minecraft.gui.setScreen(this.parent);
   }

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      this.layout();
      CloudSync.pollFriends();
      this.rows = this.buildRows();
      this.renderPage(ctx, this.panelX, this.panelX + this.panelW);
      RenderUtil.horizontalGradient(ctx, this.panelX + 10, this.panelY, this.panelX + this.panelW / 2, this.panelY + 1, 0, Theme.accent());
      RenderUtil.horizontalGradient(ctx, this.panelX + this.panelW / 2, this.panelY, this.panelX + this.panelW - 10, this.panelY + 1, Theme.accent(), 0);
      Fonts.draw(ctx, "Friends", this.panelX + 16, this.panelY + 12, -1906960, false);
      Fonts.draw(ctx, Fonts.trim(this.subtitle(), this.searchX() - this.panelX - 28), this.panelX + 16, this.panelY + 24, Theme.TEXT_DIM, false);
      int sx = this.searchX();
      RenderUtil.roundedRect(ctx, sx, this.panelY + 10, sx + 150, this.panelY + 28, 4, this.search.isFocused() ? Theme.SELECTED : Theme.PANEL);
      RenderUtil.roundedOutline(ctx, sx, this.panelY + 10, sx + 150, this.panelY + 28, 4, this.search.isFocused() ? Theme.accent() : 654311423);
      this.search.extractRenderState(ctx);
      String tooltip = this.renderList(ctx, mouseX, mouseY);
      int by = this.panelY + this.panelH - 26;
      if (this.connected()) {
         this.players.render(ctx, this.panelX + 16, by, 90, 16, mouseX, mouseY);
      }

      String why = Friends.notSharingBecause();
      this.share.label(why == null ? "Show my server: On" : "Show my server: Off");
      int shareX = this.panelX + (this.connected() ? 112 : 16);
      this.share.render(ctx, shareX, by, 130, 16, mouseX, mouseY);
      if (tooltip == null && this.share.isHovered(mouseX, mouseY)) {
         tooltip = why == null
            ? "Friends who added you back can see the server you're on and join you"
            : (why.equals("turned off") ? "Friends can't see your server. Click to share it" : "Hidden while Nick Hider is on");
      }

      this.done.render(ctx, this.panelX + this.panelW - 86, by, 70, 16, mouseX, mouseY);
      Notifications.renderIfEnabled(ctx);
      if (tooltip != null) {
         GuiDraw.tooltip(ctx, tooltip, mouseX, mouseY, this.width, this.height);
      }
   }

   private String subtitle() {
      int friends = Friends.all().size();
      String f = friends + " friend" + (friends == 1 ? "" : "s");
      if (!this.connected()) {
         return "Not on a server  -  " + f;
      } else {
         int online = this.minecraft.getConnection().getOnlinePlayers().size();
         String server = this.minecraft.getCurrentServer() != null ? this.minecraft.getCurrentServer().ip : "Singleplayer";
         return server + "  -  " + online + " online  -  " + Friends.online().size() + " of " + f + " here";
      }
   }

   private String renderList(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
      int maxScroll = Math.max(0, this.contentHeight() - (this.listBottom - this.listTop));
      this.scroll = Math.max(0.0, Math.min((double)maxScroll, this.scroll));
      if (this.rows.isEmpty()) {
         String msg = this.search.getValue().isBlank()
            ? (this.connected() ? "Nobody else is here" : "Join a server to see who's online. Friends you add show up here.")
            : "No one called '" + this.search.getValue().trim() + "'";
         Fonts.drawCentered(ctx, msg, this.width / 2, this.listTop + 20, Theme.TEXT_DIM, false);
         return null;
      } else {
         String tooltip = null;
         ctx.enableScissor(this.panelX + 8, this.listTop, this.panelX + this.panelW - 8, this.listBottom);
         int y = this.listTop - (int)this.scroll;
         int x1 = this.panelX + 12;
         int x2 = this.panelX + this.panelW - 12;

         for (FriendsScreen.Row r : this.rows) {
            int h = this.rowHeight(r);
            if (y + h < this.listTop || y > this.listBottom) {
               y += h;
            } else if (r.header()) {
               Fonts.draw(ctx, r.name(), x1 + 2, y + 5, Theme.TEXT_DIM, false);
               y += h;
            } else {
               boolean hovered = mouseY >= this.listTop && mouseY < this.listBottom && RenderUtil.isHovered(mouseX, mouseY, x1, y, x2, y + 24);
               RenderUtil.roundedRect(ctx, x1, y, x2, y + 24, 5, hovered ? Theme.PANEL_HOVER : Theme.PANEL);
               RenderUtil.roundedOutline(ctx, x1, y, x2, y + 24, 5, r.friend() ? ColorUtil.withAlpha(Theme.accent(), 160) : 654311423);
               int tx = x1 + 8;
               if (r.info() != null) {
                  PlayerFaceExtractor.extractRenderState(ctx, r.info().getSkin(), tx, y + 4, 16);
               } else {
                  RenderUtil.roundedRect(ctx, tx, y + 4, tx + 16, y + 20, 3, Theme.SWITCH_OFF);
                  Fonts.drawCentered(ctx, "?", tx + 8, y + 8, Theme.TEXT_DIM, false);
               }

               tx += 22;
               if (r.friend()) {
                  Fonts.draw(ctx, "★", tx, y + 8, Theme.accentLight(), false);
                  tx += Fonts.width("★") + 4;
               }

               List<String> acts = this.actions(r);
               int pillsW = 0;

               for (String a : acts) {
                  pillsW += GuiDraw.pillWidth(a) + 4;
               }

               int nameMax = x2 - 6 - pillsW - tx - 70;
               String name = Fonts.trim(r.name(), Math.max(30, nameMax));
               Fonts.draw(ctx, name, tx, y + 8, r.info() == null ? Theme.TEXT_DIM : -1906960, false);
               tx += Fonts.width(name) + 6;
               if (r.info() != null && CloudSync.isUser(r.info().getProfile().id())) {
                  GuiDraw.pill(ctx, tx, y + 5, "Nightshade", 14, false, Theme.accentLight(), ColorUtil.withAlpha(Theme.accent(), 64));
                  tx += GuiDraw.pillWidth("Nightshade") + 6;
               }

               if (r.info() != null && r.info().getLatency() > 0) {
                  int ping = r.info().getLatency();
                  int col = ping < 80 ? Theme.SUCCESS : (ping < 180 ? -994716 : Theme.DANGER);
                  Fonts.draw(ctx, ping + "ms", tx, y + 8, col, false);
               } else if (r.invite() != null) {
                  Fonts.draw(ctx, Fonts.trim("invited you to " + r.invite(), Math.max(30, x2 - 6 - pillsW - tx)), tx, y + 8, Theme.accentLight(), false);
               } else if (r.info() == null) {
                  Friends.Status st = r.friend() ? Friends.status(r.name()) : null;
                  String where = st == null ? "not here" : (!st.online() ? "offline" : (st.address().isEmpty() ? "playing" : "on " + st.address()));
                  Fonts.draw(ctx, Fonts.trim(where, Math.max(30, x2 - 6 - pillsW - tx)), tx, y + 8, st != null && st.online() ? Theme.SUCCESS : Theme.TEXT_DIM, false);
               }

               int bx = x2 - 6;

               for (String label : acts) {
                  int w = GuiDraw.pillWidth(label);
                  bx -= w;
                  boolean hp = hovered && RenderUtil.isHovered(mouseX, mouseY, bx, y + 5, bx + w, y + 19);
                  GuiDraw.pill(
                     ctx,
                     bx,
                     y + 5,
                     label,
                     14,
                     hp,
                     label.equals("Unfriend") ? -25938 : -1906960,
                     label.equals("Add friend") ? Theme.SELECTED : Theme.SWITCH_OFF
                  );
                  if (hp) {
                     tooltip = switch (label) {
                        case "Message" -> "Opens chat with /msg " + r.name();
                        case "Party" -> "Sends /party invite " + r.name() + " (on servers with parties)";
                        case "Copy" -> "Copy the name";
                        case "Add friend" -> "Get a notice when " + r.name() + " joins a server you're on";
                        case "Join" -> "Join " + this.joinAddress(r);
                        case "Invite" -> "Ask " + r.name() + " to join you on " + Friends.myAddress();
                        case "Dismiss" -> "Ignore this invite";
                        default -> null;
                     };
                  }

                  bx -= 4;
               }

               y += h;
            }
         }

         ctx.disableScissor();
         return tooltip;
      }
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      if ((!this.connected() || !this.players.click(mouseX, mouseY, button)) && !this.done.click(mouseX, mouseY, button) && !this.share.click(mouseX, mouseY, button)) {
         int sx = this.searchX();
         if (button == 0 && RenderUtil.isHovered(mouseX, mouseY, sx, this.panelY + 10, sx + 150, this.panelY + 28)) {
            this.setFocused(this.search);
            this.search.setFocused(true);
            return true;
         } else if (button == 0 && !(mouseY < this.listTop) && !(mouseY >= this.listBottom)) {
            int y = this.listTop - (int)this.scroll;
            int x2 = this.panelX + this.panelW - 12;

            for (FriendsScreen.Row r : this.rows) {
               int h = this.rowHeight(r);
               if (!r.header() && mouseY >= y && mouseY < y + 24) {
                  int bx = x2 - 6;

                  for (String label : this.actions(r)) {
                     int w = GuiDraw.pillWidth(label);
                     bx -= w;
                     if (RenderUtil.isHovered(mouseX, mouseY, bx, y + 5, bx + w, y + 19)) {
                        this.act(r, label);
                        return true;
                     }

                     bx -= 4;
                  }

                  return true;
               }

               y += h;
            }

            return false;
         } else {
            return false;
         }
      } else {
         return true;
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      this.scroll -= verticalAmount * 18.0;
      return true;
   }

   public List<String> rowsForTest() {
      this.rows = this.buildRows();
      List<String> out = new ArrayList<>();

      for (FriendsScreen.Row r : this.rows) {
         out.add(r.header() ? "#" + r.name() : r.name() + "|" + r.friend() + "|" + (r.info() != null));
      }

      return out;
   }

   public List<String> actionsForTest(String name) {
      for (FriendsScreen.Row r : this.buildRows()) {
         if (!r.header() && r.name().equalsIgnoreCase(name)) {
            return this.actions(r);
         }
      }

      return List.of();
   }

   public void actForTest(String name, String action) {
      for (FriendsScreen.Row r : this.buildRows()) {
         if (!r.header() && r.name().equalsIgnoreCase(name)) {
            this.act(r, action);
            return;
         }
      }
   }

   public void searchForTest(String text) {
      this.search.setValue(text);
   }

   private record Row(String name, @Nullable PlayerInfo info, boolean friend, boolean header, @Nullable String invite) {
      Row(String name, @Nullable PlayerInfo info, boolean friend, boolean header) {
         this(name, info, friend, header, null);
      }
   }
}
