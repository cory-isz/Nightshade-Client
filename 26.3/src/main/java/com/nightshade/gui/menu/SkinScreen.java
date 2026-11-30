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
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.PlayerSkin;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import com.mojang.blaze3d.platform.InputConstants;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Skins: a library of saved skins (from a file, from another player, or the one you wear now), a 3D preview, "Try on"
 * (only you see it) and "Wear" (uploads it to your Microsoft account so everyone sees it).
 */
public final class SkinScreen extends NsMenuScreen {
    private static final int PREVIEW_ENTITY_ID = -4242;
    private static final long WEAR_COOLDOWN_MS = 15_000L;
    private static final long RATE_LIMIT_COOLDOWN_MS = 60_000L;
    /** Test hook: a stand-in access token so the self-test can wear skins on its offline account. */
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
    private float yaw = 20f;
    private float pitch = 0f;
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

    // layout (worked out each frame)
    private int px1, py1, px2, py2, lx2, gx1, gy1, gy2;

    public SkinScreen(@Nullable Screen parent) {
        super(Component.literal("Skins"));
        this.parent = parent;
    }

    // ------------------------------------------------------------------ state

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
        }
        Account account = account();
        if (!NightshadeClient.client().accounts().isPremium() || account.accessToken() == null || account.accessToken().length() <= 20) {
            return null;
        }
        return account.accessToken();
    }

    private boolean canWear() {
        return token() != null;
    }

    @Nullable
    private SkinLibrary.Entry selected() {
        return library().byId(selectedId);
    }

    private void refresh() {
        entries = library().entries();
        if (selectedId == null || library().byId(selectedId) == null) {
            String worn = library().worn();
            selectedId = worn != null && library().byId(worn) != null ? worn : entries.isEmpty() ? null : entries.get(0).id;
        }
        SkinLibrary.Entry e = selected();
        model.label(e != null && e.slim ? "Arms: Slim" : "Arms: Classic");
    }

    private void select(SkinLibrary.Entry e) {
        selectedId = e.id;
        refresh();
    }

    private void setStatus(String text, int color) {
        status = text;
        statusColor = color;
    }

    @Override
    protected void init() {
        nameField = new EditBox(font, 0, 0, 100, 14, Component.literal("Player name"));
        nameField.setMaxLength(16);
        nameField.setBordered(false);
        nameField.setTextColor(Theme.TEXT);
        nameField.setHint(Component.literal("Player name"));
        addWidget(nameField);
        refresh();
    }

    /** Preview texture for a saved skin (64x32 skins upgraded to 64x64 like Minecraft does). */
    @Nullable
    private Identifier texture(SkinLibrary.Entry e) {
        Identifier id = textures.get(e.id);
        if (id != null) {
            return id;
        }
        try {
            NativeImage image = NativeImage.read(library().png(e));
            if (image.getHeight() == 32) {
                image = LocalSkin.upgradeLegacy(image);
            }
            id = Identifier.fromNamespaceAndPath("nightshade", "skinlib/" + e.id);
            minecraft.getTextureManager().register(id, new DynamicTexture(() -> "nightshade skin " + e.id, image));
            textures.put(e.id, id);
            return id;
        } catch (Exception ex) {
            return null;
        }
    }

    private void forgetTexture(String entryId) {
        Identifier id = textures.remove(entryId);
        if (id != null) {
            minecraft.getTextureManager().release(id);
        }
    }

    // ------------------------------------------------------------------ actions

    private interface Call {
        void call() throws Exception;
    }

    private void run(String working, Call call) {
        if (busy) {
            return;
        }
        busy = true;
        setStatus(working, Theme.accentLight());
        CompletableFuture.runAsync(() -> {
            try {
                call.call();
            } catch (SkinService.RateLimited e) {
                cooldownUntil = System.currentTimeMillis() + RATE_LIMIT_COOLDOWN_MS;
                setStatus(e.getMessage(), Theme.DANGER);
            } catch (Exception e) {
                setStatus(e instanceof java.io.IOException && e.getMessage() != null && !(e instanceof java.net.ConnectException)
                        ? e.getMessage() : Http.describe(e), Theme.DANGER);
            } finally {
                busy = false;
            }
        }, Util.nonCriticalIoPool());
    }

    private void onRender(Runnable r) {
        minecraft.execute(r);
    }

    /** Native file picker (SDL in Minecraft 26.3+). It is asynchronous; the result is loaded on the render thread. */
    private static org.lwjgl.sdl.SDL_DialogFileCallback dialogCallback;
    private static java.nio.ByteBuffer filterName;
    private static java.nio.ByteBuffer filterPattern;
    private static org.lwjgl.sdl.SDL_DialogFileFilter.Buffer filters;

    private void chooseFile() {
        if (dialogCallback != null) {
            return; // a dialog is already open
        }
        try {
            filterName = org.lwjgl.system.MemoryUtil.memUTF8("PNG skin (64x64)");
            filterPattern = org.lwjgl.system.MemoryUtil.memUTF8("png");
            filters = org.lwjgl.sdl.SDL_DialogFileFilter.calloc(1);
            filters.get(0).name(filterName).pattern(filterPattern);
            dialogCallback = org.lwjgl.sdl.SDL_DialogFileCallback.create((userdata, fileList, filter) -> {
                String chosen = null;
                if (fileList != 0L) {
                    long first = org.lwjgl.system.MemoryUtil.memGetAddress(fileList);
                    if (first != 0L) {
                        chosen = org.lwjgl.system.MemoryUtil.memUTF8(first);
                    }
                }
                final String path = chosen;
                minecraft.execute(() -> {
                    freeDialog();
                    if (path != null) {
                        load(Path.of(path));
                    }
                });
            });
            org.lwjgl.sdl.SDLDialog.SDL_ShowOpenFileDialog(dialogCallback, 0L, minecraft.getWindow().handle(), filters, (CharSequence) null, false);
        } catch (Throwable t) {
            freeDialog();
            setStatus("File picker unavailable - drag a PNG onto this window instead", Theme.WARNING);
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
            org.lwjgl.system.MemoryUtil.memFree(filterName);
            filterName = null;
        }
        if (filterPattern != null) {
            org.lwjgl.system.MemoryUtil.memFree(filterPattern);
            filterPattern = null;
        }
    }

    /** Dropping PNG files onto the window adds them too. */
    @Override
    public void onFilesDrop(List<Path> paths) {
        for (Path path : paths) {
            if (path.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".png")) {
                load(path);
            }
        }
    }

    /** Adds a skin file to the library and selects it. Returns an error message or null (also used by the test). */
    @Nullable
    public String load(Path path) {
        try {
            byte[] png = Files.readAllBytes(path);
            String problem = SkinLibrary.validate(png);
            if (problem != null) {
                setStatus(problem, Theme.DANGER);
                return problem;
            }
            SkinLibrary.Entry e = library().add(path.getFileName().toString(), png, guessSlim(png), "file");
            forgetTexture(e.id);
            select(e);
            setStatus("Saved " + e.name + (e.slim ? " (slim arms detected)" : ""), Theme.SUCCESS);
            return null;
        } catch (Exception ex) {
            String msg = ex instanceof java.io.IOException && ex.getMessage() != null ? ex.getMessage() : "Not a valid PNG image";
            setStatus(msg, Theme.DANGER);
            return msg;
        }
    }

    /** Slim skins leave the outer column of each arm empty. */
    private static boolean guessSlim(byte[] png) {
        try (NativeImage image = NativeImage.read(png)) {
            if (image.getHeight() != 64) {
                return false;
            }
            return ((image.getPixel(54, 20) >>> 24) == 0) && ((image.getPixel(55, 31) >>> 24) == 0);
        } catch (Exception e) {
            return false;
        }
    }

    private void copyPlayer() {
        String name = nameField.getValue().trim();
        if (name.isEmpty()) {
            setStatus("Type a player name first", Theme.WARNING);
            return;
        }
        run("Looking up " + name + "...", () -> {
            SkinService.Fetched f = service.player(name);
            SkinLibrary.Entry e = library().add(f.name(), f.png(), f.slim(), "player:" + f.name());
            onRender(() -> {
                forgetTexture(e.id);
                select(e);
                nameField.setValue("");
            });
            setStatus("Saved " + f.name() + "'s skin - Try on or Wear it", Theme.SUCCESS);
        });
    }

    private void saveCurrent() {
        String token = token();
        if (token == null) {
            return;
        }
        String name = account().name();
        run("Getting your skin...", () -> {
            SkinService.Fetched f = service.current(token, name);
            if (f == null) {
                setStatus("You're wearing a default skin - nothing to save", Theme.WARNING);
                return;
            }
            SkinLibrary.Entry e = library().add(name, f.png(), f.slim(), "current");
            onRender(() -> {
                forgetTexture(e.id);
                select(e);
                if (library().worn() == null) {
                    library().markWorn(e);
                }
            });
            setStatus("Saved the skin you wear now", Theme.SUCCESS);
        });
    }

    private void toggleModel() {
        SkinLibrary.Entry e = selected();
        if (e == null) {
            return;
        }
        library().setSlim(e, !e.slim);
        refresh();
        if (e.id.equals(LocalSkin.entryId()) && LocalSkin.isTryOn()) {
            tryOnEntry(library().byId(e.id), false);
        }
    }

    private void tryOn() {
        SkinLibrary.Entry e = selected();
        if (e == null) {
            return;
        }
        if (LocalSkin.isTryOn() && e.id.equals(LocalSkin.entryId())) {
            LocalSkin.clear();
            setStatus("Took it off - you look like your real skin again", Theme.TEXT_MUTED);
            return;
        }
        tryOnEntry(e, true);
    }

    private void tryOnEntry(@Nullable SkinLibrary.Entry e, boolean announce) {
        if (e == null) {
            return;
        }
        try {
            LocalSkin.show(library().png(e), e.slim, e.id, true);
            if (announce) {
                setStatus("Trying on " + e.name + " - only you can see it (press F5 in game)", Theme.SUCCESS);
            }
        } catch (Exception ex) {
            setStatus("Couldn't show that skin", Theme.DANGER);
        }
    }

    private void wear() {
        SkinLibrary.Entry e = selected();
        String token = token();
        if (e == null || token == null || System.currentTimeMillis() < cooldownUntil) {
            return;
        }
        byte[] png;
        try {
            png = library().png(e);
        } catch (Exception ex) {
            setStatus("That skin file is missing", Theme.DANGER);
            return;
        }
        boolean slim = e.slim;
        run("Wearing " + e.name + "...", () -> {
            service.upload(token, png, slim);
            cooldownUntil = System.currentTimeMillis() + WEAR_COOLDOWN_MS;
            onRender(() -> {
                library().markWorn(e);
                try {
                    LocalSkin.show(png, slim, e.id, false);
                } catch (Exception ignored) {
                    // the upload worked; the instant local swap is only a nicety
                }
                NightshadeClient.client().accounts().forgetSkin(account());
            });
            setStatus("You're now wearing " + e.name + " - everyone sees it on servers you join", Theme.SUCCESS);
        });
    }

    private void deleteSelected() {
        SkinLibrary.Entry e = selected();
        if (e == null) {
            return;
        }
        if (e.id.equals(LocalSkin.entryId()) && LocalSkin.isTryOn()) {
            LocalSkin.clear();
        }
        forgetTexture(e.id);
        library().remove(e);
        selectedId = null;
        refresh();
        setStatus("Deleted " + e.name + " from your library", Theme.TEXT_MUTED);
    }

    private void reset() {
        String token = token();
        if (token == null || System.currentTimeMillis() < cooldownUntil) {
            return;
        }
        run("Switching to the default skin...", () -> {
            service.reset(token);
            cooldownUntil = System.currentTimeMillis() + WEAR_COOLDOWN_MS;
            onRender(() -> {
                LocalSkin.clear();
                library().markWorn(null);
                NightshadeClient.client().accounts().forgetSkin(account());
            });
            setStatus("Switched to the default skin", Theme.SUCCESS);
        });
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void removed() {
        for (String id : List.copyOf(textures.keySet())) {
            forgetTexture(id);
        }
        super.removed();
    }

    // ------------------------------------------------------------------ drawing

    private void layout() {
        int w = Math.min(width - 20, 560);
        int h = Math.min(height - 20, 330);
        px1 = (width - w) / 2;
        py1 = (height - h) / 2;
        px2 = px1 + w;
        py2 = py1 + h;
        lx2 = px1 + Math.max(130, Math.min(190, w * 34 / 100));
        gx1 = lx2 + 10;
        gy1 = py1 + 74;
        gy2 = py2 - 50;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
        layout();
        RenderUtil.roundedRect(ctx, px1, py1, px2, py2, 8, Theme.BACKGROUND);
        RenderUtil.roundedOutline(ctx, px1, py1, px2, py2, 8, Theme.BORDER);
        Fonts.draw(ctx, "Skins", px1 + 14, py1 + 11, Theme.TEXT, false);
        Account account = account();
        String who = account.name() + (canWear() ? " (Microsoft)" : " (Try on only)");
        Fonts.draw(ctx, Fonts.trim(who, lx2 - px1 - 20), px1 + 14, py1 + 23, Theme.TEXT_DIM, false);

        boolean free = !busy;
        int wait = (int) Math.max(0, (cooldownUntil - System.currentTimeMillis() + 999) / 1000);
        SkinLibrary.Entry sel = selected();

        drawPreview(ctx, sel);
        model.enabled(sel != null).render(ctx, px1 + 10, py2 - 44, lx2 - px1 - 14, 18, mouseX, mouseY);

        // top-right: add / save / copy a player
        int rx2 = px2 - 12;
        int bw = (rx2 - gx1 - 6) / 2;
        addFile.enabled(free).render(ctx, gx1, py1 + 10, bw, 18, mouseX, mouseY);
        saveCurrent.enabled(free && canWear()).render(ctx, gx1 + bw + 6, py1 + 10, bw, 18, mouseX, mouseY);
        int fieldX2 = rx2 - 60;
        RenderUtil.roundedRect(ctx, gx1, py1 + 34, fieldX2, py1 + 52, 4, ColorUtil.withAlpha(Theme.PANEL, 0xE0));
        RenderUtil.roundedOutline(ctx, gx1, py1 + 34, fieldX2, py1 + 52, 4, nameField.isFocused() ? Theme.accent() : Theme.BORDER);
        nameField.setX(gx1 + 6);
        nameField.setY(py1 + 39);
        nameField.setWidth(fieldX2 - gx1 - 12);
        nameField.extractRenderState(ctx, mouseX, mouseY, delta);
        copy.enabled(free).render(ctx, fieldX2 + 6, py1 + 34, rx2 - fieldX2 - 6, 18, mouseX, mouseY);
        Fonts.draw(ctx, "Your skins (" + entries.size() + ")", gx1, py1 + 60, Theme.TEXT_MUTED, false);

        drawGrid(ctx, mouseX, mouseY);

        // bottom-right: try on / wear / delete / default
        int ab = (rx2 - gx1 - 18) / 4;
        boolean tryingThis = sel != null && LocalSkin.isTryOn() && sel.id.equals(LocalSkin.entryId());
        tryOn.label(tryingThis ? "Take off" : "Try on").enabled(sel != null).render(ctx, gx1, py2 - 44, ab, 18, mouseX, mouseY);
        wear.label(wait > 0 ? "Wear (" + wait + "s)" : "Wear").enabled(free && sel != null && canWear() && wait == 0)
                .render(ctx, gx1 + ab + 6, py2 - 44, ab, 18, mouseX, mouseY);
        delete.enabled(sel != null && free).render(ctx, gx1 + (ab + 6) * 2, py2 - 44, ab, 18, mouseX, mouseY);
        reset.enabled(free && canWear() && wait == 0).render(ctx, gx1 + (ab + 6) * 3, py2 - 44, ab, 18, mouseX, mouseY);

        String hint = canWear() ? "Wear: everyone sees it. Try on: only you see it."
                : "Wearing needs a Microsoft account - Try on still works";
        Fonts.draw(ctx, Fonts.trim(status.isEmpty() ? hint : status, px2 - px1 - 110), px1 + 14, py2 - 18,
                status.isEmpty() ? Theme.TEXT_DIM : statusColor, false);
        back.render(ctx, px2 - 82, py2 - 22, 70, 16, mouseX, mouseY);
        Notifications.renderIfEnabled(ctx);
    }

    private void drawPreview(GuiGraphicsExtractor ctx, @Nullable SkinLibrary.Entry sel) {
        int x1 = px1 + 10;
        int y1 = py1 + 36;
        int x2 = lx2 - 4;
        int y2 = py2 - 50;
        RenderUtil.roundedRect(ctx, x1, y1, x2, y2, 8, ColorUtil.withAlpha(Theme.PANEL, 0x90));
        int cx = (x1 + x2) / 2;
        int floor = y2 - 14;
        ctx.fill(cx - (x2 - x1) / 4, floor - 3, cx + (x2 - x1) / 4, floor, ColorUtil.withAlpha(Theme.accent(), 0x30));
        if (!dragging) {
            yaw += 0.25f;
        }
        PlayerSkin base = baseSkin();
        PlayerSkin skin = base;
        if (sel != null) {
            Identifier tex = texture(sel);
            if (tex != null) {
                skin = LocalSkin.of(tex, sel.slim, base);
            }
        }
        AvatarRenderState s = new AvatarRenderState();
        s.entityType = net.minecraft.world.entity.EntityTypes.PLAYER;
        s.id = PREVIEW_ENTITY_ID;
        s.skin = skin;
        s.ageInTicks = (System.currentTimeMillis() % 3_600_000L) / 50f;
        s.bodyRot = 180f + yaw;
        s.scale = 1f;
        s.ageScale = 1f;
        s.boundingBoxWidth = 0.6f;
        s.boundingBoxHeight = 1.8f;
        s.eyeHeight = 1.62f;
        s.pose = Pose.STANDING;
        s.lightCoords = 0xF000F0;
        s.showHat = s.showJacket = s.showLeftPants = s.showRightPants = s.showLeftSleeve = s.showRightSleeve = true;
        int size = (int) Math.min((x2 - x1) / 2.6f, (floor - y1 - 18) / 2.25f);
        Quaternionf rot = new Quaternionf().rotateZ((float) Math.PI);
        Quaternionf cam = new Quaternionf().rotateX((float) Math.toRadians(pitch));
        rot.mul(cam);
        ctx.entity(s, size, new Vector3f(0f, s.boundingBoxHeight / 2f + 0.0625f, 0f), rot, cam, x1 + 2, y1 + 14, x2 - 2, floor + 2);
        String label = sel == null ? "Your skin now" : sel.name;
        Fonts.drawCentered(ctx, Fonts.trim(label, x2 - x1 - 10), cx, y1 + 5, Theme.TEXT, false);
    }

    private PlayerSkin baseSkin() {
        if (minecraft.player != null) {
            return LocalSkin.apply(minecraft.player.getSkin());
        }
        try {
            return NightshadeClient.client().accounts().skin(account());
        } catch (RuntimeException e) {
            return net.minecraft.client.resources.DefaultPlayerSkin.get(minecraft.getUser().getProfileId());
        }
    }

    private static final int CARD_W = 58;
    private static final int CARD_H = 66;

    private int cols() {
        return Math.max(1, (px2 - 12 - gx1 + 6) / (CARD_W + 6));
    }

    private int maxScroll() {
        int rows = (entries.size() + cols() - 1) / cols();
        return Math.max(0, rows * (CARD_H + 6) - (gy2 - gy1));
    }

    private void drawGrid(GuiGraphicsExtractor ctx, int mx, int my) {
        scroll = Math.max(0, Math.min(scroll, maxScroll()));
        int midX = (gx1 + px2 - 12) / 2;
        if (entries.isEmpty()) {
            Fonts.drawCentered(ctx, "No saved skins yet", midX, (gy1 + gy2) / 2 - 8, Theme.TEXT_MUTED, false);
            Fonts.drawCentered(ctx, "Add a PNG, copy a player or save your skin", midX, (gy1 + gy2) / 2 + 4, Theme.TEXT_DIM, false);
            return;
        }
        ctx.enableScissor(gx1 - 2, gy1, px2 - 8, gy2);
        int cols = cols();
        String worn = library().worn();
        String trying = LocalSkin.isTryOn() ? LocalSkin.entryId() : null;
        for (int i = 0; i < entries.size(); i++) {
            SkinLibrary.Entry e = entries.get(i);
            int x = gx1 + (i % cols) * (CARD_W + 6);
            int y = gy1 + (i / cols) * (CARD_H + 6) - (int) scroll;
            if (y + CARD_H < gy1 || y > gy2) {
                continue;
            }
            boolean hovered = my >= gy1 && my < gy2 && RenderUtil.isHovered(mx, my, x, y, x + CARD_W, y + CARD_H);
            boolean isSel = e.id.equals(selectedId);
            RenderUtil.roundedRect(ctx, x, y, x + CARD_W, y + CARD_H, 6, isSel ? ColorUtil.withAlpha(Theme.SELECTED, 0xF0)
                    : ColorUtil.withAlpha(Theme.PANEL, hovered ? 0xF0 : 0xB0));
            RenderUtil.roundedOutline(ctx, x, y, x + CARD_W, y + CARD_H, 6, isSel ? Theme.accent() : hovered ? 0x50FFFFFF : Theme.BORDER);
            Identifier tex = texture(e);
            int face = 28;
            int fx = x + (CARD_W - face) / 2;
            int fy = y + 9;
            if (tex != null) {
                ctx.blit(RenderPipelines.GUI_TEXTURED, tex, fx, fy, 8, 8, face, face, 8, 8, 64, 64);
                ctx.blit(RenderPipelines.GUI_TEXTURED, tex, fx - 2, fy - 2, 40, 8, face + 4, face + 4, 8, 8, 64, 64);
            }
            Fonts.drawCentered(ctx, Fonts.trim(e.name, CARD_W - 6), x + CARD_W / 2, y + CARD_H - 22, Theme.TEXT, false);
            String tag = e.id.equals(trying) ? "Trying on" : e.id.equals(worn) ? "Wearing" : e.slim ? "Slim" : "Classic";
            int tagColor = e.id.equals(trying) ? Theme.accentLight() : e.id.equals(worn) ? Theme.SUCCESS : Theme.TEXT_DIM;
            Fonts.drawCentered(ctx, tag, x + CARD_W / 2, y + CARD_H - 11, tagColor, false);
        }
        ctx.disableScissor();
    }

    // ------------------------------------------------------------------ input

    @Override
    protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
        if (addFile.click(mouseX, mouseY, button) || saveCurrent.click(mouseX, mouseY, button) || copy.click(mouseX, mouseY, button)
                || model.click(mouseX, mouseY, button) || tryOn.click(mouseX, mouseY, button) || wear.click(mouseX, mouseY, button)
                || delete.click(mouseX, mouseY, button) || reset.click(mouseX, mouseY, button) || back.click(mouseX, mouseY, button)) {
            return true;
        }
        if (RenderUtil.isHovered(mouseX, mouseY, gx1, py1 + 34, px2 - 72, py1 + 52)) {
            setFocused(nameField);
            nameField.setFocused(true);
            return true;
        }
        nameField.setFocused(false);
        if (RenderUtil.isHovered(mouseX, mouseY, px1 + 10, py1 + 36, lx2 - 4, py2 - 50)) {
            dragging = true;
            return true;
        }
        if (button == 0 && mouseY >= gy1 && mouseY < gy2) {
            int cols = cols();
            for (int i = 0; i < entries.size(); i++) {
                int x = gx1 + (i % cols) * (CARD_W + 6);
                int y = gy1 + (i / cols) * (CARD_H + 6) - (int) scroll;
                if (RenderUtil.isHovered(mouseX, mouseY, x, y, x + CARD_W, y + CARD_H)) {
                    select(entries.get(i));
                    setStatus("", Theme.TEXT_DIM);
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    protected boolean onMouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging) {
            yaw += (float) dx * 1.6f;
            pitch = Math.max(-30f, Math.min(30f, pitch + (float) dy * 0.6f));
            return true;
        }
        return false;
    }

    @Override
    protected boolean onMouseReleased(double mx, double my, int button) {
        dragging = false;
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        scroll -= verticalAmount * 20;
        return true;
    }

    @Override
    protected boolean onKeyPressed(int keyCode, int scanCode, int modifiers) {
        if (nameField.isFocused() && (keyCode == InputConstants.KEY_RETURN || keyCode == InputConstants.KEY_NUMPADENTER)) {
            copyPlayer();
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ test hooks

    public String statusForTest() {
        return status;
    }

    public boolean busyForTest() {
        return busy;
    }

    public int countForTest() {
        return library().entries().size();
    }

    @Nullable
    public String selectedNameForTest() {
        SkinLibrary.Entry e = selected();
        return e == null ? null : e.name;
    }

    public boolean selectedSlimForTest() {
        SkinLibrary.Entry e = selected();
        return e != null && e.slim;
    }

    public void copyForTest(String name) {
        nameField.setValue(name);
        copyPlayer();
    }

    public void saveCurrentForTest() {
        saveCurrent();
    }

    public void tryOnForTest() {
        tryOn();
    }

    public void wearForTest() {
        wear();
    }

    public void resetSkinForTest() {
        reset();
    }

    public void deleteForTest() {
        deleteSelected();
    }

    public void toggleModelForTest() {
        toggleModel();
    }

    public void clearCooldownForTest() {
        cooldownUntil = 0;
    }

    public long cooldownLeftForTest() {
        return Math.max(0, cooldownUntil - System.currentTimeMillis());
    }

    public void selectForTest(int index) {
        refresh();
        select(entries.get(index));
    }
}
