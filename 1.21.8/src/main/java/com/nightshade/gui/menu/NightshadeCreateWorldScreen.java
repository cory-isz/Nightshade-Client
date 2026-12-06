package com.nightshade.gui.menu;

import com.nightshade.gui.ModuleIcons;
import com.nightshade.mixin.accessor.CreateWorldScreenAccess;
import com.nightshade.render.BrandLogo;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.Fx;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.WorldTypeEntry;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Nightshade's own Create World screen. All settings live in vanilla's WorldCreationUiState of the wrapped
 * CreateWorldScreen, and creating goes through vanilla's own code, so worlds come out exactly as vanilla makes
 * them. "Advanced" opens the vanilla screen for game rules, data packs and experiments.
 */
public final class NightshadeCreateWorldScreen extends NsMenuScreen {
   /** Vanilla screens the player chose to see as-is (Advanced), so they aren't wrapped again. */
   public static final java.util.Set<CreateWorldScreen> ADVANCED = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
   private static final SelectedGameMode[] MODES = new SelectedGameMode[]{SelectedGameMode.SURVIVAL, SelectedGameMode.CREATIVE, SelectedGameMode.HARDCORE};
   private static final String[] MODE_INFO = new String[]{"Gather and build", "Fly, endless blocks", "One life only"};
   private static final int[] MODE_SKY = new int[]{-12613248, -12087553, -6408672};
   private static final Difficulty[] DIFFICULTIES = new Difficulty[]{Difficulty.PEACEFUL, Difficulty.EASY, Difficulty.NORMAL, Difficulty.HARD};
   private static final int[] DIFFICULTY_COLOR = new int[]{-10754917, -4594597, -14249, -38015};
   private final CreateWorldScreen vanilla;
   private final WorldCreationUiState ui;
   private final List<Hit> hits = new ArrayList<>();
   private final Map<String, Float> anim = new HashMap<>();
   private final long openedAt = System.nanoTime();
   private final long randomSeed = new Random().nextLong();
   private long lastFrame = System.nanoTime();
   private float frameDt;
   private int skyColor;
   private EditBox name;
   private EditBox seed;
   private int nameX;
   private int nameY;
   private int nameW;
   private int seedX;
   private int seedY;
   private int seedW;

   private record Hit(int x1, int y1, int x2, int y2, Runnable action) {
   }

   public NightshadeCreateWorldScreen(CreateWorldScreen vanilla) {
      super(Component.literal("Create World"));
      this.vanilla = vanilla;
      this.ui = vanilla.getUiState();
   }

   protected void init() {
      // 1.21.8 only sets a screen's minecraft field in init(); vanilla's create/close need it
      this.vanilla.init(this.minecraft, this.width, this.height);
      this.name = new EditBox(this.font, 0, 0, 100, 12, Component.literal("World name"));
      this.name.setBordered(false);
      this.name.setMaxLength(64);
      this.name.setTextColor(-1);
      this.name.setValue(this.ui.getName());
      this.name.setResponder(this.ui::setName);
      this.seed = new EditBox(this.font, 0, 0, 100, 12, Component.literal("Seed"));
      this.seed.setBordered(false);
      this.seed.setMaxLength(32);
      this.seed.setTextColor(-1906960);
      this.seed.setHint(Component.literal("Random"));
      this.seed.setValue(this.ui.getSeed());
      this.seed.setResponder(this.ui::setSeed);
      this.addWidget(this.name);
      this.addWidget(this.seed);
      this.setInitialFocus(this.name);
   }

   private float hover(String key, boolean on) {
      float v = this.anim.getOrDefault(key, 0.0F);
      v += ((on ? 1.0F : 0.0F) - v) * Math.min(1.0F, this.frameDt * 12.0F);
      this.anim.put(key, v);
      return v;
   }

