package com.nightshade.gui.menu;

import com.mojang.blaze3d.platform.NativeImage;
import com.nightshade.NightshadeClient;
import com.nightshade.account.Account;
import com.nightshade.account.LocalSkin;
import com.nightshade.account.SkinLibrary;
import com.nightshade.account.SkinService;
import com.nightshade.gui.widget.NsButton;
import com.nightshade.module.interfaces.Notifications;
import com.nightshade.net.Http;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import java.io.IOException;
import java.net.ConnectException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import com.nightshade.render.DynamicTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.sdl.SDLDialog;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.sdl.SDL_DialogFileFilter;
import org.lwjgl.sdl.SDL_DialogFileFilter.Buffer;
import org.lwjgl.system.MemoryUtil;

public final class SkinScreen extends NsMenuScreen {
   private static final int PREVIEW_ENTITY_ID = -4242;
   private static final long WEAR_COOLDOWN_MS = 15000L;
   private static final long RATE_LIMIT_COOLDOWN_MS = 60000L;
   @Nullable
   public static String tokenForTest;
   @Nullable
   private final Screen parent;
   private final SkinService service = new SkinService();
   private final Map<String, Identifier> textures = new HashMap<>();
   private List<SkinLibrary.Entry> entries = List.of();
   @Nullable
   private String selectedId;
   private volatile String status = "";
   private volatile int statusColor = Theme.TEXT_DIM;
   private volatile boolean busy;
   private volatile long cooldownUntil;
   private EditBox nameField;
   private float yaw = 20.0F;
   private float pitch = 0.0F;
   private boolean dragging;
   private double scroll;
   private final NsButton addFile = new NsButton("Add PNG...", NsButton.Style.SECONDARY, this::chooseFile);
   private final NsButton saveCurrent = new NsButton("Save my skin", NsButton.Style.SECONDARY, this::saveCurrent);
   private final NsButton copy = new NsButton("Copy", NsButton.Style.SECONDARY, this::copyPlayer);
   private final NsButton model = new NsButton("Arms: Classic", NsButton.Style.GHOST, this::toggleModel);
   private final NsButton tryOn = new NsButton("Try on", NsButton.Style.SECONDARY, this::tryOn);
   private final NsButton wear = new NsButton("Wear", NsButton.Style.PRIMARY, this::wear);
   private final NsButton delete = new NsButton("Delete", NsButton.Style.DANGER, this::deleteSelected);
   private final NsButton reset = new NsButton("Default", NsButton.Style.GHOST, this::reset);
   private final NsButton back = new NsButton("Back", NsButton.Style.SECONDARY, this::onClose);
   private int px1;
   private int py1;
   private int px2;
   private int py2;
   private int lx2;
   private int gx1;
   private int gy1;
   private int gy2;
   private static SDL_DialogFileCallback dialogCallback;
   private static ByteBuffer filterName;
   private static ByteBuffer filterPattern;
   private static Buffer filters;
   private static final int CARD_W = 58;
   private static final int CARD_H = 66;

   public SkinScreen(@Nullable Screen parent) {
      super(Component.literal("Skins"));
      this.parent = parent;
   }

   private SkinLibrary library() {
      return SkinLibrary.get();
   }

   private Account account() {
      return NightshadeClient.client().accounts().active();
   }

   @Nullable
   private String token() {
      if (tokenForTest != null) {
         return tokenForTest;
      } else {
         Account account = this.account();
         return NightshadeClient.client().accounts().isPremium() && account.accessToken() != null && account.accessToken().length() > 20
            ? account.accessToken()
            : null;
      }
   }

   private boolean canWear() {
      return this.token() != null;
   }

   @Nullable
   private SkinLibrary.Entry selected() {
      return this.library().byId(this.selectedId);
   }

   private void refresh() {
      this.entries = this.library().entries();
      if (this.selectedId == null || this.library().byId(this.selectedId) == null) {
         String worn = this.library().worn();
         this.selectedId = worn != null && this.library().byId(worn) != null ? worn : (this.entries.isEmpty() ? null : this.entries.get(0).id);
      }

      SkinLibrary.Entry e = this.selected();
      this.model.label(e != null && e.slim ? "Arms: Slim" : "Arms: Classic");
   }

