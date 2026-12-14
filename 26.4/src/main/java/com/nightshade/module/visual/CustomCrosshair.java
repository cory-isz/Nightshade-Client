package com.nightshade.module.visual;

import com.nightshade.gui.menu.CrosshairEditorScreen;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.ActionSetting;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.ColorSetting;
import com.nightshade.module.setting.ModeSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.module.setting.TextSetting;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.CrosshairPattern;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.util.EffectProbe;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult.Type;

public final class CustomCrosshair extends Module {
   private static volatile CustomCrosshair active;
   private static boolean registered;
   private final ModeSetting style = this.add(
      new ModeSetting(
         "Style",
         "Crosshair shape (Vanilla / Pack keeps the vanilla or resource pack crosshair)",
         "Cross",
         "Cross",
         "Dot",
         "Cross + Dot",
         "Square",
         "T-Shape",
         "Custom",
         "Vanilla / Pack"
      )
   );
   private final TextSetting pattern = this.add(new TextSetting("Pattern", "The custom crosshair's pixels", CrosshairPattern.preset("Gap Cross").toHex(), 64))
      .visibleWhen(() -> false);
   private final ActionSetting editor = this.add(
      new ActionSetting(
         "Crosshair Editor",
         "Draw your own crosshair pixel by pixel, pick a preset or paste a code",
         "Open Editor",
         () -> mc.gui.setScreen(new CrosshairEditorScreen(mc.gui.screen()))
      )
   );
   private final NumberSetting pixelSize = this.add(
         new NumberSetting("Pixel Size", "Size of each pixel of the custom crosshair, in screen pixels", 2.0, 1.0, 6.0, 1.0, "px")
      )
      .visibleWhen(() -> this.style.is("Custom"));
   private final NumberSetting size = this.add(new NumberSetting("Size", "Arm length", 5.0, 1.0, 15.0, 1.0, "px")).visibleWhen(this::shaped);
   private final NumberSetting gap = this.add(new NumberSetting("Gap", "Distance from the centre", 2.0, 0.0, 10.0, 1.0, "px")).visibleWhen(this::shaped);
   private final NumberSetting thickness = this.add(new NumberSetting("Thickness", "Line thickness", 1.0, 1.0, 4.0, 1.0, "px")).visibleWhen(this::shaped);
   private final ColorSetting color = this.add(new ColorSetting("Color", "Crosshair colour", -1));
   private final BooleanSetting outline = this.add(new BooleanSetting("Outline", "Draw a dark outline for contrast", true));
   private final ColorSetting outlineColor = this.add(new ColorSetting("Outline Color", "Outline colour", -1073741824)).visibleWhen(this.outline::get);
   private final BooleanSetting targetColor = this.add(new BooleanSetting("Target Highlight", "Change colour when aiming at an entity", true));
   private final ColorSetting targetColorValue = this.add(new ColorSetting("Target Color", "Colour when aiming at an entity", -41862))
      .visibleWhen(this.targetColor::get);
   private final ModeSetting cooldown = this.add(
      new ModeSetting("Cooldown", "Attack cooldown indicator under the crosshair", "Bar", "Bar", "Arc", "Dots", "Line", "Off")
   );
   private final NumberSetting barWidth = this.add(new NumberSetting("Bar Width", "Length of the cooldown bar (Arc: radius)", 16.0, 6.0, 60.0, 1.0, "px"))
      .visibleWhen(() -> !this.cooldown.is("Off"));
   private final NumberSetting barHeight = this.add(new NumberSetting("Bar Thickness", "Thickness of the cooldown bar", 2.0, 1.0, 6.0, 1.0, "px"))
      .visibleWhen(() -> !this.cooldown.is("Off") && !this.cooldown.is("Dots"));
   private final NumberSetting barOffset = this.add(new NumberSetting("Bar Offset", "Distance below the crosshair", 9.0, 2.0, 40.0, 1.0, "px"))
      .visibleWhen(() -> !this.cooldown.is("Off") && !this.cooldown.is("Arc"));
   private final ColorSetting barFill = this.add(new ColorSetting("Bar Fill", "Colour while charging", -4745985)).visibleWhen(() -> !this.cooldown.is("Off"));
   private final ColorSetting barEmpty = this.add(new ColorSetting("Bar Empty", "Colour of the empty part", 1879048192))
      .visibleWhen(() -> !this.cooldown.is("Off"));
   private final ColorSetting barReady = this.add(new ColorSetting("Bar Ready", "Colour when fully charged", -10754917))
      .visibleWhen(() -> !this.cooldown.is("Off"));
   private final BooleanSetting barGradient = this.add(new BooleanSetting("Bar Gradient", "Fade the fill from red to green as it charges", false))
      .visibleWhen(() -> !this.cooldown.is("Off"));
   private final BooleanSetting barRounded = this.add(new BooleanSetting("Bar Rounded", "Rounded bar ends", true)).visibleWhen(() -> this.cooldown.is("Bar"));
   private final BooleanSetting barHideReady = this.add(new BooleanSetting("Hide When Ready", "Only show the bar while charging", true))
      .visibleWhen(() -> !this.cooldown.is("Off"));
   private final BooleanSetting barPercent = this.add(new BooleanSetting("Show Percent", "Show the charge as a number next to the bar", false))
      .visibleWhen(() -> !this.cooldown.is("Off"));
   private final BooleanSetting itemBar = this.add(
         new BooleanSetting("Item Cooldown Bar", "A second bar for your held item's cooldown (pearl, shield, wind charge...)", true)
      )
      .visibleWhen(() -> !this.cooldown.is("Off"));
   private final BooleanSetting barThirdPerson = this.add(new BooleanSetting("Bars In Third Person", "Keep the cooldown bars in F5", true))
      .visibleWhen(() -> !this.cooldown.is("Off"));

