package com.nightshade.input;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.mojang.blaze3d.platform.InputConstants.Type;
import com.nightshade.mixin.accessor.KeyBindingAccessor;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

public final class KeyState {
   private KeyState() {
   }

   public static Key boundKey(KeyMapping binding) {
      return ((KeyBindingAccessor)binding).nightshade$getBoundKey();
   }

   public static boolean isPhysicallyDown(KeyMapping binding) {
      Key key = boundKey(binding);
      long handle = Minecraft.getInstance().getWindow().getWindow();
      return key.getType() == Type.MOUSE
         ? GLFW.glfwGetMouseButton(handle, key.getValue()) == 1
         : key.getType() == Type.KEYSYM && key.getValue() != -1 && InputConstants.isKeyDown(Minecraft.getInstance().getWindow().getWindow(), key.getValue());
   }

   public static void restore(KeyMapping binding) {
      binding.setDown(isPhysicallyDown(binding));
   }

   public static boolean isBoundTo(KeyMapping binding, Type type, int code) {
      Key key = boundKey(binding);
      return key.getType() == type && key.getValue() == code;
   }
}
