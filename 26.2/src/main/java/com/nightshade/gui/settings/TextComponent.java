package com.nightshade.gui.settings;

import com.nightshade.module.setting.TextSetting;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class TextComponent extends SettingComponent<TextSetting> {
   private boolean focused;
   private String text = "";

   public TextComponent(TextSetting setting) {
      super(setting);
   }

   @Override
   public int height() {
      return 20;
   }

   private int fieldX1() {
      return this.x + Math.max(6 + Fonts.width(this.setting.getName()) + 12, this.width / 2);
   }

   @Override
   protected void draw(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
      this.drawLabel(ctx);
      int fx1 = this.fieldX1();
      int fx2 = this.x + this.width - 6;
      RenderUtil.roundedRect(ctx, fx1, this.y + 3, fx2, this.y + 17, 3, this.focused ? Theme.SELECTED : Theme.SWITCH_OFF);
      RenderUtil.roundedOutline(ctx, fx1, this.y + 3, fx2, this.y + 17, 3, this.focused ? Theme.accent() : 654311423);
      String shown = this.focused ? this.text : this.setting.get();
      if (!this.focused && shown.isEmpty()) {
         Fonts.draw(ctx, "Click to type...", fx1 + 4, this.y + 6, Theme.TEXT_DIM, false);
      } else {
         String caret = this.focused && System.currentTimeMillis() / 500L % 2L == 0L ? "_" : "";
         String visible = shown;

         while (visible.length() > 0 && Fonts.width(visible + caret) > fx2 - fx1 - 8) {
            visible = visible.substring(1);
         }

         Fonts.draw(ctx, visible + caret, fx1 + 4, this.y + 6, -1906960, false);
      }
   }

   @Override
   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      boolean inField = RenderUtil.isHovered(mouseX, mouseY, this.fieldX1(), this.y + 3, this.x + this.width - 6, this.y + 17);
      if (inField && button == 0) {
         if (!this.focused) {
            this.focused = true;
            this.text = this.setting.get();
         }

         return true;
      } else {
         if (this.focused) {
            this.commit();
         }

         return this.isHovered(mouseX, mouseY);
      }
   }

   private void paste() {
      String clip = Minecraft.getInstance().keyboardHandler.getClipboard();
      if (clip != null) {
         StringBuilder out = new StringBuilder(this.text);

         for (char c : clip.toCharArray()) {
            if (out.length() >= this.setting.maxLength()) {
               break;
            }

            if (!Character.isISOControl(c) && c != 167) {
               out.append(c);
            }
         }

         this.text = out.toString();
      }
   }

   public void focusForTest() {
      this.focused = true;
      this.text = this.setting.get();
   }

   private void commit() {
      this.focused = false;
      this.setting.set(this.text);
   }

   @Override
   public boolean keyPressed(int key) {
      if (!this.focused) {
         return false;
      } else {
         switch (key) {
            case 256:
               this.focused = false;
               break;
            case 257:
            case 335:
               this.commit();
               break;
            case 259:
               if (!this.text.isEmpty()) {
                  this.text = this.text.substring(0, this.text.length() - 1);
               }
               break;
            default:
               if (key == 86 && (modifiers & 10) != 0) {
                  this.paste();
               }
         }

         return true;
      }
   }

   @Override
   public boolean charTyped(char chr) {
      if (this.focused && !Character.isISOControl(chr) && chr != 167) {
         if (this.text.length() < this.setting.maxLength()) {
            this.text = this.text + chr;
         }

         return true;
      } else {
         return false;
      }
   }

   @Override
   public boolean hasFocus() {
      return this.focused;
   }

   @Override
   public void unfocus() {
      if (this.focused) {
         this.commit();
      }
   }
}