   public CustomCrosshair() {
      super("Custom Crosshair", "Replaces the crosshair with a configurable one", ModuleCategory.VISUAL);
      registerOnce();
   }

   @Override
   protected void onEnable() {
      active = this;
   }

   @Override
   protected void onDisable() {
      active = null;
   }

   private static synchronized void registerOnce() {
      if (!registered) {
         registered = true;
         HudElementRegistry.attachElementAfter(
            VanillaHudElements.CROSSHAIR, Identifier.fromNamespaceAndPath("nightshade", "cooldown_bars"), context -> {
         net.minecraft.client.DeltaTracker tickCounter = context.deltaTracker();
               CustomCrosshair module = active;
               if (module != null && !mc.gui.hud.isHidden() && mc.player != null && (mc.options.getCameraType().isFirstPerson() || module.barThirdPerson.get())
                  )
                {
                  module.drawCooldowns(context, context.guiWidth() / 2, context.guiHeight() / 2);
               }
            }
         );
      }
   }

   public static boolean render(GuiGraphicsExtractor context) {
      CustomCrosshair module = active;
      if (module != null && !module.style.is("Vanilla / Pack") && mc.options.getCameraType().isFirstPerson() && !mc.debugEntries.isOverlayVisible()) {
         module.draw(context);
         EffectProbe.hit("Custom Crosshair");
         return true;
      } else {
         return false;
      }
   }

   private boolean shaped() {
      return !this.style.is("Custom") && !this.style.is("Vanilla / Pack");
   }

   public static float guiScale() {
      int scaled = mc.getWindow().getGuiScaledWidth();
      return scaled <= 0 ? 1.0F : (float)mc.getWindow().getWidth() / scaled;
   }

   public CrosshairPattern pattern() {
      CrosshairPattern p = CrosshairPattern.fromHex(this.pattern.get());
      return p == null ? CrosshairPattern.preset("Gap Cross") : p;
   }

   public void setPattern(CrosshairPattern p) {
      this.pattern.set(p.toHex());
      this.style.set("Custom");
   }

   public ColorSetting colorSetting() {
      return this.color;
   }

   public BooleanSetting outlineSetting() {
      return this.outline;
   }

   public ColorSetting outlineColorSetting() {
      return this.outlineColor;
   }

   public NumberSetting pixelSizeSetting() {
      return this.pixelSize;
   }

   private void draw(GuiGraphicsExtractor context) {
      int cx = context.guiWidth() / 2;
      int cy = context.guiHeight() / 2;
      int col = this.targetColor.get() && mc.hitResult != null && mc.hitResult.getType() == Type.ENTITY ? this.targetColorValue.argb() : this.color.argb();
      if (this.style.is("Custom")) {
         this.pattern()
            .draw(context, context.guiWidth() / 2.0F, context.guiHeight() / 2.0F, this.pixelSize.intValue(), col, this.outline.get(), this.outlineColor.argb());
      } else {
         int s = this.size.intValue();
         int g = this.gap.intValue();
         int t = this.thickness.intValue();
         int half = t / 2;
         String shape = this.style.get();
         if (shape.equals("Cross") || shape.equals("Cross + Dot") || shape.equals("T-Shape")) {
            if (!shape.equals("T-Shape")) {
               this.bar(context, cx - half, cy - g - s, cx - half + t, cy - g, col);
            }

            this.bar(context, cx - half, cy + g + (t % 2 == 0 ? 0 : 1), cx - half + t, cy + g + s + (t % 2 == 0 ? 0 : 1), col);
            this.bar(context, cx - g - s, cy - half, cx - g, cy - half + t, col);
            this.bar(context, cx + g + (t % 2 == 0 ? 0 : 1), cy - half, cx + g + s + (t % 2 == 0 ? 0 : 1), cy - half + t, col);
         }

         if (shape.equals("Dot") || shape.equals("Cross + Dot")) {
            this.bar(context, cx - half, cy - half, cx - half + t, cy - half + t, col);
         }

         if (shape.equals("Square")) {
            int r = g + s;
            this.bar(context, cx - r, cy - r, cx + r + 1, cy - r + t, col);
            this.bar(context, cx - r, cy + r + 1 - t, cx + r + 1, cy + r + 1, col);
            this.bar(context, cx - r, cy - r + t, cx - r + t, cy + r + 1 - t, col);
            this.bar(context, cx + r + 1 - t, cy - r + t, cx + r + 1, cy + r + 1 - t, col);
         }
      }
   }