   public void render(GuiGraphics ctx, int mouseX, int mouseY, float delta) {
      long now = System.nanoTime();
      this.frameDt = Math.min(0.1F, (now - this.lastFrame) / 1.0E9F);
      this.lastFrame = now;
      super.render(ctx, mouseX, mouseY, delta);
      this.hits.clear();
      float open = Fx.easeOutCubic(Math.min(1.0F, (now - this.openedAt) / 1.0E9F / 0.4F));
      int lift = Math.round((1.0F - open) * 14.0F);
      int w = Math.min(this.width - 24, 680);
      int x1 = (this.width - w) / 2;
      int x2 = x1 + w;
      // centre the settings block (about 300 tall) between the header and the footer
      int top = (this.height < 300 ? 40 : 46) + Math.max(0, (this.height - 86 - 300) / 2) + lift;
      int bottom = this.height - (this.height < 300 ? 36 : 40);
      // header
      BrandLogo.drawMark(ctx, x1, 14, 16, Theme.accentLight());
      Fonts.draw(ctx, "NIGHTSHADE", x1 + 20, 15, Theme.accentLight(), false);
      ctx.pose().pushMatrix();
      ctx.pose().translate(x1 + 20, 25);
      ctx.pose().scale(1.5F, 1.5F);
      Fonts.draw(ctx, "New World", 0, 0, -1, false);
      ctx.pose().popMatrix();
      String hint = "Enter to create  ·  Esc to go back";
      Fonts.draw(ctx, hint, x2 - Fonts.width(hint), 22, Theme.TEXT_DIM, false);
      int left = Math.round(w * 0.42F);
      this.renderLeft(ctx, x1, top, x1 + left, bottom, mouseX, mouseY, delta);
      this.renderRight(ctx, x1 + left + 18, top, x2, bottom, mouseX, mouseY);
      this.renderFooter(ctx, x1, x2, mouseX, mouseY);
   }

   // ------------------------------------------------------------------ left: preview, name, seed

   private void renderLeft(GuiGraphics ctx, int x1, int top, int x2, int bottom, int mouseX, int mouseY, float delta) {
      int ph = Math.max(70, Math.min(170, bottom - top - 96));
      this.preview(ctx, x1, top, x2, top + ph);
      int y = top + ph + 12;
      Fonts.draw(ctx, "WORLD NAME", x1, y, Theme.TEXT_DIM, false);
      y += 11;
      this.nameX = x1;
      this.nameY = y;
      this.nameW = x2 - x1;
      this.field(ctx, this.name, x1, y, x2, mouseX, mouseY, delta);
      String folder = this.ui.getTargetFolder();
      if (folder != null && !folder.equals(this.name.getValue())) {
         Fonts.draw(ctx, Fonts.trim("Saved as " + folder, x2 - x1), x1, y + 24, Theme.TEXT_DIM, false);
      }

      y += 38;
      Fonts.draw(ctx, "SEED", x1, y, Theme.TEXT_DIM, false);
      y += 11;
      this.seedX = x1;
      this.seedY = y;
      this.seedW = x2 - x1 - 26;
      this.field(ctx, this.seed, x1, y, x2 - 26, mouseX, mouseY, delta);
      // dice: roll a random seed
      boolean dh = RenderUtil.isHovered(mouseX, mouseY, x2 - 20, y, x2, y + 20);
      float dp = this.hover("dice", dh);
      RenderUtil.roundedRect(ctx, x2 - 20, y, x2, y + 20, 5, ColorUtil.lerp(ColorUtil.withAlpha(Theme.PANEL, 216), ColorUtil.withAlpha(Theme.accent(), 200), dp));
      RenderUtil.roundedOutline(ctx, x2 - 20, y, x2, y + 20, 5, dh ? Theme.accentLight() : 822083583);
      this.die(ctx, x2 - 15, y + 5, dp);
      this.hits.add(new Hit(x2 - 20, y, x2, y + 20, () -> {
         this.seed.setValue(Long.toString(new Random().nextLong()));
         this.anim.put("roll", 1.0F);
      }));
   }

   private void field(GuiGraphics ctx, EditBox box, int x1, int y, int x2, int mouseX, int mouseY, float delta) {
      boolean f = box.isFocused();
      float p = this.hover("field" + System.identityHashCode(box), f || RenderUtil.isHovered(mouseX, mouseY, x1, y, x2, y + 20));
      RenderUtil.roundedRect(ctx, x1, y, x2, y + 20, 5, ColorUtil.withAlpha(Theme.BACKGROUND, 214));
      RenderUtil.roundedOutline(ctx, x1, y, x2, y + 20, 5, f ? Theme.accentLight() : ColorUtil.lerp(822083583, ColorUtil.withAlpha(Theme.accent(), 160), p));
      box.setX(x1 + 7);
      box.setY(y + 6);
      box.setWidth(x2 - x1 - 12);
      box.render(ctx, mouseX, mouseY, delta);
   }

