package com.nightshade.module.visual;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.util.ARGB;

import com.mojang.blaze3d.platform.NativeImage;
import com.nightshade.mixin.accessor.OverlayTextureAccessor;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.event.events.TickEvent;
import com.nightshade.module.setting.ColorSetting;
import com.nightshade.util.EffectProbe;

public final class HitColor extends Module {
   public static final int VANILLA = -1291911168;
   private final ColorSetting color = this.add(new ColorSetting("Color", "Hurt tint colour (alpha = strength)", -1602458369)).onChange(this::applyIfEnabled);

   private boolean applied;

   public HitColor() {
      super("Hit Color", "Changes the colour entities flash when hit", ModuleCategory.VISUAL);
      // Enabled from saved settings at startup runs before the renderer exists, so apply on the first tick.
      this.listen(TickEvent.Post.class, event -> {
         if (!this.applied && mc.gameRenderer != null) {
            this.applied = true;
            write(this.color.argb());
         }
      });
   }

   private void applyIfEnabled() {
      if (this.isEnabled()) {
         write(this.color.argb());
      }
   }

   @Override
   protected void onEnable() {
      this.applied = mc.gameRenderer != null;
      write(this.color.argb());
   }

   @Override
   protected void onDisable() {
      this.applied = false;
      write(-1291911168);
   }

   private static final int DEFAULT_TINT = -1291911168;
   private static int tint = DEFAULT_TINT;

   private static void write(int argb) {
      if (mc.gameRenderer != null) {
         mc.execute(() -> {
            GpuTextureView view = ((OverlayTextureAccessor)mc.gameRenderer.overlayTexture()).nightshade$getTextureView();
            // Rebuild the same 16x16 image vanilla makes, with our tint in the hurt rows.
            try (NativeImage image = new NativeImage(16, 16, false)) {
               for (int y = 0; y < 16; y++) {
                  for (int x = 0; x < 16; x++) {
                     image.setPixel(x, y, y < 8 ? argb : ARGB.white((int)((1.0F - x / 15.0F * 0.75F) * 255.0F)));
                  }
               }
               image.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), view.texture());
               tint = argb;
            }
            if (argb != DEFAULT_TINT) {
               EffectProbe.hit("Hit Color");
            }
         });
      }
   }

   public int targetTint() {
      return this.color.argb();
   }

   public static int currentTint() {
      return tint;
   }
}