   private void drawCooldowns(GuiGraphicsExtractor context, int cx, int cy) {
      if (!this.cooldown.is("Off") && mc.player != null) {
         float attack = Math.min(1.0F, mc.player.getAttackStrengthScale(0.0F));
         int y = cy + this.barOffset.intValue();
         if (!this.barHideReady.get() || !(attack >= 1.0F)) {
            this.drawIndicator(context, cx, cy, y, attack, 0);
            y += this.barHeight.intValue() + 3;
         }

         if (this.itemBar.get()) {
            float item = 0.0F;

            for (ItemStack stack : new ItemStack[]{mc.player.getMainHandItem(), mc.player.getOffhandItem()}) {
               if (!stack.isEmpty()) {
                  item = Math.max(item, mc.player.getCooldowns().getCooldownPercent(stack, 0.0F));
               }
            }

            if (item > 0.0F) {
               this.drawIndicator(context, cx, cy, y, 1.0F - item, 1);
            }
         }
      }
   }

   private int fillColor(float progress) {
      if (progress >= 1.0F) {
         return this.barReady.argb();
      } else {
         return this.barGradient.get() ? ColorUtil.lerp(-41862, this.barReady.argb(), progress) : this.barFill.argb();
      }
   }

   private void drawIndicator(GuiGraphicsExtractor context, int cx, int cy, int y, float progress, int ring) {
      int w = this.barWidth.intValue();
      int h = this.barHeight.intValue();
      int fill = this.fillColor(progress);
      String pct = this.cooldown.get();
      switch (pct) {
         case "Arc":
            int radius = Math.max(4, w / 2) + ring * (h + 2);
            int segments = Math.max(16, radius * 3);

            for (int i = 0; i < segments; i++) {
               float a = (float)i / segments;
               double ang = (Math.PI * 2) * a - (Math.PI / 2);
               int px = cx + (int)Math.round(Math.cos(ang) * radius);
               int py = cy + (int)Math.round(Math.sin(ang) * radius);
               RenderUtil.rect(context, px - h / 2, py - h / 2, px - h / 2 + h, py - h / 2 + h, a <= progress ? fill : this.barEmpty.argb());
            }
            break;
         case "Dots":
            int dots = 5;
            int size = Math.max(2, h + 1);
            int gapPx = 2;
            int total = dots * size + (dots - 1) * gapPx;
            int x = cx - total / 2;

            for (int i = 0; i < dots; i++) {
               boolean on = progress >= (float)(i + 1) / dots - 0.001F;
               RenderUtil.roundedRect(context, x, y, x + size, y + size, size / 2, on ? fill : this.barEmpty.argb());
               x += size + gapPx;
            }
            break;
         case "Line":
            int half = w / 2;
            RenderUtil.rect(context, cx - half, y, cx + half, y + h, this.barEmpty.argb());
            int f = Math.round(half * progress);
            RenderUtil.rect(context, cx - f, y, cx + f, y + h, fill);
            break;
         default:
            int x1 = cx - w / 2;
            int x2 = x1 + w;
            int r = this.barRounded.get() ? Math.max(0, h / 2) : 0;
            RenderUtil.roundedRect(context, x1, y, x2, y + h, r, this.barEmpty.argb());
            int fx = x1 + Math.max(r * 2, Math.round(w * progress));
            if (progress > 0.0F) {
               RenderUtil.roundedRect(context, x1, y, Math.min(x2, fx), y + h, r, fill);
            }
      }

      if (this.barPercent.get() && !this.cooldown.is("Arc")) {
         pct = Math.round(progress * 100.0F) + "%";
         Fonts.draw(context, pct, cx + w / 2 + 3, y + h / 2 - 4, fill, true);
      }
   }

   private void bar(GuiGraphicsExtractor context, int x1, int y1, int x2, int y2, int col) {
      if (this.outline.get()) {
         RenderUtil.rect(context, x1 - 1, y1 - 1, x2 + 1, y2 + 1, this.outlineColor.argb());
      }

      RenderUtil.rect(context, x1, y1, x2, y2, col);
   }
}
