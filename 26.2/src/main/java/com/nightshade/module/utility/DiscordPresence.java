package com.nightshade.module.utility;

import com.google.gson.JsonObject;
import com.nightshade.NightshadeClient;
import com.nightshade.event.events.TickEvent;
import com.nightshade.media.MediaInfo;
import com.nightshade.media.NowPlaying;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.TextSetting;
import com.nightshade.util.EffectProbe;
import com.nightshade.util.Log;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.client.multiplayer.ServerData;

public final class DiscordPresence extends Module {
   public static final String DEFAULT_APP_ID = "1570173573820317817";
   private final TextSetting appId = this.add(
      new TextSetting("Application ID", "Discord application ID (from discord.com/developers)", "1570173573820317817", 24)
   );
   private final BooleanSetting showServer = this.add(new BooleanSetting("Show Server", "Show which server you play on (turn off for privacy)", true));
   private final BooleanSetting showSong = this.add(new BooleanSetting("Show Song", "Show the song you listen to (needs the Spotify HUD on)", false));
   private final BooleanSetting showVersion = this.add(new BooleanSetting("Show Version", "Show your Minecraft and Nightshade version", true));
   private volatile String details = "In the menus";
   private volatile String state = "";
   private volatile long since = System.currentTimeMillis() / 1000L;
   private volatile boolean running;
   private volatile String status = "Not connected";
   private volatile Thread worker;
   private String lastPlace = "";

   public DiscordPresence() {
      super("Discord Rich Presence", "Shows that you play Nightshade Client on your Discord profile", ModuleCategory.UTILITY);
      this.enabledByDefault();
      this.listen(TickEvent.Post.class, event -> this.updateText());
   }

   @Override
   protected void onEnable() {
      this.updateText();
      this.running = true;
      this.worker = new Thread(this::loop, "Nightshade Discord");
      this.worker.setDaemon(true);
      this.worker.start();
   }

   @Override
   protected void onDisable() {
      this.running = false;
      Thread old = this.worker;
      this.worker = null;
      if (old != null) {
         old.interrupt();
      }
   }

   public String status() {
      return this.status;
   }

   private void updateText() {
      String place;
      if (mc.level == null) {
         place = "In the menus";
      } else if (mc.getSingleplayerServer() != null) {
         place = "Playing singleplayer";
      } else {
         ServerData server = mc.getCurrentServer();
         place = server == null ? "Playing multiplayer" : (this.showServer.get() ? "Playing on " + server.ip : "Playing multiplayer");
      }

      if (!place.equals(this.lastPlace)) {
         this.lastPlace = place;
         this.since = System.currentTimeMillis() / 1000L;
      }

      this.details = place;
      MediaInfo song = this.showSong.get() ? NowPlaying.current() : null;
      if (song != null && song.playing()) {
         this.state = "♫ " + song.title() + (song.artist().isBlank() ? "" : " - " + song.artist());
      } else {
         this.state = this.showVersion.get() ? "Minecraft " + SharedConstants.getCurrentVersion().name() + " | Nightshade " + NightshadeClient.VERSION : "";
      }
   }

   public String detailsForTest() {
      return this.details;
   }

   private static DiscordPresence.Pipe open() {
      String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);

      for (int i = 0; i < 10; i++) {
         try {
            if (os.contains("win")) {
               final RandomAccessFile file = new RandomAccessFile("\\\\.\\pipe\\discord-ipc-" + i, "rw");
               return new DiscordPresence.Pipe() {
                  @Override
                  public void write(ByteBuffer b) throws IOException {
                     file.write(b.array(), 0, b.limit());
                  }

                  @Override
                  public void readFully(ByteBuffer b) throws IOException {
                     file.readFully(b.array(), 0, b.limit());
                  }

                  @Override
                  public void close() throws IOException {
                     file.close();
                  }
               };
            }

            for (Path dir : socketDirs()) {
               Path socket = dir.resolve("discord-ipc-" + i);
               if (Files.exists(socket)) {
                  final SocketChannel channel = SocketChannel.open(StandardProtocolFamily.UNIX);
                  channel.connect(UnixDomainSocketAddress.of(socket));
                  return new DiscordPresence.Pipe() {
                     @Override
                     public void write(ByteBuffer b) throws IOException {
                        while (b.hasRemaining()) {
                           channel.write(b);
                        }
                     }

                     @Override
                     public void readFully(ByteBuffer b) throws IOException {
                        while (b.hasRemaining()) {
                           if (channel.read(b) < 0) {
                              throw new IOException("Discord closed the connection");
                           }
                        }
                     }

                     @Override
                     public void close() throws IOException {
                        channel.close();
                     }
                  };
               }
            }
         } catch (IOException var6) {
         }
      }

