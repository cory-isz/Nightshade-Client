package com.nightshade.gui.menu;

import com.mojang.blaze3d.platform.NativeImage;
import com.nightshade.NightshadeClient;
import com.nightshade.gui.GuiDraw;
import com.nightshade.gui.widget.NsButton;
import com.nightshade.manager.ProfileManager;
import com.nightshade.module.interfaces.Notifications;
import com.nightshade.render.Animation;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.Fx;
import com.nightshade.render.MenuBackground;
import com.nightshade.render.PixelIcons;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import com.nightshade.util.ServerMeta;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DirectJoinServerScreen;
import net.minecraft.client.gui.screens.FaviconTexture;
import net.minecraft.client.gui.screens.ManageServerScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.client.multiplayer.ServerData.State;
import net.minecraft.client.multiplayer.ServerData.Type;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.status.ServerStatus.Players;
import net.minecraft.server.network.EventLoopGroupHolder;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;

public final class ServersScreen extends NsMenuScreen {
   private static final int CARD_H = 50;
   private static final int GAP = 6;
   private static final int HEADER_H = 40;
   private static final int FOOTER_H = 34;
   private static final ExecutorService PING_POOL = Executors.newFixedThreadPool(4, r -> {
      Thread t = new Thread(r, "Nightshade server ping");
      t.setDaemon(true);
      return t;
   });
   static final String[][] FEATURED = new String[][]{
      {"Hypixel", "mc.hypixel.net"},
      {"Minemen Club", "minemen.club"},
      {"PvP Legacy", "pvplegacy.net"},
      {"Hoplite", "hoplite.gg"},
      {"CubeCraft", "play.cubecraft.net"},
      {"MCC Island", "play.mccisland.net"}
   };
   private static final String[] SORTS = new String[]{"Your order", "Last played", "Name", "Players", "Ping"};
   private static final String[] SUGGESTED_FOLDERS = new String[]{"PvP", "SMP", "Minigames", "Friends"};
   private String folderFilter = "";
   private int sortMode;
   private final List<Object[]> chipRects = new ArrayList<>();
   private static final Map<String, ServersScreen.Snapshot> CACHE = new ConcurrentHashMap<>();
   @Nullable
   private final Screen parent;
   private ServerList servers;
   private final List<ServerData> featured = new ArrayList<>();
   private boolean featuredPinged;
   private final ServerStatusPinger pinger = new ServerStatusPinger();
   private final Map<ServerData, FaviconTexture> icons = new HashMap<>();
   private final Map<ServerData, byte[]> iconBytes = new HashMap<>();
   private final Map<ServerData, Animation> hover = new HashMap<>();
   private final Animation scroll = new Animation(18.0F, 0.0F);
   private final Animation tabLine = new Animation(14.0F, 0.0F);
   private boolean tabLineReady;
   private double scrollTarget;
   private ServersScreen.Tab tab = ServersScreen.Tab.MINE;
   @Nullable
   private ServerData selected;
   private long lastClick;
   private long openedAt = System.nanoTime();
   private EditBox search;
   private final NsButton join = new NsButton("Join server", NsButton.Style.PRIMARY, this::joinSelected);
   private final NsButton direct = new NsButton("Direct connect", NsButton.Style.SECONDARY, this::directConnect);
   private final NsButton add = new NsButton("Add server", NsButton.Style.SECONDARY, this::addServer);
   private final NsButton refresh = new NsButton("Refresh", NsButton.Style.GHOST, this::refresh);
   private final NsButton back = new NsButton("Back", NsButton.Style.GHOST, this::onClose);
   private int cx1;
   private int cx2;
   private int listTop;
   private int listBottom;
   private int searchX1;
   private int searchX2;
   private final int[][] tabRects = new int[2][];
   private final List<Object[]> cardRects = new ArrayList<>();
   private final List<ServersScreen.MenuItem> menu = new ArrayList<>();
   private int menuX;
   private int menuY;
   private int menuW;
   @Nullable
   private ServerData graphFor;
   private boolean graphForTest;

   public ServersScreen(@Nullable Screen parent) {
      super(Component.literal("Multiplayer"));
      this.parent = parent;
   }

   protected void init() {
      this.layout();
      if (this.servers == null) {
         this.servers = new ServerList(this.minecraft);
         this.servers.load();
         this.pingAll(this.mine());
         if (this.servers.size() > 0) {
            this.selected = this.servers.get(0);
         }

         for (String[] f : FEATURED) {
            this.featured.add(new ServerData(f[0], f[1], Type.OTHER));
         }
      }

      String query = this.search == null ? "" : this.search.getValue();
      this.search = new EditBox(this.font, this.searchX1 + 18, 14, this.searchX2 - this.searchX1 - 22, 12, Component.literal("Search"));
      this.search.setBordered(false);
      this.search.setTextColor(-1906960);
      this.search.setHint(Component.literal("Search servers..."));
      this.search.setValue(query);
      this.search.setResponder(text -> this.scrollTarget = 0.0);
      this.addWidget(this.search);
   }

   @Override
   public void added() {
      super.added();
      this.openedAt = System.nanoTime();
   }

   private void layout() {
      int w = Math.min(this.width - 32, 600);
      this.cx1 = (this.width - w) / 2;
      this.cx2 = this.cx1 + w;
      this.listTop = 62;
      this.listBottom = this.height - 34 - 4;
      this.searchX2 = this.width - 12;
      this.searchX1 = this.searchX2 - Math.max(90, Math.min(150, this.width / 5));
      if (this.search != null) {
         this.search.setX(this.searchX1 + 18);
         this.search.setWidth(this.searchX2 - this.searchX1 - 22);
      }
   }

   private List<ServerData> mine() {
      List<ServerData> list = new ArrayList<>(this.servers.size());

      for (int i = 0; i < this.servers.size(); i++) {
         list.add(this.servers.get(i));
      }

      return list;
   }

