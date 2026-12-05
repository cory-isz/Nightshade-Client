package com.nightshade.input;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.mojang.blaze3d.platform.InputConstants.Type;
import com.nightshade.mixin.accessor.KeyBindingAccessor;
import net.minecraft.client.KeyMapping;

public final class KeyState {
   private KeyState() {
   }

   public static Key boundKey(KeyMapping binding) {
      return ((KeyBindingAccessor)binding).nightshade$getBoundKey();
   }

   public static boolean isPhysicallyDown(KeyMapping binding) {
      Key key = boundKey(binding);
      return key.getType() == Type.MOUSE
         ? MouseState.isDown(key.getValue())
         : key.getType() == Type.KEYBOARD && key.getValue() != -1 && InputConstants.isKeyDown(key.getValue());
   }

   public static void restore(KeyMapping binding) {
      binding.setDown(isPhysicallyDown(binding));
   }

   public static boolean isBoundTo(KeyMapping binding, Type type, int code) {
      Key key = boundKey(binding);
      return key.getType() == type && key.getValue() == code;
   }
}
