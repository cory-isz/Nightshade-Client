package com.nightshade.module;

import com.google.gson.JsonObject;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.ColorSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.PanelCache;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import com.nightshade.util.EffectProbe;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public abstract class HudModule extends Module {
   protected final NumberSetting scale;
   protected final BooleanSetting background;
   protected final ColorSetting backgroundColor;
   protected final ColorSetting textColor;
   protected final BooleanSetting textShadow;
   private final double defaultX;
   private final double defaultY;
   private double posX;
   private double posY;
   private boolean custom;
   private int layoutX = Integer.MIN_VALUE;
   private int layoutY;
   private long lastRefreshNanos;
   private boolean refreshedOnce;
   private static final long REFRESH_INTERVAL_NANOS = 50000000L;

   protected HudModule(String name, String description, ModuleCategory category, double defaultX, double defaultY) {
      this(name, description, category, defaultX, defaultY, true);
   }

   protected HudModule(String name, String description, ModuleCategory category, double defaultX, double defaultY, boolean defaultBackground) {
      super(name, description, category);
      this.scale = this.add(new NumberSetting("Scale", "Size of this HUD component", 1.0, 0.5, 2.5, 0.05, "x"));
      this.background = this.add(new BooleanSetting("Background", "Draw a translucent panel behind the component", defaultBackground));
      this.backgroundColor = this.add(new ColorSetting("Background Color", "Panel colour", -1709962460));
      this.backgroundColor.visibleWhen(this.background::get);
      this.textColor = this.add(new ColorSetting("Text Color", "Primary text colour", -1906960));
      this.textShadow = this.add(new BooleanSetting("Text Shadow", "Draw a drop shadow under text", true));
      this.defaultX = defaultX;
      this.defaultY = defaultY;
      this.posX = defaultX;
      this.posY = defaultY;
   }

   public abstract int getWidth();

   public abstract int getHeight();

   protected void refresh() {
   }

   protected abstract void renderElement(GuiGraphicsExtractor var1, float var2, boolean var3);

   public boolean shouldRender() {
      return mc.player != null;
   }

   public final void render(GuiGraphicsExtractor context, float tickDelta, boolean preview) {
      long now = System.nanoTime();
      long interval = preview ? 0L : 50000000L;
      if (!this.refreshedOnce || interval == 0L || now - this.lastRefreshNanos >= interval) {
         this.refresh();
         this.refreshedOnce = true;
         this.lastRefreshNanos = now;
      }

      int screenW = context.guiWidth();
      int screenH = context.guiHeight();
      float s = this.scale.floatValue();
      context.pose().pushMatrix();
      context.pose().translate(this.getScreenX(screenW), this.getScreenY(screenH));
      context.pose().scale(s, s);

      try {
         this.renderElement(context, tickDelta, preview);
         if (!preview) {
            EffectProbe.hit(this.getName());
         }
      } finally {
         context.pose().popMatrix();
      }
   }

   protected void drawBackground(GuiGraphicsExtractor context, int width, int height) {
      if (this.background.get()) {
         panel(context, 0, 0, width, height, this.backgroundColor.argb());
      }
   }

   protected boolean shadow() {
      return this.textShadow.get() && (!this.background.get() || "Minimal".equals(Theme.hudStyle()) || "Classic".equals(Theme.hudStyle()));
   }

   public static void panel(GuiGraphicsExtractor context, int x1, int y1, int x2, int y2, int color) {
      String style = Theme.hudStyle();
      int w = x2 - x1;
      int h = y2 - y1;
      if ("Minimal".equals(style) || !PanelCache.draw(context, x1, y1, x2, y2, color, style)) {
         switch (style) {
            case "Minimal":
               break;
            case "Classic":
               RenderUtil.roundedRect(context, x1, y1, x2, y2, 4, color);
               RenderUtil.roundedOutline(context, x1, y1, x2, y2, 4, 419430399);
               break;
            default:
               int r = Math.min(5, Math.min(w, h) / 2);
               RenderUtil.roundedRect(context, x1, y1 + 1, x2, y2 + 2, r, 939524096);
               RenderUtil.roundedRect(context, x1, y1, x2, y2, r, ColorUtil.withAlpha(color, Math.min(255, ColorUtil.alpha(color) + 24)));
               if (h > 6 && w > 6) {
                  context.fillGradient(x1 + 2, y1 + 1, x2 - 2, y1 + h / 2, 318767103, 16777215);
               }

               RenderUtil.roundedOutline(context, x1, y1, x2, y2, r, 620756991);
               if ("Accent".equals(style) && h > 6) {
                  RenderUtil.roundedRect(context, x1, y1 + 3, x1 + 2, y2 - 3, 1, Theme.accent());
               }
         }
      }
   }

   public int getScaledWidth() {
      return (int)Math.ceil(this.getWidth() * this.scale.get());
   }

   public int getScaledHeight() {
      return (int)Math.ceil(this.getHeight() * this.scale.get());
   }

   public int getScreenX(int screenWidth) {
      return !this.custom && this.layoutX != Integer.MIN_VALUE
         ? Math.max(0, Math.min(this.layoutX, screenWidth - this.getScaledWidth()))
         : (int)Math.round(this.posX * Math.max(0, screenWidth - this.getScaledWidth()));
   }

   public int getScreenY(int screenHeight) {
      return !this.custom && this.layoutX != Integer.MIN_VALUE
         ? Math.max(0, Math.min(this.layoutY, screenHeight - this.getScaledHeight()))
         : (int)Math.round(this.posY * Math.max(0, screenHeight - this.getScaledHeight()));
   }

   public boolean hasCustomPosition() {
      return this.custom;
   }

   public double defaultX() {
      return this.defaultX;
   }

   public double defaultY() {
      return this.defaultY;
   }

   public void clearLayout() {
      this.layoutX = Integer.MIN_VALUE;
   }

   public void setLayoutPosition(int x, int y) {
      this.layoutX = x;
      this.layoutY = y;
   }

   public void setScreenPosition(double x, double y, int screenWidth, int screenHeight) {
      double freeX = Math.max(1, screenWidth - this.getScaledWidth());
      double freeY = Math.max(1, screenHeight - this.getScaledHeight());
      double newX = clamp01(x / freeX);
      double newY = clamp01(y / freeY);
      if (newX != this.posX || newY != this.posY || !this.custom) {
         this.posX = newX;
         this.posY = newY;
         this.custom = true;
         this.markDirty();
      }
   }

   public void setFractionPosition(double x, double y) {
      this.posX = clamp01(x);
      this.posY = clamp01(y);
      this.custom = true;
      this.markDirty();
   }

   public void setScale(double value) {
      this.scale.set(value);
   }

   public BooleanSetting backgroundSetting() {
      return this.background;
   }

   public ColorSetting backgroundColorSetting() {
      return this.backgroundColor;
   }

   public ColorSetting textColorSetting() {
      return this.textColor;
   }

   public BooleanSetting textShadowSetting() {
      return this.textShadow;
   }

   public NumberSetting scaleSetting() {
      return this.scale;
   }

   public void resetPosition() {
      this.posX = this.defaultX;
      this.posY = this.defaultY;
      this.custom = false;
      this.markDirty();
   }

   @Override
   public void resetSettings() {
      super.resetSettings();
      this.resetPosition();
   }

   private static double clamp01(double v) {
      return Double.isNaN(v) ? 0.0 : Math.max(0.0, Math.min(1.0, v));
   }

   public JsonObject writeHud() {
      JsonObject object = new JsonObject();
      object.addProperty("x", this.posX);
      object.addProperty("y", this.posY);
      object.addProperty("custom", this.custom);
      return object;
   }

   public void readHud(JsonObject object) {
      if (object.has("x") && object.get("x").isJsonPrimitive()) {
         this.posX = clamp01(object.get("x").getAsDouble());
      }

      if (object.has("y") && object.get("y").isJsonPrimitive()) {
         this.posY = clamp01(object.get("y").getAsDouble());
      }

      if (object.has("custom") && object.get("custom").isJsonPrimitive()) {
         this.custom = object.get("custom").getAsBoolean();
      } else {
         this.custom = Math.abs(this.posX - this.defaultX) > 1.0E-4 || Math.abs(this.posY - this.defaultY) > 1.0E-4;
      }
   }
}