      return null;
   }

   private static List<Path> socketDirs() {
      List<Path> dirs = new ArrayList<>();

      for (String env : new String[]{"XDG_RUNTIME_DIR", "TMPDIR", "TMP", "TEMP"}) {
         String v = System.getenv(env);
         if (v != null && !v.isBlank()) {
            Path base = Path.of(v);
            dirs.add(base);
            dirs.add(base.resolve("app/com.discordapp.Discord"));
            dirs.add(base.resolve("snap.discord"));
         }
      }

      dirs.add(Path.of("/tmp"));
      return dirs;
   }

   private static void send(DiscordPresence.Pipe pipe, int op, JsonObject json) throws IOException {
      byte[] body = json.toString().getBytes(StandardCharsets.UTF_8);
      ByteBuffer buffer = ByteBuffer.allocate(8 + body.length).order(ByteOrder.LITTLE_ENDIAN);
      buffer.putInt(op).putInt(body.length).put(body).flip();
      pipe.write(buffer);
   }

   private static String receive(DiscordPresence.Pipe pipe) throws IOException {
      ByteBuffer header = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN);
      pipe.readFully(header);
      header.flip();
      header.getInt();
      int length = header.getInt();
      if (length >= 0 && length <= 1048576) {
         ByteBuffer body = ByteBuffer.allocate(length);
         pipe.readFully(body);
         return new String(body.array(), StandardCharsets.UTF_8);
      } else {
         throw new IOException("Bad reply from Discord");
      }
   }

   private JsonObject activity() {
      JsonObject activity = new JsonObject();
      activity.addProperty("details", clip(this.details));
      if (this.state.length() >= 2) {
         activity.addProperty("state", clip(this.state));
      }

      JsonObject timestamps = new JsonObject();
      timestamps.addProperty("start", this.since);
      activity.add("timestamps", timestamps);
      JsonObject assets = new JsonObject();
      assets.addProperty("large_image", "logo");
      assets.addProperty("large_text", "Nightshade Client " + NightshadeClient.VERSION);
      activity.add("assets", assets);
      return activity;
   }

   private static String clip(String s) {
      return s.length() <= 128 ? s : s.substring(0, 127) + "…";
   }

   private void loop() {
      Thread me = Thread.currentThread();

      while (this.worker == me) {
         String id = this.appId.get().trim();
         if (id.isEmpty()) {
            this.status = "Needs a Discord application ID";
            sleep(5000L);
         } else {
            try (DiscordPresence.Pipe pipe = open()) {
               if (pipe != null) {
                  JsonObject hello = new JsonObject();
                  hello.addProperty("v", 1);
                  hello.addProperty("client_id", id);
                  send(pipe, 0, hello);
                  String ready = receive(pipe);
                  if (!ready.contains("READY")) {
                     this.status = "Discord refused the connection (check the application ID)";
                     sleep(30000L);
                  } else {
                     this.status = "Connected";

                     for (String sent = ""; this.worker == me && id.equals(this.appId.get().trim()); sleep(2000L)) {
                        String now = this.details + "|" + this.state + "|" + this.since;
                        if (!now.equals(sent)) {
                           JsonObject args = new JsonObject();
                           args.addProperty("pid", ProcessHandle.current().pid());
                           args.add("activity", this.activity());
                           JsonObject frame = new JsonObject();
                           frame.addProperty("cmd", "SET_ACTIVITY");
                           frame.add("args", args);
                           frame.addProperty("nonce", UUID.randomUUID().toString());
                           send(pipe, 1, frame);
                           receive(pipe);
                           sent = now;
                           EffectProbe.hit("Discord Rich Presence");
                        }
                     }
                  }
               } else {
                  this.status = "Discord is not running";
                  sleep(15000L);
               }
            } catch (IOException var12) {
               this.status = "Disconnected from Discord";
               Log.info("Discord presence: {}", var12.getMessage());
               sleep(15000L);
            }
         }
      }

      if (this.worker == null) {
         this.status = "Not connected";
      }
   }

   private static void sleep(long ms) {
      try {
         Thread.sleep(ms);
      } catch (InterruptedException var3) {
         Thread.currentThread().interrupt();
      }
   }

   private interface Pipe extends AutoCloseable {
      void write(ByteBuffer var1) throws IOException;

      void readFully(ByteBuffer var1) throws IOException;

      @Override
      void close() throws IOException;
   }
}