   private void die(GuiGraphics ctx, int x, int y, float hover) {
      float roll = this.anim.getOrDefault("roll", 0.0F);
      this.anim.put("roll", Math.max(0.0F, roll - this.frameDt * 2.5F));
      ctx.pose().pushMatrix();
      ctx.pose().translate(x + 5.0F, y + 5.0F);
      ctx.pose().rotate(roll * (float)Math.PI * 2.0F);
      RenderUtil.roundedRect(ctx, -5, -5, 5, 5, 2, ColorUtil.lerp(-1906960, -1, hover));
      int dot = Theme.accent();
      ctx.fill(-3, -3, -1, -1, dot);
      ctx.fill(-1, -1, 1, 1, dot);
      ctx.fill(1, 1, 3, 3, dot);
      ctx.pose().popMatrix();
   }

   /** A little landscape that follows the settings: world type shapes the hills, the seed moves them, the mode tints the sky. */
   private void preview(GuiGraphics ctx, int x1, int y1, int x2, int y2) {
      int mode = Math.max(0, java.util.Arrays.asList(MODES).indexOf(this.ui.getGameMode()));
      // the sky fades to the selected mode's colour
      this.skyColor = this.skyColor == 0 ? MODE_SKY[mode] : ColorUtil.lerp(this.skyColor, MODE_SKY[mode], Math.min(1.0F, this.frameDt * 5.0F));
      int skyTop = this.skyColor;
      Fx.shadow(ctx, x1, y1, x2, y2, 12, 1711276032);
      RenderUtil.roundedRect(ctx, x1, y1, x2, y2, 8, -16052186);
      ctx.enableScissor(x1 + 1, y1 + 1, x2 - 1, y2 - 1);
      Fx.verticalGradient(ctx, x1, y1, x2, y2, ColorUtil.lerp(skyTop, -16777216, 0.55F), ColorUtil.lerp(skyTop, -1, 0.12F));
      float t = Fx.time();
      String type = this.typeName(this.ui.getWorldType());
      long s = this.seedValue();
      Random r = new Random(s);
      // stars or sun
      for (int i = 0; i < 18; i++) {
         int sx = x1 + r.nextInt(Math.max(1, x2 - x1));
         int sy = y1 + r.nextInt(Math.max(1, (y2 - y1) / 2));
         float tw = 0.5F + 0.5F * (float)Math.sin(t * 2.0F + i);
         ctx.fill(sx, sy, sx + 1, sy + 1, ColorUtil.withAlpha(-1, Math.round(60 + 120 * tw)));
      }

      int sunX = x1 + (int)((x2 - x1) * (0.72F + 0.05F * (float)Math.sin(t * 0.2F)));
      int sunY = y1 + (y2 - y1) / 4;
      Fx.glowRect(ctx, sunX - 18, sunY - 18, sunX + 18, sunY + 18, mode == 2 ? 1442775040 : 1442840575);
      RenderUtil.roundedRect(ctx, sunX - 6, sunY - 6, sunX + 6, sunY + 6, 6, mode == 2 ? -38015 : -1580);
      // three hill layers, back to front
      float p1 = (r.nextFloat() * 10.0F);
      float p2 = (r.nextFloat() * 10.0F);
      int[] cols = new int[]{ColorUtil.lerp(skyTop, -15132391, 0.55F), ColorUtil.lerp(skyTop, -15132391, 0.75F), mode == 1 ? -13017288 : (mode == 2 ? -12312296 : -13542848)};
      for (int layer = 0; layer < 3; layer++) {
         float speed = 4.0F + layer * 6.0F;
         float base = y2 - (y2 - y1) * (0.42F - layer * 0.11F);
         int col = cols[layer];
         for (int x = x1; x < x2; x += 2) {
            float u = (x - x1 + t * speed) / 40.0F;
            float h = switch (type) {
               case "flat" -> 0.0F;
               case "amplified" -> (float)(Math.abs(Math.sin(u * 0.9F + p1)) * 34.0 + Math.sin(u * 2.3F + p2) * 10.0) * (1.0F - layer * 0.15F);
               case "large_biomes" -> (float)(Math.sin(u * 0.35F + p1) * 14.0 + Math.sin(u * 0.9F + p2) * 3.0);
               case "single_biome_surface" -> (float)(Math.sin(u * 1.1F + p1) * 4.0);
               default -> (float)(Math.sin(u * 0.7F + p1) * 10.0 + Math.sin(u * 1.9F + p2) * 4.0);
            };
            int hy = Math.round(base - h * (y2 - y1) / 170.0F);
            ctx.fill(x, Math.max(y1, hy), x + 2, y2, col);
            if (layer == 2 && mode != 2) {
               ctx.fill(x, Math.max(y1, hy), x + 2, Math.max(y1, hy) + 2, mode == 1 ? -9187329 : -9718155);
            }
         }
      }

      Fx.verticalGradient(ctx, x1, y2 - 24, x2, y2, 0, -1442840576);
      ctx.disableScissor();
      RenderUtil.roundedOutline(ctx, x1, y1, x2, y2, 8, ColorUtil.withAlpha(Theme.accent(), 120));
      String label = Fonts.trim(this.name.getValue().isBlank() ? "Unnamed world" : this.name.getValue(), x2 - x1 - 20);
      Fonts.draw(ctx, label, x1 + 10, y2 - 24, -1, false);
      String sub = this.ui.getGameMode().displayName.getString() + "  ·  " + this.ui.getWorldType().describePreset().getString();
      Fonts.draw(ctx, Fonts.trim(sub, x2 - x1 - 20), x1 + 10, y2 - 13, -1906960, false);
   }

