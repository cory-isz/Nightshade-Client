package com.nightshade.replay;

import com.mojang.authlib.GameProfile;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.ItemLike;

public final class ReplayPlayer {
   private static final EquipmentSlot[] ARMOR = new EquipmentSlot[]{EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};
   private static ReplayPlayer current;
   private static int nextId = -2000000;
   private final ReplayClip clip;
   private final Map<String, RemotePlayer> ghosts = new HashMap<>();
   private final double dx;
   private final double dy;
   private final double dz;
   private double position;
   private float speed = 1.0F;
   private boolean paused;
   private ReplayPlayer.CameraMode mode = ReplayPlayer.CameraMode.POV;
   private RemotePlayer cam;
   private double camX;
   private double camY;
   private double camZ;
   private float camYaw;
   private float camPitch;
   private float orbitAngle;

   private ReplayPlayer(ReplayClip clip, boolean here) {
      this.clip = clip;
      Minecraft mc = Minecraft.getInstance();
      ReplayClip.Pose start = this.selfPose(0);
      if (here && start != null && mc.player != null) {
         this.dx = mc.player.getX() - start.x;
         this.dy = mc.player.getY() - start.y;
         this.dz = mc.player.getZ() - start.z;
      } else {
         this.dx = 0.0;
         this.dy = 0.0;
         this.dz = 0.0;
      }
   }

   public static boolean active() {
      return current != null;
   }

   public static ReplayPlayer current() {
      return current;
   }

   public static void start(ReplayClip clip, boolean here) {
      stop();
      if (Minecraft.getInstance().level != null && !clip.frames.isEmpty()) {
         current = new ReplayPlayer(clip, here);
         current.apply(0, true);
      }
   }

   public static void stop() {
      ReplayPlayer p = current;
      current = null;
      if (p != null) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level != null) {
            for (RemotePlayer ghost : p.ghosts.values()) {
               mc.level.removeEntity(ghost.getId(), RemovalReason.DISCARDED);
            }
         }

         p.ghosts.clear();
         if (p.cam != null && mc.level != null) {
         }

