package com.nightshade.media;

import org.jetbrains.annotations.Nullable;

public record MediaInfo(
   String title, String artist, String album, boolean playing, long position, long duration, long positionAtMillis, @Nullable String art, String player
) {
   public long positionNow() {
      long p = this.playing ? this.position + (System.currentTimeMillis() - this.positionAtMillis) : this.position;
      return this.duration > 0L ? Math.min(p, this.duration) : p;
   }

   public String key() {
      return this.title + "\u0000" + this.artist + "\u0000" + this.album;
   }
}
