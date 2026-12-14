package com.nightshade.hud;

import com.nightshade.manager.ClientManager;
import com.nightshade.module.HudModule;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class HudManager {
   private final ClientManager client;
   private final Minecraft mc = Minecraft.getInstance();
   public static boolean PROFILE;
   public static final Map<String, Long> TIMES = new HashMap<>();

   public HudManager(ClientManager client) {
      this.client = client;
   }

   public void render(GuiGraphicsExtractor context, float tickDelta) {
      if (!(this.mc.gui.screen() instanceof HudEditorScreen)) {
         List<HudModule> visible = new ArrayList<>();

         for (HudModule module : this.client.modules().getHudModules()) {
            if (module.isEnabled() && module.shouldRender()) {
               visible.add(module);
            }
         }

         long t0 = PROFILE ? System.nanoTime() : 0L;
         HudLayout.apply(visible, context.guiWidth(), context.guiHeight());
         if (PROFILE) {
            TIMES.merge("(layout)", System.nanoTime() - t0, Long::sum);
         }

         for (HudModule modulex : visible) {
            long t = PROFILE ? System.nanoTime() : 0L;
            this.renderSafely(modulex, context, tickDelta, false);
            if (PROFILE) {
               TIMES.merge(modulex.getName(), System.nanoTime() - t, Long::sum);
            }
         }
      }
   }

   public void renderSafely(HudModule module, GuiGraphicsExtractor context, float tickDelta, boolean preview) {
      try {
         module.render(context, tickDelta, preview);
      } catch (Throwable var6) {
         this.client.modules().handleModuleFailure(module, var6);
      }
   }
}
