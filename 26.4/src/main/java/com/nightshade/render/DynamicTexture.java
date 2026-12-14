package com.nightshade.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureHandle;
import net.minecraft.resources.Identifier;

/**
 * 26.4 removed vanilla's DynamicTexture. This keeps the same small API our code uses:
 * a CPU-side image you can edit, then upload() to the GPU.
 * Register and release through the static methods so the GPU memory is freed on release
 * (vanilla's ExternalTextureProvider never closes what it was given).
 */
public class DynamicTexture implements TextureHandle, AutoCloseable {
   private static final Map<Identifier, DynamicTexture> REGISTERED = new HashMap<>();
   private final Supplier<String> label;
   private NativeImage pixels;
   private GpuTexture texture;
   private GpuTextureView view;

   public DynamicTexture(Supplier<String> label, NativeImage pixels) {
      this.label = label;
      this.pixels = pixels;
      this.upload();
   }

   public NativeImage getPixels() {
      return this.pixels;
   }

   public void setPixels(NativeImage image) {
      if (this.pixels != null && this.pixels != image) {
         this.pixels.close();
      }
      this.pixels = image;
   }

   public void upload() {
      if (this.pixels == null) {
         return;
      }
      GpuDevice device = RenderSystem.getDevice();
      if (this.texture == null || this.texture.getWidth(0) != this.pixels.getWidth() || this.texture.getHeight(0) != this.pixels.getHeight()) {
         this.closeGpu();
         this.texture = device.createTexture(this.label, 5, GpuFormat.RGBA8_UNORM, this.pixels.getWidth(), this.pixels.getHeight(), 1, 1);
         this.view = device.createTextureView(this.texture);
      }
      this.pixels.writeToGpuTexture(device.createCommandEncoder(), this.texture);
   }

   @Override
   public GpuTextureView textureView() {
      return this.view;
   }

   @Override
   public GpuSampler sampler() {
      return RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
   }

   private void closeGpu() {
      if (this.view != null) {
         this.view.close();
         this.view = null;
      }
      if (this.texture != null) {
         this.texture.close();
         this.texture = null;
      }
   }

   @Override
   public void close() {
      this.closeGpu();
      if (this.pixels != null) {
         this.pixels.close();
         this.pixels = null;
      }
   }

   public static void register(Identifier id, DynamicTexture texture) {
      Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(texture, (i, dir) -> {}));
      DynamicTexture old = REGISTERED.put(id, texture);
      if (old != null && old != texture) {
         old.close();
      }
   }

   public static void release(Identifier id) {
      Minecraft.getInstance().getTextureManager().release(id);
      DynamicTexture old = REGISTERED.remove(id);
      if (old != null) {
         old.close();
      }
   }
}
