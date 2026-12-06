package com.nightshade.cosmetic;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A modelled cosmetic: a Bedrock geometry file (what Blockbench exports as "Bedrock Entity") with a texture and
 * keyframe animations, drawn like a vanilla entity model. Files live in assets/nightshade/cosmetic_models/<id>.json
 * and textures in assets/nightshade/textures/cosmetic/model/<id>.png. Bones whose name starts with "glow" are drawn
 * full bright in a second pass.
 */
public final class MeshModel {
   private static final Map<String, MeshModel> CACHE = new HashMap<>();
   private static final MeshModel NONE = new MeshModel();

   public final String id;
   public final float scale;
   /** Pixels from the model's origin down to its feet; above 0 means the pet walks on the ground. */
   public final float ground;
   public final boolean hasGlow;
   final List<Bone> bones = new ArrayList<>();
   final Map<String, Anim> anims = new HashMap<>();

   private MeshModel() {
      this.id = "";
      this.scale = 1.0F;
      this.ground = 0.0F;
      this.hasGlow = false;
   }

   private MeshModel(String id, JsonObject root) {
      this.id = id;
      JsonObject geo = root.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
      JsonObject desc = geo.getAsJsonObject("description");
      float texW = desc.get("texture_width").getAsFloat();
      float texH = desc.get("texture_height").getAsFloat();
      JsonObject ns = root.has("nightshade") ? root.getAsJsonObject("nightshade") : new JsonObject();
      float[] origin = ns.has("origin") ? vec(ns.get("origin")) : new float[]{0.0F, 24.0F, 0.0F};
      this.scale = ns.has("scale") ? ns.get("scale").getAsFloat() : 1.0F;
      this.ground = ns.has("ground") ? ns.get("ground").getAsFloat() : 0.0F;
      Map<String, Integer> index = new HashMap<>();
      Map<String, float[]> pivots = new HashMap<>();
      boolean glow = false;

      for (JsonElement e : geo.getAsJsonArray("bones")) {
         JsonObject b = e.getAsJsonObject();
         String name = b.get("name").getAsString();
         String parent = b.has("parent") ? b.get("parent").getAsString() : null;
         float[] pivot = b.has("pivot") ? vec(b.get("pivot")) : new float[3];
         // Bedrock files are y-up from the feet; vanilla model space is y-down from the parent's pivot (same as Blockbench's
         // own Java export: x and rotations carry over, y flips)
         float[] ref = parent != null && pivots.containsKey(parent) ? pivots.get(parent) : origin;
         Bone bone = new Bone();
         bone.name = name;
         bone.parent = parent != null && index.containsKey(parent) ? index.get(parent) : -1;
         bone.ox = pivot[0] - ref[0];
         bone.oy = ref[1] - pivot[1];
         bone.oz = pivot[2] - ref[2];
         float[] rot = b.has("rotation") ? vec(b.get("rotation")) : new float[3];
         bone.rx = (float)Math.toRadians(rot[0]);
         bone.ry = (float)Math.toRadians(rot[1]);
         bone.rz = (float)Math.toRadians(rot[2]);
         bone.glow = name.startsWith("glow");
         glow |= bone.glow;
         List<float[]> quads = new ArrayList<>();
         if (b.has("cubes")) {
            for (JsonElement c : b.getAsJsonArray("cubes")) {
               cube(c.getAsJsonObject(), pivot, texW, texH, quads);
            }
         }

         List<Integer> tints = new ArrayList<>();
         if (b.has("nightshade_quads")) {
            // free-form polygons (Blockbench meshes, see tools/models/meshwings.py); drawn from both sides so thin
            // shells and open sheets never lose a face to back-face culling
            for (int i = 0; i < quads.size(); i++) {
               tints.add(-1);
            }

            for (JsonElement poly : b.getAsJsonArray("nightshade_quads")) {
               float[] r = vec(poly);
               int tint = r.length > 20 ? 0xFF000000 | (int)r[20] : -1;
               if (polygon(r, pivot, false, quads)) {
                  polygon(r, pivot, true, quads);
                  tints.add(tint);
                  tints.add(tint);
               }
            }
         }

         bone.quads = quads.toArray(new float[0][]);
         if (!tints.isEmpty()) {
            bone.tints = tints.stream().mapToInt(Integer::intValue).toArray();
         }
         index.put(name, this.bones.size());
         pivots.put(name, pivot);
         this.bones.add(bone);
      }

      this.hasGlow = glow;
      if (root.has("animations")) {
         for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("animations").entrySet()) {
            String key = e.getKey();
            this.anims.put(key.substring(key.lastIndexOf('.') + 1), new Anim(e.getValue().getAsJsonObject(), index));
         }
      }
   }

   /** The modelled version of a cosmetic, or null when it only has the classic voxel model. */
   public static MeshModel of(String id) {
      MeshModel m = CACHE.computeIfAbsent(id, MeshModel::load);
      return m == NONE ? null : m;
   }

   private static MeshModel load(String id) {
      if (!id.matches("[a-z0-9_]+")) {
         return NONE;
      }

      try (InputStream in = MeshModel.class.getResourceAsStream("/assets/nightshade/cosmetic_models/" + id + ".json")) {
         if (in == null) {
            return NONE;
         }

         return new MeshModel(id, JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject());
      } catch (Exception e) {
         return NONE;
      }
   }

   public boolean has(String anim) {
      return this.anims.containsKey(anim);
   }

   /**
    * Draws one pass. Animation "a" plays at weight 1-blend and "b" at blend (either may be null); time is in seconds.
    */
   public void render(Pose base, VertexConsumer vc, int light, int overlay, boolean glowPass, float time, String a, String b, float blend) {
      Anim animA = a == null ? null : this.anims.get(a);
      Anim animB = b == null ? null : this.anims.get(b);
      int n = this.bones.size();
      Matrix4f[] world = new Matrix4f[n];
      float[] ch = new float[6];
      float[] chB = new float[6];
      Vector3f p = new Vector3f();
      Vector3f nrm = new Vector3f();
      float unit = this.scale / 16.0F;

      for (int i = 0; i < n; i++) {
         Bone bone = this.bones.get(i);
         java.util.Arrays.fill(ch, 0.0F);
         if (animA != null) {
            animA.sample(i, time, ch);
         }

         if (animB != null || b != null && blend > 0.0F) {
            // a missing second animation blends towards the rest pose
            java.util.Arrays.fill(chB, 0.0F);
            if (animB != null) {
               animB.sample(i, time, chB);
            }

            for (int k = 0; k < 6; k++) {
               ch[k] = ch[k] * (1.0F - blend) + chB[k] * blend;
            }
         }

         Matrix4f m = bone.parent >= 0 ? new Matrix4f(world[bone.parent]) : new Matrix4f();
         m.translate(bone.ox + ch[3], bone.oy - ch[4], bone.oz + ch[5]);
         m.rotateZYX(bone.rz + (float)Math.toRadians(ch[2]), bone.ry + (float)Math.toRadians(ch[1]), bone.rx + (float)Math.toRadians(ch[0]));
         world[i] = m;
         if (bone.glow != glowPass || bone.quads.length == 0) {
            continue;
         }

         Matrix3f normal = new Matrix3f(m).invert().transpose();

         for (int qi = 0; qi < bone.quads.length; qi++) {
            float[] q = bone.quads[qi];
            int color = bone.tints == null ? -1 : bone.tints[qi];
            normal.transform(nrm.set(q[20], q[21], q[22])).normalize();

            for (int v = 0; v < 4; v++) {
               int o = v * 5;
               m.transformPosition(p.set(q[o], q[o + 1], q[o + 2]));
               vc.addVertex(base, p.x * unit, p.y * unit, p.z * unit)
                  .setColor(color)
                  .setUv(q[o + 3], q[o + 4])
                  .setOverlay(overlay)
                  .setLight(light)
                  .setNormal(base, nrm.x, nrm.y, nrm.z);
            }
         }
      }
   }

   /** Bakes one Bedrock cube into vanilla-style quads (same face layout and UVs as a vanilla ModelPart cube). */
   private static void cube(JsonObject c, float[] bonePivot, float texW, float texH, List<float[]> out) {
      float[] o = vec(c.get("origin"));
      float[] s = vec(c.get("size"));
      float g = c.has("inflate") ? c.get("inflate").getAsFloat() : 0.0F;
      boolean mirror = c.has("mirror") && c.get("mirror").getAsBoolean();
      // vanilla space relative to the bone pivot: y flipped
      float x0 = o[0] - bonePivot[0] - g;
      float x1 = o[0] + s[0] - bonePivot[0] + g;
      float y0 = bonePivot[1] - (o[1] + s[1]) - g;
      float y1 = bonePivot[1] - o[1] + g;
      float z0 = o[2] - bonePivot[2] - g;
      float z1 = o[2] + s[2] - bonePivot[2] + g;
      if (mirror) {
         float t = x1;
         x1 = x0;
         x0 = t;
      }

      float[][] t = {{x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0}};
      float[][] l = {{x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}};
      Matrix4f rot = null;
      if (c.has("rotation")) {
         float[] r = vec(c.get("rotation"));
         float[] cp = c.has("pivot") ? vec(c.get("pivot")) : new float[]{o[0] + s[0] / 2, o[1] + s[1] / 2, o[2] + s[2] / 2};
         float px = cp[0] - bonePivot[0];
         float py = bonePivot[1] - cp[1];
         float pz = cp[2] - bonePivot[2];
         rot = new Matrix4f()
            .translate(px, py, pz)
            .rotateZYX((float)Math.toRadians(r[2]), (float)Math.toRadians(r[1]), (float)Math.toRadians(r[0]))
            .translate(-px, -py, -pz);
      }

      JsonElement uv = c.get("uv");
      if (uv != null && uv.isJsonObject()) {
         // Blockbench names the faces in its own (x-mirrored) space: "east" lands on the -x side here
         JsonObject f = uv.getAsJsonObject();
         face(out, f, "up", new float[][]{l[1], l[0], t[0], t[1]}, 0, -1, 0, texW, texH, rot);
         face(out, f, "down", new float[][]{t[2], t[3], l[3], l[2]}, 0, 1, 0, texW, texH, rot);
         face(out, f, "east", new float[][]{t[0], l[0], l[3], t[3]}, -1, 0, 0, texW, texH, rot);
         face(out, f, "north", new float[][]{t[1], t[0], t[3], t[2]}, 0, 0, -1, texW, texH, rot);
         face(out, f, "west", new float[][]{l[1], t[1], t[2], l[2]}, 1, 0, 0, texW, texH, rot);
         face(out, f, "south", new float[][]{l[0], l[1], l[2], l[3]}, 0, 0, 1, texW, texH, rot);
         return;
      }

      float[] uv0 = uv != null ? vec(uv) : new float[2];
      float w = (float)Math.floor(s[0]);
      float h = (float)Math.floor(s[1]);
      float d = (float)Math.floor(s[2]);
      float u0 = uv0[0];
      float u1 = u0 + d;
      float u2 = u1 + w;
      float u22 = u2 + w;
      float u3 = u2 + d;
      float u4 = u3 + w;
      float v0 = uv0[1];
      float v1 = v0 + d;
      float v2 = v1 + h;
      // vanilla's DOWN face is the visual top in y-down space, and so on: same order and UVs as ModelPart.Cube
      quad(out, new float[][]{l[1], l[0], t[0], t[1]}, u1, v0, u2, v1, 0, -1, 0, mirror, texW, texH, rot);
      quad(out, new float[][]{t[2], t[3], l[3], l[2]}, u2, v1, u22, v0, 0, 1, 0, mirror, texW, texH, rot);
      quad(out, new float[][]{t[0], l[0], l[3], t[3]}, u0, v1, u1, v2, -1, 0, 0, mirror, texW, texH, rot);
      quad(out, new float[][]{t[1], t[0], t[3], t[2]}, u1, v1, u2, v2, 0, 0, -1, mirror, texW, texH, rot);
      quad(out, new float[][]{l[1], t[1], t[2], l[2]}, u2, v1, u3, v2, 1, 0, 0, mirror, texW, texH, rot);
      quad(out, new float[][]{l[0], l[1], l[2], l[3]}, u3, v1, u4, v2, 0, 0, 1, mirror, texW, texH, rot);
   }

   /** One mesh polygon: Bedrock pixels and 0..1 texture coordinates per corner, turned into this bone's y-down space. */
   private static boolean polygon(float[] r, float[] bonePivot, boolean flip, List<float[]> out) {
      float[] q = new float[23];
      for (int i = 0; i < 4; i++) {
         int s = (flip ? 3 - i : i) * 5;
         q[i * 5] = r[s] - bonePivot[0];
         q[i * 5 + 1] = bonePivot[1] - r[s + 1];
         q[i * 5 + 2] = r[s + 2] - bonePivot[2];
         q[i * 5 + 3] = r[s + 3];
         q[i * 5 + 4] = r[s + 4];
      }

      // Newell's normal, so a slightly bent quad (or a triangle with a repeated corner) still faces the right way
      float nx = 0.0F, ny = 0.0F, nz = 0.0F;
      for (int i = 0; i < 4; i++) {
         int a = i * 5, b = (i + 1) % 4 * 5;
         nx += (q[a + 1] - q[b + 1]) * (q[a + 2] + q[b + 2]);
         ny += (q[a + 2] - q[b + 2]) * (q[a] + q[b]);
         nz += (q[a] - q[b]) * (q[a + 1] + q[b + 1]);
      }

      float len = (float)Math.sqrt(nx * nx + ny * ny + nz * nz);
      if (len < 1.0E-6F) {
         return false;
      }

      q[20] = nx / len;
      q[21] = ny / len;
      q[22] = nz / len;
      out.add(q);
      return true;
   }

   private static void face(List<float[]> out, JsonObject faces, String name, float[][] v, float nx, float ny, float nz, float texW, float texH, Matrix4f rot) {
      if (!faces.has(name)) {
         return;
      }

      JsonObject f = faces.getAsJsonObject(name);
      float[] uv = vec(f.get("uv"));
      float[] size = f.has("uv_size") ? vec(f.get("uv_size")) : new float[]{0, 0};
      quad(out, v, uv[0], uv[1], uv[0] + size[0], uv[1] + size[1], nx, ny, nz, false, texW, texH, rot);
   }

   private static void quad(List<float[]> out, float[][] v, float u0, float v0, float u1, float v1, float nx, float ny, float nz, boolean mirror,
                            float texW, float texH, Matrix4f rot) {
      // same corner order as vanilla's Polygon: (u1,v0) (u0,v0) (u0,v1) (u1,v1)
      float[][] uv = {{u1, v0}, {u0, v0}, {u0, v1}, {u1, v1}};
      float[] q = new float[23];

      for (int i = 0; i < 4; i++) {
         int src = mirror ? 3 - i : i;
         Vector3f p = new Vector3f(v[src][0], v[src][1], v[src][2]);
         if (rot != null) {
            rot.transformPosition(p);
         }

         q[i * 5] = p.x;
         q[i * 5 + 1] = p.y;
         q[i * 5 + 2] = p.z;
         q[i * 5 + 3] = uv[i][0] / texW;
         q[i * 5 + 4] = uv[i][1] / texH;
      }

      Vector3f n = new Vector3f(mirror ? -nx : nx, ny, nz);
      if (rot != null) {
         rot.transformDirection(n);
      }

      q[20] = n.x;
      q[21] = n.y;
      q[22] = n.z;
      out.add(q);
   }

   static float[] vec(JsonElement e) {
      if (e.isJsonPrimitive()) {
         float f = e.getAsFloat();
         return new float[]{f, f, f};
      }

      JsonArray a = e.getAsJsonArray();
      float[] r = new float[a.size()];

      for (int i = 0; i < r.length; i++) {
         r[i] = a.get(i).getAsFloat();
      }

      return r;
   }

   static final class Bone {
      String name;
      int parent;
      float ox;
      float oy;
      float oz;
      float rx;
      float ry;
      float rz;
      boolean glow;
      float[][] quads;
      /** Per-quad vertex colour (ARGB), or null when every quad is untinted. */
      int[] tints;
   }

   /** Bedrock keyframe animation: per bone rotation and position channels, linear or smooth between keys. */
   static final class Anim {
      final float length;
      final boolean loop;
      final Map<Integer, Track[]> tracks = new HashMap<>();

      Anim(JsonObject a, Map<String, Integer> bones) {
         this.loop = a.has("loop") && (a.get("loop").isJsonPrimitive() && (a.get("loop").getAsJsonPrimitive().isBoolean()
            ? a.get("loop").getAsBoolean() : "loop".equals(a.get("loop").getAsString())));
         float len = a.has("animation_length") ? a.get("animation_length").getAsFloat() : 0.0F;
         if (a.has("bones")) {
            for (Map.Entry<String, JsonElement> e : a.getAsJsonObject("bones").entrySet()) {
               Integer idx = bones.get(e.getKey());
               if (idx == null) {
                  continue;
               }

               JsonObject b = e.getValue().getAsJsonObject();
               Track rot = b.has("rotation") ? new Track(b.get("rotation")) : null;
               Track pos = b.has("position") ? new Track(b.get("position")) : null;
               this.tracks.put(idx, new Track[]{rot, pos});
               len = Math.max(len, Math.max(rot == null ? 0 : rot.end(), pos == null ? 0 : pos.end()));
            }
         }

         this.length = len;
      }

      void sample(int bone, float time, float[] out) {
         Track[] t = this.tracks.get(bone);
         if (t == null) {
            return;
         }

         float at = this.length <= 0 ? 0 : (this.loop ? time % this.length : Math.min(time, this.length));
         if (t[0] != null) {
            t[0].sample(at, out, 0, this.loop);
         }

         if (t[1] != null) {
            t[1].sample(at, out, 3, this.loop);
         }
      }
   }

   static final class Track {
      final float[] times;
      final float[][] values;
      final boolean[] smooth;

      Track(JsonElement e) {
         if (!e.isJsonObject() || e.getAsJsonObject().has("post") || e.getAsJsonObject().has("pre")) {
            this.times = new float[]{0};
            this.values = new float[][]{key(e)};
            this.smooth = new boolean[]{false};
            return;
         }

         List<Map.Entry<String, JsonElement>> keys = new ArrayList<>(e.getAsJsonObject().entrySet());
         keys.sort((x, y) -> Float.compare(Float.parseFloat(x.getKey()), Float.parseFloat(y.getKey())));
         this.times = new float[keys.size()];
         this.values = new float[keys.size()][];
         this.smooth = new boolean[keys.size()];

         for (int i = 0; i < keys.size(); i++) {
            this.times[i] = Float.parseFloat(keys.get(i).getKey());
            JsonElement v = keys.get(i).getValue();
            this.values[i] = key(v);
            this.smooth[i] = v.isJsonObject() && v.getAsJsonObject().has("lerp_mode") && !"linear".equals(v.getAsJsonObject().get("lerp_mode").getAsString());
         }
      }

      private static float[] key(JsonElement v) {
         if (v.isJsonObject()) {
            JsonObject o = v.getAsJsonObject();
            v = o.has("post") ? o.get("post") : o.get("pre");
            if (v.isJsonObject()) {
               v = v.getAsJsonObject().get("vector");
            }
         }

         float[] r = vec(v);
         return r.length >= 3 ? r : new float[]{r[0], r[0], r[0]};
      }

      float end() {
         return this.times[this.times.length - 1];
      }

      void sample(float t, float[] out, int at, boolean loop) {
         int n = this.times.length;
         if (n == 1 || t <= this.times[0]) {
            add(out, at, this.values[0], this.values[0], 0);
            return;
         }

         for (int i = 1; i < n; i++) {
            if (t <= this.times[i]) {
               float f = (t - this.times[i - 1]) / Math.max(1.0E-4F, this.times[i] - this.times[i - 1]);
               if (this.smooth[i - 1] || this.smooth[i]) {
                  // Catmull-Rom through the neighbouring keys, wrapping round on loops, the same as Blockbench
                  float[] p0 = i >= 2 ? this.values[i - 2] : (loop && n >= 3 ? this.values[n - 2] : this.values[i - 1]);
                  float[] p3 = i + 1 < n ? this.values[i + 1] : (loop && n >= 3 ? this.values[1] : this.values[i]);
                  float[] p1 = this.values[i - 1];
                  float[] p2 = this.values[i];
                  float f2 = f * f;
                  float f3 = f2 * f;

                  for (int k = 0; k < 3; k++) {
                     out[at + k] += 0.5F * (2 * p1[k] + (-p0[k] + p2[k]) * f + (2 * p0[k] - 5 * p1[k] + 4 * p2[k] - p3[k]) * f2
                        + (-p0[k] + 3 * p1[k] - 3 * p2[k] + p3[k]) * f3);
                  }

                  return;
               }

               add(out, at, this.values[i - 1], this.values[i], f);
               return;
            }
         }

         add(out, at, this.values[n - 1], this.values[n - 1], 0);
      }

      private static void add(float[] out, int at, float[] a, float[] b, float f) {
         for (int k = 0; k < 3; k++) {
            out[at + k] += a[k] + (b[k] - a[k]) * f;
         }
      }
   }
}
