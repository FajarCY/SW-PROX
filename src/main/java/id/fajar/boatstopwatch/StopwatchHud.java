package id.fajar.boatstopwatch;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2fStack;

import java.util.List;

public final class StopwatchHud {
    public static final int PANEL_WIDTH = 192;
    private static final int PAD = 6;
    private static final int LINE_H = 11;

    private static final int BORDER_SOLID = 0xFF2B3448;
    private static final int BORDER_GLASS = 0x55FFFFFF;
    private static final int ACCENT_RED = 0xFFEF4444;
    private static final int TEXT_MAIN = 0xFFFFFFFF;
    private static final int TEXT_MUTED = 0xFFCBD5E1;
    private static final int TEXT_DIM = 0xFF94A3B8;
    private static final int COLOR_RUNNING = 0xFF4ADE80;
    private static final int COLOR_GOLD = 0xFFFACC15;
    private static final int COLOR_SILVER = 0xFFE2E8F0;
    private static final int COLOR_BRONZE = 0xFFF59E0B;
    private static final int COLOR_COUNTDOWN = 0xFF38BDF8;
    private static final int COLOR_DNF = 0xFFF87171;

    private StopwatchHud() {
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.options.hideGui) {
            return;
        }
        if (client.screen instanceof HudEditorScreen) {
            return;
        }
        if (!BoatStopwatchClient.CONFIG.showHud) {
            return;
        }
        renderAt(graphics, client, false);
    }

    public static int computeBaseHeight(Minecraft client) {
        StopwatchEngine engine = BoatStopwatchClient.ENGINE;
        StopwatchConfig config = BoatStopwatchClient.CONFIG;
        List<StopwatchEngine.FinishRecord> results = engine.getResults();
        int shown = Math.min(config.maxVisibleLaps, results.size());

        boolean showSpeedRow = config.showSpeed
                && client.player != null
                && client.player.getVehicle() instanceof AbstractBoat;

        int extraRows = showSpeedRow ? 1 : 0;
        if (!results.isEmpty()) {
            extraRows += 1 + shown;
            if (results.size() > shown) {
                extraRows += 1;
            }
        }
        return PAD * 2 + (2 + extraRows) * LINE_H + 4;
    }

    public static int resolveX(int screenWidth, float scale) {
        StopwatchConfig config = BoatStopwatchClient.CONFIG;
        int scaledW = Math.round(PANEL_WIDTH * scale);
        int x = config.hudX < 0 ? (screenWidth - scaledW - 8) : config.hudX;
        return Math.max(0, Math.min(x, Math.max(0, screenWidth - scaledW)));
    }

    public static int resolveY(int screenHeight, int baseHeight, float scale) {
        StopwatchConfig config = BoatStopwatchClient.CONFIG;
        int scaledH = Math.round(baseHeight * scale);
        return Math.max(0, Math.min(config.hudY, Math.max(0, screenHeight - scaledH)));
    }

    public static void renderAt(GuiGraphics graphics, Minecraft client, boolean editorPreview) {
        StopwatchEngine engine = BoatStopwatchClient.ENGINE;
        StopwatchConfig config = BoatStopwatchClient.CONFIG;
        Font font = client.font;
        List<StopwatchEngine.FinishRecord> results = engine.getResults();
        int shown = Math.min(config.maxVisibleLaps, results.size());

        int baseHeight = computeBaseHeight(client);
        float scale = config.hudScale;
        int x = resolveX(graphics.guiWidth(), scale);
        int y = resolveY(graphics.guiHeight(), baseHeight, scale);

        boolean glass = config.transparentMode;
        int bgTop = glass ? 0x66111624 : 0xD80F131C;
        int bgBottom = glass ? 0x550B0F1A : 0xE60B0E16;
        int borderColor = glass ? BORDER_GLASS : BORDER_SOLID;

        Matrix3x2fStack matrices = graphics.pose();
        matrices.pushMatrix();
        matrices.translate(x, y);
        matrices.scale(scale, scale);

        graphics.fillGradient(0, 0, PANEL_WIDTH, baseHeight, bgTop, bgBottom);
        graphics.fill(0, 0, PANEL_WIDTH, 2, ACCENT_RED);
        graphics.fill(0, baseHeight - 1, PANEL_WIDTH, baseHeight, borderColor);
        graphics.fill(0, 0, 1, baseHeight, borderColor);
        graphics.fill(PANEL_WIDTH - 1, 0, PANEL_WIDTH, baseHeight, borderColor);

        int cx = PAD;
        int cy = PAD + 1;

        StopwatchEngine.State state = engine.getState();
        String badge = switch (state) {
            case READY -> "READY";
            case COUNTDOWN -> "IN " + engine.getCountdownSecondsLeft() + "s";
            case RUNNING -> "LIVE";
            case PAUSED -> "PAUSED";
        };
        int badgeColor = switch (state) {
            case READY -> TEXT_DIM;
            case COUNTDOWN -> COLOR_COUNTDOWN;
            case RUNNING -> COLOR_RUNNING;
            case PAUSED -> COLOR_GOLD;
        };

        graphics.drawString(font, config.raceName, cx, cy, TEXT_MUTED, true);
        graphics.drawString(font, badge, PANEL_WIDTH - PAD - font.width(badge), cy, badgeColor, true);
        cy += LINE_H + 1;

        String totalText = state == StopwatchEngine.State.COUNTDOWN
                ? "00:0" + engine.getCountdownSecondsLeft() + ".000"
                : StopwatchEngine.format(engine.getTotalElapsedNanos());
        graphics.drawString(font, totalText, cx, cy, TEXT_MAIN, true);
        String finCount = results.size() + " fin";
        graphics.drawString(font, finCount, PANEL_WIDTH - PAD - font.width(finCount), cy, TEXT_DIM, false);
        cy += LINE_H;

        boolean showSpeedRow = config.showSpeed
                && client.player != null
                && client.player.getVehicle() instanceof AbstractBoat;
        if (showSpeedRow) {
            Entity boat = client.player.getVehicle();
            Vec3 vel = boat.getDeltaMovement();
            double blocksPerSecond = Math.hypot(vel.x, vel.z) * 20.0;
            String speedText = String.format("Speed: %.1f m/s", blocksPerSecond);
            graphics.drawString(font, speedText, cx, cy, COLOR_COUNTDOWN, true);
            cy += LINE_H;
        }

        if (!results.isEmpty()) {
            graphics.fill(cx, cy + 2, PANEL_WIDTH - PAD, cy + 3, borderColor);
            cy += 6;

            long firstValid = engine.getFirstValidFinishNanos();
            int rank = 0;
            int printed = 0;
            for (StopwatchEngine.FinishRecord rec : results) {
                if (printed >= shown) {
                    break;
                }
                if (rec.dnf()) {
                    String left = "DNF " + trim(rec.racerName(), 12);
                    graphics.drawString(font, left, cx, cy, COLOR_DNF, true);
                    graphics.drawString(font, "DNF", PANEL_WIDTH - PAD - font.width("DNF"), cy, COLOR_DNF, false);
                } else {
                    rank++;
                    int rowColor = switch (rank) {
                        case 1 -> COLOR_GOLD;
                        case 2 -> COLOR_SILVER;
                        case 3 -> COLOR_BRONZE;
                        default -> TEXT_MAIN;
                    };
                    String left = "#" + rank + " " + trim(rec.racerName(), 11);
                    String right = rank == 1 ? StopwatchEngine.format(rec.finishNanos())
                            : StopwatchEngine.formatDelta(rec.finishNanos() - firstValid);
                    graphics.drawString(font, left, cx, cy, rowColor, true);
                    graphics.drawString(font, right, PANEL_WIDTH - PAD - font.width(right), cy, rowColor, false);
                }
                cy += LINE_H;
                printed++;
            }

            if (results.size() > shown) {
                String more = "+" + (results.size() - shown) + " lainnya (buka Hub)";
                graphics.drawString(font, more, cx, cy, TEXT_DIM, false);
            }
        }

        matrices.popMatrix();

        if (editorPreview) {
            int scaledW = Math.round(PANEL_WIDTH * scale);
            int scaledH = Math.round(baseHeight * scale);
            graphics.fill(x - 1, y - 1, x + scaledW + 1, y, ACCENT_RED);
            graphics.fill(x - 1, y + scaledH, x + scaledW + 1, y + scaledH + 1, ACCENT_RED);
            graphics.fill(x - 1, y - 1, x, y + scaledH + 1, ACCENT_RED);
            graphics.fill(x + scaledW, y - 1, x + scaledW + 1, y + scaledH + 1, ACCENT_RED);

            int hs = 8;
            graphics.fill(x + scaledW - hs, y + scaledH - hs, x + scaledW + 2, y + scaledH + 2, ACCENT_RED);
            graphics.fill(x + scaledW - hs + 2, y + scaledH - hs + 2, x + scaledW, y + scaledH, TEXT_MAIN);
        }
    }

    private static String trim(String text, int maxLen) {
        return text.length() > maxLen ? text.substring(0, maxLen - 1) + "." : text;
    }
}
