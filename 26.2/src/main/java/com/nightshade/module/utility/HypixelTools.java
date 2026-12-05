package com.nightshade.module.utility;

import com.nightshade.event.events.TickEvent;
import com.nightshade.event.events.WorldChangeEvent;
import com.nightshade.gui.menu.QuickPlayScreen;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.util.EffectProbe;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

public final class HypixelTools {
   public static boolean testHypixel;

   private HypixelTools() {
   }

   public static boolean onHypixel() {
      Minecraft mc = Minecraft.getInstance();
      if (testHypixel) {
         return mc.getConnection() != null;
      } else {
         ServerData server = mc.getCurrentServer();
         return mc.getConnection() != null && server != null && server.ip != null && server.ip.toLowerCase(Locale.ROOT).contains("hypixel.net");
      }
   }

   public static final class AutoTip extends Module {
      private final NumberSetting every = this.add(new NumberSetting("Every", "How often to tip", 20.0, 15.0, 60.0, 5.0, " min"));
      private long nextTip;

      public AutoTip() {
         super("Auto Tip", "Tips active Hypixel boosters every few minutes (sends /tip all)", ModuleCategory.UTILITY);
         this.listen(WorldChangeEvent.class, event -> this.nextTip = System.currentTimeMillis() + 60000L);
         this.listen(TickEvent.Post.class, event -> {
            if (HypixelTools.onHypixel() && System.currentTimeMillis() >= this.nextTip) {
               this.nextTip = System.currentTimeMillis() + this.every.intValue() * 60000L;
               mc.getConnection().sendCommand("tip all");
               EffectProbe.hit(this.getName());
            }
         });
      }

      @Override
      protected void onEnable() {
         this.nextTip = System.currentTimeMillis() + 60000L;
      }

      public void tipSoonForTest() {
         this.nextTip = 0L;
      }
   }

   public static final class QuickPlay extends Module {
      public QuickPlay() {
         super("Quick Play", "Press to pick a Hypixel game mode and join it in one click", ModuleCategory.UTILITY);
      }

      @Override
      public boolean isToggleable() {
         return false;
      }

      @Override
      public void onAction() {
         mc.gui.setScreen(new QuickPlayScreen(mc.gui.screen()));
         EffectProbe.hit(this.getName());
      }
   }
}
