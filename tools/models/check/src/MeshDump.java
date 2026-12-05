import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.nightshade.cosmetic.MeshModel;

/** Prints every vertex MeshModel draws (pixels, then texture u v): MeshDump <id> <time> [anim]. */
public class MeshDump {
   public static void main(String[] a) {
      MeshModel m = MeshModel.of(a[0]);
      StringBuilder sb = new StringBuilder("[");
      VertexConsumer rec = new VertexConsumer() {
         public VertexConsumer addVertex(PoseStack.Pose p, float x, float y, float z) {
            sb.append(sb.length() > 1 ? "]," : "").append(String.format("[%.4f,%.4f,%.4f", x * 16 / m.scale, y * 16 / m.scale, z * 16 / m.scale));
            return this;
         }

         public VertexConsumer setUv(float u, float v) {
            sb.append(String.format(",%.5f,%.5f", u, v));
            return this;
         }
      };
      String anim = a.length > 2 ? a[2] : null;
      for (boolean glow : new boolean[]{false, true}) {
         m.render(new PoseStack.Pose(), rec, 0, 0, glow, Float.parseFloat(a[1]), anim, null, 0);
      }
      System.out.println(sb.append(sb.length() > 1 ? "]]" : "]"));
   }
}