   private void select(SkinLibrary.Entry e) {
      this.selectedId = e.id;
      this.refresh();
   }

   private void setStatus(String text, int color) {
      this.status = text;
      this.statusColor = color;
   }

   protected void init() {
      this.nameField = new EditBox(this.font, 0, 0, 100, 14, Component.literal("Player name"));
      this.nameField.setMaxLength(16);
      this.nameField.setBordered(false);
      this.nameField.setTextColor(-1906960);
      this.nameField.setHint(Component.literal("Player name"));
      this.addWidget(this.nameField);
      this.refresh();
   }

   @Nullable
   private Identifier texture(SkinLibrary.Entry e) {
      Identifier id = this.textures.get(e.id);
      if (id != null) {
         return id;
      } else {
         try {
            NativeImage image = NativeImage.read(this.library().png(e));
            if (image.getHeight() == 32) {
               image = LocalSkin.upgradeLegacy(image);
            }

            id = Identifier.fromNamespaceAndPath("nightshade", "skinlib/" + e.id);
            com.nightshade.render.DynamicTexture.register(id, new DynamicTexture(() -> "nightshade skin " + e.id, image));
            this.textures.put(e.id, id);
            return id;
         } catch (Exception var4) {
            return null;
         }
      }
   }

   private void forgetTexture(String entryId) {
      Identifier id = this.textures.remove(entryId);
      if (id != null) {
         com.nightshade.render.DynamicTexture.release(id);
      }
   }

   private void run(String working, SkinScreen.Call call) {
      if (!this.busy) {
         this.busy = true;
         this.setStatus(working, Theme.accentLight());
         CompletableFuture.runAsync(
            () -> {
               try {
                  call.call();
               } catch (SkinService.RateLimited var7) {
                  this.cooldownUntil = System.currentTimeMillis() + 60000L;
                  this.setStatus(var7.getMessage(), -41862);
               } catch (Exception var8) {
                  this.setStatus(
                     var8 instanceof IOException && var8.getMessage() != null && !(var8 instanceof ConnectException) ? var8.getMessage() : Http.describe(var8),
                     -41862
                  );
               } finally {
                  this.busy = false;
               }
            },
            Util.nonCriticalIoPool()
         );
      }
   }

   private void onRender(Runnable r) {
      this.minecraft.execute(r);
   }

   private void chooseFile() {
      if (dialogCallback == null) {
         try {
            filterName = MemoryUtil.memUTF8("PNG skin (64x64)");
            filterPattern = MemoryUtil.memUTF8("png");
            filters = SDL_DialogFileFilter.calloc(1);
            ((SDL_DialogFileFilter)filters.get(0)).name(filterName).pattern(filterPattern);
            dialogCallback = SDL_DialogFileCallback.create((userdata, fileList, filter) -> {
               String chosen = null;
               if (fileList != 0L) {
                  long first = MemoryUtil.memGetAddress(fileList);
                  if (first != 0L) {
                     chosen = MemoryUtil.memUTF8(first);
                  }
               }

               String path = chosen;
               this.minecraft.execute(() -> {
                  freeDialog();
                  if (path != null) {
                     this.load(Path.of(path));
                  }
               });
            });
            SDLDialog.SDL_ShowOpenFileDialog(dialogCallback, 0L, this.minecraft.getWindow().handle(), filters, (CharSequence)null, false);
         } catch (Throwable var2) {
            freeDialog();
            this.setStatus("File picker unavailable - drag a PNG onto this window instead", -14249);
         }
      }
   }

   private static void freeDialog() {
      if (dialogCallback != null) {
         dialogCallback.free();
         dialogCallback = null;
      }

      if (filters != null) {
         filters.free();
         filters = null;
      }

      if (filterName != null) {
         MemoryUtil.memFree(filterName);
         filterName = null;
      }

      if (filterPattern != null) {
         MemoryUtil.memFree(filterPattern);
         filterPattern = null;
      }
   }

   public void onFilesDrop(List<Path> paths) {
      for (Path path : paths) {
         if (path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png")) {
            this.load(path);
         }
      }
   }