   private List<ServerData> visible() {
      List<ServerData> source = this.tab == ServersScreen.Tab.MINE ? this.mine() : this.featured;
      String q = this.search == null ? "" : this.search.getValue().trim().toLowerCase(Locale.ROOT);
      List<ServerData> out = new ArrayList<>();

      for (ServerData s : source) {
         if ((q.isEmpty() || s.name.toLowerCase(Locale.ROOT).contains(q) || s.ip.toLowerCase(Locale.ROOT).contains(q))
            && (this.tab != ServersScreen.Tab.MINE || this.folderFilter.isEmpty() || this.folderFilter.equalsIgnoreCase(ServerMeta.folder(s.ip)))) {
            out.add(s);
         }
      }

      if (this.tab == ServersScreen.Tab.MINE) {
         switch (this.sortMode) {
            case 1:
               out.sort((a, b) -> Long.compare(ServerMeta.lastJoined(b.ip), ServerMeta.lastJoined(a.ip)));
               break;
            case 2:
               out.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
               break;
            case 3:
               out.sort((a, b) -> Integer.compare(b.players == null ? -1 : b.players.online(), a.players == null ? -1 : a.players.online()));
               break;
            case 4:
               out.sort((a, b) -> Long.compare(a.ping < 0L ? Long.MAX_VALUE : a.ping, b.ping < 0L ? Long.MAX_VALUE : b.ping));
         }
      }

      return out;
   }

   private boolean isMine(ServerData data) {
      for (int i = 0; i < this.servers.size(); i++) {
         if (this.servers.get(i) == data) {
            return true;
         }
      }

      return false;
   }

   private void pingAll(List<ServerData> list) {
      list.forEach(this::ping);
   }

   private void ping(ServerData data) {
      ping(this.pinger, data);
   }

   static void ping(ServerStatusPinger pinger, ServerData data) {
      Minecraft minecraft = Minecraft.getInstance();
      if (!applyCached(data)) {
         data.setState(State.PINGING);
         data.motd = Component.literal("Pinging...");
         data.ping = -1L;
         data.players = null;
         data.playerList = List.of();
      }

      ServerWatch.track(data);
      PING_POOL.submit(
         () -> {
            try {
               pinger.pingServer(
                  data,
                  () -> minecraft.execute(() -> {}),
                  () -> {
                     data.setState(data.protocol == SharedConstants.getCurrentVersion().protocolVersion() ? State.SUCCESSFUL : State.INCOMPATIBLE);
                     CACHE.put(
                        cacheKey(data),
                        new ServersScreen.Snapshot(
                           data.motd,
                           data.ping,
                           data.protocol,
                           data.version,
                           data.players,
                           data.playerList,
                           data.state(),
                           data.getIconBytes(),
                           System.currentTimeMillis()
                        )
                     );
                  },
                  EventLoopGroupHolder.remote(minecraft.options.useNativeTransport())
               );
            } catch (Exception var4) {
               data.setState(State.UNREACHABLE);
               data.ping = -1L;
               data.motd = Component.literal("Can't connect to server");
            }
         }
      );
   }

   private static String cacheKey(ServerData data) {
      return data.ip == null ? "" : data.ip.trim().toLowerCase(Locale.ROOT);
   }

   private static boolean applyCached(ServerData data) {
      ServersScreen.Snapshot snap = CACHE.get(cacheKey(data));
      if (snap != null && System.currentTimeMillis() - snap.time() <= 120000L) {
         data.motd = snap.motd();
         data.ping = snap.ping();
         data.protocol = snap.protocol();
         data.version = snap.version();
         data.players = snap.players();
         data.playerList = snap.playerList();
         data.setState(snap.state());
         if (snap.icon() != null && data.getIconBytes() == null) {
            data.setIconBytes(snap.icon());
         }

         return true;
      } else {
         return false;
      }
   }

   @Nullable
   static String shortStatus(ServerData s) {
      return !online(s) ? null : String.format(Locale.ROOT, "%,d online", s.players.online()) + (s.ping >= 0L ? String.format(Locale.ROOT, "  ·  %d ms", s.ping) : "");
   }

   static int statusColor(ServerData s) {
      if (pinging(s)) {
         return -2130706433;
      } else if (!online(s)) {
         return -38015;
      } else {
         return s.ping < 80L ? Theme.SUCCESS : (s.ping < 160L ? -4594597 : (s.ping < 300L ? -14249 : -30147));
      }
   }

   private void refresh() {
      this.pinger.removeAll();
      this.pingAll(this.tab == ServersScreen.Tab.MINE ? this.mine() : this.featured);
   }

   private void switchTab(ServersScreen.Tab next) {
      if (this.tab != next) {
         this.tab = next;
         this.scrollTarget = 0.0;
         this.closeMenu();
         List<ServerData> list = this.visible();
         this.selected = list.isEmpty() ? null : list.get(0);
         if (next == ServersScreen.Tab.FEATURED && !this.featuredPinged) {
            this.featuredPinged = true;
            this.pingAll(this.featured);
         }
      }
   }

   static boolean pinging(ServerData s) {
      return s.ping < 0L && s.motd != null && s.motd.getString().equals("Pinging...");
   }

   static boolean online(ServerData s) {
      // a status reply is enough: some proxies never answer the follow-up ping
      return s.players != null && !pinging(s);
   }

   @Override
   public void tick() {
      super.tick();
      this.pinger.tick();
   }

   private void join(ServerData data) {
      ConnectScreen.startConnecting(this, this.minecraft, ServerAddress.parseString(data.ip), data, false, null);
   }

   private void joinSelected() {
      if (this.selected != null) {
         this.join(this.selected);
      }
   }

   private void directConnect() {
      ServerData data = new ServerData("Direct connection", "", Type.OTHER);
      this.minecraft.gui.setScreen(new DirectJoinServerScreen(this, ok -> {
         if (ok) {
            this.join(data);
         } else {
            this.minecraft.gui.setScreen(this);
         }
      }, data));
   }

   private void addServer() {
      ServerData data = new ServerData("Minecraft Server", "", Type.OTHER);
      this.minecraft.gui.setScreen(new ManageServerScreen(this, Component.translatable("manageServer.add.title"), ok -> {
         if (ok) {
            this.servers.add(data, false);
            this.servers.save();
            this.tab = ServersScreen.Tab.MINE;
            this.selected = data;
            this.ping(data);
         }

         this.minecraft.gui.setScreen(this);
      }, data));
   }

   private void addFeatured(ServerData data) {
      for (int i = 0; i < this.servers.size(); i++) {
         if (this.servers.get(i).ip.equalsIgnoreCase(data.ip)) {
            NightshadeClient.client().notifications().info("Multiplayer", data.name + " is already in your servers");
            return;
         }
      }

      ServerData copy = new ServerData(data.name, data.ip, Type.OTHER);
      this.servers.add(copy, false);
      this.servers.save();
      this.ping(copy);
      NightshadeClient.client().notifications().info("Multiplayer", data.name + " added to your servers");
   }

