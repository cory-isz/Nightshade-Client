package com.nightshade.replay;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

public final class ReplayClip {
   public static final int FORMAT = 1;
   private static final Gson GSON = new GsonBuilder().create();
   public int format = 1;
   public String client = "";
   public String server = "";
   public String dimension = "";
   public long recordedAt;
   public String self = "";
   public Map<String, String> names = new LinkedHashMap<>();
   public List<ReplayClip.Frame> frames = new ArrayList<>();

   public double seconds() {
      return this.frames.size() / 20.0;
   }

   public void write(Path file) throws IOException {
      Files.createDirectories(file.getParent());

      try (Writer out = new OutputStreamWriter(new GZIPOutputStream(Files.newOutputStream(file)), StandardCharsets.UTF_8)) {
         GSON.toJson(this, out);
      }
   }

   public static ReplayClip read(Path file) throws IOException {
      ReplayClip var3;
      try (Reader in = new InputStreamReader(new GZIPInputStream(Files.newInputStream(file)), StandardCharsets.UTF_8)) {
         ReplayClip clip = (ReplayClip)GSON.fromJson(in, ReplayClip.class);
         if (clip == null || clip.frames == null) {
            throw new IOException("Not a replay");
         }

         var3 = clip;
      }

      return var3;
   }

   public static final class Frame {
      public List<ReplayClip.Pose> players = new ArrayList<>();
   }

   public static final class Pose {
      public String id;
      public double x;
      public double y;
      public double z;
      public float yaw;
      public float pitch;
      public float head;
      public float body;
      public boolean sneak;
      public boolean swing;
      public int hurt;
      public String main;
      public String off;
      public String[] armor;
   }
}
