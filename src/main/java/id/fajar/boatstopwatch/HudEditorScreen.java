package id.fajar.boatstopwatch;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public class HudEditorScreen extends Screen {
    private static final int HANDLE_SIZE = 12;
    private static final int TOOLBAR_W = 248;
    private static final int TOOLBAR_H = 28;

    private final Screen parent;
    private boolean draggingMove = false;
    private boolean draggingResize = false;
    private double dragOffsetX = 0;
    private double dragOffsetY = 0;
    private double resizeStartMouseX = 0;
    private float resizeStartScale = 1.0f;

    public HudEditorScreen(Screen parent) {
        super(Component.literal("Edit HUD"));
        this.parent = parent;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, width, height, 0x55000000);
        graphics.fill(width / 2, 0, width / 2 + 1, height, 0x22FFFFFF);
        graphics.fill(0, height / 2, width, height / 2 + 1, 0x22FFFFFF);

        String tip = "Geser HUD untuk pindah | Tarik sudut merah / scroll untuk ubah ukuran";
        graphics.drawString(font, tip, (width - font.width(tip)) / 2, 14, 0xFFFFFFFF, true);

        StopwatchHud.renderAt(graphics, minecraft, true);

        int tx = (width - TOOLBAR_W) / 2;
        int ty = height - TOOLBAR_H - 18;
        graphics.fill(tx, ty, tx + TOOLBAR_W, ty + TOOLBAR_H, 0xEE0F131C);
        graphics.fill(tx, ty, tx + TOOLBAR_W, ty + 1, 0xFFEF4444);
        graphics.fill(tx, ty + TOOLBAR_H - 1, tx + TOOLBAR_W, ty + TOOLBAR_H, 0xFF2B3448);
        graphics.fill(tx, ty, tx + 1, ty + TOOLBAR_H, 0xFF2B3448);
        graphics.fill(tx + TOOLBAR_W - 1, ty, tx + TOOLBAR_W, ty + TOOLBAR_H, 0xFF2B3448);

        String scaleLabel = String.format("Skala %.2fx", BoatStopwatchClient.CONFIG.hudScale);
        graphics.drawString(font, scaleLabel, tx + 10, ty + 10, 0xFFE2E8F0, false);

        drawBtn(graphics, tx + 86, ty + 5, 22, 18, "-", mouseX, mouseY, false);
        drawBtn(graphics, tx + 112, ty + 5, 22, 18, "+", mouseX, mouseY, false);
        drawBtn(graphics, tx + 138, ty + 5, 48, 18, "Reset", mouseX, mouseY, false);
        drawBtn(graphics, tx + 190, ty + 5, 50, 18, "Simpan", mouseX, mouseY, true);
    }

    private void drawBtn(GuiGraphics g, int x, int y, int w, int h, String text, int mx, int my, boolean primary) {
        boolean hover = mx >= x && mx <= x + w && my >= y && my <= y + h;
        int bg = primary ? (hover ? 0xFFEF4444 : 0xFFDC2626) : (hover ? 0xFF334155 : 0xFF1F273A);
        g.fill(x, y, x + w, y + h, bg);
        g.drawString(font, text, x + (w - font.width(text)) / 2, y + (h - 8) / 2, 0xFFFFFFFF, false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        double mx = event.x();
        double my = event.y();

        if (event.button() == 0) {
            int tx = (width - TOOLBAR_W) / 2;
            int ty = height - TOOLBAR_H - 18;
            if (inRect(mx, my, tx + 86, ty + 5, 22, 18)) {
                adjustScale(-0.1f);
                return true;
            }
            if (inRect(mx, my, tx + 112, ty + 5, 22, 18)) {
                adjustScale(0.1f);
                return true;
            }
            if (inRect(mx, my, tx + 138, ty + 5, 48, 18)) {
                BoatStopwatchClient.CONFIG.resetHudLayout();
                return true;
            }
            if (inRect(mx, my, tx + 190, ty + 5, 50, 18)) {
                saveAndClose();
                return true;
            }

            float scale = BoatStopwatchClient.CONFIG.hudScale;
            int baseH = StopwatchHud.computeBaseHeight(minecraft);
            int hx = StopwatchHud.resolveX(width, scale);
            int hy = StopwatchHud.resolveY(height, baseH, scale);
            int hw = Math.round(StopwatchHud.PANEL_WIDTH * scale);
            int hh = Math.round(baseH * scale);

            if (inRect(mx, my, hx + hw - HANDLE_SIZE, hy + hh - HANDLE_SIZE, HANDLE_SIZE + 4, HANDLE_SIZE + 4)) {
                draggingResize = true;
                resizeStartMouseX = mx;
                resizeStartScale = scale;
                return true;
            }
            if (inRect(mx, my, hx, hy, hw, hh)) {
                draggingMove = true;
                dragOffsetX = mx - hx;
                dragOffsetY = my - hy;
                return true;
            }
        }
        return super.mouseClicked(event, doubled);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        double mx = event.x();
        double my = event.y();

        if (draggingResize) {
            float deltaScale = (float) ((mx - resizeStartMouseX) / 140.0);
            setScaleClamped(resizeStartScale + deltaScale);
            return true;
        }
        if (draggingMove) {
            float scale = BoatStopwatchClient.CONFIG.hudScale;
            int baseH = StopwatchHud.computeBaseHeight(minecraft);
            int hw = Math.round(StopwatchHud.PANEL_WIDTH * scale);
            int hh = Math.round(baseH * scale);
            int newX = (int) Math.round(mx - dragOffsetX);
            int newY = (int) Math.round(my - dragOffsetY);
            BoatStopwatchClient.CONFIG.hudX = Math.max(0, Math.min(newX, Math.max(0, width - hw)));
            BoatStopwatchClient.CONFIG.hudY = Math.max(0, Math.min(newY, Math.max(0, height - hh)));
            return true;
        }
        return super.mouseDragged(event, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (draggingMove || draggingResize) {
            draggingMove = false;
            draggingResize = false;
            BoatStopwatchClient.CONFIG.save();
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        adjustScale(scrollY > 0 ? 0.05f : -0.05f);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
            saveAndClose();
            return true;
        }
        return super.keyPressed(event);
    }

    private void adjustScale(float delta) {
        setScaleClamped(BoatStopwatchClient.CONFIG.hudScale + delta);
    }

    private void setScaleClamped(float newScale) {
        BoatStopwatchClient.CONFIG.hudScale = Math.max(0.5f, Math.min(2.5f, Math.round(newScale * 20f) / 20f));
        BoatStopwatchClient.CONFIG.save();
    }

    private void saveAndClose() {
        BoatStopwatchClient.CONFIG.save();
        minecraft.setScreen(parent);
    }

    private static boolean inRect(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
}
