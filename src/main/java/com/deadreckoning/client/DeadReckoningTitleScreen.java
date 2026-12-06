package com.deadreckoning.client;

import com.deadreckoning.compat.ValkyrienCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * Custom full-screen atmospheric title screen for <b>Dead Reckoning // DR-1047</b>.
 * Replaces the vanilla Minecraft world screen with an animated Abyssal Canyon diorama,
 * a silhouetted 3-car armored locomotive gliding across the elevated viaduct, rising lava embers,
 * subtle CRT scanlines, and direct industrial controls — clicking «ИГРАТЬ» leads straight to
 * the mode & difficulty selector (with NO world list!).
 */
public class DeadReckoningTitleScreen extends Screen {
    private static final int COL_BG_TOP = 0xFF07090D;
    private static final int COL_BG_MID = 0xFF10131B;
    private static final int COL_LAVA   = 0xFF3E1308;
    private static final int COL_PANEL  = 0xD80D1117;
    private static final int COL_BORDER = 0xFF2B3442;
    private static final int COL_AMBER  = 0xFFFFAE34;
    private static final int COL_GREEN  = 0xFF4BE88A;
    private static final int COL_RED    = 0xFFD94436;

    private final long openedMs = System.currentTimeMillis();
    private final List<MenuBtn> buttons = new ArrayList<>();

    public DeadReckoningTitleScreen() {
        super(Component.literal("DEAD RECKONING"));
    }

