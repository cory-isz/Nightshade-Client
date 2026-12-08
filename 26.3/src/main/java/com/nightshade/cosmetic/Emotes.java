package com.nightshade.cosmetic;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class Emotes {
   private static final float BLEND = 0.25F;
   private static Emotes.Emote current;
   private static long startedAt;
   private static long endingAt;
   private static Vec3 startPos;
   private static boolean switchedCamera;
   private static CameraType cameraBefore;
   public static boolean thirdPerson = true;
   public static long posedFrames;

   private Emotes() {
   }

   public static Emotes.Emote current() {
      return current;
   }

   public static boolean playing() {
      return current != null;
   }

   public static void play(Emotes.Emote e) {
      Minecraft mc = Minecraft.getInstance();
      Player p = mc.player;
      if (p != null) {
         current = e;
         PetMood.emoteStarted(e);
         startedAt = System.currentTimeMillis();
         endingAt = 0L;
         startPos = p.position();
         if (thirdPerson && mc.options.getCameraType() == CameraType.FIRST_PERSON) {
            cameraBefore = CameraType.FIRST_PERSON;
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            switchedCamera = true;
         }
      }
   }

   public static void stop() {
      if (current != null && endingAt == 0L) {
         endingAt = System.currentTimeMillis();
      }
   }

   public static void tick() {
      if (current != null) {
         Minecraft mc = Minecraft.getInstance();
         Player p = mc.player;
         long now = System.currentTimeMillis();
         if (p != null && !p.isDeadOrDying()) {
            boolean moved = startPos != null && p.position().distanceToSqr(startPos) > 0.04;
            boolean timeUp = current.seconds > 0.0F && (float)(now - startedAt) > current.seconds * 1000.0F;
            if (endingAt == 0L && (moved || timeUp || p.isSwinging())) {
               endingAt = now;
            }

            if (endingAt != 0L && (float)(now - endingAt) > 250.0F) {
               finish(mc);
            }
         } else {
            finish(mc);
         }
      }
   }

   private static void finish(Minecraft mc) {
      current = null;
      endingAt = 0L;
      if (switchedCamera && mc.options != null && mc.options.getCameraType() == CameraType.THIRD_PERSON_FRONT) {
         mc.options.setCameraType(cameraBefore);
      }

      switchedCamera = false;
   }

   private static float weight(long now) {
      float in = Math.min(1.0F, (float)(now - startedAt) / 250.0F);
      float out = endingAt == 0L ? 1.0F : Math.max(0.0F, 1.0F - (float)(now - endingAt) / 250.0F);
      float w = Math.min(in, out);
      return w * w * (3.0F - 2.0F * w);
   }

   public static void apply(ModelPart head, ModelPart body, ModelPart rightArm, ModelPart leftArm, ModelPart rightLeg, ModelPart leftLeg) {
      Emotes.Emote e = current;
      if (e != null) {
         long now = System.currentTimeMillis();
         float w = weight(now);
         float t = (float)(now - startedAt) / 50.0F;
         posedFrames++;
         switch (e) {
            case WAVE:
               pose(rightArm, w, -2.7F, 0.0F, 0.25F + (float)Math.sin(t * 0.55F) * 0.4F);
               pose(head, w, -0.1F, 0.25F, 0.05F);
               break;
            case CLAP:
               float c = ((float)Math.sin(t * 0.9F) + 1.0F) / 2.0F;
               pose(rightArm, w, -1.35F, -0.15F - 0.45F * c, 0.0F);
               pose(leftArm, w, -1.35F, 0.15F + 0.45F * c, 0.0F);
               break;
            case CHEER:
               float b = (float)Math.sin(t * 0.5F) * 0.12F;
               pose(rightArm, w, -2.95F, 0.0F, 0.35F + b);
               pose(leftArm, w, -2.95F, 0.0F, -0.35F - b);
               pose(head, w, -0.3F, 0.0F, 0.0F);
               break;
            case DAB:
               pose(head, w, 0.55F, -0.55F, 0.0F);
               pose(rightArm, w, -1.75F, -0.85F, 0.0F);
               pose(leftArm, w, -2.3F, 0.0F, -1.1F);
               break;
            case FACEPALM:
               pose(rightArm, w, -2.25F, -0.55F, 0.1F);
               pose(head, w, 0.45F, 0.0F, (float)Math.sin(t * 0.25F) * 0.08F);
               break;
            case SALUTE:
               pose(rightArm, w, -2.35F, -0.95F, 0.45F);
               pose(head, w, -0.05F, 0.0F, 0.0F);
               break;
            case SHRUG:
               float s = Math.min(1.0F, t / 8.0F);
               pose(rightArm, w, -0.45F, 0.2F, 0.55F * s);
               pose(leftArm, w, -0.45F, -0.2F, -0.55F * s);
               pose(head, w, 0.0F, 0.0F, 0.22F * s);
               break;
            case SIT:
               float drop = 10.0F * w;

               for (ModelPart part : new ModelPart[]{head, body, rightArm, leftArm, rightLeg, leftLeg}) {
                  part.y += drop;
               }

               pose(rightLeg, w, -1.45F, 0.18F, 0.05F);
               pose(leftLeg, w, -1.45F, -0.18F, -0.05F);
               pose(rightArm, w, -0.55F, 0.0F, 0.15F);
               pose(leftArm, w, -0.55F, 0.0F, -0.15F);
               break;
            case DANCE:
               float d = (float)Math.sin(t * 0.38F);
               float d2 = (float)Math.sin(t * 0.76F);
               pose(rightArm, w, -2.5F + d * 0.45F, 0.0F, 0.45F);
               pose(leftArm, w, -0.6F - d * 0.45F, 0.0F, -0.35F);
               pose(body, w, 0.0F, d * 0.18F, 0.0F);
               pose(head, w, -0.05F, d * 0.25F, d2 * 0.12F);
               pose(rightLeg, w, Math.max(0.0F, d) * -0.6F, 0.0F, 0.06F);
               pose(leftLeg, w, Math.max(0.0F, -d) * -0.6F, 0.0F, -0.06F);
               break;
            case BOW:
               // bend at the waist like crouching does (body tilts, head and arms drop with it), hold, then come back up
               float k = w * Math.min(1.0F, t / 7.0F) * Math.min(1.0F, Math.max(0.0F, (e.seconds * 20.0F - t) / 7.0F));
               pose(body, k, 0.6F, 0.0F, 0.0F);
               pose(head, k, 0.45F, 0.0F, 0.0F);
               pose(rightArm, k, -0.5F, 0.6F, 0.0F);
               pose(leftArm, k, 0.75F, 0.0F, -0.1F);
               head.y += 4.6F * k;
               body.y += 3.4F * k;
               rightArm.y += 3.4F * k;
               leftArm.y += 3.4F * k;
               rightLeg.z += 4.0F * k;
               leftLeg.z += 4.0F * k;
         }
      }
   }

   private static void pose(ModelPart part, float w, float x, float y, float z) {
      part.xRot = part.xRot + (x - part.xRot) * w;
      part.yRot = part.yRot + (y - part.yRot) * w;
      part.zRot = part.zRot + (z - part.zRot) * w;
   }

   public static enum Emote {
      WAVE("Wave", 2.6F),
      CLAP("Clap", 2.8F),
      CHEER("Cheer", 2.8F),
      DAB("Dab", 2.0F),
      FACEPALM("Facepalm", 2.6F),
      SALUTE("Salute", 2.4F),
      SHRUG("Shrug", 2.2F),
      SIT("Sit", 0.0F),
      DANCE("Dance", 5.0F),
      BOW("Bow", 2.2F);

      public final String label;
      public final float seconds;

      private Emote(String label, float seconds) {
         this.label = label;
         this.seconds = seconds;
      }
   }
}
