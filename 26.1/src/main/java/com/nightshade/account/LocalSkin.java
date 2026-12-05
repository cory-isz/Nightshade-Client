package com.nightshade.account;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset.ResourceTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jetbrains.annotations.Nullable;

public final class LocalSkin {
   private static Identifier texture;
   private static boolean slim;
   @Nullable
   private static UUID owner;
   @Nullable
   private static String entryId;
   private static boolean tryOn;
   private static int counter;

   private LocalSkin() {
   }

   public static void show(byte[] png, boolean slimModel, @Nullable String libraryId, boolean onlyTryOn) throws IOException {
      Minecraft mc = Minecraft.getInstance();
      NativeImage image = NativeImage.read(png);
      if (image.getHeight() == 32) {
         image = upgradeLegacy(image);
      }

      clear();
      texture = Identifier.fromNamespaceAndPath("nightshade", "local_skin_" + counter++);
      mc.getTextureManager().register(texture, new DynamicTexture(() -> "nightshade local skin", image));
      slim = slimModel;
      owner = mc.getUser().getProfileId();
      entryId = libraryId;
      tryOn = onlyTryOn;
   }

   public static void clear() {
      if (texture != null) {
         Minecraft.getInstance().getTextureManager().release(texture);
         texture = null;
      }

      owner = null;
      entryId = null;
      tryOn = false;
   }

   public static boolean active() {
      if (texture != null && owner != null && !owner.equals(Minecraft.getInstance().getUser().getProfileId())) {
         clear();
      }

      return texture != null;
   }

   public static boolean isTryOn() {
      return active() && tryOn;
   }

   @Nullable
   public static String entryId() {
      return active() ? entryId : null;
   }

   public static PlayerSkin apply(PlayerSkin real) {
      return active() && real != null
         ? new PlayerSkin(new ResourceTexture(texture, texture), real.cape(), real.elytra(), slim ? PlayerModelType.SLIM : PlayerModelType.WIDE, real.secure())
         : real;
   }

   public static PlayerSkin of(Identifier tex, boolean slimModel, PlayerSkin base) {
      return new PlayerSkin(new ResourceTexture(tex, tex), null, null, slimModel ? PlayerModelType.SLIM : PlayerModelType.WIDE, base.secure());
   }

   public static NativeImage upgradeLegacy(NativeImage old) {
      NativeImage img = new NativeImage(64, 64, true);

      for (int y = 0; y < 32; y++) {
         for (int x = 0; x < 64; x++) {
            img.setPixel(x, y, old.getPixel(x, y));
         }
      }

      old.close();
      copyMirrored(img, 4, 16, 16, 32, 4, 4);
      copyMirrored(img, 8, 16, 16, 32, 4, 4);
      copyMirrored(img, 0, 20, 24, 32, 4, 12);
      copyMirrored(img, 4, 20, 16, 32, 4, 12);
      copyMirrored(img, 8, 20, 8, 32, 4, 12);
      copyMirrored(img, 12, 20, 16, 32, 4, 12);
      copyMirrored(img, 44, 16, -8, 32, 4, 4);
      copyMirrored(img, 48, 16, -8, 32, 4, 4);
      copyMirrored(img, 40, 20, 0, 32, 4, 12);
      copyMirrored(img, 44, 20, -8, 32, 4, 12);
      copyMirrored(img, 48, 20, -16, 32, 4, 12);
      copyMirrored(img, 52, 20, -8, 32, 4, 12);
      return img;
   }

   private static void copyMirrored(NativeImage img, int x, int y, int dx, int dy, int w, int h) {
      for (int j = 0; j < h; j++) {
         for (int i = 0; i < w; i++) {
            img.setPixel(x + dx + (w - 1 - i), y + dy + j, img.getPixel(x + i, y + j));
         }
      }
   }
}