   private void edit(ServerData original) {
      ServerData copy = new ServerData(original.name, original.ip, Type.OTHER);
      copy.copyFrom(original);
      this.minecraft.gui.setScreen(new ManageServerScreen(this, Component.translatable("manageServer.edit.title"), ok -> {
         if (ok) {
            original.copyNameIconFrom(copy);
            original.ip = copy.ip;
            original.setResourcePackStatus(copy.getResourcePackStatus());
            this.servers.save();
            this.ping(original);
         }

         this.minecraft.gui.setScreen(this);
      }, copy));
   }

   private void delete(ServerData data) {
      this.minecraft
         .gui
         .setScreen(
            new ConfirmScreen(
               confirmed -> {
                  if (confirmed) {
                     this.servers.remove(data);
                     this.servers.save();
                     FaviconTexture icon = this.icons.remove(data);
                     if (icon != null && !icon.isClosed()) {
                        icon.close();
                     }

                     if (this.selected == data) {
                        this.selected = this.servers.size() > 0 ? this.servers.get(0) : null;
                     }
                  }

                  this.minecraft.gui.setScreen(this);
               },
               Component.literal("Remove \"" + data.name + "\"?"),
               Component.literal("It will be removed from your server list."),
               Component.literal("Remove"),
               Component.literal("Cancel")
            )
         );
   }

   private void move(ServerData data, int by) {
      for (int i = 0; i < this.servers.size(); i++) {
         if (this.servers.get(i) == data) {
            int j = i + by;
            if (j >= 0 && j < this.servers.size()) {
               this.servers.swap(i, j);
               this.servers.save();
            }

            return;
         }
      }
   }

   private void cycleProfile(ServerData s) {
      ProfileManager profiles = NightshadeClient.client().profiles();
      List<String> names = profiles.list();
      String current = profiles.profileForServer(s.ip);
      int index = current == null ? -1 : names.indexOf(current);
      String next = index + 1 < names.size() ? names.get(index + 1) : null;
      profiles.linkServer(s.ip, next);
      NightshadeClient.client().notifications().info("Profiles", next == null ? s.name + ": no profile" : "'" + next + "' loads when you join " + s.name);
   }

   private void cycleFolder(ServerData s) {
      List<String> options = new ArrayList<>(ServerMeta.folders());

      for (String f : SUGGESTED_FOLDERS) {
         if (options.stream().noneMatch(f::equalsIgnoreCase)) {
            options.add(f);
         }
      }

      String current = ServerMeta.folder(s.ip);
      int index = -1;

      for (int i = 0; i < options.size(); i++) {
         if (options.get(i).equalsIgnoreCase(current)) {
            index = i;
         }
      }

      String next = index + 1 < options.size() ? options.get(index + 1) : "";
      ServerMeta.setFolder(s.ip, next);
      NightshadeClient.client().notifications().info("Multiplayer", next.isEmpty() ? s.name + ": no folder" : s.name + " moved to " + next);
      this.openMenu(s, this.menuX, this.menuY);
   }

   private void openMenu(ServerData s, int x, int y) {
      this.menu.clear();
      this.menu.add(new ServersScreen.MenuItem("Join", -1906960, () -> this.join(s)));
      if (this.isMine(s)) {
         this.menu.add(new ServersScreen.MenuItem("Edit", -1906960, () -> this.edit(s)));
         this.menu.add(new ServersScreen.MenuItem("Copy address", -1906960, () -> this.copy(s)));
         this.menu.add(new ServersScreen.MenuItem("Move up", -1906960, () -> this.move(s, -1)));
         this.menu.add(new ServersScreen.MenuItem("Move down", -1906960, () -> this.move(s, 1)));
         if (!NightshadeClient.client().profiles().list().isEmpty()) {
            String linked = NightshadeClient.client().profiles().profileForServer(s.ip);
            this.menu.add(new ServersScreen.MenuItem(linked == null ? "Profile: none" : "Profile: " + linked, -1906960, () -> this.cycleProfile(s)));
         }

         String folder = ServerMeta.folder(s.ip);
         this.menu.add(new ServersScreen.MenuItem(folder.isEmpty() ? "Folder: none" : "Folder: " + folder, -1906960, () -> this.cycleFolder(s)));
         this.menu.add(new ServersScreen.MenuItem("Remove", -38015, () -> this.delete(s)));
      } else {
         this.menu.add(new ServersScreen.MenuItem("Add to my servers", -1906960, () -> this.addFeatured(s)));
         this.menu.add(new ServersScreen.MenuItem("Copy address", -1906960, () -> this.copy(s)));
      }

      boolean watching = ServerWatch.watched(s.ip);
      this.menu
         .add(
            this.menu.size() - (this.isMine(s) ? 1 : 0),
            new ServersScreen.MenuItem(
               watching ? "Stop watching" : "Watch: tell me when it's online",
               -1906960,
               () -> {
                  ServerWatch.setWatched(s.ip, s.name, !watching);
                  NightshadeClient.client()
                     .notifications()
                     .info("Server Watch", watching ? "Stopped watching " + s.name : "Watching " + s.name + " - you'll get a message when it comes back online");
               }
            )
         );
      this.menuW = 0;

      for (ServersScreen.MenuItem item : this.menu) {
         this.menuW = Math.max(this.menuW, Fonts.width(item.label()) + 20);
      }

      this.menuX = Math.min(x, this.width - this.menuW - 4);
      this.menuY = Math.min(y, this.height - this.menu.size() * 14 - 8);
   }

   private void closeMenu() {
      this.menu.clear();
   }

   private void copy(ServerData s) {
      this.minecraft.keyboardHandler.setClipboard(s.ip);
      NightshadeClient.client().notifications().info("Multiplayer", "Copied " + s.ip);
   }

   public void onClose() {
      this.minecraft.gui.setScreen(this.parent);
   }

   @Override
   public void removed() {
      this.pinger.removeAll();
      this.icons.values().forEach(icon -> {
         if (!icon.isClosed()) {
            icon.close();
         }
      });
      this.icons.clear();
      this.iconBytes.clear();
      super.removed();
   }