         p.cam = null;
         if (mc.player != null) {
            mc.setCameraEntity(mc.player);
         }
      }
   }

   public static void tickPlayback() {
      ReplayPlayer p = current;
      if (p != null) {
         if (Minecraft.getInstance().level == null) {
            current = null;
         } else {
            if (!p.paused) {
               int before = (int)p.position;
               p.position = Math.min((double)(p.clip.frames.size() - 1), p.position + p.speed);
               int after = (int)p.position;

               for (int f = before + 1; f <= after; f++) {
                  p.apply(f, f == after);
               }

               if (after >= p.clip.frames.size() - 1) {
                  p.paused = true;
               }
            }

            p.updateCamera();
         }
      }
   }

   private ReplayClip.Pose selfPose(int frame) {
      for (ReplayClip.Pose pose : this.clip.frames.get(frame).players) {
         if (pose.id.equals(this.clip.self)) {
            return pose;
         }
      }

      return null;
   }

   private void apply(int index, boolean last) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null) {
         ReplayClip.Frame frame = this.clip.frames.get(index);
         Set<String> present = new HashSet<>();

         for (ReplayClip.Pose pose : frame.players) {
            present.add(pose.id);
            RemotePlayer ghost = this.ghosts.computeIfAbsent(pose.id, id -> this.spawn(id));
            double x = pose.x + this.dx;
            double y = pose.y + this.dy;
            double z = pose.z + this.dz;
            ghost.setOldPosAndRot();
            ghost.yHeadRotO = ghost.getYHeadRot();
            ghost.yBodyRotO = ghost.yBodyRot;
            ghost.snapTo(x, y, z, pose.yaw, pose.pitch);
            if (!last) {
               ghost.setOldPosAndRot();
            }

            ghost.setYHeadRot(pose.head);
            ghost.setYBodyRot(pose.body);
            ghost.setShiftKeyDown(pose.sneak);
            if (pose.swing) {
               ghost.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
            }

            if (pose.hurt > ghost.hurtTime) {
               ghost.hurtDuration = 10;
            }

            ghost.hurtTime = pose.hurt;
            ghost.setItemSlot(EquipmentSlot.MAINHAND, stack(pose.main));
            ghost.setItemSlot(EquipmentSlot.OFFHAND, stack(pose.off));

            for (int i = 0; i < 4; i++) {
               ghost.setItemSlot(ARMOR[i], stack(pose.armor == null ? null : pose.armor[i]));
            }

            ghost.setInvisible(false);
         }

         for (Entry<String, RemotePlayer> e : this.ghosts.entrySet()) {
            if (!present.contains(e.getKey())) {
               e.getValue().setInvisible(true);
            }
         }

         if (last) {
            this.updateCamera();
         }
      }
   }

   private void updateCamera() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null) {
         RemotePlayer self = this.ghosts.get(this.clip.self);
         if (this.mode != ReplayPlayer.CameraMode.POV && self != null) {
            if (this.cam == null) {
               this.cam = new RemotePlayer(mc.level, new GameProfile(UUID.randomUUID(), "camera"));
               this.cam.setId(nextId--);
               this.cam.setInvisible(true);
               this.cam.noPhysics = true;
               this.cam.setNoGravity(true);
               this.camX = self.getX();
               this.camY = self.getEyeY();
               this.camZ = self.getZ();
            }

            switch (this.mode) {
               case FOLLOW:
                  double r = Math.toRadians(self.getYRot());
                  this.camX = self.getX() + Math.sin(r) * 4.0;
                  this.camZ = self.getZ() - Math.cos(r) * 4.0;
                  this.camY = self.getEyeY() + 1.0;
                  this.lookAt(self.getX(), self.getEyeY(), self.getZ());
                  break;
               case ORBIT:
                  double cx = 0.0;
                  double cy = 0.0;
                  double cz = 0.0;
                  int n = 0;

                  for (RemotePlayer g : this.ghosts.values()) {
                     if (!g.isInvisible()) {
                        cx += g.getX();
                        cy += g.getY();
                        cz += g.getZ();
                        n++;
                     }
                  }

                  if (n == 0) {
                     cx = self.getX();
                     cy = self.getY();
                     cz = self.getZ();
                     n = 1;
                  }

                  cx /= n;
                  cy /= n;
                  cz /= n;
                  this.orbitAngle++;
                  double a = Math.toRadians(this.orbitAngle);
                  this.camX = cx + Math.sin(a) * 6.0;
                  this.camZ = cz + Math.cos(a) * 6.0;
                  this.camY = cy + 3.0;
                  this.lookAt(cx, cy + 1.0, cz);
               case FREE:
            }

            this.cam.setOldPosAndRot();
            this.cam.yHeadRotO = this.cam.getYHeadRot();
            this.cam.snapTo(this.camX, this.camY - this.cam.getEyeHeight(), this.camZ, this.camYaw, this.camPitch);
            this.cam.setYHeadRot(this.camYaw);
            if (mc.getCameraEntity() != this.cam) {
               mc.setCameraEntity(this.cam);
               this.cam.setOldPosAndRot();
            }
         } else {
            if (self != null && mc.getCameraEntity() != self) {
               mc.setCameraEntity(self);
            }
         }
      }
   }

   private void lookAt(double x, double y, double z) {
      double dx = x - this.camX;
      double dy = y - this.camY;
      double dz = z - this.camZ;
      this.camYaw = (float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
      this.camPitch = (float)(-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))));
   }

   public void cycleCamera() {
      ReplayPlayer.CameraMode[] all = ReplayPlayer.CameraMode.values();
      this.mode = all[(this.mode.ordinal() + 1) % all.length];
      if (this.mode == ReplayPlayer.CameraMode.FREE && this.cam != null) {
         this.camX = this.cam.getX();
         this.camY = this.cam.getEyeY();
         this.camZ = this.cam.getZ();
      }

      this.updateCamera();
   }

   public ReplayPlayer.CameraMode camera() {
      return this.mode;
   }

   public void moveFree(double forward, double strafe, double up) {
      if (this.mode == ReplayPlayer.CameraMode.FREE) {
         double r = Math.toRadians(this.camYaw);
         this.camX = this.camX + (-Math.sin(r) * forward - Math.cos(r) * strafe);
         this.camZ = this.camZ + (Math.cos(r) * forward - Math.sin(r) * strafe);
         this.camY += up;
      }
   }

   public void lookFree(float yaw, float pitch) {
      if (this.mode == ReplayPlayer.CameraMode.FREE) {
         this.camYaw += yaw;
         this.camPitch = Math.max(-90.0F, Math.min(90.0F, this.camPitch + pitch));
      }
   }

   public double[] cameraPosForTest() {
      Entity e = Minecraft.getInstance().getCameraEntity();
      return e == null ? null : new double[]{e.getX(), e.getY(), e.getZ()};
   }

   public boolean cameraIsOwnViewForTest() {
      return Minecraft.getInstance().getCameraEntity() == this.ghosts.get(this.clip.self);
   }

   private RemotePlayer spawn(String id) {
      Minecraft mc = Minecraft.getInstance();
      String name = this.clip.names.getOrDefault(id, "Player");

      UUID uuid;
      try {
         uuid = UUID.fromString(id);
      } catch (IllegalArgumentException var6) {
         uuid = UUID.randomUUID();
      }

      if (mc.level.getPlayerByUUID(uuid) != null) {
         uuid = UUID.randomUUID();
      }

      RemotePlayer ghost = new RemotePlayer(mc.level, new GameProfile(uuid, name));
      ghost.setId(nextId--);
      mc.level.addEntity(ghost);
      return ghost;
   }

   private static ItemStack stack(String id) {
      if (id == null) {
         return ItemStack.EMPTY;
      } else {
         try {
            return new ItemStack((ItemLike)BuiltInRegistries.ITEM.getValue(Identifier.parse(id)));
         } catch (Exception var2) {
            return ItemStack.EMPTY;
         }
      }
   }

   public void togglePause() {
      if (this.paused && this.position >= this.clip.frames.size() - 1) {
         this.seekTo(0.0);
      }

      this.paused = !this.paused;
   }

   public void seek(double seconds) {
      this.seekTo(this.position + seconds * 20.0);
   }

   public void seekTo(double frame) {
      this.position = Math.max(0.0, Math.min((double)(this.clip.frames.size() - 1), frame));
      this.apply((int)this.position, true);
      this.apply((int)this.position, true);
   }

   public void faster() {
      this.speed = Math.min(4.0F, this.speed * 2.0F);
   }

   public void slower() {
      this.speed = Math.max(0.25F, this.speed / 2.0F);
   }

   public float speed() {
      return this.speed;
   }

   public boolean paused() {
      return this.paused;
   }

   public double seconds() {
      return this.position / 20.0;
   }

   public double length() {
      return this.clip.seconds();
   }

   public double progress() {
      return this.clip.frames.size() <= 1 ? 1.0 : this.position / (this.clip.frames.size() - 1);
   }

   public int players() {
      return this.ghosts.size();
   }

   public static enum CameraMode {
      POV("Your view"),
      FOLLOW("Follow"),
      ORBIT("Orbit"),
      FREE("Free camera");

      public final String label;

      private CameraMode(String label) {
         this.label = label;
      }
   }
}
