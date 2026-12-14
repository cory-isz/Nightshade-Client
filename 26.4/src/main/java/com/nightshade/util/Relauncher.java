package com.nightshade.util;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class Relauncher {
   private Relauncher() {
   }

   public static void main(String[] args) throws Exception {
      long pid = Long.parseLong(args[0]);
      List<String> command = Files.readAllLines(Path.of(args[1]), StandardCharsets.UTF_8);
      ProcessHandle.of(pid).ifPresent(p -> {
         try {
            p.onExit().get();
         } catch (Exception var2) {
         }
      });
      Thread.sleep(1500L);
      new ProcessBuilder(command).directory(Path.of(args[2]).toFile()).inheritIO().start();
      Files.deleteIfExists(Path.of(args[1]));
   }
}