   @Nullable
   private FaviconTexture icon(ServerData data) {
      byte[] bytes = data.getIconBytes();
      FaviconTexture icon = this.icons.get(data);
      if (bytes == null) {
         return null;
      } else {
         if (icon == null || !Arrays.equals(bytes, this.iconBytes.get(data))) {
            if (icon == null) {
               icon = FaviconTexture.forServer(this.minecraft.getTextureManager(), data.ip);
               this.icons.put(data, icon);
            }

            try {
               icon.upload(NativeImage.read(bytes));
               this.iconBytes.put(data, bytes);
            } catch (Exception var5) {
               this.iconBytes.put(data, bytes);
               return null;
            }
         }

         return icon;
      }
   }

   private float appear() {
      return Fx.easeOutCubic((float)(System.nanoTime() - this.openedAt) / 1.0E9F / 0.35F);
   }

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      this.layout();
      int accent = MenuBackground.accent();
      boolean menuOpen = !this.menu.isEmpty();
      int mx = menuOpen ? -1 : mouseX;
      int my = menuOpen ? -1 : mouseY;
      ctx.fillGradient(0, 0, this.width, 40, Theme.tint(-1073084908), 656916);
      RenderUtil.roundedRect(ctx, 12, 9, 34, 31, 6, ColorUtil.withAlpha(accent, 85));
      PixelIcons.menu(ctx, PixelIcons.MENU_MULTIPLAYER, 14, 11, 2, -1448705, MenuBackground.accentLight());
      Fonts.draw(ctx, "Multiplayer", 42, 11, -1, false);
      int onlineCount = 0;

      for (int i = 0; i < this.servers.size(); i++) {
         if (online(this.servers.get(i))) {
            onlineCount++;
         }
      }

      String count = this.servers.size() + (this.servers.size() == 1 ? " server" : " servers");
      int room = this.tabsLeft() - 10 - 42;
      String full = count + "  ·  " + onlineCount + " online";
      Fonts.draw(ctx, Fonts.width(full) <= room ? full : Fonts.trim(count, Math.max(0, room)), 42, 22, Theme.TEXT_DIM, false);
      this.renderTabs(ctx, mx, my, accent);
      boolean sf = this.search.isFocused();
      boolean sh = RenderUtil.isHovered(mx, my, this.searchX1, 9, this.searchX2, 29);
      RenderUtil.roundedRect(
         ctx, this.searchX1, 9, this.searchX2, 29, 10, sf ? Theme.tint(-534374328) : (sh ? Theme.tint(-1340337610) : Theme.tint(-1877734620))
      );
      RenderUtil.roundedOutline(ctx, this.searchX1, 9, this.searchX2, 29, 10, sf ? ColorUtil.withAlpha(accent, 208) : 822083583);
      PixelIcons.search(ctx, this.searchX1 + 6, 15, sf ? Theme.accentLight() : Theme.TEXT_DIM);
      this.search.extractRenderState(ctx);
      float a = this.appear();
      int lift = Math.round((1.0F - a) * 10.0F);
      ctx.pose().pushMatrix();
      ctx.pose().translate(0.0F, lift);
      this.graphFor = null;
      String tooltip = this.renderList(ctx, mx, my - lift, accent);
      ctx.pose().popMatrix();
      int fy = this.height - 34;
      ctx.fillGradient(0, fy - 8, this.width, this.height, 656916, Theme.tint(-804649452));
      this.join.enabled(this.selected != null);
      NsButton[] buttons = this.tab == ServersScreen.Tab.MINE
         ? new NsButton[]{this.back, this.refresh, this.direct, this.add, this.join}
         : new NsButton[]{this.back, this.refresh, this.direct, this.join};
      int bx = this.width - 12;

      for (int ix = buttons.length - 1; ix >= 0; ix--) {
         int bw = Math.max(54, buttons[ix].preferredWidth());
         bx -= bw;
         buttons[ix].render(ctx, bx, fy + 8, bw, 18, mx, my);
         bx -= 6;
      }

      String hint = "Double-click to join  ·  Right-click for more  ·  F5 to refresh";
      if (14 + Fonts.width(hint) + 12 < bx) {
         Fonts.draw(ctx, hint, 14, fy + 13, Theme.TEXT_DIM, false);
      } else if (14 + Fonts.width("Right-click for more") + 12 < bx) {
         Fonts.draw(ctx, "Right-click for more", 14, fy + 13, Theme.TEXT_DIM, false);
      }

      if (menuOpen) {
         this.renderMenu(ctx, mouseX, mouseY, accent);
      }

      Notifications.renderIfEnabled(ctx);
      if (this.graphForTest && this.graphFor == null && !this.mine().isEmpty()) {
         this.graphFor = this.mine().get(0);
      }

