package com.nightshade.module.visual;

import com.mojang.blaze3d.platform.NativeImage;
import com.nightshade.mixin.accessor.OverlayTextureAccessor;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.event.events.TickEvent;
import com.nightshade.module.setting.ColorSetting;
import com.nightshade.util.EffectProbe;
import net.minecraft.client.renderer.texture.DynamicTexture;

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

   private static void write(int argb) {
      if (mc.gameRenderer != null) {
         mc.execute(() -> {
            DynamicTexture texture = ((OverlayTextureAccessor)mc.gameRenderer.overlayTexture()).nightshade$getTexture();
            NativeImage image = texture.getPixels();
            if (image != null) {
               for (int y = 0; y < 8; y++) {
                  for (int x = 0; x < 16; x++) {
                     image.setPixel(x, y, argb);
                  }
               }

               texture.upload();
               if (argb != -1291911168) {
                  EffectProbe.hit("Hit Color");
               }
            }
         });
      }
   }

   public int targetTint() {
      return this.color.argb();
   }

   public static int currentTint() {
      NativeImage image = ((OverlayTextureAccessor)mc.gameRenderer.overlayTexture()).nightshade$getTexture().getPixels();
      return image == null ? 0 : image.getPixel(0, 0);
   }
}
