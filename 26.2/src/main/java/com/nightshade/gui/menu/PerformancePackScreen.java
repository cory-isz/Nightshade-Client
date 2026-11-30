package com.nightshade.gui.menu;

import com.nightshade.NightshadeClient;
import com.nightshade.gui.widget.NsButton;
import com.nightshade.module.interfaces.Notifications;
import com.nightshade.mods.ModrinthClient;
import com.nightshade.mods.PerformancePack;
import com.nightshade.net.Http;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Boost FPS: installs the Performance Pack mods in one click and measures the difference with a 15-second test. */
public final class PerformancePackScreen extends NsMenuScreen {
    @Nullable
    private final Screen parent;
    private final ModrinthClient modrinth = new ModrinthClient();
    private final Map<PerformancePack.Part, PerformancePack.State> states = new LinkedHashMap<>();
    private final Map<PerformancePack.Part, String> notes = new LinkedHashMap<>();
    private volatile boolean busy;
    private volatile boolean checked;
    private volatile String status = "";
    private volatile int statusColor = Theme.TEXT_DIM;

    private final NsButton boost = new NsButton("Boost FPS", NsButton.Style.PRIMARY, this::installAll);
    private final NsButton test = new NsButton("Test FPS", NsButton.Style.SECONDARY, this::startTest);
    private final NsButton restart = new NsButton("Restart now", NsButton.Style.PRIMARY, this::restart);
    private final NsButton remove = new NsButton("Remove pack", NsButton.Style.DANGER, this::removeAll);
    private final NsButton back = new NsButton("Back", NsButton.Style.SECONDARY, this::onClose);

    private int px1, py1, px2, py2;

    public PerformancePackScreen(@Nullable Screen parent) {
        super(Component.literal("Boost FPS"));
        this.parent = parent;
        for (PerformancePack.Part p : PerformancePack.PARTS) {
            states.put(p, PerformancePack.State.CHECKING);
        }
    }

    @Override
    protected void init() {
        if (!checked && !busy) {
            refresh();
        }
    }

    private void refresh() {
        busy = true;
        CompletableFuture.supplyAsync(() -> PerformancePack.check(modrinth), Util.nonCriticalIoPool())
                .whenComplete((result, failure) -> minecraft.execute(() -> {
                    busy = false;
                    checked = true;
                    if (result != null) {
                        states.putAll(result);
                        for (PerformancePack.Part p : PerformancePack.PARTS) {
                            String c = PerformancePack.conflict(p);
                            if (c != null) {
                                notes.put(p, "Can't run with " + c);
                            }
                        }
                    }
                    if (failure != null) {
                        setStatus("Couldn't reach Modrinth: " + Http.describe(failure), Theme.DANGER);
                    }
                }));
    }

    private void setStatus(String text, int color) {
        status = text;
        statusColor = color;
    }

    private long count(PerformancePack.State s) {
        return states.values().stream().filter(v -> v == s).count();
    }

    // ------------------------------------------------------------------ actions

    private void installAll() {
        if (busy) {
            return;
        }
        List<PerformancePack.Part> todo = new ArrayList<>();
        states.forEach((p, s) -> {
            if (s == PerformancePack.State.READY || s == PerformancePack.State.FAILED) {
                todo.add(p);
            }
        });
        if (todo.isEmpty()) {
            return;
        }
        busy = true;
        CompletableFuture.runAsync(() -> {
            int ok = 0;
            for (PerformancePack.Part p : todo) {
                setStatus("Installing " + p.name() + "...", Theme.accentLight());
                try {
                    PerformancePack.install(p, modrinth, msg -> setStatus(msg, Theme.accentLight()));
                    minecraft.execute(() -> states.put(p, PerformancePack.loaded(p) ? PerformancePack.State.LOADED : PerformancePack.State.RESTART));
                    ok++;
                } catch (Exception e) {
                    String msg = e instanceof java.io.IOException && e.getMessage() != null ? e.getMessage() : Http.describe(e);
                    minecraft.execute(() -> {
                        states.put(p, PerformancePack.State.FAILED);
                        notes.put(p, msg);
                    });
                }
            }
            int done = ok;
            minecraft.execute(() -> {
                busy = false;
                if (done == todo.size()) {
                    setStatus("Installed " + done + (done == 1 ? " mod" : " mods") + " - restart Minecraft to start using them", Theme.SUCCESS);
                } else {
                    setStatus("Installed " + done + " of " + todo.size() + " - the others are marked Failed", Theme.WARNING);
                }
            });
        }, Util.nonCriticalIoPool());
    }

