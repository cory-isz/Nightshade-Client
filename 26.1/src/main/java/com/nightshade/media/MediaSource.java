package com.nightshade.media;

import org.jetbrains.annotations.Nullable;

public interface MediaSource extends AutoCloseable {
   @Nullable
   MediaInfo poll(boolean var1) throws Exception;

   void control(String var1) throws Exception;

   @Override
   default void close() {
   }
}
