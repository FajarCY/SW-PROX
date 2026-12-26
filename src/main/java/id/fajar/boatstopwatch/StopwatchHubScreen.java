package id.fajar.boatstopwatch;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.List;

public class StopwatchHubScreen extends Screen {
    private static final Identifier LOGO_ID = Identifier.fromNamespaceAndPath(
            BoatStopwatchClient.MOD_ID, "textures/gui/prox_logo.png"
    );

    private static final String[] ROUNDS = {"Heat 1", "Heat 2", "Semifinal", "Final"};

    private static final int BASE_W = 564;
    private static final int BASE_H = 334;
    private static final int SIDEBAR_W = 128;
    private static final int HEADER_H = 34;
    private static final int ROW_H = 20;
    private static final int HANDLE_SIZE = 12;

    private static final int ACCENT_RED = 0xFFDC2626;
    private static final int ACCENT_RED_BRIGHT = 0xFFEF4444;
    private static final int TEXT_MAIN = 0xFFFFFFFF;
    private static final int TEXT_MUTED = 0xFFCBD5E1;
    private static final int TEXT_DIM = 0xFF8A97B1;
    private static final int COLOR_GOLD = 0xFFFACC15;
    private static final int COLOR_SILVER = 0xFFE2E8F0;
    private static final int COLOR_BRONZE = 0xFFF59E0B;
    private static final int COLOR_RUNNING = 0xFF4ADE80;
    private static final int COLOR_DNF = 0xFFF87171;
    private static final int COLOR_COUNTDOWN = 0xFF38BDF8;

    private enum Tab {
        DASHBOARD,
        RESULTS,
        SETTINGS
    }

    private Tab activeTab = Tab.DASHBOARD;
    private int scrollOffset = 0;
    private boolean draggingScrollbar = false;
    private int scrollThumbOffsetY = 0;

    private boolean draggingMove = false;
    private boolean draggingResize = false;
    private double dragOffsetX = 0;
    private double dragOffsetY = 0;
    private double resizeStartMouseX = 0;
    private float resizeStartScale = 1.0f;

    private int editingResultIndex = -1;
    private EditBox inputBox;
    private int inputMode = 0; // 0 none, 1 racer name, 2 room code, 3 firebase url, 4 discord webhook

    private String toastText = "";
    private long toastUntilMs = 0L;

