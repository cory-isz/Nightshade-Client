package com.nightshade.cosmetic;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class PetMood {
   public static final float SLEEP_AFTER = 30.0F;
   private static long hurtAt;
   private static long cheerAt;
   private static long lastMoveAt = System.currentTimeMillis();
   private static Vec3 lastPos;
   private static float sleep;
   private static long lastNanos;
   private static int lastHurtTime;
   private static float clock;
   private static float move;
   private static float vy;
   private static Vec3 lastTickPos;

   private PetMood() {
   }

   private static long spinAt;
   private static long bowAt;

   /** Pet tricks: your pet reacts to the emote you play. */
   public static void emoteStarted(Emotes.Emote e) {
      long now = System.currentTimeMillis();
      switch (e) {
         case WAVE, SALUTE -> spinAt = now;
         case CHEER, CLAP, DAB -> cheerAt = now;
         case BOW -> bowAt = now;
         default -> {
         }
      }
   }

   /** A full turn when you wave or salute. */
   public static float trickSpin() {
      float t = (float)(System.currentTimeMillis() - spinAt) / 800.0F;
      return t >= 0.0F && t < 1.0F ? 360.0F * ease(t) : 0.0F;
   }

   /** Bows back (degrees of forward tilt) when you bow. */
   public static float trickBow() {
      float t = (float)(System.currentTimeMillis() - bowAt) / 1600.0F;
      return t >= 0.0F && t < 1.0F ? (float)Math.sin(t * Math.PI) * 35.0F : 0.0F;
   }

   /** Bounces to the beat while you dance. */
   public static float trickDance() {
      return Emotes.current() == Emotes.Emote.DANCE ? (float)Math.abs(Math.sin(System.currentTimeMillis() * 0.0075)) * 0.14F : 0.0F;
   }

   public static void cheer() {
      cheerAt = System.currentTimeMillis();
   }

   public static void hurtForTest() {
      hurtAt = System.currentTimeMillis();
   }

   public static void idleForTest(float seconds) {
      lastMoveAt = System.currentTimeMillis() - (long)(seconds * 1000.0F);
      lastPos = null;
   }

   public static void update() {
      long now = System.currentTimeMillis();
      long nanos = System.nanoTime();
      float dt = lastNanos == 0L ? 0.0F : Math.min(0.1F, (float)(nanos - lastNanos) / 1.0E9F);
      lastNanos = nanos;
      Player p = Minecraft.getInstance().player;
      if (p != null) {
         Vec3 pos = p.position();
         if (lastPos == null || pos.distanceToSqr(lastPos) > 4.0E-4 || p.isSwinging()) {
            if (lastPos != null) {
               lastMoveAt = now;
            }

            lastPos = pos;
         }

         if (p.hurtTime > lastHurtTime) {
            hurtAt = now;
         }

         lastHurtTime = p.hurtTime;
         // smoothed walking speed (0 standing, 1 sprinting) and vertical speed, for leaning and trailing
         if (lastTickPos != null && dt > 0.0F) {
            double dx = pos.x - lastTickPos.x;
            double dz = pos.z - lastTickPos.z;
            float speed = Math.min(1.0F, (float)Math.sqrt(dx * dx + dz * dz) / dt / 5.6F);
            float up = Math.max(-1.0F, Math.min(1.0F, (float)(pos.y - lastTickPos.y) / dt / 8.0F));
            move = move + (speed - move) * Math.min(1.0F, dt * 5.0F);
            vy = vy + (up - vy) * Math.min(1.0F, dt * 6.0F);
         }

         lastTickPos = pos;
      }

      boolean asleep = (float)(now - lastMoveAt) / 1000.0F > 30.0F;
      sleep = sleep + ((asleep ? 1.0F : 0.0F) - sleep) * Math.min(1.0F, dt * (asleep ? 0.8F : 4.0F));
      clock = clock + dt * 20.0F * (1.0F - 0.75F * sleep);
   }

   public static float move() {
      return move;
   }

   public static float vy() {
      return vy;
   }

   public static float clock() {
      return clock;
   }

   public static float sleep() {
      return sleep;
   }

   public static boolean asleep() {
      return sleep > 0.5F;
   }

   public static float hurtSpin() {
      float t = (float)(System.currentTimeMillis() - hurtAt) / 600.0F;
      return t >= 0.0F && t < 1.0F ? 360.0F * ease(t) : 0.0F;
   }

   public static float hurtRecoil() {
      float t = (float)(System.currentTimeMillis() - hurtAt) / 500.0F;
      return t >= 0.0F && t < 1.0F ? (float)Math.sin(t * Math.PI) * 0.18F : 0.0F;
   }

   public static float cheerHop() {
      float t = (float)(System.currentTimeMillis() - cheerAt) / 1500.0F;
      return t >= 0.0F && t < 1.0F ? (float)Math.abs(Math.sin(t * Math.PI * 3.0)) * 0.22F * (1.0F - t * 0.5F) : 0.0F;
   }

   public static boolean cheering() {
      return System.currentTimeMillis() - cheerAt < 1500L;
   }

   private static float ease(float t) {
      return 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
   }
}