   @Nullable
   public String load(Path path) {
      try {
         byte[] png = Files.readAllBytes(path);
         String problem = SkinLibrary.validate(png);
         if (problem != null) {
            this.setStatus(problem, -41862);
            return problem;
         } else {
            SkinLibrary.Entry e = this.library().add(path.getFileName().toString(), png, guessSlim(png), "file");
            this.forgetTexture(e.id);
            this.select(e);
            this.setStatus("Saved " + e.name + (e.slim ? " (slim arms detected)" : ""), -10754917);
            return null;
         }
      } catch (Exception var5) {
         String msg = var5 instanceof IOException && var5.getMessage() != null ? var5.getMessage() : "Not a valid PNG image";
         this.setStatus(msg, -41862);
         return msg;
      }
   }

   private static boolean guessSlim(byte[] png) {
      try {
         NativeImage image = NativeImage.read(png);

         boolean var7;
         label55: {
            try {
               if (image.getHeight() != 64) {
                  var7 = false;
                  break label55;
               }

               var7 = image.getPixel(54, 20) >>> 24 == 0 && image.getPixel(55, 31) >>> 24 == 0;
            } catch (Throwable var5) {
               if (image != null) {
                  try {
                     image.close();
                  } catch (Throwable var4) {
                     var5.addSuppressed(var4);
                  }
               }

               throw var5;
            }

            if (image != null) {
               image.close();
            }

            return var7;
         }

         if (image != null) {
            image.close();
         }

         return var7;
      } catch (Exception var6) {
         return false;
      }
   }

   private void copyPlayer() {
      String name = this.nameField.getValue().trim();
      if (name.isEmpty()) {
         this.setStatus("Type a player name first", -14249);
      } else {
         this.run("Looking up " + name + "...", () -> {
            SkinService.Fetched f = this.service.player(name);
            SkinLibrary.Entry e = this.library().add(f.name(), f.png(), f.slim(), "player:" + f.name());
            this.onRender(() -> {
               this.forgetTexture(e.id);
               this.select(e);
               this.nameField.setValue("");
            });
            this.setStatus("Saved " + f.name() + "'s skin - Try on or Wear it", -10754917);
         });
      }
   }

   private void saveCurrent() {
      String token = this.token();
      if (token != null) {
         String name = this.account().name();
         this.run("Getting your skin...", () -> {
            SkinService.Fetched f = this.service.current(token, name);
            if (f == null) {
               this.setStatus("You're wearing a default skin - nothing to save", -14249);
            } else {
               SkinLibrary.Entry e = this.library().add(name, f.png(), f.slim(), "current");
               this.onRender(() -> {
                  this.forgetTexture(e.id);
                  this.select(e);
                  if (this.library().worn() == null) {
                     this.library().markWorn(e);
                  }
               });
               this.setStatus("Saved the skin you wear now", -10754917);
            }
         });
      }
   }

   private void toggleModel() {
      SkinLibrary.Entry e = this.selected();
      if (e != null) {
         this.library().setSlim(e, !e.slim);
         this.refresh();
         if (e.id.equals(LocalSkin.entryId()) && LocalSkin.isTryOn()) {
            this.tryOnEntry(this.library().byId(e.id), false);
         }
      }
   }

   private void tryOn() {
      SkinLibrary.Entry e = this.selected();
      if (e != null) {
         if (LocalSkin.isTryOn() && e.id.equals(LocalSkin.entryId())) {
            LocalSkin.clear();
            this.setStatus("Took it off - you look like your real skin again", Theme.TEXT_MUTED);
         } else {
            this.tryOnEntry(e, true);
         }
      }
   }

   private void tryOnEntry(@Nullable SkinLibrary.Entry e, boolean announce) {
      if (e != null) {
         try {
            LocalSkin.show(this.library().png(e), e.slim, e.id, true);
            if (announce) {
               this.setStatus("Trying on " + e.name + " - only you can see it (press F5 in game)", -10754917);
            }
         } catch (Exception var4) {
            this.setStatus("Couldn't show that skin", -41862);
         }
      }
   }

