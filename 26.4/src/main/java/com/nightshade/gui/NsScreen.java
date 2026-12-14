package com.nightshade.gui;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;

public abstract class NsScreen extends Screen {
   protected NsScreen(Component title) {
      super(title);
   }

   public static int glfwButton(int nativeButton) {
      return switch (nativeButton) {
         case 1 -> 0;
         case 2 -> 2;
         case 3 -> 1;
         default -> nativeButton - 1;
      };
   }

   public static int nativeButton(int glfwButton) {
      return switch (glfwButton) {
         case 0 -> 1;
         case 1 -> 3;
         case 2 -> 2;
         default -> glfwButton + 1;
      };
   }

   public void added() {
      super.added();
      if (this.minecraft != null) {
         this.minecraft.textInputManager().startTextInput(this);
      }
   }

   public void tick() {
      super.tick();
      if (this.minecraft != null) {
         this.minecraft.textInputManager().startTextInput(this);
      }
   }

   public void removed() {
      if (this.minecraft != null) {
         this.minecraft.textInputManager().stopTextInput(this);
      }

      super.removed();
   }

   protected float inputScale() {
      return 1.0F;
   }

   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      return false;
   }

   protected boolean onMouseReleased(double mouseX, double mouseY, int button) {
      return false;
   }

   protected boolean onMouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
      return false;
   }

   protected boolean onKeyPressed(int keyCode, int scanCode, int modifiers) {
      return false;
   }

   protected boolean onKeyReleased(int keyCode, int scanCode, int modifiers) {
      return false;
   }

   protected boolean onCharTyped(char chr, int modifiers) {
      return false;
   }

   public boolean mouseClicked(MouseButtonEvent click, boolean doubled) {
      float s = this.inputScale();
      return this.onMouseClicked(click.x() / s, click.y() / s, glfwButton(click.button())) || super.mouseClicked(click, doubled);
   }

   public boolean mouseReleased(MouseButtonEvent click) {
      float s = this.inputScale();
      boolean handled = this.onMouseReleased(click.x() / s, click.y() / s, glfwButton(click.button()));
      return super.mouseReleased(click) || handled;
   }

   public boolean mouseDragged(MouseButtonEvent click, double deltaX, double deltaY) {
      float s = this.inputScale();
      return this.onMouseDragged(click.x() / s, click.y() / s, glfwButton(click.button()), deltaX / s, deltaY / s) || super.mouseDragged(click, deltaX, deltaY);
   }

   public boolean keyPressed(KeyEvent input) {
      return this.onKeyPressed(input.key(), input.keycode(), input.modifiers()) || super.keyPressed(input);
   }

   public boolean keyReleased(KeyEvent input) {
      return this.onKeyReleased(input.key(), input.keycode(), input.modifiers()) || super.keyReleased(input);
   }

   public boolean charTyped(CharacterEvent input) {
      return Character.charCount(input.codepoint()) == 1 && this.onCharTyped((char)input.codepoint(), 0) ? true : super.charTyped(input);
   }

   public static MouseButtonEvent click(double x, double y, int button) {
      return new MouseButtonEvent(x, y, new MouseButtonInfo(nativeButton(button), 0));
   }

   public static KeyEvent key(int keyCode) {
      return new KeyEvent(keyCode, 0, 0, false);
   }

   public static CharacterEvent chr(char c) {
      return new CharacterEvent(c);
   }
}
