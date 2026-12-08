package com.nightshade.cosmetic;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

public final class CosmeticLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
   private static final Identifier WHITE = Identifier.fromNamespaceAndPath("nightshade", "textures/cosmetic/white.png");
   public static final long[] SUBMITTED = new long[Catalog.Category.values().length];
   public static float lastWingAngle;
   private static float localOpen;
   private static float previewOpen = 1.0F;
   private static long lastNanos;
   private static final long HOLD_OPEN_NANOS = 450000000L;
   private static long lastAirborne;
   private static long previewNanos;
   public static final Set<String> AURA_MOTIONS = Set.of(
      "petals", "embers", "frost_motes", "fireflies", "hearts", "rainbow", "bubbles", "notes", "void_rift", "orbit", "snowfall", "twinkle"
   );

   public CosmeticLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
      super(parent);
   }

   private static RenderType type() {
      return RenderTypes.entityCutoutNoCull(WHITE);
   }

   private static RenderType type(Identifier texture) {
      return RenderTypes.entityCutoutNoCull(texture);
   }

   private static RenderType glowType(Identifier texture) {
      return RenderTypes.entityTranslucent(texture);
   }

   static Map<Catalog.Category, String> remote(AvatarRenderState state) {
      Minecraft mc = Minecraft.getInstance();
      return state.id != -735412 && mc.level != null && (mc.player == null || state.id != mc.player.getId())
         ? CloudSync.outfitOf(mc.level.getEntity(state.id))
         : null;
   }

   private static String shown(Map<Catalog.Category, String> remote, Catalog.Category c, boolean preview) {
      return remote != null ? remote.get(c) : Wardrobe.shown(c, preview);
   }

   public static boolean applies(AvatarRenderState state) {
      if (state.id == -735412) {
         return true;
      } else {
         Minecraft mc = Minecraft.getInstance();
         return mc.player != null && state.id == mc.player.getId()
            ? !Wardrobe.hidden() && !state.isInvisible && !state.isSpectator
            : remote(state) != null && !state.isInvisible && !state.isSpectator;
      }
   }

   public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
      if (applies(state)) {
         boolean preview = state.id == -735412;
         Map<Catalog.Category, String> remote = remote(state);
         int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
         float t = state.ageInTicks;
         String wing = shown(remote, Catalog.Category.WINGS, preview);
         if (wing != null && Catalog.byId(wing) != null) {
            float open = remote != null ? (state.isFallFlying ? 1.0F : 0.0F) : openness(state, preview);
            if (MeshModel.of(wing) != null) {
               pose.pushPose();
               ((PlayerModel)this.getParentModel()).body.translateAndRotate(pose);
               mesh(pose, out, light, overlay, wing, Catalog.Category.WINGS, t, "idle", "fly", open);
               pose.popPose();
            } else {
            WingModel w = Models.wing(wing);
            float clear = WingPose.clearance(w);
            this.wings(pose, out, light, overlay, state, w, t, open, 0.0F, 1.0F, clear);
            if (w.lower != null) {
               this.wings(pose, out, light, overlay, state, w.lower, t + 6.0F, open, 5.5F, 0.78F, clear);
            }
            }
         }

         String cape = shown(remote, Catalog.Category.CAPES, preview);
         if (cape != null && cape.startsWith("cape_") && !state.isFallFlying) {
            this.cape(pose, out, light, overlay, state, Models.cape(cape), cape.substring("cape_".length()));
         }

         String hat = shown(remote, Catalog.Category.HATS, preview);
         if (hat != null && Catalog.byId(hat) != null) {
            this.hat(pose, out, light, overlay, state, hat, t);
         }

         String aura = shown(remote, Catalog.Category.AURAS, preview);
         if (aura != null && Catalog.byId(aura) != null) {
            this.aura(pose, out, aura, t, overlay);
         }

         String pet = shown(remote, Catalog.Category.COMPANIONS, preview);
         if (pet != null && Catalog.byId(pet) != null) {
            this.companion(pose, out, light, overlay, pet, t, preview || remote != null);
         }
      }
   }

   /** Draws the modelled version of a cosmetic (see MeshModel); false when it has none. */
   private static boolean mesh(PoseStack pose, SubmitNodeCollector out, int light, int overlay, String id, Catalog.Category cat, float t, String a, String b, float blend) {
      MeshModel m = MeshModel.of(id);
      if (m == null) {
         return false;
      }

      Identifier tex = Identifier.fromNamespaceAndPath("nightshade", "textures/cosmetic/model/" + id + ".png");
      float sec = t / 20.0F;
      SUBMITTED[cat.ordinal()]++;
      out.submitCustomGeometry(pose, type(tex), (p, vc) -> m.render(p, vc, light, overlay, false, sec, a, b, blend));
      if (m.hasGlow) {
         out.submitCustomGeometry(pose, glowType(tex), (p, vc) -> m.render(p, vc, 15728880, overlay, true, sec, a, b, blend));
      }

      return true;
   }

   private static void draw(PoseStack pose, SubmitNodeCollector out, VoxelModel m, int light, int overlay, float unit, Catalog.Category cat) {
      if (m != null && m.quadCount() != 0) {
         SUBMITTED[cat.ordinal()] += m.quadCount();
         out.submitCustomGeometry(pose, type(), (p, vc) -> m.render(p, vc, light, overlay, unit, 1.0F));
      }
   }

   private static float openness(AvatarRenderState s, boolean preview) {
      long now = System.nanoTime();
      if (preview) {
         float dt = previewNanos == 0L ? 0.0F : Math.min(0.25F, (float)(now - previewNanos) / 1.0E9F);
         previewNanos = now;
         float target = Wardrobe.previewWings == 1 ? 0.0F : (Wardrobe.previewWings == 2 ? 1.0F : (Math.sin(s.ageInTicks * 0.025F) > -0.35F ? 1.0F : 0.0F));
         previewOpen = step(previewOpen, target, dt);
         return previewOpen;
      } else {
         float dt = lastNanos == 0L ? 0.0F : Math.min(0.25F, (float)(now - lastNanos) / 1.0E9F);
         lastNanos = now;
         Minecraft mc = Minecraft.getInstance();
         boolean airborne = mc.player != null && (!mc.player.onGround() || mc.player.isSprinting() || mc.player.getAbilities().flying);
         if ((airborne || s.isFallFlying) && !s.isCrouching) {
            lastAirborne = now;
         }

         float target = !s.isCrouching && now - lastAirborne < 450000000L ? 1.0F : 0.0F;
         localOpen = step(localOpen, target, dt);
         return localOpen;
      }
   }

   private static float step(float cur, float target, float dt) {
      float rate = target > cur ? 2.4F : 1.8F;
      return cur < target ? Math.min(target, cur + rate * dt) : Math.max(target, cur - rate * dt);
   }

   private static float lerp(float a, float b, float t) {
      return a + (b - a) * t;
   }

   private void wings(
      PoseStack pose,
      SubmitNodeCollector out,
      int light,
      int overlay,
      AvatarRenderState s,
      WingModel w,
      float t,
      float open,
      float dropPx,
      float scale,
      float clear
   ) {
      float speed = Math.min(1.0F, s.walkAnimationSpeed);
      float freq = 0.08F + 0.18F * open + 0.12F * speed;
      WingPose wp = WingPose.of(w, open, speed, (float)Math.sin(t * freq), (float)Math.sin(t * freq - 0.7F), s.isFallFlying);
      float sweep = wp.sweep;
      float drop = wp.drop;
      float bend = wp.bend;
      lastWingAngle = sweep + drop;
      float unit = 0.025F * w.size * scale;
      float unitZ = 0.01875F * scale;
      pose.pushPose();
      ((PlayerModel)this.getParentModel()).body.translateAndRotate(pose);
      pose.translate(0.0F, (1.0F + dropPx + clear) / 16.0F, WingPose.zOffset(open) / 16.0F);

      for (int side = 0; side < 2; side++) {
         pose.pushPose();
         if (side == 1) {
            pose.scale(-1.0F, 1.0F, 1.0F);
         }

         pose.translate(0.21875F, 0.0F, 0.0F);
         pose.mulPose(Axis.YP.rotationDegrees(-sweep));
         pose.mulPose(Axis.ZP.rotationDegrees(drop));
         pose.translate(0.0F, -w.anchorY * unit, 0.0F);

         for (int seg = 0; seg < w.base.length; seg++) {
            if (seg > 0) {
               pose.translate((w.start[seg] - w.start[seg - 1]) * unit, 0.0F, 0.0F);
               pose.mulPose(Axis.YP.rotationDegrees(-bend * (seg == 1 ? 0.45F : 0.6F)));
            }

            VoxelModel b = w.base[seg];
            VoxelModel g = w.glow[seg];
            if (b.quadCount() > 0) {
               SUBMITTED[Catalog.Category.WINGS.ordinal()] += b.quadCount();
               out.submitCustomGeometry(pose, type(), (p, vc) -> b.render(p, vc, light, overlay, unit, unitZ, 1.0F));
            }

            if (g.quadCount() > 0) {
               SUBMITTED[Catalog.Category.WINGS.ordinal()] += g.quadCount();
               out.submitCustomGeometry(pose, type(), (p, vc) -> g.render(p, vc, 15728880, overlay, unit, unitZ, 1.0F));
            }
         }

         pose.popPose();
      }

      pose.popPose();
   }

   private void cape(PoseStack pose, SubmitNodeCollector out, int light, int overlay, AvatarRenderState s, Designs.Cape c, String capeStyle) {
      pose.pushPose();
      ((PlayerModel)this.getParentModel()).body.translateAndRotate(pose);
      pose.translate(0.0F, 0.0F, 0.128125F + (s.isCrouching ? 0.08F : 0.0F));
      boolean preview = s.id == -735412;
      boolean own = !preview && remote(s) == null;
      if (own) {
         CapeSway.update(s.ageInTicks);
      }

      float lift = own
         ? CapeSway.lift()
         : (preview ? CapeSway.previewLift(s.ageInTicks) : 6.0F + s.capeLean / 2.0F + s.capeFlap + (s.isCrouching ? 20.0F : 0.0F));
      pose.mulPose(Axis.XP.rotationDegrees(lift));
      pose.mulPose(Axis.ZP.rotationDegrees(own ? CapeSway.side() : (preview ? 0.0F : s.capeLean2 / 2.0F)));
      if (FlatCape.has(capeStyle)) {
         SUBMITTED[Catalog.Category.CAPES.ordinal()] += 6L;
         out.submitCustomGeometry(pose, type(FlatCape.texture(capeStyle)), (p, vc) -> FlatCape.render(p, vc, light, overlay, false));
         if (FlatCape.hasGlow(capeStyle)) {
            out.submitCustomGeometry(pose, glowType(FlatCape.glow(capeStyle)), (p, vc) -> FlatCape.render(p, vc, 15728880, overlay, true));
         }
      } else {
         draw(pose, out, c.model, light, overlay, c.unit, Catalog.Category.CAPES);
         draw(pose, out, c.glow, 15728880, overlay, c.unit, Catalog.Category.CAPES);
      }

      pose.popPose();
   }

   private void hat(PoseStack pose, SubmitNodeCollector out, int light, int overlay, AvatarRenderState s, String id, float t) {
      pose.pushPose();
      ((PlayerModel)this.getParentModel()).head.translateAndRotate(pose);
      if (mesh(pose, out, light, overlay, id, Catalog.Category.HATS, t, "idle", null, 0.0F)) {
         pose.popPose();
         return;
      }

      for (Hats.Part part : Models.hat(id).parts) {
         pose.pushPose();
         float u = 0.03125F;
         switch (part.anim) {
            case 1:
               pose.translate(part.px * u, 0.0F, part.pz * u);
               pose.mulPose(Axis.YP.rotation(t * 0.55F));
               pose.translate(-part.px * u, 0.0F, -part.pz * u);
               break;
            case 2:
               double a = t * 0.05;
               pose.translate((float)Math.cos(a) * 15.0F * u, (-21.0F + (float)Math.sin(t * 0.09F) * 1.5F) * u, (float)Math.sin(a) * 15.0F * u);
               pose.mulPose(Axis.YP.rotation((float)(-a * 2.0)));
               break;
            case 3:
               pose.translate(0.0F, (float)Math.sin(t * 0.08F) * 1.2F * u, 0.0F);
         }

         draw(pose, out, part.model, part.glow ? 15728880 : light, overlay, u, Catalog.Category.HATS);
         pose.popPose();
      }

      pose.popPose();
   }

   private void companion(PoseStack pose, SubmitNodeCollector out, int light, int overlay, String id, float t0, boolean preview) {
      float sleep = 0.0F;
      float hop = 0.0F;
      float spin = 0.0F;
      float recoil = 0.0F;
      float trail = 0.0F;
      float move = 0.0F;
      float vy = 0.0F;
      if (!preview) {
         PetMood.update();
         sleep = PetMood.sleep();
         hop = PetMood.cheerHop() + PetMood.trickDance();
         spin = PetMood.hurtSpin() + PetMood.trickSpin();
         recoil = PetMood.hurtRecoil();
         trail = CapeSway.trail();
         move = PetMood.move();
         vy = PetMood.vy();
      }

      float t = preview ? t0 : PetMood.clock();
      Companions.Companion c = Models.companion(id);
      float u = 0.0390625F;
      pose.pushPose();
      float bob = (float)Math.sin(t * (0.08F + 0.06F * move)) * 0.06F * (1.0F - 0.6F * sleep);
      pose.mulPose(Axis.YP.rotationDegrees(trail));
      MeshModel gm = MeshModel.of(id);
      boolean ground = gm != null && gm.ground > 0.0F;
      // walking pets stand on the ground beside your feet (1.5 blocks below the model origin) instead of hovering
      // flyers drift back and trail behind jumps and falls a little, so they feel like they follow you
      float trailY = ground ? 0.0F : -vy * 0.25F;
      pose.translate(-0.78F, ground ? 1.5F - gm.ground * gm.scale / 16.0F - hop : -0.5F + bob + 0.2F * sleep - hop + trailY, 0.12F + recoil + (ground ? 0.0F : 0.18F * move));
      pose.mulPose(Axis.YP.rotationDegrees((float)Math.sin(t * 0.03F) * 18.0F * (1.0F - sleep) * (1.0F - 0.7F * move) + spin));
      if (!preview) {
         pose.mulPose(Axis.XP.rotationDegrees(PetMood.trickBow()));
      }

      if (!ground) {
         pose.mulPose(Axis.XP.rotationDegrees(-14.0F * move + 10.0F * vy));
         pose.mulPose(Axis.ZP.rotationDegrees((float)Math.sin(t * 0.05F) * 4.0F + 22.0F * sleep));
      }
      // shortcut: walkers are listed by id; give them a separate "walk" animation if more walking pets are added
      boolean walker = !preview && (id.equals("pet_slime") || id.equals("pet_winter_reindeer"));
      float rest = walker ? Math.max(sleep, 1.0F - Math.min(1.0F, move * 3.0F)) : sleep;
      if (mesh(pose, out, light, overlay, id, Catalog.Category.COMPANIONS, t, "idle", "sleep", rest)) {
         pose.popPose();
         return;
      }

      for (Companions.Part part : c.parts) {
         pose.pushPose();
         switch (part.anim) {
            case 1:
               pose.translate(part.px * u, 0.0F, part.pz * u);
               pose.mulPose(Axis.YP.rotation(t * 0.12F));
               pose.translate(-part.px * u, 0.0F, -part.pz * u);
            case 2:
            default:
               break;
            case 3:
               pose.translate(0.0F, (float)Math.abs(Math.sin(t * 0.15F)) * -2.5F * u, 0.0F);
               break;
            case 4:
               float angle = (float)Math.sin(t * 0.45F * c.flapSpeed) * 35.0F * (part.px < 0.0F ? 1.0F : -1.0F);
               pose.translate(part.px * u, part.py * u, 0.0F);
               pose.mulPose(Axis.ZP.rotationDegrees(angle));
               pose.translate(-part.px * u, -part.py * u, 0.0F);
         }

         draw(pose, out, part.model, part.glow ? 15728880 : light, overlay, u, Catalog.Category.COMPANIONS);
         pose.popPose();
      }

      pose.popPose();
   }

   private static String motion(String id) {
      RemoteContent.Aura r = RemoteContent.aura(id);
      return r != null ? r.motion() : id;
   }

   public static int auraCount(String id) {
      RemoteContent.Aura r = RemoteContent.aura(id);
      if (r != null) {
         return r.count();
      } else {
         return switch (id) {
            case "petals" -> 22;
            case "frost_motes" -> 20;
            case "embers" -> 26;
            case "fireflies" -> 14;
            case "hearts" -> 16;
            case "rainbow" -> 28;
            case "void_rift" -> 30;
            case "bubbles" -> 16;
            case "notes" -> 12;
            default -> 22;
         };
      }
   }

   public static int[] auraColors(String id) {
      RemoteContent.Aura r = RemoteContent.aura(id);
      if (r != null) {
         return r.colors();
      } else {
         return switch (id) {
            case "petals" -> new int[]{-28728, -18212, -36944};
            case "frost_motes" -> new int[]{-4201217, -1640705, -7420417};
            case "embers" -> new int[]{-11654, -24765, -1550038};
            case "fireflies" -> new int[]{-2556054, -3462};
            case "hearts" -> new int[]{-45702, -28752, -53666};
            case "rainbow" -> new int[]{-45715, -24765, -8054, -13703779, -12737025, -4745985};
            case "void_rift" -> new int[]{-8635649, -14021030, -1648385, -11919712};
            case "bubbles" -> new int[]{-4199937, -1640705, -2701057};
            case "notes" -> new int[]{-45715, -12737025, -13703779, -14249};
            default -> new int[]{-1, -2503425, -8054};
         };
      }
   }

   private void aura(PoseStack pose, SubmitNodeCollector out, String id, float t, int overlay) {
      int n = auraCount(id);
      int[] colors = auraColors(id);

      for (int i = 0; i < n; i++) {
         float phase = i * 2.399F;
         String var14 = motion(id);
         float x;
         float y;
         float z;
         float size;
         switch (var14) {
            case "snowfall": {
               float fall = (t * 0.006F + i * 0.113F) % 1.0F;
               float r = 0.5F + i % 4 * 0.16F;
               float a = phase + (float)Math.sin(t * 0.01F + i) * 0.4F;
               x = (float)Math.cos(a) * r + (float)Math.sin(t * 0.04F + i * 1.3F) * 0.1F;
               z = (float)Math.sin(a) * r + (float)Math.cos(t * 0.035F + i) * 0.1F;
               y = -0.9F + fall * 2.6F;
               size = 0.45F + i % 3 * 0.15F;
               break;
            }
            case "twinkle": {
               float a = phase + t * 0.004F;
               float r = 0.55F + i % 3 * 0.17F;
               x = (float)Math.cos(a) * r;
               z = (float)Math.sin(a) * r;
               y = -0.6F + i * 0.37F % 1.0F * 2.0F;
               size = Math.max(0.0F, (float)Math.sin(t * 0.07F + i * 1.9F)) * 1.4F;
               break;
            }
            case "petals": {
               float fall = (t * 0.02F + i * 0.137F) % 1.0F;
               float r = 0.55F + i % 3 * 0.12F;
               x = (float)Math.cos(phase + t * 0.01F) * r + (float)Math.sin(t * 0.05F + i) * 0.08F;
               z = (float)Math.sin(phase + t * 0.01F) * r;
               y = -0.6F + fall * 2.0F;
               size = 1.4F;
               break;
            }
            case "embers": {
               float rise = (t * 0.025F + i * 0.173F) % 1.0F;
               float r = 0.35F + i % 4 * 0.1F;
               x = (float)Math.cos(phase) * r * (1.0F - rise * 0.4F);
               z = (float)Math.sin(phase) * r * (1.0F - rise * 0.4F);
               y = 1.45F - rise * 2.1F;
               size = 1.2F * (1.0F - rise * 0.6F);
               break;
            }
            case "frost_motes": {
               float a = phase + t * 0.015F;
               x = (float)Math.cos(a) * 0.7F;
               z = (float)Math.sin(a) * 0.7F;
               y = -0.2F + (float)Math.sin(t * 0.03F + i) * 0.6F + i % 3 * 0.3F;
               size = 1.3F;
               break;
            }
            case "fireflies":
               x = (float)(Math.sin(t * 0.013F + i * 1.7F) * 0.8F);
               z = (float)(Math.cos(t * 0.011F + i * 2.3F) * 0.8F);
               y = 0.2F + (float)Math.sin(t * 0.02F + i) * 0.7F;
               size = Math.max(0.0F, (float)Math.sin(t * 0.09F + i * 0.9F)) * 1.3F;
               break;
            case "hearts": {
               float rise = (t * 0.012F + i * 0.21F) % 1.0F;
               float r = 0.55F + i % 2 * 0.15F;
               x = (float)Math.cos(phase) * r + (float)Math.sin(t * 0.06F + i) * 0.06F;
               z = (float)Math.sin(phase) * r;
               y = 0.9F - rise * 2.4F;
               size = 1.5F * (float)Math.sin(rise * Math.PI);
               break;
            }
            case "rainbow": {
               float u = (t * 0.006F + (float)i / n) % 1.0F;
               float a = u * 12.566F + t * 0.02F;
               x = (float)Math.cos(a) * 0.65F;
               z = (float)Math.sin(a) * 0.65F;
               y = 1.4F - u * 2.6F;
               size = 1.1F;
               break;
            }
            case "bubbles": {
               float rise = (t * 0.008F + i * 0.0625F) % 1.0F;
               float r = 0.55F + i % 3 * 0.12F;
               x = (float)Math.cos(phase) * r + (float)Math.sin(t * 0.07F + i) * 0.07F;
               z = (float)Math.sin(phase) * r + (float)Math.cos(t * 0.06F + i) * 0.07F;
               y = 1.4F - rise * 2.6F;
               size = 1.3F + i % 3 * 0.35F;
               break;
            }
            case "notes": {
               float a = phase + t * 0.025F;
               x = (float)Math.cos(a) * 0.65F;
               z = (float)Math.sin(a) * 0.65F;
               y = -0.35F - (float)Math.abs(Math.sin(t * 0.12F + i * 0.8F)) * 0.35F;
               size = 1.25F;
               break;
            }
            case "void_rift": {
               float u = (t * 0.01F + i * 0.0331F) % 1.0F;
               float r = 1.1F * (1.0F - u) + 0.15F;
               float a = phase + u * 6.0F;
               x = (float)Math.cos(a) * r;
               z = (float)Math.sin(a) * r;
               y = 0.1F + (float)Math.sin(phase * 3.0F + t * 0.03F) * 0.5F;
               size = 0.6F + 1.2F * (1.0F - u);
               break;
            }
            default: {
               float a = phase + t * 0.04F * (i % 2 == 0 ? 1 : -1);
               float r = 0.6F + i % 3 * 0.1F;
               x = (float)Math.cos(a) * r;
               z = (float)Math.sin(a) * r;
               y = -0.3F + i % 5 * 0.32F;
               size = 0.8F + 0.6F * (float)Math.abs(Math.sin(t * 0.15F + i));
            }
         }

         size *= 1.7F;
         pose.pushPose();
         pose.translate(x, y, z);
         pose.mulPose(Axis.YP.rotation(t * 0.05F + i));
         pose.mulPose(Axis.XP.rotation(t * 0.04F + i));
         pose.translate(-size / 32.0F, -size / 32.0F, -size / 32.0F);
         draw(pose, out, Models.speck(colors[i % colors.length]), 15728880, overlay, size / 16.0F, Catalog.Category.AURAS);
         pose.popPose();
      }
   }
}