    @Override
    protected void init() {
        buttons.clear();
        int bw = 228;
        int bh = 28;
        int bx = Math.max(28, (int) (this.width * 0.08F));
        int by = Math.max(126, (this.height / 2) - 24);

        buttons.add(new MenuBtn(bx, by, bw, bh + 6, "▶   ИГРАТЬ", "Выбор режима и сложности", true, () -> {
            click(1.2F);
            Minecraft.getInstance().setScreen(new ExpeditionSetupScreen(this));
        }));
        buttons.add(new MenuBtn(bx, by + 44, bw, bh, "◈   СЕТЕВАЯ ИГРА", "Подключиться к LAN / серверу", false, () -> {
            click(1.0F);
            Minecraft.getInstance().setScreen(new JoinMultiplayerScreen(this));
        }));
        buttons.add(new MenuBtn(bx, by + 80, bw, bh, "⚙   НАСТРОЙКИ", "Графика, звук, управление", false, () -> {
            click(1.0F);
            Minecraft.getInstance().setScreen(new OptionsScreen(this, Minecraft.getInstance().options));
        }));
        buttons.add(new MenuBtn(bx, by + 116, bw, bh, "✕   ВЫХОД", "Закрыть клиент", false, () -> {
            click(0.75F);
            Minecraft.getInstance().stop();
        }));
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        float t = (System.currentTimeMillis() - openedMs) / 1000.0F;
        renderCanyonDiorama(g, this.width, this.height, t);

        int bx = Math.max(28, (int) (this.width * 0.08F));
        int titleY = Math.max(36, (this.height / 2) - 102);

        // Top-left industrial dossier tag
        g.fill(bx, titleY - 14, bx + 178, titleY - 2, 0xCC1B1F27);
        g.fill(bx, titleY - 14, bx + 3, titleY - 2, COL_AMBER);
        g.drawString(this.font, "СЕКТОР 00 · БОРТ DR-1047", bx + 8, titleY - 12, 0xFFD9C7A0, false);

        // Large bold main title (2.5x scaled)
        g.pose().pushPose();
        g.pose().translate(bx, titleY + 4, 0);
        g.pose().scale(2.55F, 2.55F, 1.0F);
        g.drawString(this.font, "DEAD", 0, 0, 0xFFF2E8D5, true);
        g.drawString(this.font, "RECKONING", 0, 10, COL_AMBER, true);
        g.pose().popPose();

        // Crimson divider rule + subtitle
        int subY = titleY + 60;
        g.fill(bx, subY, bx + 228, subY + 1, COL_RED);
        g.drawString(this.font, "КАНЬОН БЕЗДНЫ  //  РЕЛЬСОВАЯ ЭКСПЕДИЦИЯ", bx, subY + 5, 0xFF9AA7B8, false);

        // Render tactile industrial buttons
        for (MenuBtn b : buttons) {
            boolean hovered = b.contains(mouseX, mouseY);
            int bg = b.primary
                    ? (hovered ? 0xEE2A1E10 : 0xDD1A140E)
                    : (hovered ? 0xEE18202B : COL_PANEL);
            int border = b.primary
                    ? (hovered ? 0xFFFFCE66 : COL_AMBER)
                    : (hovered ? 0xFF6B809B : COL_BORDER);
            int accent = b.primary ? COL_AMBER : (hovered ? COL_GREEN : 0xFF424E5E);

            g.fill(b.x, b.y, b.x + b.w, b.y + b.h, bg);
            // 1px crisp outer frame
            g.fill(b.x, b.y, b.x + b.w, b.y + 1, border);
            g.fill(b.x, b.y + b.h - 1, b.x + b.w, b.y + b.h, border);
            g.fill(b.x, b.y, b.x + 1, b.y + b.h, border);
            g.fill(b.x + b.w - 1, b.y, b.x + b.w, b.y + b.h, border);
            // Left vertical industrial stripe
            g.fill(b.x + 1, b.y + 1, b.x + (hovered ? 6 : 4), b.y + b.h - 1, accent);

            int textX = b.x + 14;
            int textY = b.primary ? b.y + 8 : b.y + 6;
            g.drawString(this.font, b.label, textX, textY, b.primary ? (hovered ? 0xFFFFE6A8 : 0xFFFFD173) : (hovered ? 0xFFF2F6FA : 0xFFD0D9E4), true);
            g.drawString(this.font, b.sub, textX, textY + 11, hovered ? 0xFFBAC7D6 : 0xFF6F7D8E, false);
        }

        // Right-bottom status dossier card (physics engine indicator + version)
        boolean vs2 = ValkyrienCompat.isLoaded();
        String physText = vs2 ? "● ФИЗИКА: VALKYRIEN SKIES 2 ✓" : "◐ ФИЗИКА: ВСТРОЕННАЯ (РЕК. VS2)";
        int physCol = vs2 ? COL_GREEN : 0xFFFFC155;
        int cardW = Math.max(this.font.width(physText) + 20, 198);
        int cx = this.width - cardW - 18;
        int cy = this.height - 46;
        g.fill(cx, cy, cx + cardW, cy + 32, 0xCC0B0E14);
        g.fill(cx, cy, cx + cardW, cy + 1, COL_BORDER);
        g.fill(cx, cy + 31, cx + cardW, cy + 32, COL_BORDER);
        g.fill(cx, cy, cx + 3, cy + 32, physCol);
        g.drawString(this.font, physText, cx + 10, cy + 7, physCol, false);
        g.drawString(this.font, "DEAD RECKONING v2.3.0 · FORGE 1.20.1", cx + 10, cy + 19, 0xFF7B8898, false);

        // Subtle animated CRT scanlines
        renderScanlines(g, this.width, this.height);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            for (MenuBtn b : buttons) {
                if (b.contains(mouseX, mouseY)) {
                    b.onClick.run();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private static void click(float pitch) {
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, pitch));
    }

    /**
     * Reusable animated Abyssal Canyon backdrop shared by Title, Setup & Loading screens.
     */
    public static void renderCanyonDiorama(GuiGraphics g, int w, int h, float t) {
        // Sky-to-chasm vertical gradient
        g.fillGradient(0, 0, w, (int) (h * 0.58F), COL_BG_TOP, COL_BG_MID);
        g.fillGradient(0, (int) (h * 0.58F), w, h, COL_BG_MID, COL_LAVA);

        // Pulsing crimson Void Wall glow creeping on the far left horizon
        float pulse = 0.5F + 0.5F * Mth.sin(t * 1.4F);
        int wallAlpha = (int) (46 + pulse * 30);
        int wallW = (int) (w * 0.24F);
        for (int i = 0; i < 6; i++) {
            int x1 = wallW * (i + 1) / 6;
            int a = Math.max(4, wallAlpha - i * 11);
            g.fill(0, 0, x1, h, (a << 24) | 0x3A0B4A);
        }

        // Distant jagged canyon cliffs (parallax silhouette)
        int horizonY = (int) (h * 0.62F);
        for (int x = 0; x < w; x += 14) {
            int ridge = (int) (Math.sin(x * 0.017 + 1.1) * 28 + Math.cos(x * 0.041) * 14);
            int topY = horizonY - 48 + ridge;
            g.fill(x, topY, x + 15, h, 0xFF0A0D12);
        }

        // Elevated railway viaduct arches scrolling subtly right-to-left
        int trackY = (int) (h * 0.72F);
        g.fill(0, trackY, w, trackY + 9, 0xFF161B23);
        g.fill(0, trackY, w, trackY + 2, 0xFF313B4A);
        int scroll = (int) ((t * 58.0F) % 68.0F);
        for (int px = -scroll; px < w + 68; px += 68) {
            g.fill(px, trackY + 9, px + 14, h, 0xFF11151C);
            // Catenary mast + faint red track lamp
            g.fill(px + 5, trackY - 38, px + 7, trackY, 0xFF1D2430);
            g.fill(px + 3, trackY - 38, px + 11, trackY - 36, 0xFF283242);
            if (((px + scroll) / 68) % 2 == 0) {
                g.fill(px + 10, trackY - 35, px + 12, trackY - 33, 0xCCFF4433);
            }
        }

        // Silhouetted 3-car Armored Train DR-1047 gently swaying on the viaduct (right side focus)
        int swayY = (int) Math.round(Math.sin(t * 7.5F) * 0.7F);
        int trainBaseY = trackY - 1 + swayY;
        int locoX = (int) (w * 0.69F);

        // Headlight volumetric amber beam cutting forward across the fog (+X)
        for (int i = 0; i < 16; i++) {
            int bx0 = locoX + 64 + i * 11;
            int spread = 4 + i * 3;
            int a = Math.max(2, 42 - i * 2);
            g.fill(bx0, trainBaseY - 14 - spread / 2, bx0 + 12, trainBaseY - 8 + spread, (a << 24) | 0xFFCC66);
        }

        // Car 3 (rear flatcar with red tail lamp)
        g.fill(locoX - 156, trainBaseY - 11, locoX - 102, trainBaseY - 2, 0xFF12161E);
        g.fill(locoX - 146, trainBaseY - 20, locoX - 122, trainBaseY - 11, 0xFF1C222D);
        g.fill(locoX - 156, trainBaseY - 17, locoX - 153, trainBaseY - 14, 0xFFFF3026);
        // Car 2 (crew & workshop car with warm golden windows)
        g.fill(locoX - 96, trainBaseY - 29, locoX - 8, trainBaseY - 2, 0xFF141922);
        g.fill(locoX - 96, trainBaseY - 11, locoX - 8, trainBaseY - 6, 0xFF6B1E1A);
        for (int wx : new int[]{-86, -72, -36, -22}) {
            g.fill(locoX + wx, trainBaseY - 23, locoX + wx + 9, trainBaseY - 15, 0xFFFFB74D);
            g.fill(locoX + wx - 2, trainBaseY - 25, locoX + wx + 11, trainBaseY - 13, 0x30FFA030);
        }
        // Car 1 (armored locomotive DR-1047 + smokestack + illuminated cab window)
        g.fill(locoX - 2, trainBaseY - 32, locoX + 64, trainBaseY - 2, 0xFF171C26);
        g.fill(locoX - 2, trainBaseY - 11, locoX + 64, trainBaseY - 5, 0xFF7D221D);
        g.fill(locoX + 26, trainBaseY - 38, locoX + 34, trainBaseY - 32, 0xFF1F2633);
        g.fill(locoX + 38, trainBaseY - 26, locoX + 56, trainBaseY - 16, 0xFFFFCE6B);
        g.fill(locoX + 61, trainBaseY - 15, locoX + 66, trainBaseY - 9, 0xFFFFF2B0);
        // Wheels / bogies
        for (int wx = -146; wx <= 56; wx += 22) {
            g.fill(locoX + wx, trainBaseY - 3, locoX + wx + 9, trainBaseY + 1, 0xFF0A0C10);
        }

        // Drifting exhaust smoke puffs from smokestack
        for (int i = 0; i < 10; i++) {
            float age = (t * 0.9F + i * 0.37F) % 3.7F;
            int sx = (int) (locoX + 28 - age * 44.0F);
            int sy = (int) (trainBaseY - 40 - age * 14.0F + Math.sin(age * 3.0F + i) * 4.0F);
            int rad = (int) (4 + age * 4.2F);
            int a = (int) Math.max(0, 40 - age * 10);
            if (a > 0) {
                g.fill(sx - rad, sy - rad / 2, sx + rad, sy + rad / 2, (a << 24) | 0x99A4B2);
            }
        }

        // Rising glowing lava embers across the lower canyon
        for (int i = 0; i < 36; i++) {
            float seed = i * 19.37F;
            float prog = ((t * (0.14F + (i % 5) * 0.035F)) + (seed % 1.0F)) % 1.0F;
            int ex = (int) (((seed * 73.0F) % w) - prog * 55.0F + Math.sin(t * 1.5F + i) * 14.0F);
            if (ex < 0) ex += w;
            int ey = (int) (h - prog * h * 0.85F);
            int a = (int) ((1.0F - prog) * 185);
            int col = (i % 3 == 0) ? 0xFFFFC855 : 0xFFFF6828;
            int sz = (i % 4 == 0) ? 2 : 1;
            g.fill(ex, ey, ex + sz, ey + sz, (a << 24) | col);
        }

        // Subtle left-side readability vignette
        g.fillGradient(0, 0, w, h, 0x5504060A, 0x2204060A);
    }

    public static void renderScanlines(GuiGraphics g, int w, int h) {
        for (int y = 0; y < h; y += 3) {
            g.fill(0, y, w, y + 1, 0x16000000);
        }
    }

    private record MenuBtn(int x, int y, int w, int h, String label, String sub, boolean primary, Runnable onClick) {
        boolean contains(double mx, double my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }
}