   private void wear() {
      SkinLibrary.Entry e = this.selected();
      String token = this.token();
      if (e != null && token != null && System.currentTimeMillis() >= this.cooldownUntil) {
         byte[] png;
         try {
            png = this.library().png(e);
         } catch (Exception var5) {
            this.setStatus("That skin file is missing", -41862);
            return;
         }

         boolean slim = e.slim;
         this.run("Wearing " + e.name + "...", () -> {
            this.service.upload(token, png, slim);
            this.cooldownUntil = System.currentTimeMillis() + 15000L;
            this.onRender(() -> {
               this.library().markWorn(e);

               try {
                  LocalSkin.show(png, slim, e.id, false);
               } catch (Exception var5x) {
               }

               NightshadeClient.client().accounts().forgetSkin(this.account());
            });
            this.setStatus("You're now wearing " + e.name + " - everyone sees it on servers you join", -10754917);
         });
      }
   }

   private void deleteSelected() {
      SkinLibrary.Entry e = this.selected();
      if (e != null) {
         if (e.id.equals(LocalSkin.entryId()) && LocalSkin.isTryOn()) {
            LocalSkin.clear();
         }

         this.forgetTexture(e.id);
         this.library().remove(e);
         this.selectedId = null;
         this.refresh();
         this.setStatus("Deleted " + e.name + " from your library", Theme.TEXT_MUTED);
      }
   }

   private void reset() {
      String token = this.token();
      if (token != null && System.currentTimeMillis() >= this.cooldownUntil) {
         this.run("Switching to the default skin...", () -> {
            this.service.reset(token);
            this.cooldownUntil = System.currentTimeMillis() + 15000L;
            this.onRender(() -> {
               LocalSkin.clear();
               this.library().markWorn(null);
               NightshadeClient.client().accounts().forgetSkin(this.account());
            });
            this.setStatus("Switched to the default skin", -10754917);
         });
      }
   }

   public void onClose() {
      this.minecraft.gui.setScreen(this.parent);
   }

   @Override
   public void removed() {
      for (String id : List.copyOf(this.textures.keySet())) {
         this.forgetTexture(id);
      }

      super.removed();
   }