   private long seedValue() {
      String s = this.seed == null ? "" : this.seed.getValue().trim();
      if (s.isEmpty()) {
         return this.randomSeed;
      }

      try {
         return Long.parseLong(s);
      } catch (NumberFormatException e) {
         return s.hashCode();
      }
   }

   private String typeName(WorldTypeEntry e) {
      String n = e.preset().getRegisteredName();
      int colon = n.indexOf(':');
      return colon >= 0 ? n.substring(colon + 1) : n;
   }

   // ------------------------------------------------------------------ right: mode, difficulty, type, options

   private void renderRight(GuiGraphics ctx, int x1, int top, int x2, int bottom, int mouseX, int mouseY) {
      int y = top;
      // short windows (big GUI scale): smaller cards, tighter gaps, options on one row
      boolean compact = bottom - top < 330;
      // very short: world type becomes a one-row picker instead of wrapping chips
      boolean tiny = bottom - top < 250;
      int gapY = compact ? 6 : 12;
      Fonts.draw(ctx, "GAME MODE", x1, y, Theme.TEXT_DIM, false);
      y += compact ? 12 : 15;
      int gap = 6;
      int cw = (x2 - x1 - gap * 2) / 3;
      int ch = tiny ? 36 : (compact ? 40 : 56);
      Item[] icons = new Item[]{Items.IRON_SWORD, Items.GRASS_BLOCK, Items.WITHER_SKELETON_SKULL};
      for (int i = 0; i < 3; i++) {
         int cx = x1 + i * (cw + gap);
         boolean sel = this.ui.getGameMode() == MODES[i];
         boolean hov = RenderUtil.isHovered(mouseX, mouseY, cx, y, cx + cw, y + ch);
         float p = this.hover("mode" + i, sel);
         float h = this.hover("modeh" + i, hov);
         int accent = i == 2 ? -38015 : Theme.accent();
         if (p > 0.02F) {
            Fx.glowRect(ctx, cx - 6, y - 2, cx + cw + 6, y + ch + 6, ColorUtil.withAlpha(accent, Math.round(60 * p)));
         }

         RenderUtil.roundedRect(ctx, cx, y - Math.round(2 * h), cx + cw, y + ch - Math.round(2 * h), 7,
            ColorUtil.lerp(ColorUtil.withAlpha(Theme.BACKGROUND, 214), ColorUtil.withAlpha(accent, 70), p));
         RenderUtil.roundedOutline(ctx, cx, y - Math.round(2 * h), cx + cw, y + ch - Math.round(2 * h), 7,
            sel ? ColorUtil.withAlpha(accent, 230) : ColorUtil.lerp(486539263, ColorUtil.withAlpha(accent, 150), h));
         int iy = y + 6 - Math.round(2 * h);
         ItemStack st = i == 2 ? null : ModuleIcons.stack(icons[i]);
         if (i == 2) {
            this.heart(ctx, cx + cw / 2 - 7, iy + 1 - Math.round(2 * p), sel);
         } else if (st != null) {
            ctx.pose().pushMatrix();
            ctx.pose().translate(cx + cw / 2.0F - 8.0F, iy - 1);
            float sc = 1.15F + 0.15F * p;
            ctx.pose().translate(8.0F, 8.0F);
            ctx.pose().scale(sc, sc);
            ctx.pose().translate(-8.0F, -8.0F);
            ctx.renderItem(st, 0, 0);
            ctx.pose().popMatrix();
         }

         Fonts.drawCentered(ctx, MODES[i].displayName.getString(), cx + cw / 2, iy + 21, sel ? -1 : -1906960, false);
         if (!compact) {
            Fonts.drawCentered(ctx, Fonts.trim(MODE_INFO[i], cw - 6), cx + cw / 2, iy + 33, sel ? -2039584 : Theme.TEXT_DIM, false);
         }
         int fi = i;
         this.hits.add(new Hit(cx, y, cx + cw, y + ch, () -> this.ui.setGameMode(MODES[fi])));
      }

      y += ch + gapY;
      Fonts.draw(ctx, "DIFFICULTY", x1, y, Theme.TEXT_DIM, false);
      y += 12;
      boolean hardcore = this.ui.isHardcore();
      int sw = (x2 - x1) / 4;
      RenderUtil.roundedRect(ctx, x1, y, x2, y + 20, 6, ColorUtil.withAlpha(Theme.BACKGROUND, 214));
      int cur = java.util.Arrays.asList(DIFFICULTIES).indexOf(this.ui.getDifficulty());
      float knob = this.anim.getOrDefault("diff", (float)cur);
      knob += (cur - knob) * Math.min(1.0F, this.frameDt * 14.0F);
      this.anim.put("diff", knob);
      int kx = x1 + Math.round(knob * sw);
      int kc = ColorUtil.lerp(DIFFICULTY_COLOR[Math.max(0, (int)Math.floor(knob))], DIFFICULTY_COLOR[Math.min(3, (int)Math.ceil(knob))], knob - (float)Math.floor(knob));
      RenderUtil.roundedRect(ctx, kx + 2, y + 2, kx + sw - 2, y + 18, 5, ColorUtil.withAlpha(kc, 90));
      RenderUtil.roundedOutline(ctx, kx + 2, y + 2, kx + sw - 2, y + 18, 5, ColorUtil.withAlpha(kc, 220));
      for (int i = 0; i < 4; i++) {
         int dx = x1 + i * sw;
         boolean locked = hardcore && i != 3;
         String label = DIFFICULTIES[i].getDisplayName().getString();
         int color = i == cur ? -1 : (locked ? Theme.TEXT_DIM : -1906960);
         RenderUtil.roundedRect(ctx, dx + 7, y + 8, dx + 11, y + 12, 2, ColorUtil.withAlpha(DIFFICULTY_COLOR[i], locked ? 90 : 255));
         Fonts.draw(ctx, Fonts.trim(label, sw - 18), dx + 14, y + 6, color, false);
         if (!locked) {
            int fi = i;
            this.hits.add(new Hit(dx, y, dx + sw, y + 20, () -> this.ui.setDifficulty(DIFFICULTIES[fi])));
         }
      }

      y += 20 + gapY;
      Fonts.draw(ctx, "WORLD TYPE", x1, y, Theme.TEXT_DIM, false);
      y += 12;
      int px = x1;
      List<WorldTypeEntry> types = this.ui.getNormalPresetList();
      if (tiny && !types.isEmpty()) {
         int idx = Math.max(0, types.indexOf(this.ui.getWorldType()));
         WorldTypeEntry e = types.get(idx);
         RenderUtil.roundedRect(ctx, x1, y, x2, y + 20, 6, ColorUtil.withAlpha(Theme.BACKGROUND, 214));
         RenderUtil.roundedOutline(ctx, x1, y, x2, y + 20, 6, ColorUtil.withAlpha(Theme.accent(), 150));
         String label = e.describePreset().getString();
         int lx = (x1 + x2) / 2 - (Fonts.width(label) + 13) / 2;
         this.typeIcon(ctx, this.typeName(e), lx, y + 6, true);
         Fonts.draw(ctx, label, lx + 13, y + 6, -1, false);
         boolean lh = RenderUtil.isHovered(mouseX, mouseY, x1, y, x1 + 22, y + 20);
         boolean rh = RenderUtil.isHovered(mouseX, mouseY, x2 - 22, y, x2, y + 20);
         Fonts.draw(ctx, "<", x1 + 8, y + 6, lh ? -1 : Theme.TEXT_DIM, false);
         Fonts.draw(ctx, ">", x2 - 8 - Fonts.width(">"), y + 6, rh ? -1 : Theme.TEXT_DIM, false);
         List<WorldTypeEntry> all = types;
         int n = all.size();
         this.hits.add(new Hit(x1 + 22, y, x2, y + 20, () -> this.ui.setWorldType(all.get((idx + 1) % n))));
         this.hits.add(new Hit(x1, y, x1 + 22, y + 20, () -> this.ui.setWorldType(all.get((idx + n - 1) % n))));
         types = List.of();
      }

      for (WorldTypeEntry e : types) {
         String label = e.describePreset().getString();
         int pw = Fonts.width(label) + 28;
         if (px + pw > x2 && px > x1) {
            px = x1;
            y += 24;
         }

         boolean sel = e.equals(this.ui.getWorldType());
         boolean hov = RenderUtil.isHovered(mouseX, mouseY, px, y, px + pw, y + 20);
         float p = this.hover("type" + label, sel);
         RenderUtil.roundedRect(ctx, px, y, px + pw, y + 20, 10,
            ColorUtil.lerp(hov ? 587202559 : ColorUtil.withAlpha(Theme.BACKGROUND, 214), ColorUtil.withAlpha(Theme.accent(), 200), p));
         RenderUtil.roundedOutline(ctx, px, y, px + pw, y + 20, 10, sel ? Theme.accentLight() : (hov ? ColorUtil.withAlpha(Theme.accent(), 150) : 486539263));
         this.typeIcon(ctx, this.typeName(e), px + 7, y + 6, sel);
         Fonts.draw(ctx, label, px + 20, y + 6, sel ? -1 : -1906960, false);
         this.hits.add(new Hit(px, y, px + pw, y + 20, () -> this.ui.setWorldType(e)));
         px += pw + 5;
      }

      y += 20 + gapY;
      Fonts.draw(ctx, "OPTIONS", x1, y, Theme.TEXT_DIM, false);
      y += 12;
      if (compact) {
         // chips instead of switches: the label itself shows on/off
         String[] labels = {"Cheats", "Structures", "Bonus chest"};
         boolean[] on = {this.ui.isAllowCommands(), this.ui.isGenerateStructures(), this.ui.isBonusChest()};
         boolean[] ok = {!hardcore, true, true};
         Runnable[] flip = {() -> this.ui.setAllowCommands(!this.ui.isAllowCommands()),
            () -> this.ui.setGenerateStructures(!this.ui.isGenerateStructures()), () -> this.ui.setBonusChest(!this.ui.isBonusChest())};
         int cx = x1;
         for (int i = 0; i < 3; i++) {
            int pw = Fonts.width(labels[i]) + 22;
            boolean hov = ok[i] && RenderUtil.isHovered(mouseX, mouseY, cx, y, cx + pw, y + 20);
            float p = this.hover("chip" + i, on[i] && ok[i]);
            RenderUtil.roundedRect(ctx, cx, y, cx + pw, y + 20, 10,
               ColorUtil.lerp(hov ? 587202559 : ColorUtil.withAlpha(Theme.BACKGROUND, 214), ColorUtil.withAlpha(Theme.accent(), 200), p));
            RenderUtil.roundedOutline(ctx, cx, y, cx + pw, y + 20, 10, p > 0.5F ? Theme.accentLight() : (hov ? ColorUtil.withAlpha(Theme.accent(), 150) : 486539263));
            RenderUtil.roundedRect(ctx, cx + 7, y + 7, cx + 13, y + 13, 3, p > 0.5F ? -1 : ColorUtil.withAlpha(-1, ok[i] ? 70 : 30));
            Fonts.draw(ctx, labels[i], cx + 17, y + 6, ok[i] ? (p > 0.5F ? -1 : -1906960) : Theme.TEXT_DIM, false);
            if (ok[i]) {
               this.hits.add(new Hit(cx, y, cx + pw, y + 20, flip[i]));
            }
            cx += pw + 5;
         }
         return;
      }
      y = this.toggle(ctx, x1, y, x2, mouseX, mouseY, "Allow commands", hardcore ? "Off in Hardcore" : "Cheats like /gamemode and /tp",
         this.ui.isAllowCommands(), !hardcore, () -> this.ui.setAllowCommands(!this.ui.isAllowCommands()));
      y = this.toggle(ctx, x1, y, x2, mouseX, mouseY, "Generate structures", "Villages, temples, strongholds...",
         this.ui.isGenerateStructures(), true, () -> this.ui.setGenerateStructures(!this.ui.isGenerateStructures()));
      this.toggle(ctx, x1, y, x2, mouseX, mouseY, "Bonus chest", "A starter chest near spawn",
         this.ui.isBonusChest(), true, () -> this.ui.setBonusChest(!this.ui.isBonusChest()));
   }

