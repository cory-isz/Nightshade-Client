package com.nightshade.module.utility;

import com.nightshade.media.NowPlaying;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.util.EffectProbe;

public final class MediaKeys {
   private MediaKeys() {
   }

   private abstract static class MediaKey extends Module {
      private final String command;

      MediaKey(String name, String description, String command) {
         super(name, description, ModuleCategory.UTILITY);
         this.command = command;
      }

      @Override
      public boolean isToggleable() {
         return false;
      }

      @Override
      public void onAction() {
         NowPlaying.control(this.command);
         EffectProbe.hit(this.getName());
      }
   }

   public static final class Next extends MediaKeys.MediaKey {
      public Next() {
         super("Media Next", "Press to skip to the next song", "next");
      }
   }

   public static final class PlayPause extends MediaKeys.MediaKey {
      public PlayPause() {
         super("Media Play/Pause", "Press to play or pause your music (Spotify and other players)", "playpause");
      }
   }

   public static final class Previous extends MediaKeys.MediaKey {
      public Previous() {
         super("Media Previous", "Press to go back to the previous song", "previous");
      }
   }
}
