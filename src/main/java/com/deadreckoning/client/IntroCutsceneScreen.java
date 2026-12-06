package com.deadreckoning.client;

import com.deadreckoning.registry.ModSounds;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

/**
 * Atmospheric cinematic letterbox intro cutscene played right after leaving the Start Lobby.
 * Streams the native Ogg Vorbis Russian voiceover ({@code intro_narration.ogg}, 41.59 s)
 * paired with a dark abyssal railway horizon, animated Void Wall glow, cassette waveform,
 * and timed archival record cards. Press SPACE or ESC at any moment to skip cleanly.
 */
public class IntroCutsceneScreen extends Screen {
    private static final float AUDIO_DURATION_SEC = 41.6F;
    private static final float TOTAL_DURATION_SEC = 42.8F;

    private static final ChapterCard[] CARDS = {
            new ChapterCard(0.5F, 8.8F, "АРХИВНАЯ ЗАПИСЬ  ·  ГОД V",
                    "Пятый год после разлома…"),
            new ChapterCard(9.2F, 18.5F, "ОБЪЕКТ: СТЕНА ПУСТОТЫ",
                    "Западный горизонт стёрт. Она не останавливается."),
            new ChapterCard(19.0F, 28.0F, "НЕБО НАД КАНЬОНОМ",
                    "Излучение убивает без бронированного купола и скафандра."),
            new ChapterCard(28.5F, 36.2F, "ЭКИПАЖ СОСТАВА DR-1047",
                    "Диспетчер ведёт локомотив. Ныряльщик добывает топливо на тросе."),
            new ChapterCard(36.6F, 41.8F, "ДИРЕКТИВА ПОСЛЕДНЕГО РЕЙСА",
                    "Рельсы ведут только на восток.")
    };

    private long startTimeMs;
    private SoundInstance narrationSound;
    private boolean soundStarted = false;

    public IntroCutsceneScreen() {
        super(Component.literal("Dead Reckoning — Пролог"));
    }

