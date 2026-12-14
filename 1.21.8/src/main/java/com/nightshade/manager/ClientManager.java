package com.nightshade.manager;

import com.nightshade.account.AccountManager;
import com.nightshade.cosmetic.Wardrobe;
import com.nightshade.event.EventManager;
import com.nightshade.event.events.BlockOutlineEvent;
import com.nightshade.event.events.HudRenderEvent;
import com.nightshade.event.events.TickEvent;
import com.nightshade.event.events.WorldChangeEvent;
import com.nightshade.event.events.WorldRenderEvent;
import com.nightshade.gui.ScreenTransitions;
import com.nightshade.gui.TitleScreenBadge;
import com.nightshade.gui.menu.ServerWatch;
import com.nightshade.hud.HudManager;
import com.nightshade.input.CpsTracker;
import com.nightshade.mods.ModFileManager;
import com.nightshade.mods.PerformancePack;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleRegistry;
import com.nightshade.module.interfaces.ServerTips;
import com.nightshade.render.BrandLogo;
import com.nightshade.util.FrameTimeTracker;
import com.nightshade.util.LastPlayed;
import com.nightshade.util.Log;
import com.nightshade.util.NotificationManager;
import com.nightshade.util.RecentGames;
import com.nightshade.waypoint.WaypointManager;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.ClientStarted;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.ClientStopping;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.StartTick;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.Disconnect;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.Join;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.BlockOutline;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.Last;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class ClientManager {
   private final Minecraft mc = Minecraft.getInstance();
   private final HudRenderEvent hudRenderEvent = new HudRenderEvent();
   public static long hudNanos;
   public static long hudFrames;
   public static long tickNanos;
   public static long ticks;
   private final WorldRenderEvent worldRenderEvent = new WorldRenderEvent();
   private EventManager events;
   private ModuleManager modules;
   private ConfigManager config;
   private KeybindManager keybinds;
   private HudManager hud;
   private NotificationManager notifications;
   private CpsTracker cps;
   private FrameTimeTracker frameTimes;
   private AccountManager accounts;
   private ModFileManager mods;
   private ProfileManager profiles;
   private WaypointManager waypoints;
   private boolean initialized;

   public void initialize() {
      if (this.initialized) {
         throw new IllegalStateException("ClientManager already initialised");
      } else {
         long start = System.nanoTime();
         this.events = new EventManager(this::onListenerError);
         this.notifications = new NotificationManager();
         this.cps = new CpsTracker();
         this.frameTimes = new FrameTimeTracker();
         this.modules = new ModuleManager(this);
         this.config = new ConfigManager(this, FabricLoader.getInstance().getConfigDir().resolve("nightshade"));
         this.keybinds = new KeybindManager(this);
         this.hud = new HudManager(this);
         this.accounts = new AccountManager(this.config.getRoot(), this.notifications);
         this.mods = new ModFileManager(this.config.getRoot(), this.notifications);
         this.profiles = new ProfileManager(this, this.config.getRoot());
         this.waypoints = new WaypointManager(this.config, this.config.getRoot());
         ModuleRegistry.registerAll(this.modules);
         this.modules.lockAndValidate();
         this.config.loadAll();
         this.keybinds.init();
         this.profiles.init();
         this.registerFabricHooks();
         this.initialized = true;
         Log.info(
            "Nightshade Client initialised in {} ms ({} modules, {} enabled)",
            (System.nanoTime() - start) / 1000000L,
            this.modules.getModules().size(),
            this.modules.countEnabled(null)
         );
      }
   }

   private void registerFabricHooks() {
      ClientTickEvents.START_CLIENT_TICK.register((StartTick)client -> this.events.post(TickEvent.Pre.INSTANCE));
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> {
         long tickStart = System.nanoTime();
         this.events.post(TickEvent.Post.INSTANCE);
         tickNanos = tickNanos + (System.nanoTime() - tickStart);
         ticks++;
         this.config.tick();
         Wardrobe.tick(client);
         ServerWatch.tick(client);
         Friends.tick(client);
         com.nightshade.mods.SpikeWatch.onTick(client);
         com.nightshade.util.ModuleCheck.tick(client);
         com.nightshade.module.utility.ChatTabs.tick(client);
         RecentGames.tick(client);
         com.nightshade.mods.FirstFpsTest.tick(client);
      });
      HudElementRegistry.addLast(ResourceLocation.fromNamespaceAndPath("nightshade", "hud"), (context, tickCounter) -> {
         this.frameTimes.onFrame();
         PerformancePack.onFrame();
         com.nightshade.mods.SpikeWatch.onFrame();
         if (!this.mc.options.hideGui) {
            float tickDelta = tickCounter.getGameTimeDeltaPartialTick(true);
            long start = System.nanoTime();
            this.hud.render(context, tickDelta);
            this.events.post(this.hudRenderEvent.set(context, tickDelta));
            hudNanos = hudNanos + (System.nanoTime() - start);
            hudFrames++;
         }
      });
      WorldRenderEvents.LAST.register((Last)context -> this.events.post(this.worldRenderEvent.set(context)));
      WorldRenderEvents.BLOCK_OUTLINE.register((BlockOutline)(context, outline) -> {
         if (this.events.hasListeners(BlockOutlineEvent.class) && context.world() != null) {
            VoxelShape shape = outline.blockState().getShape(context.world(), outline.blockPos(), CollisionContext.of(outline.entity()));
            return !this.events.post(new BlockOutlineEvent(context, new BlockOutlineEvent.Outline(outline.blockPos(), shape))).isCancelled();
         } else {
            return true;
         }
      });
      ClientPlayConnectionEvents.JOIN.register((Join)(handler, sender, client) -> client.execute(() -> {
         LastPlayed.recordJoin(client);
         ServerTips.onJoin();
      }));
      ClientPlayConnectionEvents.DISCONNECT.register((Disconnect)(handler, client) -> client.execute(() -> {
         this.cps.reset();
         this.events.post(new WorldChangeEvent(null));
      }));
      ClientLifecycleEvents.CLIENT_STARTED.register((ClientStarted)client -> {
         BrandLogo.applyWindowIcon(client);
         this.accounts.restoreActive();
      });
      ClientLifecycleEvents.CLIENT_STOPPING.register((ClientStopping)client -> this.shutdown());
      TitleScreenBadge.register();
      com.nightshade.module.utility.ChatTabs.register();
      ScreenTransitions.register();
   }

   private void onListenerError(Object owner, Throwable throwable) {
      if (owner instanceof Module module) {
         this.modules.handleModuleFailure(module, throwable);
      } else {
         Log.error("Event listener of " + owner.getClass().getSimpleName() + " failed", throwable);
      }
   }

   private void shutdown() {
      Log.info("Saving configuration and shutting down");

      try {
         this.config.saveAll();
      } catch (Throwable var2) {
         Log.error("Failed to save configuration on shutdown", var2);
      }

      this.modules.shutdown();
      this.mods.onShutdown();
      this.notifications.clear();
   }

   public EventManager events() {
      return this.events;
   }

   public ModuleManager modules() {
      return this.modules;
   }

   public ConfigManager config() {
      return this.config;
   }

   public KeybindManager keybinds() {
      return this.keybinds;
   }

   public HudManager hud() {
      return this.hud;
   }

   public NotificationManager notifications() {
      return this.notifications;
   }

   public CpsTracker cps() {
      return this.cps;
   }

   public AccountManager accounts() {
      return this.accounts;
   }

   public WaypointManager waypoints() {
      return this.waypoints;
   }

   public ProfileManager profiles() {
      return this.profiles;
   }

   public ModFileManager mods() {
      return this.mods;
   }

   public FrameTimeTracker frameTimes() {
      return this.frameTimes;
   }

   public boolean isInitialized() {
      return this.initialized;
   }
}