   /** Hardcore's icon: the hardcore heart, pulsing when picked. */
   private void heart(GuiGraphics ctx, int x, int y, boolean sel) {
      String[] rows = new String[]{".##...##.", "####.####", "#########", "#########", ".#######.", "..#####..", "...###...", "....#...."};
      float beat = sel ? 1.0F + 0.08F * (float)Math.max(0.0, Math.sin(Fx.time() * 6.0F)) : 1.0F;
      ctx.pose().pushMatrix();
      ctx.pose().translate(x + 7.0F, y + 6.0F);
      ctx.pose().scale(beat, beat);
      for (int r = 0; r < rows.length; r++) {
         for (int c = 0; c < rows[r].length(); c++) {
            if (rows[r].charAt(c) == '#') {
               int px = -9 + c * 2;
               int py = -8 + r * 2;
               int col = r < 2 && c > 0 && c < 3 ? -26215 : (sel ? -1888478 : -5167053);
               ctx.fill(px, py, px + 2, py + 2, col);
            }
         }
      }

      ctx.pose().popMatrix();
   }

   private void typeIcon(GuiGraphics ctx, String type, int x, int y, boolean sel) {
      int c = sel ? -1 : Theme.accentLight();
      switch (type) {
         case "flat" -> {
            ctx.fill(x, y + 5, x + 9, y + 7, c);
            ctx.fill(x, y + 7, x + 9, y + 8, ColorUtil.withAlpha(c, 120));
         }
         case "amplified" -> {
            ctx.fill(x + 1, y + 3, x + 3, y + 8, c);
            ctx.fill(x + 3, y, x + 5, y + 8, c);
            ctx.fill(x + 5, y + 4, x + 8, y + 8, c);
         }
         case "large_biomes" -> {
            RenderUtil.roundedRect(ctx, x, y, x + 9, y + 8, 2, ColorUtil.withAlpha(c, 90));
            ctx.fill(x + 4, y, x + 5, y + 8, c);
            ctx.fill(x, y + 4, x + 9, y + 5, c);
         }
         case "single_biome_surface" -> RenderUtil.roundedRect(ctx, x + 1, y + 1, x + 8, y + 8, 3, c);
         default -> {
            ctx.fill(x, y + 5, x + 9, y + 8, c);
            ctx.fill(x + 1, y + 3, x + 4, y + 5, c);
            ctx.fill(x + 5, y + 2, x + 8, y + 5, c);
         }
      }
   }