    private void removeAll() {
        if (busy) {
            return;
        }
        int n = PerformancePack.uninstall();
        for (PerformancePack.Part p : PerformancePack.PARTS) {
            if (states.get(p) == PerformancePack.State.RESTART) {
                states.put(p, PerformancePack.State.READY);
            }
        }
        setStatus(n == 0 ? "Nothing to remove" : "Removed " + n + (n == 1 ? " mod" : " mods") + " - restart Minecraft to finish", Theme.TEXT_MUTED);
    }

    private void restart() {
        if (!com.nightshade.util.GameRestart.restart()) {
            NightshadeClient.client().notifications().error("Restart", "Couldn't restart automatically - please close and reopen Minecraft");
        }
    }

    private void startTest() {
        if (minecraft.level == null || PerformancePack.testing()) {
            return;
        }
        PerformancePack.startTest(r -> {
            if (r == null) {
                NightshadeClient.client().notifications().warn("FPS test", "Not enough frames - stay in the game for the whole test");
                return;
            }
            Integer gain = r.packMods() > 0 ? PerformancePack.gainPercent() : null;
            String text = Math.round(r.fps()) + " fps on average, 1% low " + Math.round(r.low())
                    + (gain != null ? " (" + (gain >= 0 ? "+" : "") + gain + "% vs before)" : r.packMods() == 0 ? " - saved as your 'before' result" : "");
            NightshadeClient.client().notifications().success("FPS test", text);
        });
        NightshadeClient.client().notifications().info("FPS test", "Testing for 15 seconds - play or look around normally");
        minecraft.gui.setScreen(null);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void extractRenderState(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
        int w = Math.min(width - 20, 460);
        int h = Math.min(height - 20, 330);
        px1 = (width - w) / 2;
        py1 = (height - h) / 2;
        px2 = px1 + w;
        py2 = py1 + h;
        RenderUtil.roundedRect(ctx, px1, py1, px2, py2, 8, Theme.BACKGROUND);
        RenderUtil.roundedOutline(ctx, px1, py1, px2, py2, 8, Theme.BORDER);
        Fonts.draw(ctx, "Boost FPS", px1 + 14, py1 + 11, Theme.TEXT, false);
        Fonts.draw(ctx, Fonts.trim("The best performance mods for Minecraft " + PerformancePack.gameVersion() + ", from Modrinth", w - 28),
                px1 + 14, py1 + 23, Theme.TEXT_DIM, false);

        // the mods
        int rowH = 25;
        int y = py1 + 40;
        for (PerformancePack.Part p : PerformancePack.PARTS) {
            PerformancePack.State s = states.get(p);
            RenderUtil.roundedRect(ctx, px1 + 10, y, px2 - 10, y + rowH - 2, 5, ColorUtil.withAlpha(Theme.PANEL, 0xB0));
            Fonts.draw(ctx, p.name(), px1 + 18, y + 3, Theme.TEXT, false);
            String note = notes.getOrDefault(p, p.what());
            String label = s == PerformancePack.State.UNAVAILABLE ? "Not out for " + PerformancePack.gameVersion() + " yet" : s.label;
            int pillW = Fonts.width(label) + 12;
            Fonts.draw(ctx, Fonts.trim(note, px2 - px1 - pillW - 46), px1 + 18, y + 13, Theme.TEXT_DIM, false);
            int color = switch (s) {
                case LOADED -> Theme.SUCCESS;
                case RESTART, READY -> Theme.accentLight();
                case FAILED -> Theme.DANGER;
                case CONFLICT, UNAVAILABLE -> Theme.WARNING;
                default -> Theme.TEXT_DIM;
            };
            int pillX = px2 - 16 - pillW;
            RenderUtil.roundedRect(ctx, pillX, y + 5, pillX + pillW, y + rowH - 7, 4, ColorUtil.withAlpha(color, 0x30));
            Fonts.drawCentered(ctx, label, pillX + pillW / 2, y + 8, color, false);
            y += rowH;
        }

        // FPS test card
        int cy = y + 4;
        RenderUtil.roundedRect(ctx, px1 + 10, cy, px2 - 10, cy + 40, 6, ColorUtil.withAlpha(Theme.PANEL, 0xD0));
        Fonts.draw(ctx, "FPS test", px1 + 18, cy + 6, Theme.TEXT, false);
        PerformancePack.Result before = PerformancePack.before();
        PerformancePack.Result after = PerformancePack.after();
        Integer gain = PerformancePack.gainPercent();
        String b = before == null ? "Before: not tested" : "Before: " + Math.round(before.fps()) + " fps (1% low " + Math.round(before.low()) + ")";
        String a = after == null ? "After: not tested" : "After: " + Math.round(after.fps()) + " fps (1% low " + Math.round(after.low()) + ")"
                + (gain != null ? "  " + (gain >= 0 ? "+" : "") + gain + "%" : "");
        Fonts.draw(ctx, Fonts.trim(b, px2 - px1 - 130), px1 + 18, cy + 17, Theme.TEXT_MUTED, false);
        Fonts.draw(ctx, Fonts.trim(a, px2 - px1 - 130), px1 + 18, cy + 27, gain != null && gain > 0 ? Theme.SUCCESS : Theme.TEXT_MUTED, false);
        boolean inWorld = minecraft.level != null;
        test.label(PerformancePack.testing() ? "Testing " + PerformancePack.secondsLeft() + "s" : inWorld ? "Test FPS" : "Join a world")
                .enabled(inWorld && !PerformancePack.testing()).render(ctx, px2 - 104, cy + 11, 86, 18, mouseX, mouseY);

        // buttons
        int by = py2 - 44;
        int bw = (px2 - px1 - 20 - 12) / 3;
        long ready = count(PerformancePack.State.READY) + count(PerformancePack.State.FAILED);
        boost.label(busy && checked ? "Installing..." : ready > 0 ? "Boost FPS (" + ready + ")" : "Boost FPS")
                .enabled(!busy && ready > 0).render(ctx, px1 + 10, by, bw, 18, mouseX, mouseY);
        restart.enabled(!busy && count(PerformancePack.State.RESTART) > 0).render(ctx, px1 + 16 + bw, by, bw, 18, mouseX, mouseY);
        remove.enabled(!busy && PerformancePack.anyInstalledByUs()).render(ctx, px1 + 22 + bw * 2, by, bw, 18, mouseX, mouseY);

        String hint = !checked ? "Checking Modrinth..." : ready > 0 ? "Tip: run Test FPS in a world first, so you can see the difference after"
                : count(PerformancePack.State.RESTART) > 0 ? "Restart Minecraft to start using the new mods" : "You have everything that's available";
        Fonts.draw(ctx, Fonts.trim(status.isEmpty() ? hint : status, px2 - px1 - 110), px1 + 14, py2 - 18,
                status.isEmpty() ? Theme.TEXT_DIM : statusColor, false);
        back.render(ctx, px2 - 82, py2 - 22, 70, 16, mouseX, mouseY);
        Notifications.renderIfEnabled(ctx);
    }

    @Override
    protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
        return boost.click(mouseX, mouseY, button) || test.click(mouseX, mouseY, button) || restart.click(mouseX, mouseY, button)
                || remove.click(mouseX, mouseY, button) || back.click(mouseX, mouseY, button);
    }

    // ------------------------------------------------------------------ test hooks

    public boolean busyForTest() {
        return busy || !checked;
    }

    public Map<PerformancePack.Part, PerformancePack.State> statesForTest() {
        return Map.copyOf(states);
    }

    public void installForTest() {
        installAll();
    }

    public void removeForTest() {
        removeAll();
    }

    public String statusForTest() {
        return status;
    }
}
