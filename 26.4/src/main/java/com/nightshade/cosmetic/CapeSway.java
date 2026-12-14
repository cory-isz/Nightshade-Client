package com.nightshade.cosmetic;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class CapeSway {
   private static final float STIFFNESS = 55.0F;
   private static final float DAMPING = 2.0F * (float)Math.sqrt(55.0) * 0.55F;
   private static float lift = 6.0F;
   private static float liftVel;
   private static float side;
   private static float sideVel;
   private static float trail;
   private static float trailVel;
   private static float lastYaw = Float.NaN;
   private static long lastNanos;

   private CapeSway() {
   }

   public static void update(float ageTicks) {
      long now = System.nanoTime();
      float dt = lastNanos == 0L ? 0.0F : Math.min(0.05F, (float)(now - lastNanos) / 1.0E9F);
      lastNanos = now;
      Player p = Minecraft.getInstance().player;
      if (p != null && !(dt <= 0.0F)) {
         Vec3 v = p.getDeltaMovement();
         double horizontal = Math.sqrt(v.x * v.x + v.z * v.z);
         float yaw = p.getYRot();
         float turn = Float.isNaN(lastYaw) ? 0.0F : wrap(yaw - lastYaw) / dt;
         lastYaw = yaw;
         double rad = Math.toRadians(yaw);
         double strafe = v.x * Math.cos(rad) + v.z * Math.sin(rad);
         float liftTarget = 6.0F + (float)Math.min(70.0, horizontal * 230.0);
         if (!p.onGround() && v.y < -0.1) {
            liftTarget += (float)Math.min(35.0, -v.y * 45.0);
         }

         if (p.isSprinting() && horizontal > 0.15) {
            liftTarget += (float)Math.sin(ageTicks * 0.9F) * 4.0F + (float)Math.sin(ageTicks * 1.7F) * 1.5F;
         }

         if (p.isCrouching()) {
            liftTarget += 20.0F;
         }

         float sideTarget = clamp(-turn * 0.04F + (float)strafe * -60.0F, -16.0F, 16.0F);
         float trailTarget = clamp(-turn * 0.06F, -25.0F, 25.0F);
         liftVel = liftVel + (55.0F * (liftTarget - lift) - DAMPING * liftVel) * dt;
         lift = lift + liftVel * dt;
         sideVel = sideVel + (55.0F * (sideTarget - side) - DAMPING * sideVel) * dt;
         side = side + sideVel * dt;
         trailVel = trailVel + (33.0F * (trailTarget - trail) - DAMPING * 0.8F * trailVel) * dt;
         trail = trail + trailVel * dt;
      }
   }

   public static float lift() {
      return clamp(lift, 0.0F, 100.0F);
   }

   public static float side() {
      return side;
   }

   public static float trail() {
      return trail;
   }

   public static float previewLift(float ageTicks) {
      return 8.0F + (float)Math.sin(ageTicks * 0.07F) * 3.0F;
   }

   private static float wrap(float d) {
      d %= 360.0F;
      return d >= 180.0F ? d - 360.0F : (d < -180.0F ? d + 360.0F : d);
   }

   private static float clamp(float v, float lo, float hi) {
      return Math.max(lo, Math.min(hi, v));
   }
}