    @Override
    protected void init() {
        super.init();
        if (!soundStarted) {
            soundStarted = true;
            startTimeMs = System.currentTimeMillis();
            if (this.minecraft != null) {
                this.narrationSound = SimpleSoundInstance.forUI(ModSounds.INTRO_NARRATION.get(), 1.0F, 1.0F);
                this.minecraft.getSoundManager().play(this.narrationSound);
            }
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        float elapsed = (System.currentTimeMillis() - startTimeMs) / 1000.0F;
        if (elapsed >= TOTAL_DURATION_SEC) {
            this.onClose();
            return;
        }

        // Smooth fade-in and fade-out
        float globalAlpha = 1.0F;
        if (elapsed < 1.2F) {
            globalAlpha = elapsed / 1.2F;
        } else if (elapsed > AUDIO_DURATION_SEC) {
            globalAlpha = Mth.clamp(1.0F - (elapsed - AUDIO_DURATION_SEC) / (TOTAL_DURATION_SEC - AUDIO_DURATION_SEC), 0.0F, 1.0F);
        }

        int w = this.width;
        int h = this.height;
        int barH = Math.max(28, h / 8);

        // Deep dark atmospheric backdrop fading over live train view
        int bgA = Math.round(globalAlpha * 238);
        g.fill(0, 0, w, h, (bgA << 24) | 0x06070A);

        // Subtle abyssal slate-blue horizon glow + approaching crimson-violet Void Wall on the left
        int horizonY = h / 2 + 12;
        int wallSpread = (int) (w * Mth.clamp(0.16F + (elapsed / AUDIO_DURATION_SEC) * 0.22F, 0.16F, 0.38F));
        float pulse = 0.80F + 0.20F * Mth.sin(elapsed * 2.4F);
        for (int i = 0; i < 6; i++) {
            int bandW = wallSpread - i * (wallSpread / 7);
            int a = Math.round(globalAlpha * pulse * (14 + i * 6));
            g.fill(0, barH, bandW, h - barH, (a << 24) | (i > 3 ? 0x6A1230 : 0x2A0A1E));
        }

        // Subtle film scanlines inside frame
        int scanA = Math.round(globalAlpha * 14);
        int scanCol = (scanA << 24) | 0xFFFFFF;
        for (int sy = barH; sy < h - barH; sy += 4) {
            g.fill(0, sy, w, sy + 1, scanCol);
        }

        // Perspective viaduct rails receding east into the mist
        int railAlpha = Math.round(globalAlpha * 95);
        int railCol = (railAlpha << 24) | 0x5A6674;
        int tieCol = (Math.round(globalAlpha * 55) << 24) | 0x3E4650;
        g.fill(0, horizonY, w, horizonY + 1, railCol);
        g.fill(0, horizonY + 8, w, horizonY + 10, railCol);
        int tieOffset = (int) ((elapsed * 32.0F) % 24.0F);
        for (int tx = -tieOffset; tx < w; tx += 24) {
            g.fill(tx, horizonY + 1, tx + 4, horizonY + 8, tieCol);
        }

        // Tiny amber locomotive headlight crawling slowly eastward
        int locoX = (int) (w * (0.28F + 0.44F * Mth.clamp(elapsed / AUDIO_DURATION_SEC, 0.0F, 1.0F)));
        int locoA = Math.round(globalAlpha * 210);
        g.fill(locoX - 28, horizonY - 9, locoX, horizonY, (locoA << 24) | 0x1A1E24);
        g.fill(locoX - 26, horizonY - 5, locoX - 1, horizonY - 3, (locoA << 24) | 0xA82022);
        // Warm headlight beam ahead (+X)
        for (int b = 0; b < 5; b++) {
            int ba = Math.round(globalAlpha * (55 - b * 10));
            g.fill(locoX + b * 14, horizonY - 7 - b, locoX + (b + 1) * 14, horizonY + 1 + b, (ba << 24) | 0xFFCC66);
        }
        // Subtle twin red watchtower eyes in the distant canyon dark
        int eyeA = Math.round(globalAlpha * (140 + 60 * Mth.sin(elapsed * 1.7F)));
        g.fill(w - w / 4, horizonY - 36, w - w / 4 + 3, horizonY - 34, (eyeA << 24) | 0xFF2822);
        g.fill(w - w / 4 + 7, horizonY - 36, w - w / 4 + 10, horizonY - 34, (eyeA << 24) | 0xFF2822);

        // Cinema letterbox bars
        int barCol = (Math.round(globalAlpha * 255) << 24);
        g.fill(0, 0, w, barH, barCol);
        g.fill(0, h - barH, w, h, barCol);
        int lineCol = (Math.round(globalAlpha * 90) << 24) | 0x8A2828;
        g.fill(0, barH, w, barH + 1, lineCol);
        g.fill(0, h - barH - 1, w, h - barH, lineCol);

        // Top recording indicator
        int textA = Math.max(8, Math.round(globalAlpha * 235));
        boolean recBlink = ((int) (elapsed * 2.0F) & 1) == 0;
        if (recBlink) {
            g.fill(16, barH / 2 - 2, 21, barH / 2 + 3, (textA << 24) | 0xFF3328);
        }
        g.drawString(this.font, "БОРТОВОЙ САМОПИСЕЦ  ::  DR-1047", 27, barH / 2 - 4, (textA << 24) | 0xC8BDB4, false);
        String timer = String.format("%02d:%02d / %02d:%02d",
                (int) elapsed / 60, (int) elapsed % 60,
                (int) AUDIO_DURATION_SEC / 60, (int) AUDIO_DURATION_SEC % 60);
        g.drawString(this.font, timer, w - this.font.width(timer) - 16, barH / 2 - 4, (textA << 24) | 0x88807A, false);

        // Center chapter title & subtle voiceover tape-card
        g.drawCenteredString(this.font, "DEAD RECKONING", w / 2, barH + 18,
                (Math.max(8, Math.round(globalAlpha * 200)) << 24) | 0xE8D8CC);

        for (ChapterCard card : CARDS) {
            if (elapsed >= card.startSec && elapsed <= card.endSec) {
                float localA = 1.0F;
                if (elapsed - card.startSec < 0.7F) {
                    localA = (elapsed - card.startSec) / 0.7F;
                } else if (card.endSec - elapsed < 0.7F) {
                    localA = (card.endSec - elapsed) / 0.7F;
                }
                int ca = Math.max(8, Math.round(globalAlpha * localA * 245));
                g.drawCenteredString(this.font, card.tag, w / 2, horizonY + 28, (ca << 24) | 0xCC5548);
                g.drawCenteredString(this.font, card.caption, w / 2, horizonY + 42, (ca << 24) | 0xF0E6DC);
                break;
            }
        }

        // Subtle cassette audio waveform bar
        int bars = 28;
        int wfW = bars * 5;
        int wfX = (w - wfW) / 2;
        int wfY = h - barH - 18;
        boolean speaking = elapsed > 0.3F && elapsed < AUDIO_DURATION_SEC;
        for (int i = 0; i < bars; i++) {
            float wave = speaking
                    ? Math.abs(Mth.sin(elapsed * 5.8F + i * 0.65F) * Mth.cos(elapsed * 2.9F - i * 0.42F))
                    : 0.08F;
            int bh = Math.max(2, Math.round(wave * 11.0F));
            int wa = Math.round(globalAlpha * 145);
            g.fill(wfX + i * 5, wfY - bh / 2, wfX + i * 5 + 3, wfY + bh / 2 + 1, (wa << 24) | 0xD46A4A);
        }

        // Bottom thin progress bar + skip hint
        int progW = (int) (w * Mth.clamp(elapsed / AUDIO_DURATION_SEC, 0.0F, 1.0F));
        g.fill(0, h - 2, progW, h, (textA << 24) | 0xCC3328);
        g.drawCenteredString(this.font, "[SPACE / ESC] — пропустить", w / 2, h - barH / 2 - 4,
                (Math.max(8, Math.round(globalAlpha * 165)) << 24) | 0x9A928C);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_SPACE || keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_ENTER) {
            this.onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 1) {
            this.onClose();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void onClose() {
        if (this.minecraft != null && this.narrationSound != null) {
            this.minecraft.getSoundManager().stop(this.narrationSound);
            this.narrationSound = null;
        }
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private record ChapterCard(float startSec, float endSec, String tag, String caption) {
    }
}
