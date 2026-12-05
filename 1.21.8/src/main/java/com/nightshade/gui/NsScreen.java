package com.nightshade.gui;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public abstract class NsScreen extends Screen {
   protected NsScreen(Component title) {
      super(title);
   }

   public static int glfwButton(int nativeButton) {
      return nativeButton;
   }

   public static int nativeButton(int glfwButton) {
      return glfwButton;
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

   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      float s = this.inputScale();
      return this.onMouseClicked(mouseX / s, mouseY / s, glfwButton(button)) || super.mouseClicked(mouseX, mouseY, button);
   }

   public boolean mouseReleased(double mouseX, double mouseY, int button) {
      float s = this.inputScale();
      boolean handled = this.onMouseReleased(mouseX / s, mouseY / s, glfwButton(button));
      return super.mouseReleased(mouseX, mouseY, button) || handled;
   }

   public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
      float s = this.inputScale();
      return this.onMouseDragged(mouseX / s, mouseY / s, glfwButton(button), deltaX / s, deltaY / s)
         || super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
   }

   public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
      return this.onKeyPressed(keyCode, scanCode, modifiers) || super.keyPressed(keyCode, scanCode, modifiers);
   }

   public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
      return this.onKeyReleased(keyCode, scanCode, modifiers) || super.keyReleased(keyCode, scanCode, modifiers);
   }

   public boolean charTyped(char chr, int modifiers) {
      return this.onCharTyped(chr, modifiers) || super.charTyped(chr, modifiers);
   }
}