   private int toggle(GuiGraphics ctx, int x1, int y, int x2, int mouseX, int mouseY, String title, String sub, boolean on, boolean enabled, Runnable flip) {
      boolean hov = enabled && RenderUtil.isHovered(mouseX, mouseY, x1, y, x2, y + 24);
      float h = this.hover("row" + title, hov);
      if (h > 0.02F) {
         RenderUtil.roundedRect(ctx, x1 - 4, y, x2 + 4, y + 24, 5, ColorUtil.withAlpha(-1, Math.round(14 * h)));
      }

      if (sub == null) {
         Fonts.draw(ctx, Fonts.trim(title, x2 - x1 - 28), x1, y + 8, enabled ? -1906960 : Theme.TEXT_DIM, false);
      } else {
         Fonts.draw(ctx, title, x1, y + 3, enabled ? -1906960 : Theme.TEXT_DIM, false);
         Fonts.draw(ctx, Fonts.trim(sub, x2 - x1 - 40), x1, y + 13, Theme.TEXT_DIM, false);
      }
      float p = this.hover("sw" + title, on && enabled);
      int sx = x2 - 24;
      int sy = y + 6;
      RenderUtil.roundedRect(ctx, sx, sy, sx + 24, sy + 12, 6, ColorUtil.lerp(enabled ? 1442840575 : 587202559, Theme.accent(), p));
      int kx = sx + 2 + Math.round(12 * p);
      RenderUtil.roundedRect(ctx, kx, sy + 2, kx + 8, sy + 10, 4, enabled ? -1 : -8355712);
      if (enabled) {
         this.hits.add(new Hit(x1, y, x2, y + 24, flip));
      }

      return y + 26;
   }