    public StopwatchHubScreen() {
        super(Component.literal("Boat Stopwatch Hub"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private float getScale() {
        return BoatStopwatchClient.CONFIG.hubScale;
    }

    private int resolvePx() {
        int scaledW = Math.round(BASE_W * getScale());
        int x = BoatStopwatchClient.CONFIG.hubX < 0
                ? (width - scaledW) / 2
                : BoatStopwatchClient.CONFIG.hubX;
        return Math.max(0, Math.min(x, Math.max(0, width - scaledW)));
    }

    private int resolvePy() {
        int scaledH = Math.round(BASE_H * getScale());
        int y = BoatStopwatchClient.CONFIG.hubY < 0
                ? (height - scaledH) / 2
                : BoatStopwatchClient.CONFIG.hubY;
        return Math.max(0, Math.min(y, Math.max(0, height - scaledH)));
    }

    private void openInput(int mode, String title, String initial, int maxLen) {
        closeInput();
        inputMode = mode;
        int bw = Math.min(340, width - 40);
        int bx = (width - bw) / 2;
        int by = height / 2 - 10;
        inputBox = new EditBox(font, bx, by, bw, 20, Component.literal(title));
        inputBox.setMaxLength(maxLen);
        inputBox.setValue(initial == null ? "" : initial);
        addRenderableWidget(inputBox);
        setFocused(inputBox);
    }

    private void commitInput() {
        if (inputBox == null || inputMode == 0) {
            return;
        }
        String val = inputBox.getValue().trim();
        String ign = BoatStopwatchClient.getIgn(minecraft);
        StopwatchConfig cfg = BoatStopwatchClient.CONFIG;
        switch (inputMode) {
            case 1 -> {
                BoatStopwatchClient.ENGINE.updateRacerName(editingResultIndex, val, ign);
                RaceSyncClient.pushAsync();
                showToast("Nama pemain diperbarui");
            }
            case 2 -> {
                cfg.roomCode = val.isEmpty() ? "PROX-RACE-01" : val;
                cfg.save();
                RaceSyncClient.pollIfDue();
                showToast("Room code disimpan");
            }
            case 3 -> {
                cfg.firebaseDbUrl = val;
                cfg.save();
                showToast("Firebase URL disimpan");
            }
            case 4 -> {
                cfg.discordWebhookUrl = val;
                cfg.save();
                showToast("Discord Webhook disimpan");
            }
        }
        closeInput();
    }

    private void closeInput() {
        if (inputBox != null) {
            removeWidget(inputBox);
            inputBox = null;
        }
        inputMode = 0;
        editingResultIndex = -1;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        StopwatchConfig cfg = BoatStopwatchClient.CONFIG;
        boolean glass = cfg.transparentMode;
        float scale = getScale();
        int px = resolvePx();
        int py = resolvePy();

        g.fill(0, 0, width, height, glass ? 0x26000000 : 0x7A000000);

        int lmx = inputMode != 0 ? -100 : (int) Math.round((mouseX - px) / scale);
        int lmy = inputMode != 0 ? -100 : (int) Math.round((mouseY - py) / scale);

        int panelTop = glass ? 0x99121726 : 0xEB101522;
        int panelBot = glass ? 0x800C101B : 0xF20B0E17;
        int sideTop = glass ? 0xAA0C101C : 0xF40A0D15;
        int sideBot = glass ? 0x94090C14 : 0xF8080B12;
        int border = glass ? 0x44FFFFFF : 0xFF283146;

        g.pose().pushMatrix();
        g.pose().translate(px, py);
        g.pose().scale(scale, scale);

        g.fillGradient(0, 0, BASE_W, BASE_H, panelTop, panelBot);
        g.fillGradient(0, 0, SIDEBAR_W, BASE_H, sideTop, sideBot);
        g.fill(SIDEBAR_W, 0, SIDEBAR_W + 1, BASE_H, border);
        drawBorder(g, 0, 0, BASE_W, BASE_H, border);

        renderSidebar(g, lmx, lmy, glass, border);
        renderHeader(g, lmx, lmy, glass, border);

        int cx = SIDEBAR_W + 14;
        int cy = HEADER_H + 10;
        int cw = BASE_W - SIDEBAR_W - 28;
        int ch = BASE_H - HEADER_H - 20;

        switch (activeTab) {
            case DASHBOARD -> renderDashboard(g, cx, cy, cw, ch, lmx, lmy, glass, border);
            case RESULTS -> renderResults(g, cx, cy, cw, ch, lmx, lmy, glass, border);
            case SETTINGS -> renderSettings(g, cx, cy, cw, ch, lmx, lmy, glass, border);
        }

        g.fill(BASE_W - 10, BASE_H - 3, BASE_W - 3, BASE_H - 2, ACCENT_RED_BRIGHT);
        g.fill(BASE_W - 3, BASE_H - 10, BASE_W - 2, BASE_H - 3, ACCENT_RED_BRIGHT);
        g.fill(BASE_W - 7, BASE_H - 6, BASE_W - 5, BASE_H - 4, TEXT_MAIN);

        if (!toastText.isEmpty() && System.currentTimeMillis() < toastUntilMs) {
            int tw = font.width(toastText) + 16;
            int tx = SIDEBAR_W + (BASE_W - SIDEBAR_W - tw) / 2;
            int ty = BASE_H - 26;
            g.fill(tx, ty, tx + tw, ty + 17, 0xEE182032);
            drawBorder(g, tx, ty, tw, 17, ACCENT_RED_BRIGHT);
            g.drawString(font, toastText, tx + 8, ty + 5, TEXT_MAIN, false);
        }

        g.pose().popMatrix();

        // Modal text input overlay when editing names / URLs
        if (inputMode != 0 && inputBox != null) {
            g.fill(0, 0, width, height, 0x99000000);
            int bw = inputBox.getWidth() + 24;
            int bx = (width - bw) / 2;
            int by = height / 2 - 36;
            g.fill(bx, by, bx + bw, by + 84, 0xF5101522);
            drawBorder(g, bx, by, bw, 84, ACCENT_RED_BRIGHT);
            String title = switch (inputMode) {
                case 1 -> "Nama Pemain (Finish #" + (editingResultIndex + 1) + ")";
                case 2 -> "Room Code Sync Panitia";
                case 3 -> "Firebase Realtime Database URL";
                default -> "Discord Webhook URL";
            };
            g.drawString(font, title, bx + 12, by + 10, TEXT_MAIN, true);
            String hint = "Enter = Simpan  •  Esc = Batal  •  Ctrl+V = Paste";
            g.drawString(font, hint, bx + 12, by + 62, TEXT_DIM, false);
            super.render(g, mouseX, mouseY, partialTick);
        }
    }

    private void renderSidebar(GuiGraphics g, int mx, int my, boolean glass, int border) {
        g.blit(RenderPipelines.GUI_TEXTURED, LOGO_ID, 12, 10, 0f, 0f, 22, 22, 22, 22);
        g.drawString(font, "PROX", 40, 12, TEXT_MAIN, true);
        g.drawString(font, "STOPWATCH", 40, 22, ACCENT_RED_BRIGHT, false);

        int finishCount = BoatStopwatchClient.ENGINE.getResults().size();
        drawNavItem(g, 0, "Dashboard", null, activeTab == Tab.DASHBOARD, mx, my, glass);
        drawNavItem(g, 1, "Hasil Finish", finishCount > 0 ? String.valueOf(finishCount) : null, activeTab == Tab.RESULTS, mx, my, glass);
        drawNavItem(g, 2, "Edit HUD", null, false, mx, my, glass);

        g.fill(10, BASE_H - 86, SIDEBAR_W - 10, BASE_H - 85, border);
        drawBottomNav(g, BASE_H - 76, 3, "Pengaturan", activeTab == Tab.SETTINGS, mx, my, glass);
        drawBottomNav(g, BASE_H - 50, 4, "Tutup", false, mx, my, glass);

        String ign = BoatStopwatchClient.getIgn(minecraft);
        g.drawString(font, ign, 12, BASE_H - 24, TEXT_MAIN, false);
        g.drawString(font, "LimitCY Studio", 12, BASE_H - 13, TEXT_DIM, false);
    }

    private void drawNavItem(GuiGraphics g, int iconType, String label, String badge,
                             boolean active, int mx, int my, boolean glass) {
        int ix = 8;
        int iy = 50 + iconType * 32;
        int iw = SIDEBAR_W - 16;
        int ih = 24;
        boolean hover = inRect(mx, my, ix, iy, iw, ih);

        if (active) {
            g.fillGradient(ix, iy, ix + iw, iy + ih, 0xCC991B1B, 0x883B1219);
            drawBorder(g, ix, iy, iw, ih, 0x88EF4444);
        } else if (hover) {
            g.fill(ix, iy, ix + iw, iy + ih, glass ? 0x33FFFFFF : 0xFF1A2234);
        }

        drawNavIcon(g, iconType, ix + 8, iy + 7, active ? TEXT_MAIN : TEXT_MUTED);
        g.drawString(font, label, ix + 24, iy + 8, active ? TEXT_MAIN : TEXT_MUTED, false);

        if (badge != null) {
            int bw = font.width(badge) + 7;
            int bx = ix + iw - bw - 4;
            g.fill(bx, iy + 6, bx + bw, iy + 18, ACCENT_RED);
            g.drawString(font, badge, bx + 4, iy + 8, TEXT_MAIN, false);
        }
    }

    private void drawBottomNav(GuiGraphics g, int iy, int iconType, String label, boolean active, int mx, int my, boolean glass) {
        int ix = 8;
        int iw = SIDEBAR_W - 16;
        int ih = 22;
        boolean hover = inRect(mx, my, ix, iy, iw, ih);
        if (active) {
            g.fillGradient(ix, iy, ix + iw, iy + ih, 0xCC991B1B, 0x883B1219);
            drawBorder(g, ix, iy, iw, ih, 0x88EF4444);
        } else if (hover) {
            g.fill(ix, iy, ix + iw, iy + ih, glass ? 0x33FFFFFF : 0xFF1A2234);
        }
        drawNavIcon(g, iconType, ix + 8, iy + 6, active ? TEXT_MAIN : TEXT_MUTED);
        g.drawString(font, label, ix + 24, iy + 7, active ? TEXT_MAIN : TEXT_MUTED, false);
    }

    private static void drawNavIcon(GuiGraphics g, int type, int x, int y, int color) {
        switch (type) {
            case 0 -> {
                g.fill(x, y, x + 4, y + 4, color);
                g.fill(x + 6, y, x + 10, y + 4, color);
                g.fill(x, y + 6, x + 4, y + 10, color);
                g.fill(x + 6, y + 6, x + 10, y + 10, color);
            }
            case 1 -> {
                g.fill(x, y + 1, x + 2, y + 3, COLOR_GOLD);
                g.fill(x + 4, y + 1, x + 10, y + 3, color);
                g.fill(x, y + 5, x + 2, y + 7, COLOR_SILVER);
                g.fill(x + 4, y + 5, x + 10, y + 7, color);
                g.fill(x, y + 9, x + 2, y + 11, COLOR_BRONZE);
                g.fill(x + 4, y + 9, x + 10, y + 11, color);
            }
            case 2 -> {
                g.fill(x, y, x + 4, y + 1, color);
                g.fill(x, y, x + 1, y + 4, color);
                g.fill(x + 6, y, x + 10, y + 1, color);
                g.fill(x + 9, y, x + 10, y + 4, color);
                g.fill(x, y + 9, x + 4, y + 10, color);
                g.fill(x, y + 6, x + 1, y + 10, color);
                g.fill(x + 6, y + 9, x + 10, y + 10, color);
                g.fill(x + 9, y + 6, x + 10, y + 10, color);
            }
            case 3 -> {
                g.fill(x, y + 2, x + 10, y + 3, color);
                g.fill(x + 2, y + 1, x + 4, y + 4, ACCENT_RED_BRIGHT);
                g.fill(x, y + 7, x + 10, y + 8, color);
                g.fill(x + 6, y + 6, x + 8, y + 9, ACCENT_RED_BRIGHT);
            }
            default -> {
                g.fill(x + 2, y + 2, x + 4, y + 4, color);
                g.fill(x + 6, y + 2, x + 8, y + 4, color);
                g.fill(x + 4, y + 4, x + 6, y + 6, color);
                g.fill(x + 2, y + 6, x + 4, y + 8, color);
                g.fill(x + 6, y + 6, x + 8, y + 8, color);
            }
        }
    }

    private void renderHeader(GuiGraphics g, int mx, int my, boolean glass, int border) {
        g.fill(SIDEBAR_W + 1, HEADER_H, BASE_W, HEADER_H + 1, border);

        String crumb = "PROX / " + switch (activeTab) {
            case DASHBOARD -> "Dashboard";
            case RESULTS -> "Hasil Finish";
            case SETTINGS -> "Pengaturan";
        };
        g.drawString(font, crumb, SIDEBAR_W + 14, 13, TEXT_MUTED, false);

        int right = BASE_W - 10;

        boolean closeHover = inRect(mx, my, right - 18, 9, 18, 16);
        g.fill(right - 18, 9, right, 25, closeHover ? ACCENT_RED : (glass ? 0x33FFFFFF : 0xFF1A2234));
        g.drawString(font, "x", right - 12, 13, TEXT_MAIN, false);
        right -= 24;

        drawPillBtn(g, right - 18, 9, 18, 16, "+", mx, my, false, glass);
        right -= 21;
        String scaleTxt = Math.round(getScale() * 100) + "%";
        int sw = font.width(scaleTxt) + 8;
        g.drawString(font, scaleTxt, right - sw + 4, 13, TEXT_DIM, false);
        right -= sw + 3;
        drawPillBtn(g, right - 18, 9, 18, 16, "-", mx, my, false, glass);
        right -= 24;

        drawPillBtn(g, right - 42, 9, 42, 16, glass ? "Glass" : "Solid", mx, my, glass, glass);
        right -= 48;

        // Live sync pill
        if (BoatStopwatchClient.CONFIG.syncEnabled) {
            String sync = RaceSyncClient.lastStatus;
            int syW = font.width(sync) + 12;
            int syX = right - syW;
            boolean ok = "SYNCED".equals(sync);
            g.fill(syX, 9, syX + syW, 25, ok ? 0x44166534 : 0x447F1D1D);
            drawBorder(g, syX, 9, syW, 16, ok ? COLOR_RUNNING : COLOR_DNF);
            g.drawString(font, sync, syX + 6, 13, ok ? COLOR_RUNNING : COLOR_DNF, false);
            right -= syW + 6;
        }

        StopwatchEngine engine = BoatStopwatchClient.ENGINE;
        String live = StopwatchEngine.format(engine.getTotalElapsedNanos());
        int lw = font.width(live) + 16;
        int lx = right - lw;
        g.fill(lx, 9, lx + lw, 25, glass ? 0x38000000 : 0xFF161D2C);
        drawBorder(g, lx, 9, lw, 16, border);
        int dotColor = switch (engine.getState()) {
            case RUNNING -> COLOR_RUNNING;
            case PAUSED -> COLOR_GOLD;
            case COUNTDOWN -> COLOR_COUNTDOWN;
            case READY -> TEXT_DIM;
        };
        g.fill(lx + 5, 15, lx + 9, 19, dotColor);
        g.drawString(font, live, lx + 13, 13, TEXT_MAIN, false);
    }

    private void renderDashboard(GuiGraphics g, int cx, int cy, int cw, int ch, int mx, int my, boolean glass, int border) {
        StopwatchEngine engine = BoatStopwatchClient.ENGINE;
        StopwatchConfig cfg = BoatStopwatchClient.CONFIG;
        List<StopwatchEngine.FinishRecord> finishes = engine.getResults();
        int gap = 10;
        int rightW = 154;
        int leftW = cw - rightW - gap;

        int cardTop = glass ? 0x66171E30 : 0xFF161D2B;
        int cardBot = glass ? 0x52101522 : 0xFF121826;

        g.drawString(font, "Lomba Speed Boat", cx, cy + 2, TEXT_MAIN, true);
        // Round selector button
        drawPillBtn(g, cx + leftW - 76, cy, 76, 16, cfg.raceName + " >", mx, my, false, glass);
        g.drawString(font, "Drag header • Tarik sudut kanan", cx, cy + 15, TEXT_DIM, false);

        int stackY = cy + 32;
        int cardH = 54;
        boolean running = engine.isRunning();

        drawDashboardCard(g, cx, stackY, leftW, cardH,
                running ? "Race Sedang Berjalan" : "Mulai Race Baru",
                running ? "Tekan Jeda saat race selesai" : "Keybind cepat: V",
                running ? "Jeda" : "Mulai",
                true, true, mx, my, glass, border);
        stackY += cardH + 8;

        drawDashboardCard(g, cx, stackY, leftW, cardH,
                "Catat Finish",
                "Urutan #" + (finishes.size() + 1) + " • Keybind: B",
                "Pos #" + (finishes.size() + 1),
                running, false, mx, my, glass, border);
        stackY += cardH + 8;

        drawDashboardCard(g, cx, stackY, leftW, cardH,
                "Countdown " + cfg.countdownSeconds + " Detik",
                "Mulai otomatis (G)",
                cfg.countdownSeconds + "..2..1",
                engine.isCountingDown(), false, mx, my, glass, border);
        stackY += cardH + 8;

        drawDashboardCard(g, cx, stackY, leftW, cardH,
                "Reset Race",
                "Hapus timer & hasil (N)",
                "Reset",
                false, false, mx, my, glass, border);

        int rx = cx + leftW + gap;
        int timerH = 82;
        g.fillGradient(rx, cy, rx + rightW, cy + timerH, glass ? 0xB8991B1B : 0xFF7F1D1D, glass ? 0x801A1320 : 0xFF1F1624);
        drawBorder(g, rx, cy, rightW, timerH, 0x88EF4444);

        String statusTxt = switch (engine.getState()) {
            case READY -> "LIVE • READY";
            case COUNTDOWN -> "START IN " + engine.getCountdownSecondsLeft() + "s";
            case RUNNING -> "LIVE • RUNNING";
            case PAUSED -> "LIVE • PAUSED";
        };
        g.drawString(font, statusTxt, rx + 10, cy + 10, 0xFFFEE2E2, false);

        String bigTime = engine.isCountingDown()
                ? "00:" + String.format("%02d", engine.getCountdownSecondsLeft()) + ".000"
                : StopwatchEngine.format(engine.getTotalElapsedNanos());
        g.pose().pushMatrix();
        g.pose().translate(rx + 10, cy + 28);
        g.pose().scale(1.65f, 1.65f);
        g.drawString(font, bigTime, 0, 0, TEXT_MAIN, true);
        g.pose().popMatrix();

        String subCount = "Finish: " + engine.getValidFinishCount() + " / " + finishes.size() + " perahu";
        g.drawString(font, subCount, rx + 10, cy + timerH - 18, TEXT_MUTED, false);

        int sy = cy + timerH + 10;
        int sh = 84;
        g.fillGradient(rx, sy, rx + rightW, sy + sh, cardTop, cardBot);
        drawBorder(g, rx, sy, rightW, sh, border);
        g.drawString(font, "Podium Finish", rx + 10, sy + 9, TEXT_MAIN, true);

        drawPodiumRank(g, rx + 10, sy + 26, rightW - 20, finishes, 1, COLOR_GOLD);
        drawPodiumRank(g, rx + 10, sy + 41, rightW - 20, finishes, 2, COLOR_SILVER);
        drawPodiumRank(g, rx + 10, sy + 56, rightW - 20, finishes, 3, COLOR_BRONZE);
        g.drawString(font, "Ronde: " + cfg.raceName, rx + 10, sy + 71, TEXT_DIM, false);

        int gy = sy + sh + 10;
        int gh = ch - (gy - cy);
        if (gh >= 48) {
            g.fillGradient(rx, gy, rx + rightW, gy + gh, cardTop, cardBot);
            drawBorder(g, rx, gy, rightW, gh, border);
            g.drawString(font, "Selisih Finish", rx + 10, gy + 8, TEXT_MAIN, true);
            renderGapChart(g, rx + 10, gy + 22, rightW - 20, gh - 30);
        }
    }

    private void drawPodiumRank(GuiGraphics g, int x, int y, int w,
                                List<StopwatchEngine.FinishRecord> finishes, int targetRank, int color) {
        int rank = 0;
        StopwatchEngine.FinishRecord match = null;
        for (StopwatchEngine.FinishRecord rec : finishes) {
            if (rec.dnf()) continue;
            rank++;
            if (rank == targetRank) {
                match = rec;
                break;
            }
        }
        String left = match == null ? ("#" + targetRank) : ("#" + targetRank + " " + trim(match.racerName(), 9));
        String val = match == null ? "--:--.---" : StopwatchEngine.format(match.finishNanos());
        g.drawString(font, left, x, y, color, false);
        g.drawString(font, val, x + w - font.width(val), y, match == null ? TEXT_DIM : TEXT_MAIN, false);
    }

    private void drawDashboardCard(GuiGraphics g, int x, int y, int w, int h,
                                   String title, String sub, String btnText,
                                   boolean active, boolean featured, int mx, int my, boolean glass, int border) {
        if (featured && active) {
            g.fillGradient(x, y, x + w, y + h, glass ? 0xAA7F1D1D : 0xCC7F1D1D, glass ? 0x77161B2B : 0xEE181B29);
            drawBorder(g, x, y, w, h, 0x99EF4444);
        } else {
            g.fillGradient(x, y, x + w, y + h, glass ? 0x66171E30 : 0xFF161D2B, glass ? 0x52101522 : 0xFF121826);
            drawBorder(g, x, y, w, h, active ? 0x77EF4444 : border);
        }
        g.drawString(font, title, x + 10, y + 12, TEXT_MAIN, true);
        g.drawString(font, sub, x + 10, y + 27, TEXT_MUTED, false);

        int bw = 58;
        int bh = 20;
        int bx = x + w - bw - 8;
        int by = y + (h - bh) / 2;
        drawPillBtn(g, bx, by, bw, bh, btnText, mx, my, active, glass);
    }

    private void renderGapChart(GuiGraphics g, int x, int y, int w, int h) {
        List<StopwatchEngine.FinishRecord> finishes = BoatStopwatchClient.ENGINE.getResults();
        List<StopwatchEngine.FinishRecord> valid = finishes.stream().filter(r -> !r.dnf()).toList();
        if (valid.isEmpty()) {
            String empty = "Belum ada finish";
            g.drawString(font, empty, x + (w - font.width(empty)) / 2, y + h / 2 - 4, TEXT_DIM, false);
            return;
        }
        int count = Math.min(8, valid.size());
        long maxFinish = Math.max(1L, valid.get(count - 1).finishNanos());
        int slotW = Math.max(8, w / count);
        int barW = Math.max(5, slotW - 3);
        for (int i = 0; i < count; i++) {
            long val = valid.get(i).finishNanos();
            int barH = Math.max(4, (int) ((double) val / maxFinish * (h - 2)));
            int bx = x + i * slotW;
            int by = y + h - barH;
            int color = switch (i) {
                case 0 -> COLOR_GOLD;
                case 1 -> COLOR_SILVER;
                case 2 -> COLOR_BRONZE;
                default -> ACCENT_RED_BRIGHT;
            };
            g.fill(bx, by, bx + barW, y + h, color);
        }
    }

    private void renderResults(GuiGraphics g, int cx, int cy, int cw, int ch, int mx, int my, boolean glass, int border) {
        List<StopwatchEngine.FinishRecord> finishes = BoatStopwatchClient.ENGINE.getResults();

        g.drawString(font, "Finish: " + finishes.size(), cx, cy + 5, TEXT_MUTED, false);
        drawPillBtn(g, cx + cw - 208, cy, 80, 18, "Kirim Discord", mx, my, true, glass);
        drawPillBtn(g, cx + cw - 122, cy, 66, 18, "Salin CSV", mx, my, false, glass);
        drawPillBtn(g, cx + cw - 50, cy, 50, 18, "Hapus", mx, my, false, glass);

        int tableY = cy + 24;
        int tableH = ch - 24;
        g.fillGradient(cx, tableY, cx + cw, tableY + tableH, glass ? 0x66171E30 : 0xFF161D2B, glass ? 0x52101522 : 0xFF121826);
        drawBorder(g, cx, tableY, cw, tableH, border);

        g.fill(cx + 1, tableY + 1, cx + cw - 1, tableY + 19, glass ? 0x44FFFFFF : 0xFF1F273A);
        g.drawString(font, "POS", cx + 8, tableY + 6, TEXT_MAIN, false);
        g.drawString(font, "PEMAIN", cx + 40, tableY + 6, TEXT_MAIN, false);
        g.drawString(font, "WAKTU", cx + 150, tableY + 6, TEXT_MAIN, false);
        g.drawString(font, "GAP #1", cx + 226, tableY + 6, TEXT_MAIN, false);
        g.drawString(font, "AKSI", cx + cw - 82, tableY + 6, TEXT_MAIN, false);

        int listTop = tableY + 20;
        int listBottom = tableY + tableH - 2;
        int viewH = Math.max(0, listBottom - listTop);
        int contentH = finishes.size() * ROW_H;
        int maxScroll = Math.max(0, contentH - viewH);
        scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));

        if (finishes.isEmpty()) {
            String empty = "Belum ada finish. Tekan B saat perahu melewati garis finish.";
            g.drawString(font, empty, cx + (cw - font.width(empty)) / 2, listTop + viewH / 2 - 4, TEXT_DIM, false);
            return;
        }

        long firstValid = BoatStopwatchClient.ENGINE.getFirstValidFinishNanos();
        int rank = 0;

        g.enableScissor(cx + 1, listTop, cx + cw - 9, listBottom);
        for (int i = 0; i < finishes.size(); i++) {
            StopwatchEngine.FinishRecord rec = finishes.get(i);
            int ry = listTop + i * ROW_H - scrollOffset;
            String posText;
            int posColor;
            String timeText;
            String gapText;

            if (rec.dnf()) {
                posText = "DNF";
                posColor = COLOR_DNF;
                timeText = "--:--.---";
                gapText = "DNF";
            } else {
                rank++;
                posText = "#" + rank;
                posColor = switch (rank) {
                    case 1 -> COLOR_GOLD;
                    case 2 -> COLOR_SILVER;
                    case 3 -> COLOR_BRONZE;
                    default -> TEXT_MUTED;
                };
                timeText = StopwatchEngine.format(rec.finishNanos());
                gapText = rank == 1 ? "JUARA 1" : StopwatchEngine.formatDelta(rec.finishNanos() - firstValid);
            }

            if (ry + ROW_H < listTop || ry > listBottom) {
                continue;
            }
            if (i % 2 == 1) {
                g.fill(cx + 1, ry, cx + cw - 9, ry + ROW_H, 0x18FFFFFF);
            }

            g.drawString(font, posText, cx + 8, ry + 6, posColor, rank == 1 && !rec.dnf());
            g.drawString(font, trim(rec.racerName(), 16), cx + 40, ry + 6, rec.dnf() ? TEXT_DIM : TEXT_MAIN, false);
            g.drawString(font, timeText, cx + 150, ry + 6, rank == 1 && !rec.dnf() ? COLOR_GOLD : TEXT_MAIN, false);
            g.drawString(font, gapText, cx + 226, ry + 6, posColor, false);

            drawPillBtn(g, cx + cw - 86, ry + 2, 36, 15, "Nama", mx, my, false, glass);
            drawPillBtn(g, cx + cw - 46, ry + 2, 32, 15, "DNF", mx, my, rec.dnf(), glass);
        }
        g.disableScissor();

        if (maxScroll > 0) {
            int trackX = cx + cw - 7;
            g.fill(trackX, listTop, trackX + 5, listBottom, 0x44000000);
            int thumbH = Math.max(20, (int) ((double) viewH * viewH / contentH));
            int thumbY = listTop + (int) ((double) (viewH - thumbH) * scrollOffset / maxScroll);
            g.fill(trackX, thumbY, trackX + 5, thumbY + thumbH, ACCENT_RED_BRIGHT);
        }
    }

    private void renderSettings(GuiGraphics g, int cx, int cy, int cw, int ch, int mx, int my, boolean glass, int border) {
        StopwatchConfig cfg = BoatStopwatchClient.CONFIG;
        int ry = cy;
        ry = drawToggleRow(g, cx, ry, cw, "Mode transparan (Glass)", "Hub & HUD bening", cfg.transparentMode, mx, my, glass, border);
        ry = drawToggleRow(g, cx, ry, cw, "Tampilkan HUD & Kecepatan", "Tekan H untuk sembunyikan HUD", cfg.showHud, mx, my, glass, border);
        ry = drawToggleRow(g, cx, ry, cw, "Sync Multi-Panitia (Firebase)", "Room: " + cfg.roomCode + " (" + RaceSyncClient.lastStatus + ")", cfg.syncEnabled, mx, my, glass, border);

        // Countdown & HUD limit side by side
        int halfW = (cw - 8) / 2;
        drawCompactBox(g, cx, ry, halfW, 30, "Countdown: " + cfg.countdownSeconds + "s", mx, my, glass, border);
        drawPillBtn(g, cx + halfW - 46, ry + 6, 40, 18, "Ganti", mx, my, false, glass);

        drawCompactBox(g, cx + halfW + 8, ry, halfW, 30, "HUD tampil: " + cfg.maxVisibleLaps, mx, my, glass, border);
        drawPillBtn(g, cx + cw - 52, ry + 6, 20, 18, "-", mx, my, false, glass);
        drawPillBtn(g, cx + cw - 28, ry + 6, 20, 18, "+", mx, my, false, glass);
        ry += 36;

        // Config URLs
        drawInputRow(g, cx, ry, cw, "Room Code Sync", cfg.roomCode, "Edit", mx, my, glass, border);
        ry += 34;
        drawInputRow(g, cx, ry, cw, "Firebase DB URL", cfg.firebaseDbUrl.isEmpty() ? "(belum diisi)" : trim(cfg.firebaseDbUrl, 30), "Set URL", mx, my, glass, border);
        ry += 34;
        drawInputRow(g, cx, ry, cw, "Discord Webhook URL", cfg.discordWebhookUrl.isEmpty() ? "(belum diisi)" : "(tersimpan)", "Set URL", mx, my, glass, border);
        ry += 38;

        drawPillBtn(g, cx, ry, 92, 19, "Edit HUD", mx, my, true, glass);
        drawPillBtn(g, cx + 98, ry, 106, 19, "Reset Posisi Hub", mx, my, false, glass);
        drawPillBtn(g, cx + 210, ry, 106, 19, "Reset Posisi HUD", mx, my, false, glass);
        drawPillBtn(g, cx + 322, ry, 86, 19, cfg.playSound ? "Beep: ON" : "Beep: OFF", mx, my, cfg.playSound, glass);
    }

    private void drawCompactBox(GuiGraphics g, int x, int y, int w, int h, String label, int mx, int my, boolean glass, int border) {
        g.fill(x, y, x + w, y + h, glass ? 0x55171E30 : 0xFF161D2B);
        drawBorder(g, x, y, w, h, border);
        g.drawString(font, label, x + 8, y + 11, TEXT_MAIN, false);
    }

    private void drawInputRow(GuiGraphics g, int x, int y, int w, String label, String val, String btn, int mx, int my, boolean glass, int border) {
        g.fill(x, y, x + w, y + 28, glass ? 0x55171E30 : 0xFF161D2B);
        drawBorder(g, x, y, w, 28, border);
        g.drawString(font, label, x + 10, y + 5, TEXT_MAIN, false);
        g.drawString(font, val, x + 10, y + 16, TEXT_DIM, false);
        drawPillBtn(g, x + w - 58, y + 5, 50, 18, btn, mx, my, false, glass);
    }

    private int drawToggleRow(GuiGraphics g, int x, int y, int w, String label, String sub,
                              boolean on, int mx, int my, boolean glass, int border) {
        g.fill(x, y, x + w, y + 30, glass ? 0x55171E30 : 0xFF161D2B);
        drawBorder(g, x, y, w, 30, border);
        g.drawString(font, label, x + 10, y + 6, TEXT_MAIN, false);
        g.drawString(font, sub, x + 10, y + 17, TEXT_DIM, false);
        drawPillBtn(g, x + w - 56, y + 6, 48, 18, on ? "AKTIF" : "MATI", mx, my, on, glass);
        return y + 35;
    }

    private void drawPillBtn(GuiGraphics g, int x, int y, int w, int h, String text, int mx, int my, boolean primary, boolean glass) {
        boolean hover = inRect(mx, my, x, y, w, h);
        int bg;
        if (primary) {
            bg = hover ? ACCENT_RED_BRIGHT : ACCENT_RED;
        } else {
            bg = hover ? (glass ? 0x55FFFFFF : 0xFF33405A) : (glass ? 0x33FFFFFF : 0xFF252E42);
        }
        g.fill(x, y, x + w, y + h, bg);
        g.drawString(font, text, x + (w - font.width(text)) / 2, y + (h - 8) / 2, TEXT_MAIN, false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (inputMode != 0) {
            return super.mouseClicked(event, doubled);
        }
        if (event.button() != 0) {
            return super.mouseClicked(event, doubled);
        }

        double mx = event.x();
        double my = event.y();
        float scale = getScale();
        int px = resolvePx();
        int py = resolvePy();
        int scaledW = Math.round(BASE_W * scale);
        int scaledH = Math.round(BASE_H * scale);

        if (inRect(mx, my, px + scaledW - HANDLE_SIZE, py + scaledH - HANDLE_SIZE, HANDLE_SIZE + 4, HANDLE_SIZE + 4)) {
            draggingResize = true;
            resizeStartMouseX = mx;
            resizeStartScale = scale;
            return true;
        }

        double lx = (mx - px) / scale;
        double ly = (my - py) / scale;

        if (!inRect(lx, ly, 0, 0, BASE_W, BASE_H)) {
            return super.mouseClicked(event, doubled);
        }

        int right = BASE_W - 10;
        if (inRect(lx, ly, right - 18, 9, 18, 16)) {
            minecraft.setScreen(null);
            return true;
        }
        right -= 24;
        if (inRect(lx, ly, right - 18, 9, 18, 16)) {
            setHubScale(scale + 0.05f);
            return true;
        }
        right -= 21;
        String scaleTxt = Math.round(scale * 100) + "%";
        int sw = font.width(scaleTxt) + 8;
        right -= sw + 3;
        if (inRect(lx, ly, right - 18, 9, 18, 16)) {
            setHubScale(scale - 0.05f);
            return true;
        }
        right -= 24;
        if (inRect(lx, ly, right - 42, 9, 42, 16)) {
            BoatStopwatchClient.CONFIG.transparentMode = !BoatStopwatchClient.CONFIG.transparentMode;
            BoatStopwatchClient.CONFIG.save();
            return true;
        }

        if (inRect(lx, ly, SIDEBAR_W, 0, BASE_W - SIDEBAR_W, HEADER_H)) {
            draggingMove = true;
            dragOffsetX = mx - px;
            dragOffsetY = my - py;
            return true;
        }

        if (inRect(lx, ly, 8, 50, SIDEBAR_W - 16, 24)) {
            activeTab = Tab.DASHBOARD;
            return true;
        }
        if (inRect(lx, ly, 8, 82, SIDEBAR_W - 16, 24)) {
            activeTab = Tab.RESULTS;
            return true;
        }
        if (inRect(lx, ly, 8, 114, SIDEBAR_W - 16, 24)) {
            minecraft.setScreen(new HudEditorScreen(this));
            return true;
        }
        if (inRect(lx, ly, 8, BASE_H - 76, SIDEBAR_W - 16, 22)) {
            activeTab = Tab.SETTINGS;
            return true;
        }
        if (inRect(lx, ly, 8, BASE_H - 50, SIDEBAR_W - 16, 22)) {
            minecraft.setScreen(null);
            return true;
        }

        int cx = SIDEBAR_W + 14;
        int cy = HEADER_H + 10;
        int cw = BASE_W - SIDEBAR_W - 28;
        int ch = BASE_H - HEADER_H - 20;

        if (activeTab == Tab.DASHBOARD) {
            int leftW = cw - 154 - 10;
            if (inRect(lx, ly, cx + leftW - 76, cy, 76, 16)) {
                cycleRaceRound();
                return true;
            }
            int stackY = cy + 32;
            int cardH = 54;
            int bx = cx + leftW - 58 - 8;
            if (inRect(lx, ly, bx, stackY + (cardH - 20) / 2, 58, 20)) {
                BoatStopwatchClient.toggleFromUi(minecraft);
                return true;
            }
            stackY += cardH + 8;
            if (inRect(lx, ly, bx, stackY + (cardH - 20) / 2, 58, 20)) {
                BoatStopwatchClient.recordFinishFromUi(minecraft);
                return true;
            }
            stackY += cardH + 8;
            if (inRect(lx, ly, bx, stackY + (cardH - 20) / 2, 58, 20)) {
                BoatStopwatchClient.countdownFromUi(minecraft);
                return true;
            }
            stackY += cardH + 8;
            if (inRect(lx, ly, bx, stackY + (cardH - 20) / 2, 58, 20)) {
                BoatStopwatchClient.resetFromUi(minecraft);
                scrollOffset = 0;
                return true;
            }
        } else if (activeTab == Tab.RESULTS) {
            if (inRect(lx, ly, cx + cw - 208, cy, 80, 18)) {
                DiscordWebhookClient.sendResultsAsync(
                        BoatStopwatchClient.CONFIG.discordWebhookUrl,
                        BoatStopwatchClient.CONFIG.raceName,
                        BoatStopwatchClient.getIgn(minecraft),
                        BoatStopwatchClient.ENGINE.getResults(),
                        BoatStopwatchClient.ENGINE.getFirstValidFinishNanos(),
                        msg -> minecraft.execute(() -> showToast(msg))
                );
                showToast("Mengirim ke Discord...");
                return true;
            }
            if (inRect(lx, ly, cx + cw - 122, cy, 66, 18)) {
                if (BoatStopwatchClient.ENGINE.getResults().isEmpty()) {
                    showToast("Belum ada hasil untuk disalin");
                } else {
                    minecraft.keyboardHandler.setClipboard(
                            BoatStopwatchClient.ENGINE.exportResultsCsv(BoatStopwatchClient.CONFIG.raceName)
                    );
                    showToast("CSV hasil disalin ke clipboard");
                }
                return true;
            }
            if (inRect(lx, ly, cx + cw - 50, cy, 50, 18)) {
                BoatStopwatchClient.ENGINE.clearResultsOnly(BoatStopwatchClient.getIgn(minecraft));
                RaceSyncClient.pushAsync();
                scrollOffset = 0;
                showToast("Daftar finish dihapus");
                return true;
            }

            int listTop = cy + 24 + 20;
            int listBottom = cy + ch - 2;
            int viewH = Math.max(0, listBottom - listTop);
            List<StopwatchEngine.FinishRecord> finishes = BoatStopwatchClient.ENGINE.getResults();
            int contentH = finishes.size() * ROW_H;
            int maxScroll = Math.max(0, contentH - viewH);

            if (maxScroll > 0 && inRect(lx, ly, cx + cw - 10, listTop, 10, viewH)) {
                int thumbH = Math.max(20, (int) ((double) viewH * viewH / contentH));
                int thumbY = listTop + (int) ((double) (viewH - thumbH) * scrollOffset / maxScroll);
                scrollThumbOffsetY = (ly >= thumbY && ly <= thumbY + thumbH) ? (int) (ly - thumbY) : thumbH / 2;
                updateScrollFromLocalY(ly, listTop, viewH, thumbH, maxScroll);
                draggingScrollbar = true;
                return true;
            }

            // Row buttons: Nama / DNF
            if (ly >= listTop && ly <= listBottom) {
                for (int i = 0; i < finishes.size(); i++) {
                    int ry = listTop + i * ROW_H - scrollOffset;
                    if (ry + ROW_H < listTop || ry > listBottom) continue;
                    if (inRect(lx, ly, cx + cw - 86, ry + 2, 36, 15)) {
                        editingResultIndex = i;
                        openInput(1, "Nama Pemain", finishes.get(i).racerName(), 24);
                        return true;
                    }
                    if (inRect(lx, ly, cx + cw - 46, ry + 2, 32, 15)) {
                        BoatStopwatchClient.ENGINE.toggleDnf(i, BoatStopwatchClient.getIgn(minecraft));
                        RaceSyncClient.pushAsync();
                        return true;
                    }
                }
            }
        } else if (activeTab == Tab.SETTINGS) {
            StopwatchConfig cfg = BoatStopwatchClient.CONFIG;
            int ry = cy;
            if (inRect(lx, ly, cx + cw - 56, ry + 6, 48, 18)) {
                cfg.transparentMode = !cfg.transparentMode;
                cfg.save();
                return true;
            }
            ry += 35;
            if (inRect(lx, ly, cx + cw - 56, ry + 6, 48, 18)) {
                cfg.showHud = !cfg.showHud;
                cfg.save();
                return true;
            }
            ry += 35;
            if (inRect(lx, ly, cx + cw - 56, ry + 6, 48, 18)) {
                cfg.syncEnabled = !cfg.syncEnabled;
                cfg.save();
                if (cfg.syncEnabled) RaceSyncClient.pollIfDue();
                return true;
            }
            ry += 35;
            int halfW = (cw - 8) / 2;
            if (inRect(lx, ly, cx + halfW - 46, ry + 6, 40, 18)) {
                cfg.countdownSeconds = switch (cfg.countdownSeconds) {
                    case 3 -> 5;
                    case 5 -> 10;
                    default -> 3;
                };
                cfg.save();
                return true;
            }
            if (inRect(lx, ly, cx + cw - 52, ry + 6, 20, 18)) {
                cfg.maxVisibleLaps = Math.max(1, cfg.maxVisibleLaps - 1);
                cfg.save();
                return true;
            }
            if (inRect(lx, ly, cx + cw - 28, ry + 6, 20, 18)) {
                cfg.maxVisibleLaps = Math.min(15, cfg.maxVisibleLaps + 1);
                cfg.save();
                return true;
            }
            ry += 36;
            if (inRect(lx, ly, cx + cw - 58, ry + 5, 50, 18)) {
                openInput(2, "Room Code", cfg.roomCode, 32);
                return true;
            }
            ry += 34;
            if (inRect(lx, ly, cx + cw - 58, ry + 5, 50, 18)) {
                openInput(3, "Firebase URL", cfg.firebaseDbUrl, 200);
                return true;
            }
            ry += 34;
            if (inRect(lx, ly, cx + cw - 58, ry + 5, 50, 18)) {
                openInput(4, "Discord Webhook URL", cfg.discordWebhookUrl, 240);
                return true;
            }
            ry += 38;
            if (inRect(lx, ly, cx, ry, 92, 19)) {
                minecraft.setScreen(new HudEditorScreen(this));
                return true;
            }
            if (inRect(lx, ly, cx + 98, ry, 106, 19)) {
                cfg.resetHubLayout();
                showToast("Posisi Hub di-reset");
                return true;
            }
            if (inRect(lx, ly, cx + 210, ry, 106, 19)) {
                cfg.resetHudLayout();
                showToast("Posisi HUD di-reset");
                return true;
            }
            if (inRect(lx, ly, cx + 322, ry, 86, 19)) {
                cfg.playSound = !cfg.playSound;
                cfg.save();
                return true;
            }
        }

        return super.mouseClicked(event, doubled);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (inputMode != 0) {
            return super.mouseDragged(event, deltaX, deltaY);
        }
        double mx = event.x();
        double my = event.y();

        if (draggingResize) {
            float deltaScale = (float) ((mx - resizeStartMouseX) / 360.0);
            setHubScale(resizeStartScale + deltaScale);
            return true;
        }
        if (draggingMove) {
            int scaledW = Math.round(BASE_W * getScale());
            int scaledH = Math.round(BASE_H * getScale());
            int newX = (int) Math.round(mx - dragOffsetX);
            int newY = (int) Math.round(my - dragOffsetY);
            BoatStopwatchClient.CONFIG.hubX = Math.max(0, Math.min(newX, Math.max(0, width - scaledW)));
            BoatStopwatchClient.CONFIG.hubY = Math.max(0, Math.min(newY, Math.max(0, height - scaledH)));
            return true;
        }
        if (draggingScrollbar && activeTab == Tab.RESULTS) {
            double ly = (my - resolvePy()) / getScale();
            int listTop = HEADER_H + 10 + 24 + 20;
            int viewH = Math.max(0, (BASE_H - HEADER_H - 20 - 24) - 22);
            int contentH = BoatStopwatchClient.ENGINE.getResults().size() * ROW_H;
            int maxScroll = Math.max(0, contentH - viewH);
            if (maxScroll > 0) {
                int thumbH = Math.max(20, (int) ((double) viewH * viewH / contentH));
                updateScrollFromLocalY(ly, listTop, viewH, thumbH, maxScroll);
            }
            return true;
        }
        return super.mouseDragged(event, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (draggingMove || draggingResize || draggingScrollbar) {
            draggingMove = false;
            draggingResize = false;
            draggingScrollbar = false;
            BoatStopwatchClient.CONFIG.save();
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (activeTab == Tab.RESULTS && inputMode == 0) {
            int viewH = Math.max(0, (BASE_H - HEADER_H - 20 - 24) - 22);
            int contentH = BoatStopwatchClient.ENGINE.getResults().size() * ROW_H;
            int maxScroll = Math.max(0, contentH - viewH);
            scrollOffset = (int) Math.max(0, Math.min(maxScroll, scrollOffset - scrollY * ROW_H * 2));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (inputMode != 0) {
            if (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER) {
                commitInput();
                return true;
            }
            if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
                closeInput();
                return true;
            }
            return super.keyPressed(event);
        }
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
            minecraft.setScreen(null);
            return true;
        }
        return super.keyPressed(event);
    }

    private void cycleRaceRound() {
        StopwatchConfig cfg = BoatStopwatchClient.CONFIG;
        int idx = 0;
        for (int i = 0; i < ROUNDS.length; i++) {
            if (ROUNDS[i].equalsIgnoreCase(cfg.raceName)) {
                idx = (i + 1) % ROUNDS.length;
                break;
            }
        }
        cfg.raceName = ROUNDS[idx];
        cfg.save();
        RaceSyncClient.pushAsync();
    }

    private void setHubScale(float newScale) {
        BoatStopwatchClient.CONFIG.hubScale = Math.max(0.65f, Math.min(1.4f, Math.round(newScale * 20f) / 20f));
        BoatStopwatchClient.CONFIG.save();
    }

    private void updateScrollFromLocalY(double ly, int listTop, int viewH, int thumbH, int maxScroll) {
        int trackRange = Math.max(1, viewH - thumbH);
        double rel = Math.max(0, Math.min(trackRange, ly - listTop - scrollThumbOffsetY));
        scrollOffset = (int) Math.round((rel / trackRange) * maxScroll);
    }

    private void showToast(String text) {
        toastText = text;
        toastUntilMs = System.currentTimeMillis() + 2400L;
    }

    private static String trim(String text, int maxLen) {
        return text.length() > maxLen ? text.substring(0, maxLen - 1) + "." : text;
    }

    private static void drawBorder(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y, x + 1, y + h, color);
        g.fill(x + w - 1, y, x + w, y + h, color);
    }

    private static boolean inRect(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
}