   private void layout() {
      int w = Math.min(this.width - 20, 560);
      int h = Math.min(this.height - 20, 330);
      this.px1 = (this.width - w) / 2;
      this.py1 = (this.height - h) / 2;
      this.px2 = this.px1 + w;
      this.py2 = this.py1 + h;
      this.lx2 = this.px1 + Math.max(130, Math.min(190, w * 34 / 100));
      this.gx1 = this.lx2 + 10;
      this.gy1 = this.py1 + 74;
      this.gy2 = this.py2 - 50;
   }

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      this.layout();
      RenderUtil.roundedRect(ctx, this.px1, this.py1, this.px2, this.py2, 8, Theme.BACKGROUND);
      RenderUtil.roundedOutline(ctx, this.px1, this.py1, this.px2, this.py2, 8, 654311423);
      Fonts.draw(ctx, "Skins", this.px1 + 14, this.py1 + 11, -1906960, false);
      Account account = this.account();
      String who = account.name() + (this.canWear() ? " (Microsoft)" : " (Try on only)");
      Fonts.draw(ctx, Fonts.trim(who, this.lx2 - this.px1 - 20), this.px1 + 14, this.py1 + 23, Theme.TEXT_DIM, false);
      boolean free = !this.busy;
      int wait = (int)Math.max(0L, (this.cooldownUntil - System.currentTimeMillis() + 999L) / 1000L);
      SkinLibrary.Entry sel = this.selected();
      this.drawPreview(ctx, sel);
      this.model.enabled(sel != null).render(ctx, this.px1 + 10, this.py2 - 44, this.lx2 - this.px1 - 14, 18, mouseX, mouseY);
      int rx2 = this.px2 - 12;
      int bw = (rx2 - this.gx1 - 6) / 2;
      this.addFile.enabled(free).render(ctx, this.gx1, this.py1 + 10, bw, 18, mouseX, mouseY);
      this.saveCurrent.enabled(free && this.canWear()).render(ctx, this.gx1 + bw + 6, this.py1 + 10, bw, 18, mouseX, mouseY);
      int fieldX2 = rx2 - 60;
      RenderUtil.roundedRect(ctx, this.gx1, this.py1 + 34, fieldX2, this.py1 + 52, 4, ColorUtil.withAlpha(Theme.PANEL, 224));
      RenderUtil.roundedOutline(ctx, this.gx1, this.py1 + 34, fieldX2, this.py1 + 52, 4, this.nameField.isFocused() ? Theme.accent() : 654311423);
      this.nameField.setX(this.gx1 + 6);
      this.nameField.setY(this.py1 + 39);
      this.nameField.setWidth(fieldX2 - this.gx1 - 12);
      this.nameField.extractRenderState(ctx);
      this.copy.enabled(free).render(ctx, fieldX2 + 6, this.py1 + 34, rx2 - fieldX2 - 6, 18, mouseX, mouseY);
      Fonts.draw(ctx, "Your skins (" + this.entries.size() + ")", this.gx1, this.py1 + 60, Theme.TEXT_MUTED, false);
      this.drawGrid(ctx, mouseX, mouseY);
      int ab = (rx2 - this.gx1 - 18) / 4;
      boolean tryingThis = sel != null && LocalSkin.isTryOn() && sel.id.equals(LocalSkin.entryId());
      this.tryOn.label(tryingThis ? "Take off" : "Try on").enabled(sel != null).render(ctx, this.gx1, this.py2 - 44, ab, 18, mouseX, mouseY);
      this.wear
         .label(wait > 0 ? "Wear (" + wait + "s)" : "Wear")
         .enabled(free && sel != null && this.canWear() && wait == 0)
         .render(ctx, this.gx1 + ab + 6, this.py2 - 44, ab, 18, mouseX, mouseY);
      this.delete.enabled(sel != null && free).render(ctx, this.gx1 + (ab + 6) * 2, this.py2 - 44, ab, 18, mouseX, mouseY);
      this.reset.enabled(free && this.canWear() && wait == 0).render(ctx, this.gx1 + (ab + 6) * 3, this.py2 - 44, ab, 18, mouseX, mouseY);
      String hint = this.canWear() ? "Wear: everyone sees it. Try on: only you see it." : "Wearing needs a Microsoft account - Try on still works";
      Fonts.draw(
         ctx,
         Fonts.trim(this.status.isEmpty() ? hint : this.status, this.px2 - this.px1 - 110),
         this.px1 + 14,
         this.py2 - 18,
         this.status.isEmpty() ? Theme.TEXT_DIM : this.statusColor,
         false
      );
      this.back.render(ctx, this.px2 - 82, this.py2 - 22, 70, 16, mouseX, mouseY);
      Notifications.renderIfEnabled(ctx);
   }

   private void drawPreview(GuiGraphicsExtractor ctx, @Nullable SkinLibrary.Entry sel) {
      int x1 = this.px1 + 10;
      int y1 = this.py1 + 36;
      int x2 = this.lx2 - 4;
      int y2 = this.py2 - 50;
      RenderUtil.roundedRect(ctx, x1, y1, x2, y2, 8, ColorUtil.withAlpha(Theme.PANEL, 144));
      int cx = (x1 + x2) / 2;
      int floor = y2 - 14;
      ctx.fill(cx - (x2 - x1) / 4, floor - 3, cx + (x2 - x1) / 4, floor, ColorUtil.withAlpha(Theme.accent(), 48));
      if (!this.dragging) {
         this.yaw += 0.25F;
      }

      PlayerSkin base = this.baseSkin();
      PlayerSkin skin = base;
      if (sel != null) {
         Identifier tex = this.texture(sel);
         if (tex != null) {
            skin = LocalSkin.of(tex, sel.slim, base);
         }
      }

      AvatarRenderState s = new AvatarRenderState();
      s.entityType = EntityTypes.PLAYER;
      s.id = -4242;
      s.skin = skin;
      s.ageInTicks = (float)(System.currentTimeMillis() % 3600000L) / 50.0F;
      s.bodyRot = 180.0F + this.yaw;
      s.scale = 1.0F;
      s.ageScale = 1.0F;
      s.boundingBoxWidth = 0.6F;
      s.boundingBoxHeight = 1.8F;
      s.eyeHeight = 1.62F;
      s.pose = Pose.STANDING;
      s.lightCoords = 15728880;
      s.showHat = s.showJacket = s.showLeftPants = s.showRightPants = s.showLeftSleeve = s.showRightSleeve = true;
      int size = (int)Math.min((x2 - x1) / 2.6F, (floor - y1 - 18) / 2.25F);
      Quaternionf rot = new Quaternionf().rotateZ((float) Math.PI);
      Quaternionf cam = new Quaternionf().rotateX((float)Math.toRadians(this.pitch));
      rot.mul(cam);
      ctx.entity(s, size, new Vector3f(0.0F, s.boundingBoxHeight / 2.0F + 0.0625F, 0.0F), rot, cam, x1 + 2, y1 + 14, x2 - 2, floor + 2);
      String label = sel == null ? "Your skin now" : sel.name;
      Fonts.drawCentered(ctx, Fonts.trim(label, x2 - x1 - 10), cx, y1 + 5, -1906960, false);
   }

   private PlayerSkin baseSkin() {
      if (this.minecraft.player != null) {
         return LocalSkin.apply(this.minecraft.player.getSkin());
      } else {
         try {
            return NightshadeClient.client().accounts().skin(this.account());
         } catch (RuntimeException var2) {
            return DefaultPlayerSkin.get(this.minecraft.getUser().getProfileId());
         }
      }
   }

   private int cols() {
      return Math.max(1, (this.px2 - 12 - this.gx1 + 6) / 64);
   }

   private int maxScroll() {
      int rows = (this.entries.size() + this.cols() - 1) / this.cols();
      return Math.max(0, rows * 72 - (this.gy2 - this.gy1));
   }

   private void drawGrid(GuiGraphicsExtractor ctx, int mx, int my) {
      this.scroll = Math.max(0.0, Math.min(this.scroll, (double)this.maxScroll()));
      int midX = (this.gx1 + this.px2 - 12) / 2;
      if (this.entries.isEmpty()) {
         Fonts.drawCentered(ctx, "No saved skins yet", midX, (this.gy1 + this.gy2) / 2 - 8, Theme.TEXT_MUTED, false);
         Fonts.drawCentered(ctx, "Add a PNG, copy a player or save your skin", midX, (this.gy1 + this.gy2) / 2 + 4, Theme.TEXT_DIM, false);
      } else {
         ctx.enableScissor(this.gx1 - 2, this.gy1, this.px2 - 8, this.gy2);
         int cols = this.cols();
         String worn = this.library().worn();
         String trying = LocalSkin.isTryOn() ? LocalSkin.entryId() : null;

         for (int i = 0; i < this.entries.size(); i++) {
            SkinLibrary.Entry e = this.entries.get(i);
            int x = this.gx1 + i % cols * 64;
            int y = this.gy1 + i / cols * 72 - (int)this.scroll;
            if (y + 66 >= this.gy1 && y <= this.gy2) {
               boolean hovered = my >= this.gy1 && my < this.gy2 && RenderUtil.isHovered(mx, my, x, y, x + 58, y + 66);
               boolean isSel = e.id.equals(this.selectedId);
               RenderUtil.roundedRect(
                  ctx, x, y, x + 58, y + 66, 6, isSel ? ColorUtil.withAlpha(Theme.SELECTED, 240) : ColorUtil.withAlpha(Theme.PANEL, hovered ? 240 : 176)
               );
               RenderUtil.roundedOutline(ctx, x, y, x + 58, y + 66, 6, isSel ? Theme.accent() : (hovered ? 1358954495 : 654311423));
               Identifier tex = this.texture(e);
               int face = 28;
               int fx = x + (58 - face) / 2;
               int fy = y + 9;
               if (tex != null) {
                  ctx.blit(GuiPipeline.TEXTURED, tex, fx, fy, 8.0F, 8.0F, face, face, 8, 8, 64, 64);
                  ctx.blit(GuiPipeline.TEXTURED, tex, fx - 2, fy - 2, 40.0F, 8.0F, face + 4, face + 4, 8, 8, 64, 64);
               }

               Fonts.drawCentered(ctx, Fonts.trim(e.name, 52), x + 29, y + 66 - 22, -1906960, false);
               String tag = e.id.equals(trying) ? "Trying on" : (e.id.equals(worn) ? "Wearing" : (e.slim ? "Slim" : "Classic"));
               int tagColor = e.id.equals(trying) ? Theme.accentLight() : (e.id.equals(worn) ? -10754917 : Theme.TEXT_DIM);
               Fonts.drawCentered(ctx, tag, x + 29, y + 66 - 11, tagColor, false);
            }
         }

         ctx.disableScissor();
      }
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      if (!this.addFile.click(mouseX, mouseY, button)
         && !this.saveCurrent.click(mouseX, mouseY, button)
         && !this.copy.click(mouseX, mouseY, button)
         && !this.model.click(mouseX, mouseY, button)
         && !this.tryOn.click(mouseX, mouseY, button)
         && !this.wear.click(mouseX, mouseY, button)
         && !this.delete.click(mouseX, mouseY, button)
         && !this.reset.click(mouseX, mouseY, button)
         && !this.back.click(mouseX, mouseY, button)) {
         if (RenderUtil.isHovered(mouseX, mouseY, this.gx1, this.py1 + 34, this.px2 - 72, this.py1 + 52)) {
            this.setFocused(this.nameField);
            this.nameField.setFocused(true);
            return true;
         } else {
            this.nameField.setFocused(false);
            if (RenderUtil.isHovered(mouseX, mouseY, this.px1 + 10, this.py1 + 36, this.lx2 - 4, this.py2 - 50)) {
               this.dragging = true;
               return true;
            } else {
               if (button == 0 && mouseY >= this.gy1 && mouseY < this.gy2) {
                  int cols = this.cols();

                  for (int i = 0; i < this.entries.size(); i++) {
                     int x = this.gx1 + i % cols * 64;
                     int y = this.gy1 + i / cols * 72 - (int)this.scroll;
                     if (RenderUtil.isHovered(mouseX, mouseY, x, y, x + 58, y + 66)) {
                        this.select(this.entries.get(i));
                        this.setStatus("", Theme.TEXT_DIM);
                        return true;
                     }
                  }
               }

               return false;
            }
         }
      } else {
         return true;
      }
   }

   @Override
   protected boolean onMouseDragged(double mx, double my, int button, double dx, double dy) {
      if (this.dragging) {
         this.yaw += (float)dx * 1.6F;
         this.pitch = Math.max(-30.0F, Math.min(30.0F, this.pitch + (float)dy * 0.6F));
         return true;
      } else {
         return false;
      }
   }

   @Override
   protected boolean onMouseReleased(double mx, double my, int button) {
      this.dragging = false;
      return false;
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      this.scroll -= verticalAmount * 20.0;
      return true;
   }

   @Override
   protected boolean onKeyPressed(int keyCode, int scanCode, int modifiers) {
      if (!this.nameField.isFocused() || keyCode != 40 && keyCode != 88) {
         return false;
      } else {
         this.copyPlayer();
         return true;
      }
   }

   public String statusForTest() {
      return this.status;
   }

   public boolean busyForTest() {
      return this.busy;
   }

   public int countForTest() {
      return this.library().entries().size();
   }

   @Nullable
   public String selectedNameForTest() {
      SkinLibrary.Entry e = this.selected();
      return e == null ? null : e.name;
   }

   public boolean selectedSlimForTest() {
      SkinLibrary.Entry e = this.selected();
      return e != null && e.slim;
   }

   public void copyForTest(String name) {
      this.nameField.setValue(name);
      this.copyPlayer();
   }

   public void saveCurrentForTest() {
      this.saveCurrent();
   }

   public void tryOnForTest() {
      this.tryOn();
   }

   public void wearForTest() {
      this.wear();
   }

   public void resetSkinForTest() {
      this.reset();
   }

   public void deleteForTest() {
      this.deleteSelected();
   }

   public void toggleModelForTest() {
      this.toggleModel();
   }

   public void clearCooldownForTest() {
      this.cooldownUntil = 0L;
   }

   public long cooldownLeftForTest() {
      return Math.max(0L, this.cooldownUntil - System.currentTimeMillis());
   }

   public void selectForTest(int index) {
      this.refresh();
      this.select(this.entries.get(index));
   }

   private interface Call {
      void call() throws Exception;
   }
}