   // ------------------------------------------------------------------ footer

   private void renderFooter(GuiGraphics ctx, int x1, int x2, int mouseX, int mouseY) {
      int y = this.height - 32;
      boolean can = !this.name.getValue().isBlank();
      int cw = 150;
      boolean ch = can && RenderUtil.isHovered(mouseX, mouseY, x2 - cw, y, x2, y + 24);
      float cp = this.hover("create", ch);
      if (can) {
         Fx.glowRect(ctx, x2 - cw - 14, y - 8, x2 + 14, y + 32, ColorUtil.withAlpha(Theme.accent(), Math.round(40 + 60 * cp)));
      }

      RenderUtil.roundedRect(ctx, x2 - cw, y, x2, y + 24, 7, can ? ColorUtil.lerp(Theme.accent(), Theme.accentLight(), cp * 0.35F) : Theme.SWITCH_OFF);
      float sweep = Fx.time() * 0.35F % 1.6F;
      int swx = x2 - cw + Math.round((cw + 40) * sweep) - 40;
      int s1 = Math.max(x2 - cw + 4, swx);
      int s2 = Math.min(x2 - 4, swx + 40);
      if (can && s2 > s1) {
         RenderUtil.horizontalGradient(ctx, s1, y + 1, (s1 + s2) / 2, y + 23, 16777215, 721420287);
         RenderUtil.horizontalGradient(ctx, (s1 + s2) / 2, y + 1, s2, y + 23, 721420287, 16777215);
      }

      Fonts.drawCentered(ctx, "Create World", x2 - cw / 2, y + 8, can ? -1 : Theme.TEXT_DIM, false);
      if (can) {
         this.hits.add(new Hit(x2 - cw, y, x2, y + 24, this::create));
      }

      int bx = x2 - cw - 8 - 80;
      this.ghost(ctx, bx, y, 80, "Cancel", mouseX, mouseY, this::onClose);
      this.ghost(ctx, x1, y, 96, "Advanced...", mouseX, mouseY, this::advanced);
      if (x1 + 104 + Fonts.width("Game rules, data packs") < bx - 8) {
         Fonts.draw(ctx, "Game rules, data packs", x1 + 104, y + 8, Theme.TEXT_DIM, false);
      }
   }

