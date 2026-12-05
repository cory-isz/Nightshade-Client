package com.nightshade.mods;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

public record ModEntry(
   String id,
   String name,
   String version,
   String description,
   List<String> authors,
   List<String> licenses,
   Map<String, String> contact,
   String environment,
   @Nullable String iconPath,
   @Nullable Path jar,
   boolean loaded,
   boolean builtin,
   boolean library,
   ModEntry.State state,
   List<String> dependents
) {
   public boolean editable() {
      return this.jar != null && !this.builtin && !this.library && !"nightshade".equals(this.id);
   }

   public static enum State {
      ENABLED("Enabled", -10754917),
      DISABLED("Disabled", -7696477),
      PENDING_DISABLE("Disabled after restart", -14249),
      PENDING_ENABLE("Enabled after restart", -14249),
      PENDING_DELETE("Deleted after restart", -41862);

      private final String label;
      private final int color;

      private State(String label, int color) {
         this.label = label;
         this.color = color;
      }

      public String label() {
         return this.label;
      }

      public int color() {
         return this.color;
      }
   }
}
