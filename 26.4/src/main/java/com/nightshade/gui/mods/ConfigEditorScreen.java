package com.nightshade.gui.mods;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.mojang.blaze3d.Blaze3D;
import com.nightshade.gui.menu.NsMenuScreen;
import com.nightshade.gui.widget.NsButton;
import com.nightshade.module.interfaces.Notifications;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import com.nightshade.util.Log;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class ConfigEditorScreen extends NsMenuScreen {
   private static final int MAX_BYTES = 524288;
   private final Screen parent;
   private final Path file;
   private final String displayName;
   private MultiLineEditBox editor;
   private String original = "";
   private String loadError;
   private String status = "";
   private int statusColor = Theme.TEXT_DIM;
   private final NsButton save = new NsButton("Save", NsButton.Style.PRIMARY, this::save);
   private final NsButton revert = new NsButton("Revert", NsButton.Style.SECONDARY, this::revert);
   private final NsButton openExternal = new NsButton("Open externally", NsButton.Style.GHOST, this::openExternally);
   private final NsButton back = new NsButton("Back", NsButton.Style.SECONDARY, this::onClose);
   private int winX;
   private int winY;
   private int winW;
   private int winH;

   public ConfigEditorScreen(Screen parent, Path file) {
      super(Component.literal("Edit config"));
      this.parent = parent;
      this.file = file;
      this.displayName = FabricLoader.getInstance().getConfigDir().relativize(file).toString().replace('\\', '/');

      try {
         if (Files.size(file) > 524288L) {
            this.loadError = "File is larger than 512 KB - use 'Open externally'.";
         } else {
            this.original = Files.readString(file, StandardCharsets.UTF_8).replace("\r\n", "\n").replace("\t", "    ");
         }
      } catch (IOException var4) {
         this.loadError = "Could not read file: " + var4.getMessage();
      }
   }

   protected void init() {
      this.layout();
      this.editor = MultiLineEditBox.builder()
         .setX(this.winX + 12)
         .setY(this.winY + 34)
         .setPlaceholder(Component.literal(""))
         .setTextColor(-1906960)
         .build(this.font, this.winW - 24, this.winH - 72, Component.literal(this.displayName));
      this.editor.setCharacterLimit(524288);
      this.editor.setValue(this.original);
      this.editor.setValueListener(text -> {
         this.status = this.isModified() ? "Unsaved changes" : "";
         this.statusColor = -14249;
      });
      if (this.loadError == null) {
         this.addRenderableWidget(this.editor);
         this.setInitialFocus(this.editor);
      }
   }

   private void layout() {
      this.winW = Math.min(this.width - 16, 720);
      this.winH = Math.min(this.height - 16, 420);
      this.winX = (this.width - this.winW) / 2;
      this.winY = (this.height - this.winH) / 2;
   }

   private boolean isModified() {
      return this.editor != null && !this.editor.getValue().equals(this.original);
   }

   private boolean isJson() {
      String name = this.file.getFileName().toString().toLowerCase(Locale.ROOT);
      return name.endsWith(".json");
   }

   private void save() {
      if (this.editor != null && this.loadError == null) {
         String text = this.editor.getValue();
         if (this.isJson()) {
            try {
               JsonReader reader = new JsonReader(new StringReader(text));
               reader.setStrictness(Strictness.STRICT);
               new Gson().getAdapter(JsonElement.class).read(reader);
               if (reader.peek() != JsonToken.END_DOCUMENT) {
                  throw new IllegalStateException("unexpected content after the end of the document");
               }
            } catch (Exception var4) {
               this.status = "Invalid JSON: " + var4.getMessage();
               this.statusColor = -41862;
               return;
            }
         }

         try {
            Path backup = this.file.resolveSibling(this.file.getFileName() + ".bak");
            if (Files.exists(this.file)) {
               Files.copy(this.file, backup, StandardCopyOption.REPLACE_EXISTING);
            }

            Files.writeString(this.file, text, StandardCharsets.UTF_8);
            this.original = text;
            this.status = "Saved (backup: " + backup.getFileName() + "). Some mods only reload config on restart.";
            this.statusColor = -10754917;
         } catch (IOException var3) {
            Log.error("Could not save " + this.file, var3);
            this.status = "Save failed: " + var3.getMessage();
            this.statusColor = -41862;
         }
      }
   }

   private void openExternally() {
      Blaze3D.openPath(this.file);
   }

   private void revert() {
      if (this.editor != null) {
         this.editor.setValue(this.original);
         this.status = "Reverted";
         this.statusColor = Theme.TEXT_DIM;
      }
   }

   public void onClose() {
      if (this.isModified()) {
         this.minecraft
            .gui
            .setScreen(
               new ConfirmScreen(
                  discard -> this.minecraft.gui.setScreen((Screen)(discard ? this.parent : this)),
                  Component.literal("Discard unsaved changes?"),
                  Component.literal(this.displayName)
               )
            );
      } else {
         this.minecraft.gui.setScreen(this.parent);
      }
   }

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      RenderUtil.roundedRect(ctx, this.winX, this.winY, this.winX + this.winW, this.winY + this.winH, 8, Theme.BACKGROUND);
      RenderUtil.roundedOutline(ctx, this.winX, this.winY, this.winX + this.winW, this.winY + this.winH, 8, 654311423);
      Fonts.draw(ctx, "Edit config", this.winX + 14, this.winY + 10, -1906960, false);
      Fonts.draw(ctx, Fonts.trim(this.displayName, this.winW - 120), this.winX + 14, this.winY + 21, Theme.TEXT_DIM, false);
      String hint = this.isJson() ? "JSON is validated on save" : "Ctrl+S to save";
      Fonts.draw(ctx, hint, this.winX + this.winW - 14 - Fonts.width(hint), this.winY + 14, Theme.TEXT_DIM, false);
      if (this.loadError != null) {
         Fonts.drawCentered(ctx, this.loadError, this.width / 2, this.winY + this.winH / 2, -41862, false);
      } else {
         super.extractRenderState(ctx);
      }

      int fy = this.winY + this.winH - 28;
      Fonts.draw(ctx, Fonts.trim(this.status, this.winW - 330), this.winX + 14, fy + 5, this.statusColor, false);
      int x = this.winX + this.winW - 12;

      for (NsButton button : new NsButton[]{this.back, this.openExternal, this.revert, this.save}) {
         int w = Math.max(56, button.preferredWidth());
         x -= w;
         button.enabled(this.loadError == null || button == this.back || button == this.openExternal);
         button.render(ctx, x, fy, w, 18, mouseX, mouseY);
         x -= 6;
      }

      Notifications.renderIfEnabled(ctx);
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      return this.save.click(mouseX, mouseY, button)
         || this.revert.click(mouseX, mouseY, button)
         || this.openExternal.click(mouseX, mouseY, button)
         || this.back.click(mouseX, mouseY, button);
   }

   @Override
   protected boolean onKeyPressed(int keyCode, int scanCode, int modifiers) {
      if (keyCode == 22 && (modifiers & 192) != 0) {
         this.save();
         return true;
      } else if (keyCode == 41) {
         this.onClose();
         return true;
      } else {
         return false;
      }
   }

   public void setTextForTest(String text) {
      this.editor.setValue(text);
   }

   public void saveForTest() {
      this.save();
   }

   public String statusForTest() {
      return this.status;
   }
}