   private void ghost(GuiGraphics ctx, int x, int y, int w, String label, int mouseX, int mouseY, Runnable action) {
      boolean h = RenderUtil.isHovered(mouseX, mouseY, x, y, x + w, y + 24);
      float p = this.hover("ghost" + label, h);
      RenderUtil.roundedRect(ctx, x, y, x + w, y + 24, 7, ColorUtil.lerp(ColorUtil.withAlpha(Theme.BACKGROUND, 200), ColorUtil.withAlpha(Theme.accent(), 90), p));
      RenderUtil.roundedOutline(ctx, x, y, x + w, y + 24, 7, ColorUtil.lerp(822083583, Theme.accentLight(), p));
      Fonts.drawCentered(ctx, label, x + w / 2, y + 8, -1906960, false);
      this.hits.add(new Hit(x, y, x + w, y + 24, action));
   }

   // ------------------------------------------------------------------ actions

   private void create() {
      if (!this.name.getValue().isBlank()) {
         ((CreateWorldScreenAccess)this.vanilla).nightshade$create();
      }
   }

   private void advanced() {
      ADVANCED.add(this.vanilla);
      this.minecraft.setScreen(this.vanilla);
   }

   public void onClose() {
      this.vanilla.onClose();
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      if (button != 0) {
         return false;
      }

      boolean inName = RenderUtil.isHovered(mouseX, mouseY, this.nameX, this.nameY, this.nameX + this.nameW, this.nameY + 20);
      boolean inSeed = RenderUtil.isHovered(mouseX, mouseY, this.seedX, this.seedY, this.seedX + this.seedW, this.seedY + 20);
      this.name.setFocused(inName);
      this.seed.setFocused(inSeed);
      if (inName || inSeed) {
         this.setFocused(inName ? this.name : this.seed);
         return false;
      }

      // newest first: whatever was drawn last (footer, on top) gets the click
      List<Hit> snap = new ArrayList<>(this.hits);
      for (int i = snap.size() - 1; i >= 0; i--) {
         Hit h = snap.get(i);
         if (RenderUtil.isHovered(mouseX, mouseY, h.x1, h.y1, h.x2, h.y2)) {
            h.action.run();
            return true;
         }
      }

      return false;
   }

   @Override
   protected boolean onKeyPressed(int keyCode, int scanCode, int modifiers) {
      if (keyCode == 257 || keyCode == 335) {
         this.create();
         return true;
      }

      return false;
   }
}
