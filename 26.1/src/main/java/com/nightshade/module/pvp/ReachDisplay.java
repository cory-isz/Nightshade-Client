package com.nightshade.module.pvp;

import com.nightshade.event.events.AttackEntityEvent;
import com.nightshade.event.events.HitLandedEvent;
import com.nightshade.event.events.TickEvent;
import com.nightshade.module.HudModule;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.render.Fonts;
import com.nightshade.util.EffectProbe;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class ReachDisplay extends HudModule {
   private final NumberSetting decimals = this.add(new NumberSetting("Decimals", "Digits after the decimal point", 2.0, 0.0, 3.0, 1.0));
   private final NumberSetting hideAfter = this.add(new NumberSetting("Hide After", "Seconds before the value fades (0 = keep)", 3.0, 0.0, 15.0, 0.5, "s"));
   private final BooleanSetting confirmedOnly = this.add(new BooleanSetting("Confirmed Hits Only", "Only count hits that actually damaged the target", true));
   private double reach = -1.0;
   private long shownAt;
   private LivingEntity pending;
   private double pendingReach;
   private int pendingTicks;

   public ReachDisplay() {
      super("Reach Display", "Shows the distance of your last hit", ModuleCategory.PVP, 0.5, 0.68);
      this.listen(AttackEntityEvent.class, event -> this.onAttack(event.target()));
      this.listen(HitLandedEvent.class, event -> {
         if (this.pending != null && event.target() == this.pending) {
            this.show(this.pendingReach);
            this.pending = null;
         }
      });
      this.listen(TickEvent.Post.class, event -> this.tick());
   }

   public static double reachTo(Vec3 eye, AABB box) {
      double x = Mth.clamp(eye.x, box.minX, box.maxX);
      double y = Mth.clamp(eye.y, box.minY, box.maxY);
      double z = Mth.clamp(eye.z, box.minZ, box.maxZ);
      return eye.distanceTo(new Vec3(x, y, z));
   }

   private void onAttack(Entity target) {
      if (mc.player != null) {
         double distance = reachTo(mc.player.getEyePosition(), target.getBoundingBox());
         if (this.confirmedOnly.get() && target instanceof LivingEntity living) {
            this.pending = living;
            this.pendingReach = distance;
            this.pendingTicks = 20;
         } else {
            this.show(distance);
         }
      }
   }

   private void tick() {
      if (this.pending != null && (--this.pendingTicks <= 0 || this.pending.isRemoved())) {
         this.pending = null;
      }
   }

   private void show(double distance) {
      this.reach = distance;
      this.shownAt = System.currentTimeMillis();
      EffectProbe.hit("Reach Display");
   }

   public double lastReach() {
      return this.reach;
   }

   private String text() {
      boolean expired = this.hideAfter.get() > 0.0 && System.currentTimeMillis() - this.shownAt > this.hideAfter.get() * 1000.0;
      return !(this.reach < 0.0) && !expired ? String.format(Locale.ROOT, "Reach: %." + this.decimals.get().intValue() + "f", this.reach) : "Reach: -";
   }

   @Override
   protected void onDisable() {
      this.pending = null;
      this.reach = -1.0;
   }

   @Override
   public int getWidth() {
      return Math.max(Fonts.width("Reach: 0.000"), Fonts.width(this.text())) + 8;
   }

   @Override
   public int getHeight() {
      return Fonts.height() + 6;
   }

   @Override
   protected void renderElement(GuiGraphicsExtractor context, float tickDelta, boolean preview) {
      this.drawBackground(context, this.getWidth(), this.getHeight());
      String text = preview && this.reach < 0.0 ? "Reach: 2.87" : this.text();
      Fonts.draw(context, text, 4, 4, this.textColor.argb(), this.textShadow.get());
   }
}