      if (this.graphFor != null && !menuOpen) {
         this.renderGraph(ctx, this.graphFor, mouseX, mouseY, accent);
      } else if (tooltip != null && !menuOpen) {
         GuiDraw.tooltip(ctx, tooltip, mouseX, mouseY, this.width, this.height);
      }
   }

   public void showGraphForTest() {
      this.graphForTest = true;
   }

   @Nullable
   public String firstServerIpForTest() {
      return this.mine().isEmpty() ? null : this.mine().get(0).ip;
   }

   private void renderGraph(GuiGraphicsExtractor ctx, ServerData s, int mouseX, int mouseY, int accent) {
      List<ServerWatch.Sample> h = ServerWatch.history(s.ip);
      int w = 210;
      int gh = 54;
      String names = null;
      if (s.playerList != null && !s.playerList.isEmpty()) {
         StringBuilder b = new StringBuilder();

         for (int i = 0; i < Math.min(8, s.playerList.size()); i++) {
            b.append(i == 0 ? "" : ", ").append(((Component)s.playerList.get(i)).getString());
         }

         names = b.toString();
      }

      int ph = 16 + gh + 26 + (names != null ? 12 : 0);
      int x1 = Math.max(4, Math.min(mouseX - w - 8, this.width - w - 4));
      int y1 = Math.max(4, Math.min(mouseY + 10, this.height - ph - 4));
      RenderUtil.roundedRect(ctx, x1, y1, x1 + w, y1 + ph, 6, Theme.tint(-267121626));
      RenderUtil.roundedOutline(ctx, x1, y1, x1 + w, y1 + ph, 6, ColorUtil.withAlpha(accent, 144));
      Fonts.draw(ctx, "Players - last 24 hours", x1 + 8, y1 + 6, -1906960, false);
      int gx1 = x1 + 8;
      int gx2 = x1 + w - 8;
      int gy1 = y1 + 18;
      int gy2 = gy1 + gh;
      ctx.fill(gx1, gy2, gx2, gy2 + 1, 822083583);
      long now = System.currentTimeMillis();
      int max = 1;

      for (ServerWatch.Sample sm : h) {
         max = Math.max(max, sm.players());
      }

      if (h.size() < 2) {
         Fonts.drawCentered(
            ctx,
            ServerWatch.watched(s.ip) ? "Collecting data - check back soon" : "Right-click > Watch to keep a full graph",
            (gx1 + gx2) / 2,
            gy1 + gh / 2 - 4,
            Theme.TEXT_DIM,
            false
         );
      } else {
         int prevX = -1;
         int prevY = 0;

         for (ServerWatch.Sample sm : h) {
            int x = gx1 + (int)((gx2 - gx1) * (1.0 - (now - sm.time()) / 8.64E7));
            if (x >= gx1) {
               if (sm.players() < 0) {
                  ctx.fill(x, gy2 - 3, x + 2, gy2, -38015);
                  prevX = -1;
               } else {
                  int y = gy2 - Math.round((float)((gh - 2) * sm.players()) / max);
                  ctx.fill(x, y, x + 2, gy2, ColorUtil.withAlpha(accent, 69));
                  if (prevX >= 0) {
                     int lo = Math.min(prevY, y);
                     int hi = Math.max(prevY, y);
                     ctx.fill(prevX, prevY, x + 1, prevY + 1, MenuBackground.accentLight());
                     ctx.fill(x, lo, x + 1, hi + 1, MenuBackground.accentLight());
                  }

                  prevX = x;
                  prevY = y;
               }
            }
         }
      }

      ServerWatch.Sample peak = ServerWatch.peak(h);
      int ty = gy2 + 5;
      String nowText = online(s) ? String.format(Locale.ROOT, "Now %,d", s.players.online()) : "Now offline";
      Fonts.draw(ctx, nowText, gx1, ty, -1906960, false);
      if (peak != null) {
         String when = DateTimeFormatter.ofPattern("HH:mm").format(LocalTime.ofInstant(Instant.ofEpochMilli(peak.time()), ZoneId.systemDefault()));
         String p = String.format(Locale.ROOT, "Peak %,d at %s", peak.players(), when);
         Fonts.draw(ctx, p, gx2 - Fonts.width(p), ty, Theme.TEXT_DIM, false);
      }

      if (names != null) {
         Fonts.draw(ctx, Fonts.trim(names, w - 16), gx1, ty + 12, Theme.TEXT_DIM, false);
      }
   }

   private int tabsLeft() {
      int total = Fonts.width("My servers  " + this.servers.size()) + Fonts.width("Featured") + 28;
      return this.width / 2 - total / 2 - 6;
   }

   private void renderTabs(GuiGraphicsExtractor ctx, int mx, int my, int accent) {
      String[] labels = new String[]{"My servers  " + this.servers.size(), "Featured"};
      int total = Fonts.width(labels[0]) + Fonts.width(labels[1]) + 28;
      int x = this.width / 2 - total / 2;
      float lineTarget = 0.0F;
      float lineW = 0.0F;

      for (int i = 0; i < 2; i++) {
         int w = Fonts.width(labels[i]);
         this.tabRects[i] = new int[]{x - 6, 8, x + w + 6, 30};
         boolean active = this.tab.ordinal() == i;
         boolean hov = RenderUtil.isHovered(mx, my, x - 6, 8, x + w + 6, 30);
         Fonts.draw(ctx, labels[i], x, 15, active ? -1 : (hov ? -1906960 : Theme.TEXT_DIM), false);
         if (active) {
            lineTarget = x;
            lineW = w;
         }

         x += w + 28;
      }

      if (!this.tabLineReady) {
         this.tabLine.snap(lineTarget);
         this.tabLineReady = true;
      }

      float lx = this.tabLine.setTarget(lineTarget).update();
      RenderUtil.roundedRect(ctx, Math.round(lx), 27, Math.round(lx + lineW), 29, 1, accent);
   }

   private String renderList(GuiGraphicsExtractor ctx, int mouseX, int mouseY, int accent) {
      this.cardRects.clear();
      List<ServerData> list = this.visible();
      String tooltip = null;
      String section = this.tab == ServersScreen.Tab.MINE ? "Your servers" : "Featured PvP servers";
      Fonts.draw(ctx, section, this.cx1 + 2, 46, -1906960, false);
      if (this.tab == ServersScreen.Tab.FEATURED) {
         Fonts.draw(ctx, "Popular servers, with live status", this.cx1 + 6 + Fonts.width(section), 46, Theme.TEXT_DIM, false);
      }

      this.chipRects.clear();
      if (this.tab == ServersScreen.Tab.MINE) {
         String sortLabel = "Sort: " + SORTS[this.sortMode];
         int sw = Fonts.width(sortLabel) + 12;
         int sx = this.cx2 - sw;
         boolean sh = RenderUtil.isHovered(mouseX, mouseY, sx, 43, this.cx2, 56);
         RenderUtil.roundedRect(ctx, sx, 43, this.cx2, 56, 6, sh ? 1090519039 : 587202559);
         Fonts.draw(ctx, sortLabel, sx + 6, 45, -1906960, false);
         this.chipRects.add(new Object[]{new int[]{sx, 43, this.cx2, 56}, "#sort"});
         List<String> folders = ServerMeta.folders();
         if (!folders.isEmpty()) {
            int fx = this.cx1 + 10 + Fonts.width(section);
            List<String> chips = new ArrayList<>();
            chips.add("");
            chips.addAll(folders);

            for (String f : chips) {
               String label = f.isEmpty() ? "All" : f;
               int fw = Fonts.width(label) + 12;
               if (fx + fw > sx - 6) {
                  break;
               }

               boolean active = this.folderFilter.equalsIgnoreCase(f);
               boolean fh = RenderUtil.isHovered(mouseX, mouseY, fx, 43, fx + fw, 56);
               RenderUtil.roundedRect(ctx, fx, 43, fx + fw, 56, 6, active ? ColorUtil.withAlpha(accent, 176) : (fh ? 1090519039 : 452984831));
               Fonts.draw(ctx, label, fx + 6, 45, active ? -1 : Theme.TEXT_MUTED, false);
               this.chipRects.add(new Object[]{new int[]{fx, 43, fx + fw, 56}, f});
               fx += fw + 4;
            }
         }
      }

      int total = list.size() * 56;
      double max = Math.max(0, total - (this.listBottom - this.listTop));
      this.scrollTarget = Math.max(0.0, Math.min(max, this.scrollTarget));
      int offset = Math.round(this.scroll.setTarget((float)this.scrollTarget).update());
      boolean inside = mouseY >= this.listTop && mouseY < this.listBottom;
      ctx.enableScissor(this.cx1 - 4, this.listTop - 2, this.cx2 + 8, this.listBottom);

      for (int i = 0; i < list.size(); i++) {
         ServerData s = list.get(i);
         int y = this.listTop + i * 56 - offset;
         if (y + 50 >= this.listTop && y <= this.listBottom) {
            String t = this.renderCard(ctx, s, this.cx1, y, this.cx2, inside ? mouseX : -1, inside ? mouseY : -1, accent);
            if (t != null) {
               tooltip = t;
            }
         }
      }

      ctx.disableScissor();
      if (list.isEmpty()) {
         int cy = (this.listTop + this.listBottom) / 2 - 20;
         RenderUtil.roundedRect(ctx, this.width / 2 - 18, cy - 14, this.width / 2 + 18, cy + 22, 8, ColorUtil.withAlpha(accent, 48));
         PixelIcons.menu(ctx, PixelIcons.MENU_MULTIPLAYER, this.width / 2 - 9, cy - 5, 2, -1448705, MenuBackground.accentLight());
         boolean searching = !this.search.getValue().isBlank();
         Fonts.drawCentered(
            ctx, searching ? "No servers match \"" + this.search.getValue().trim() + "\"" : "No servers yet", this.width / 2, cy + 30, -1, false
         );
         Fonts.drawCentered(
            ctx, searching ? "Try another name or address" : "Press Add server, or pick one from Featured", this.width / 2, cy + 42, Theme.TEXT_DIM, false
         );
      }

      if (max > 0.0) {
         int trackH = this.listBottom - this.listTop;
         int thumbH = Math.max(16, (int)(trackH * ((double)trackH / total)));
         int thumbY = this.listTop + (int)((trackH - thumbH) * (offset / max));
         RenderUtil.roundedRect(ctx, this.cx2 + 4, this.listTop, this.cx2 + 6, this.listBottom, 1, 419430399);
         RenderUtil.roundedRect(ctx, this.cx2 + 4, thumbY, this.cx2 + 6, thumbY + thumbH, 1, ColorUtil.withAlpha(accent, 160));
      }

      return tooltip;
   }

   private String renderCard(GuiGraphicsExtractor ctx, ServerData s, int x1, int y, int x2, int mouseX, int mouseY, int accent) {
      String tooltip = null;
      boolean hovered = RenderUtil.isHovered(mouseX, mouseY, x1, y, x2, y + 50);
      float h = this.hover.computeIfAbsent(s, k -> new Animation(16.0F, 0.0F)).setTarget(hovered ? 1.0F : 0.0F).update();
      boolean sel = s == this.selected;
      int y2 = y + 50;
      if (sel) {
         Fx.glowRect(ctx, x1 - 8, y - 6, x2 + 8, y2 + 6, ColorUtil.withAlpha(accent, 48));
      }

      RenderUtil.roundedRect(ctx, x1, y, x2, y2, 8, sel ? Theme.tint(-534439869) : ColorUtil.lerp(Theme.tint(-1609430494), Theme.tint(-937552840), h));
      if (sel || h > 0.01F) {
         RenderUtil.horizontalGradient(ctx, x1 + 1, y + 1, x1 + (x2 - x1) / 3, y2 - 1, ColorUtil.withAlpha(accent, sel ? 48 : Math.round(24.0F * h)), 0);
      }

      RenderUtil.roundedOutline(ctx, x1, y, x2, y2, 8, sel ? ColorUtil.withAlpha(accent, 224) : ColorUtil.lerp(486539263, ColorUtil.withAlpha(accent, 144), h));
      int ix = x1 + 8;
      int iy = y + 7;
      FaviconTexture icon = this.icon(s);
      if (icon != null) {
         ctx.blit(GuiPipeline.TEXTURED, icon.textureLocation(), ix, iy, 0.0F, 0.0F, 36, 36, 36, 36);
      } else {
         RenderUtil.roundedRect(ctx, ix, iy, ix + 36, iy + 36, 6, ColorUtil.withAlpha(accent, 69));
         PixelIcons.menu(ctx, PixelIcons.MENU_MULTIPLAYER, ix + 9, iy + 9, 2, -1448705, MenuBackground.accentLight());
      }

      RenderUtil.roundedOutline(ctx, ix - 1, iy - 1, ix + 37, iy + 37, 6, 822083583);
      int tx = ix + 46;
      int rx = x2 - 10;
      boolean failed = !online(s) && !pinging(s);
      String pingText;
      int pingColor;
      if (pinging(s)) {
         pingText = "...";
         pingColor = Theme.TEXT_DIM;
      } else if (failed) {
         pingText = "Offline";
         pingColor = -38015;
      } else {
         pingText = s.ping + " ms";
         pingColor = s.ping < 80L ? Theme.SUCCESS : (s.ping < 160L ? -4594597 : (s.ping < 300L ? -14249 : -30147));
      }

      int pw = Fonts.width(pingText);
      this.drawPing(ctx, rx - 14, y + 8, s);
      Fonts.draw(ctx, pingText, rx - 18 - pw, y + 9, pingColor, false);
      if (hovered && RenderUtil.isHovered(mouseX, mouseY, rx - 18 - pw, y + 6, rx, y + 18)) {
         tooltip = failed ? "Couldn't reach the server" : (pinging(s) ? "Pinging..." : "Ping: " + s.ping + " ms");
      }

      int statsLeft = rx - 18 - pw;
      if (online(s)) {
         int on = s.players.online();
         int mx = Math.max(1, s.players.max());
         String players = String.format(Locale.ROOT, "%,d", on) + " / " + String.format(Locale.ROOT, "%,d", s.players.max());
         int plw = Fonts.width(players);
         Fonts.draw(ctx, players, rx - plw, y + 22, -1906960, false);
         int barW = Math.max(plw, 60);
         RenderUtil.roundedRect(ctx, rx - barW, y + 35, rx, y + 38, 1, 654311423);
         int fillW = Math.max(2, Math.round(barW * Math.min(1.0F, (float)on / mx)));
         RenderUtil.roundedRect(ctx, rx - barW, y + 35, rx - barW + fillW, y + 38, 1, accent);
         statsLeft = Math.min(statsLeft, rx - barW);
         if (hovered && RenderUtil.isHovered(mouseX, mouseY, rx - barW, y + 20, rx, y + 40)) {
            this.graphFor = s;
         }
      }

      int[] joinRect = null;
      if (h > 0.05F) {
         int jw = 44;
         int jx2 = statsLeft - 10;
         int jx1 = jx2 - jw;
         int jy = y + 25 - 9;
         boolean jh = RenderUtil.isHovered(mouseX, mouseY, jx1, jy, jx2, jy + 18);
         RenderUtil.roundedRect(ctx, jx1, jy, jx2, jy + 18, 9, ColorUtil.withAlpha(jh ? MenuBackground.accentLight() : accent, Math.round(255.0F * h)));
         Fonts.drawCentered(ctx, "Join", (jx1 + jx2) / 2, jy + 5, ColorUtil.withAlpha(16777215, Math.round(255.0F * h)), false);
         joinRect = new int[]{jx1, jy, jx2, jy + 18};
         statsLeft = jx1;
      }

      int textMax = statsLeft - 10 - tx;
      String name = Fonts.trim(s.name, textMax);
      Fonts.draw(ctx, name, tx, y + 8, -1, false);
      int tagX = tx + Fonts.width(name) + 6;
      if (ServerWatch.watched(s.ip) && tagX + Fonts.width("Watching") + 8 < statsLeft - 6) {
         RenderUtil.roundedRect(ctx, tagX, y + 7, tagX + Fonts.width("Watching") + 8, y + 18, 3, ColorUtil.withAlpha(accent, 80));
         Fonts.draw(ctx, "Watching", tagX + 4, y + 9, MenuBackground.accentLight(), false);
         tagX += Fonts.width("Watching") + 12;
         if (hovered && RenderUtil.isHovered(mouseX, mouseY, tagX - Fonts.width("Watching") - 12, y + 6, tagX, y + 18)) {
            tooltip = "You'll get a message when this server comes back online";
         }
      }

      if (s.state() == State.INCOMPATIBLE && s.version != null) {
         String v = s.version.getString();
         if (tagX + Fonts.width(v) + 8 < statsLeft - 6) {
            RenderUtil.roundedRect(ctx, tagX, y + 7, tagX + Fonts.width(v) + 8, y + 18, 3, 1090488893);
            Fonts.draw(ctx, v, tagX + 4, y + 9, -19590, false);
         }

         if (hovered) {
            tooltip = tooltip != null ? tooltip : "Runs " + v + " - you may need a different Minecraft version";
         }
      } else if (this.isMine(s)) {
         String linked = NightshadeClient.client().profiles().profileForServer(s.ip);
         if (linked != null && tagX + Fonts.width(linked) + 8 < statsLeft - 6) {
            RenderUtil.roundedRect(ctx, tagX, y + 7, tagX + Fonts.width(linked) + 8, y + 18, 3, 822083583);
            Fonts.draw(ctx, linked, tagX + 4, y + 9, -1906960, false);
         }
      }

      Component motd = (Component)(s.motd == null ? Component.empty() : s.motd);
      if (failed) {
         motd = Component.literal(this.isMine(s) ? s.ip + "  ·  can't connect" : s.ip);
      }

      List<FormattedCharSequence> lines = this.font.split(motd, Math.max(20, textMax));
      int ly = y + 21;

      for (int l = 0; l < Math.min(2, lines.size()); l++) {
         ctx.text(this.font, lines.get(l), tx, ly, failed ? Theme.TEXT_DIM : -4607281, false);
         ly += 10;
      }

      this.cardRects.add(new Object[]{new int[]{x1, y, x2, y2}, s, joinRect});
      return tooltip;
   }

   private void drawPing(GuiGraphicsExtractor ctx, int x, int y, ServerData s) {
      if (!pinging(s)) {
         int bars = s.ping < 0L ? 0 : (s.ping < 80L ? 4 : (s.ping < 160L ? 3 : (s.ping < 300L ? 2 : 1)));
         int color = bars >= 3 ? Theme.SUCCESS : (bars == 2 ? -14249 : (bars == 1 ? -30147 : -38015));

         for (int i = 0; i < 4; i++) {
            int hgt = 3 + i * 2;
            ctx.fill(x + i * 3, y + 10 - hgt, x + i * 3 + 2, y + 10, i < bars ? color : 822083583);
         }
      } else {
         float t = Fx.time();

         for (int i = 0; i < 3; i++) {
            int alpha = 64 + Math.round(160.0F * (0.5F + 0.5F * (float)Math.sin(t * 6.0F - i)));
            ctx.fill(x + i * 4, y + 6, x + i * 4 + 2, y + 8, ColorUtil.withAlpha(16777215, alpha));
         }
      }
   }

   private void renderMenu(GuiGraphicsExtractor ctx, int mouseX, int mouseY, int accent) {
      int h = this.menu.size() * 14 + 6;
      Fx.shadow(ctx, this.menuX, this.menuY + 2, this.menuX + this.menuW, this.menuY + h + 2, 8, -1879048192);
      RenderUtil.roundedRect(ctx, this.menuX, this.menuY, this.menuX + this.menuW, this.menuY + h, 6, Theme.tint(-233567194));
      RenderUtil.roundedOutline(ctx, this.menuX, this.menuY, this.menuX + this.menuW, this.menuY + h, 6, ColorUtil.withAlpha(accent, 128));

      for (int i = 0; i < this.menu.size(); i++) {
         int iy = this.menuY + 3 + i * 14;
         boolean hov = RenderUtil.isHovered(mouseX, mouseY, this.menuX + 2, iy, this.menuX + this.menuW - 2, iy + 14);
         if (hov) {
            RenderUtil.roundedRect(ctx, this.menuX + 3, iy, this.menuX + this.menuW - 3, iy + 14, 4, ColorUtil.withAlpha(accent, 96));
         }

         Fonts.draw(ctx, this.menu.get(i).label(), this.menuX + 10, iy + 3, hov ? -1 : this.menu.get(i).color(), false);
      }
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      if (!this.menu.isEmpty()) {
         int h = this.menu.size() * 14 + 6;
         if (RenderUtil.isHovered(mouseX, mouseY, this.menuX, this.menuY, this.menuX + this.menuW, this.menuY + h)) {
            int index = (int)((mouseY - this.menuY - 3.0) / 14.0);
            if (index >= 0 && index < this.menu.size()) {
               Runnable action = this.menu.get(index).action();
               this.closeMenu();
               action.run();
            }

            return true;
         } else {
            this.closeMenu();
            return true;
         }
      } else if (RenderUtil.isHovered(mouseX, mouseY, this.searchX1, 9, this.searchX2, 29)) {
         this.setFocused(this.search);
         this.search.setFocused(true);
         if (!super.onMouseClicked(mouseX, mouseY, button)) {
         }

         return true;
      } else {
         this.search.setFocused(false);
         double chipY = mouseY - Math.round((1.0F - this.appear()) * 10.0F);

         for (Object[] chip : List.copyOf(this.chipRects)) {
            int[] r = (int[])chip[0];
            if (RenderUtil.isHovered(mouseX, chipY, r[0], r[1], r[2], r[3])) {
               String id = (String)chip[1];
               if (id.equals("#sort")) {
                  this.sortMode = (this.sortMode + 1) % SORTS.length;
               } else {
                  this.folderFilter = id;
               }

               this.scrollTarget = 0.0;
               return true;
            }
         }

         for (int i = 0; i < 2; i++) {
            int[] r = this.tabRects[i];
            if (r != null && RenderUtil.isHovered(mouseX, mouseY, r[0], r[1], r[2], r[3])) {
               this.switchTab(ServersScreen.Tab.values()[i]);
               return true;
            }
         }

         for (NsButton b : new NsButton[]{this.join, this.direct, this.add, this.refresh, this.back}) {
            if ((b != this.add || this.tab == ServersScreen.Tab.MINE) && b.click(mouseX, mouseY, button)) {
               return true;
            }
         }

         double my = mouseY - Math.round((1.0F - this.appear()) * 10.0F);
         if (my >= this.listTop && my < this.listBottom) {
            for (Object[] card : List.copyOf(this.cardRects)) {
               int[] r = (int[])card[0];
               ServerData s = (ServerData)card[1];
               if (RenderUtil.isHovered(mouseX, my, r[0], r[1], r[2], r[3])) {
                  if (button == 1) {
                     this.selected = s;
                     this.openMenu(s, (int)mouseX, (int)mouseY);
                     return true;
                  }

                  if (button != 0) {
                     return true;
                  }

                  int[] jr = (int[])card[2];
                  if (jr != null && RenderUtil.isHovered(mouseX, my, jr[0], jr[1], jr[2], jr[3])) {
                     this.selected = s;
                     this.join(s);
                     return true;
                  }

                  long now = System.currentTimeMillis();
                  boolean again = s == this.selected && now - this.lastClick < 350L;
                  this.selected = s;
                  this.lastClick = now;
                  if (again) {
                     this.join(s);
                  }

                  return true;
               }
            }
         }

         return false;
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      this.closeMenu();
      this.scrollTarget -= verticalAmount * 32.0;
      return true;
   }

   @Override
   protected boolean onKeyPressed(int keyCode, int scanCode, int modifiers) {
      if (!this.menu.isEmpty() && keyCode == 41) {
         this.closeMenu();
         return true;
      } else {
         if (this.search.isFocused()) {
            if (keyCode == 41) {
               this.search.setFocused(false);
               return true;
            }

            if (keyCode != 40 && keyCode != 88 && keyCode != 81 && keyCode != 82) {
               return false;
            }
         }

         if (keyCode == 40 || keyCode == 88) {
            this.joinSelected();
            return true;
         } else if (keyCode == 62) {
            this.refresh();
            return true;
         } else if (keyCode == 43) {
            this.switchTab(this.tab == ServersScreen.Tab.MINE ? ServersScreen.Tab.FEATURED : ServersScreen.Tab.MINE);
            return true;
         } else if (keyCode == 76 && this.selected != null && this.isMine(this.selected)) {
            this.delete(this.selected);
            return true;
         } else if (keyCode != 81 && keyCode != 82) {
            return false;
         } else {
            List<ServerData> list = this.visible();
            if (!list.isEmpty()) {
               int i = Math.max(0, list.indexOf(this.selected));
               i = Math.max(0, Math.min(list.size() - 1, i + (keyCode == 81 ? 1 : -1)));
               this.selected = list.get(i);
               int y = i * 56;
               int view = this.listBottom - this.listTop;
               if (y < this.scrollTarget) {
                  this.scrollTarget = y;
               } else if (y + 50 > this.scrollTarget + view) {
                  this.scrollTarget = y + 50 - view;
               }
            }

            return true;
         }
      }
   }

   public int serverCountForTest() {
      return this.servers == null ? 0 : this.servers.size();
   }

   @Nullable
   public ServerData serverForTest(int index) {
      return this.servers.get(index);
   }

   public void selectForTest(int index) {
      this.selected = this.servers.get(index);
   }

   public void joinForTest() {
      this.joinSelected();
   }

   public void featuredForTest() {
      this.switchTab(ServersScreen.Tab.FEATURED);
   }

   public void menuForTest(int index) {
      this.selected = this.servers.get(index);
      this.openMenu(this.selected, this.width / 2, this.height / 2);
   }

   public void folderForTest(int index, String folder) {
      ServerMeta.setFolder(this.servers.get(index).ip, folder);
      this.folderFilter = folder;
   }

   public int visibleCountForTest() {
      return this.visible().size();
   }

   public void sortForTest(int mode) {
      this.sortMode = mode;
   }

   public int menuSizeForTest() {
      return this.menu.size();
   }

   private record MenuItem(String label, int color, Runnable action) {
   }

   private record Snapshot(
      Component motd, long ping, int protocol, Component version, Players players, List<Component> playerList, State state, byte[] icon, long time
   ) {
   }

   private static enum Tab {
      MINE,
      FEATURED;
   }
}
