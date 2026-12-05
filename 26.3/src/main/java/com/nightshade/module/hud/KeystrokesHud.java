package com.nightshade.module.hud;

import com.nightshade.NightshadeClient;
import com.nightshade.module.HudModule;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.ColorSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.render.Animation;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.PanelCache;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class KeystrokesHud extends HudModule {
   private final NumberSetting keySize = this.add(new NumberSetting("Key Size", "Size of a single key", 22.0, 16.0, 32.0, 1.0, "px"));
   private final NumberSetting gap = this.add(new NumberSetting("Gap", "Spacing between keys", 2.0, 0.0, 6.0, 1.0, "px"));
   private final NumberSetting fadeSpeed = this.add(new NumberSetting("Fade Speed", "Speed of the press fade transition", 18.0, 4.0, 40.0, 1.0));
   private final BooleanSetting showSpace = this.add(new BooleanSetting("Show Space", "Show the jump key", true));
   private final BooleanSetting showMouse = this.add(new BooleanSetting("Show Mouse", "Show left and right mouse buttons", true));
   private final BooleanSetting showCps = this.add(new BooleanSetting("Show CPS", "Show clicks per second on mouse buttons", true))
      .visibleWhen(this.showMouse::get);
   private final BooleanSetting rounded = this.add(new BooleanSetting("Rounded", "Rounded key corners", true));
   private final ColorSetting pressedColor = this.add(new ColorSetting("Pressed Color", "Key colour while pressed", -528716545));
   private final ColorSetting pressedTextColor = this.add(new ColorSetting("Pressed Text", "Label colour while pressed", -1));
   private static final int W = 0;
   private static final int A = 1;
   private static final int S = 2;
   private static final int D = 3;
   private static final int SPACE = 4;
   private static final int LMB = 5;
   private static final int RMB = 6;
   private final Animation[] animations = new Animation[7];
   private float currentFadeSpeed = -1.0F;
   private final String[] labels = new String[4];
   private String leftCpsText = "0 CPS";
   private String rightCpsText = "0 CPS";

   public KeystrokesHud() {
      super("Keystrokes", "Shows WASD, Space and mouse buttons with press highlighting", ModuleCategory.HUD, 0.0, 0.42);
      this.enabledByDefault();
      this.rebuildAnimations();
   }

   private void rebuildAnimations() {
      this.currentFadeSpeed = this.fadeSpeed.floatValue();

      for (int i = 0; i < this.animations.length; i++) {
         float value = this.animations[i] == null ? 0.0F : this.animations[i].get();
         this.animations[i] = new Animation(this.currentFadeSpeed, value);
      }
   }

   private int size() {
      return this.keySize.intValue();
   }

   private int spaceHeight() {
      return Math.max(8, Math.round(this.size() * 0.5F));
   }

   @Override
   public int getWidth() {
      return this.size() * 3 + this.gap.intValue() * 2;
   }

   @Override
   public int getHeight() {
      int g = this.gap.intValue();
      int height = this.size() * 2 + g;
      if (this.showMouse.get()) {
         height += g + this.size();
      }

      if (this.showSpace.get()) {
         height += g + this.spaceHeight();
      }

      return height;
   }

   @Override
   protected void refresh() {
      this.labels[0] = shortName(mc.options.keyUp);
      this.labels[1] = shortName(mc.options.keyLeft);
      this.labels[2] = shortName(mc.options.keyDown);
      this.labels[3] = shortName(mc.options.keyRight);
      if (this.showCps.get()) {
         this.leftCpsText = NightshadeClient.client().cps().leftCps() + " CPS";
         this.rightCpsText = NightshadeClient.client().cps().rightCps() + " CPS";
      }
   }

   private static String shortName(KeyMapping binding) {
      String name = binding.getTranslatedKeyMessage().getString();
      return name.length() > 3 ? name.substring(0, 3) : name;
   }

   @Override
   protected void renderElement(GuiGraphicsExtractor context, float tickDelta, boolean preview) {
      if (this.currentFadeSpeed != this.fadeSpeed.floatValue()) {
         this.rebuildAnimations();
      }

      int size = this.size();
      int g = this.gap.intValue();
      this.animations[0].setTarget(mc.options.keyUp.isDown() ? 1.0F : 0.0F);
      this.animations[1].setTarget(mc.options.keyLeft.isDown() ? 1.0F : 0.0F);
      this.animations[2].setTarget(mc.options.keyDown.isDown() ? 1.0F : 0.0F);
      this.animations[3].setTarget(mc.options.keyRight.isDown() ? 1.0F : 0.0F);
      this.animations[4].setTarget(mc.options.keyJump.isDown() ? 1.0F : 0.0F);
      this.animations[5].setTarget(mc.options.keyAttack.isDown() ? 1.0F : 0.0F);
      this.animations[6].setTarget(mc.options.keyUse.isDown() ? 1.0F : 0.0F);
      this.drawKey(context, size + g, 0, size, size, this.labels[0], null, this.animations[0].update());
      int row = size + g;
      this.drawKey(context, 0, row, size, size, this.labels[1], null, this.animations[1].update());
      this.drawKey(context, size + g, row, size, size, this.labels[2], null, this.animations[2].update());
      this.drawKey(context, (size + g) * 2, row, size, size, this.labels[3], null, this.animations[3].update());
      int y = row + size + g;
      if (this.showMouse.get()) {
         int half = (this.getWidth() - g) / 2;
         this.drawKey(context, 0, y, half, size, "LMB", this.showCps.get() ? this.leftCpsText : null, this.animations[5].update());
         this.drawKey(context, half + g, y, this.getWidth() - half - g, size, "RMB", this.showCps.get() ? this.rightCpsText : null, this.animations[6].update());
         y += size + g;
      }

      if (this.showSpace.get()) {
         float progress = this.animations[4].update();
         int h = this.spaceHeight();
         this.drawKeyBackground(context, 0, y, this.getWidth(), h, progress);
         int barColor = ColorUtil.lerp(this.textColor.argb(), this.pressedTextColor.argb(), progress);
         int barWidth = this.getWidth() / 3;
         RenderUtil.rect(context, (this.getWidth() - barWidth) / 2, y + h / 2 - 1, (this.getWidth() + barWidth) / 2, y + h / 2, barColor);
      }
   }

   private void drawKeyBackground(GuiGraphicsExtractor context, int x, int y, int w, int h, float progress) {
      String style = Theme.hudStyle();
      if (this.background.get() && !"Classic".equals(style) && !"Minimal".equals(style)) {
         int lift = Math.round(progress);
         PanelCache.shape(context, x, y + 1, x + w, y + h + 1, this.rounded.get() ? 4 : 0, 939524096, false);
         int body = ColorUtil.lerp(
            ColorUtil.withAlpha(this.backgroundColor.argb(), Math.min(255, ColorUtil.alpha(this.backgroundColor.argb()) + 24)),
            this.pressedColor.argb(),
            progress
         );
         PanelCache.shape(context, x, y - lift, x + w, y + h - lift, this.rounded.get() ? 4 : 0, body, false);
         context.fillGradient(x + 2, y + 1 - lift, x + w - 2, y + h / 2 - lift, 318767103, 16777215);
         PanelCache.shape(
            context,
            x,
            y - lift,
            x + w,
            y + h - lift,
            this.rounded.get() ? 4 : 0,
            ColorUtil.lerp(620756991, ColorUtil.withAlpha(Theme.accentLight(), 192), progress),
            true
         );
      } else {
         int base = this.background.get() ? this.backgroundColor.argb() : 0;
         int color = ColorUtil.lerp(base, this.pressedColor.argb(), progress);
         RenderUtil.roundedRect(context, x, y, x + w, y + h, this.rounded.get() ? 3 : 0, color);
      }
   }

   private void drawKey(GuiGraphicsExtractor context, int x, int y, int w, int h, String label, String sub, float progress) {
      this.drawKeyBackground(context, x, y, w, h, progress);
      int color = ColorUtil.lerp(this.textColor.argb(), this.pressedTextColor.argb(), progress);
      int fontHeight = Fonts.height();
      if (sub == null) {
         Fonts.drawCentered(context, label, x + w / 2, y + (h - fontHeight) / 2 + 1, color, this.shadow());
      } else {
         Fonts.drawCentered(context, label, x + w / 2, y + 2, color, this.shadow());
         context.pose().pushMatrix();
         float subScale = 0.7F;
         context.pose().translate(x + w / 2.0F, y + h - fontHeight * subScale - 1.0F);
         context.pose().scale(subScale, subScale);
         Fonts.drawCentered(context, sub, 0, 0, ColorUtil.fade(color, 0.85F), this.shadow());
         context.pose().popMatrix();
      }
   }
}
