package com.nightshade.media;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

final class WindowsMediaSource implements MediaSource {
   private static final String SCRIPT = "param($cmdFile, $artDir)\n$ErrorActionPreference = 'Stop'\n[Console]::OutputEncoding = [Text.Encoding]::UTF8\nAdd-Type -AssemblyName System.Runtime.WindowsRuntime\n$asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]\nfunction Await($op, [Type]$t) { $task = $asTask.MakeGenericMethod($t).Invoke($null, @($op)); $task.Wait(-1) | Out-Null; $task.Result }\nfunction Say($text) { [Console]::Out.WriteLine($text); [Console]::Out.Flush() }\n[void][Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime]\n[void][Windows.Storage.Streams.IRandomAccessStreamWithContentType, Windows.Storage.Streams, ContentType = WindowsRuntime]\n$mgr = Await ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager])\n$lastKey = ''\n$artPath = ''\nwhile ($true) {\n  try {\n    $session = $null\n    foreach ($s in $mgr.GetSessions()) { if ($s.SourceAppUserModelId -like '*Spotify*') { $session = $s } }\n    $spotify = $null -ne $session\n    if ($null -eq $session) { $session = $mgr.GetCurrentSession() }\n    if (Test-Path $cmdFile) {\n      $cmd = (Get-Content $cmdFile -Raw).Trim()\n      Remove-Item $cmdFile -Force\n      if ($null -ne $session) {\n        switch ($cmd) {\n          'next' { [void](Await ($session.TrySkipNextAsync()) ([bool])) }\n          'previous' { [void](Await ($session.TrySkipPreviousAsync()) ([bool])) }\n          default { [void](Await ($session.TryTogglePlayPauseAsync()) ([bool])) }\n        }\n      }\n    }\n    if ($null -eq $session) { Say '{}' } else {\n      $p = Await ($session.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties])\n      $tl = $session.GetTimelineProperties()\n      $playing = $session.GetPlaybackInfo().PlaybackStatus.ToString() -eq 'Playing'\n      $key = \"$($p.Title)|$($p.Artist)|$($p.AlbumTitle)\"\n      if ($key -ne $lastKey) {\n        $lastKey = $key\n        $artPath = ''\n        if ($null -ne $p.Thumbnail) {\n          $stream = Await ($p.Thumbnail.OpenReadAsync()) ([Windows.Storage.Streams.IRandomAccessStreamWithContentType])\n          $file = Join-Path $artDir ('art-' + [Math]::Abs($key.GetHashCode()) + '.img')\n          $net = [System.IO.WindowsRuntimeStreamExtensions]::AsStreamForRead($stream)\n          $fs = [System.IO.File]::Create($file)\n          $net.CopyTo($fs)\n          $fs.Close()\n          $net.Close()\n          $artPath = $file\n        }\n      }\n      $pos = $tl.Position.TotalMilliseconds\n      if ($playing) { $pos += ([DateTimeOffset]::Now - $tl.LastUpdatedTime).TotalMilliseconds }\n      $o = [ordered]@{ title = $p.Title; artist = $p.Artist; album = $p.AlbumTitle; playing = $playing; position = [long]$pos;\n                       duration = [long]$tl.EndTime.TotalMilliseconds; art = $artPath; player = $session.SourceAppUserModelId; spotify = $spotify }\n      Say ($o | ConvertTo-Json -Compress)\n    }\n  } catch {\n    Say ('{\"error\":' + (ConvertTo-Json ([string]$_.Exception.Message)) + '}')\n  }\n  Start-Sleep -Milliseconds 700\n}\n";
   private final Path dir = Files.createTempDirectory("nightshade-media");
   private final Path commandFile = this.dir.resolve("command.txt");
   private Process process;
   private volatile String lastLine;
   private volatile long lastLineAt;

