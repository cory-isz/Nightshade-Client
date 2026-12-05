package com.nightshade;

import com.nightshade.manager.ClientManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

public final class NightshadeClient implements ClientModInitializer {
   public static final String MOD_ID = "nightshade";
   public static final String NAME = "Nightshade Client";
   public static final String VERSION = FabricLoader.getInstance()
      .getModContainer("nightshade")
      .map(container -> container.getMetadata().getVersion().getFriendlyString().split("\\+")[0])
      .orElse("dev");
   private static final ClientManager CLIENT = new ClientManager();

   public static ClientManager client() {
      return CLIENT;
   }

   public void onInitializeClient() {
      CLIENT.initialize();
   }
}
