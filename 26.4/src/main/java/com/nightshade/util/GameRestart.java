package com.nightshade.util;

import java.lang.ProcessBuilder.Redirect;
import java.lang.ProcessHandle.Info;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.client.Minecraft;

public final class GameRestart {
   private GameRestart() {
   }

   public static Optional<List<String>> currentCommand() {
      Info info = ProcessHandle.current().info();
      Optional<String> exe = info.command();
      Optional<String[]> arguments = info.arguments();
      if (exe.isPresent() && arguments.isPresent() && arguments.get().length > 0) {
         List<String> out = new ArrayList<>();
         out.add(exe.get());
         out.addAll(List.of(arguments.get()));
         return Optional.of(out);
      } else {
         if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
            try {
               Process p = new ProcessBuilder(
                     "powershell.exe",
                     "-NoProfile",
                     "-NonInteractive",
                     "-Command",
                     "[Console]::OutputEncoding=[Text.Encoding]::UTF8; (Get-CimInstance Win32_Process -Filter \"ProcessId="
                        + ProcessHandle.current().pid()
                        + "\").CommandLine"
                  )
                  .redirectErrorStream(true)
                  .start();
               String line = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
               p.waitFor();
               List<String> parsed = parseWindowsCommandLine(line);
               if (parsed.size() > 1) {
                  return Optional.of(parsed);
               }
            } catch (Exception var6) {
            }
         }

         return Optional.empty();
      }
   }

   public static List<String> parseWindowsCommandLine(String line) {
      List<String> args = new ArrayList<>();
      StringBuilder current = new StringBuilder();
      boolean inQuotes = false;
      boolean has = false;
      int i = 0;

      while (i < line.length()) {
         char c = line.charAt(i);
         if (c == '\\') {
            int slashes;
            for (slashes = 0; i < line.length() && line.charAt(i) == '\\'; i++) {
               slashes++;
            }

            if (i < line.length() && line.charAt(i) == '"') {
               current.append("\\".repeat(slashes / 2));
               if (slashes % 2 == 1) {
                  current.append('"');
                  i++;
               }
            } else {
               current.append("\\".repeat(slashes));
            }

            has = true;
         } else if (c == '"') {
            if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
               current.append('"');
               i += 2;
            } else {
               inQuotes = !inQuotes;
               has = true;
               i++;
            }
         } else if (Character.isWhitespace(c) && !inQuotes) {
            if (has) {
               args.add(current.toString());
               current.setLength(0);
               has = false;
            }

            i++;
         } else {
            current.append(c);
            has = true;
            i++;
         }
      }

      if (has) {
         args.add(current.toString());
      }

      return args;
   }

   private static Path ownLocation() throws Exception {
      return Path.of(GameRestart.class.getProtectionDomain().getCodeSource().getLocation().toURI());
   }

   public static boolean restart() {
      try {
         Optional<List<String>> command = currentCommand();
         if (command.isEmpty()) {
            return false;
         } else {
            Path args = Files.createTempFile("nightshade-restart", ".txt");
            Files.write(args, command.get(), StandardCharsets.UTF_8);
            String java = Path.of(
                  System.getProperty("java.home"), "bin", System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win") ? "javaw.exe" : "java"
               )
               .toString();
            new ProcessBuilder(
                  java,
                  "-cp",
                  ownLocation().toString(),
                  Relauncher.class.getName(),
                  Long.toString(ProcessHandle.current().pid()),
                  args.toString(),
                  System.getProperty("user.dir")
               )
               .redirectErrorStream(true)
               .redirectOutput(Redirect.DISCARD)
               .start();
            Log.info("Restarting Minecraft with the same launch command ({} arguments)", command.get().size() - 1);
            Minecraft.getInstance().stop();
            return true;
         }
      } catch (Exception var3) {
         Log.warn("Could not restart Minecraft: {}", var3.getMessage());
         return false;
      }
   }

   public static List<String> jvmArguments() {
      return ManagementFactory.getRuntimeMXBean().getInputArguments();
   }
}