   WindowsMediaSource() throws IOException {
      Path script = this.dir.resolve("now-playing.ps1");
      Files.writeString(
         script,
         "\ufeffparam($cmdFile, $artDir)\n$ErrorActionPreference = 'Stop'\n[Console]::OutputEncoding = [Text.Encoding]::UTF8\nAdd-Type -AssemblyName System.Runtime.WindowsRuntime\n$asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]\nfunction Await($op, [Type]$t) { $task = $asTask.MakeGenericMethod($t).Invoke($null, @($op)); $task.Wait(-1) | Out-Null; $task.Result }\nfunction Say($text) { [Console]::Out.WriteLine($text); [Console]::Out.Flush() }\n[void][Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime]\n[void][Windows.Storage.Streams.IRandomAccessStreamWithContentType, Windows.Storage.Streams, ContentType = WindowsRuntime]\n$mgr = Await ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager])\n$lastKey = ''\n$artPath = ''\nwhile ($true) {\n  try {\n    $session = $null\n    foreach ($s in $mgr.GetSessions()) { if ($s.SourceAppUserModelId -like '*Spotify*') { $session = $s } }\n    $spotify = $null -ne $session\n    if ($null -eq $session) { $session = $mgr.GetCurrentSession() }\n    if (Test-Path $cmdFile) {\n      $cmd = (Get-Content $cmdFile -Raw).Trim()\n      Remove-Item $cmdFile -Force\n      if ($null -ne $session) {\n        switch ($cmd) {\n          'next' { [void](Await ($session.TrySkipNextAsync()) ([bool])) }\n          'previous' { [void](Await ($session.TrySkipPreviousAsync()) ([bool])) }\n          default { [void](Await ($session.TryTogglePlayPauseAsync()) ([bool])) }\n        }\n      }\n    }\n    if ($null -eq $session) { Say '{}' } else {\n      $p = Await ($session.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties])\n      $tl = $session.GetTimelineProperties()\n      $playing = $session.GetPlaybackInfo().PlaybackStatus.ToString() -eq 'Playing'\n      $key = \"$($p.Title)|$($p.Artist)|$($p.AlbumTitle)\"\n      if ($key -ne $lastKey) {\n        $lastKey = $key\n        $artPath = ''\n        if ($null -ne $p.Thumbnail) {\n          $stream = Await ($p.Thumbnail.OpenReadAsync()) ([Windows.Storage.Streams.IRandomAccessStreamWithContentType])\n          $file = Join-Path $artDir ('art-' + [Math]::Abs($key.GetHashCode()) + '.img')\n          $net = [System.IO.WindowsRuntimeStreamExtensions]::AsStreamForRead($stream)\n          $fs = [System.IO.File]::Create($file)\n          $net.CopyTo($fs)\n          $fs.Close()\n          $net.Close()\n          $artPath = $file\n        }\n      }\n      $pos = $tl.Position.TotalMilliseconds\n      if ($playing) { $pos += ([DateTimeOffset]::Now - $tl.LastUpdatedTime).TotalMilliseconds }\n      $o = [ordered]@{ title = $p.Title; artist = $p.Artist; album = $p.AlbumTitle; playing = $playing; position = [long]$pos;\n                       duration = [long]$tl.EndTime.TotalMilliseconds; art = $artPath; player = $session.SourceAppUserModelId; spotify = $spotify }\n      Say ($o | ConvertTo-Json -Compress)\n    }\n  } catch {\n    Say ('{\"error\":' + (ConvertTo-Json ([string]$_.Exception.Message)) + '}')\n  }\n  Start-Sleep -Milliseconds 700\n}\n",
         StandardCharsets.UTF_8
      );
      this.process = new ProcessBuilder(
            "powershell.exe",
            "-NoProfile",
            "-NonInteractive",
            "-ExecutionPolicy",
            "Bypass",
            "-WindowStyle",
            "Hidden",
            "-File",
            script.toString(),
            this.commandFile.toString(),
            this.dir.toString()
         )
         .redirectErrorStream(true)
         .start();
      Thread reader = new Thread(() -> {
         String line;
         try (BufferedReader in = new BufferedReader(new InputStreamReader(this.process.getInputStream(), StandardCharsets.UTF_8))) {
            while ((line = in.readLine()) != null) {
               if (line.startsWith("{")) {
                  this.lastLine = line;
                  this.lastLineAt = System.currentTimeMillis();
               }
            }
         } catch (IOException var6) {
         }
      }, "Nightshade media reader");
      reader.setDaemon(true);
      reader.start();
      Runtime.getRuntime().addShutdownHook(new Thread(this::close));
   }

   @Override
   public MediaInfo poll(boolean spotifyOnly) throws Exception {
      if (this.process != null && this.process.isAlive()) {
         String line = this.lastLine;
         if (line != null && System.currentTimeMillis() - this.lastLineAt <= 10000L) {
            JsonObject o = JsonParser.parseString(line).getAsJsonObject();
            if (o.has("error")) {
               throw new IOException(o.get("error").getAsString());
            } else if (o.has("title") && !o.get("title").getAsString().isBlank()) {
               if (!spotifyOnly || o.has("spotify") && o.get("spotify").getAsBoolean()) {
                  String art = o.has("art") ? o.get("art").getAsString() : "";
                  return new MediaInfo(
                     o.get("title").getAsString(),
                     str(o, "artist"),
                     str(o, "album"),
                     o.has("playing") && o.get("playing").getAsBoolean(),
                     o.has("position") ? o.get("position").getAsLong() : 0L,
                     o.has("duration") ? o.get("duration").getAsLong() : 0L,
                     this.lastLineAt,
                     art.isBlank() ? null : art,
                     str(o, "player")
                  );
               } else {
                  return null;
               }
            } else {
               return null;
            }
         } else {
            return null;
         }
      } else {
         throw new IOException("The Windows media reader stopped");
      }
   }

   private static String str(JsonObject o, String key) {
      return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : "";
   }

   @Override
   public void control(String command) throws Exception {
      Files.writeString(this.commandFile, command, StandardCharsets.UTF_8);
   }

   @Override
   public synchronized void close() {
      if (this.process != null) {
         this.process.destroy();
         this.process = null;
      }
   }
}
