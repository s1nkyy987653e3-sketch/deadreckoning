package com.deadreckoning.client;

import com.deadreckoning.world.ExpeditionDifficulty;
import com.deadreckoning.world.PendingExpeditionConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.server.level.progress.StoringChunkProgressListener;
import net.minecraft.util.Mth;

import java.lang.reflect.Field;

/**
 * Custom atmospheric loading overlay drawn in place of vanilla Minecraft dirt screens
 * while generating chunks, connecting to an expedition world, or preparing Armored Train DR-1047.
 */
public final class ExpeditionLoadingScreen {
    private static final String[] TIPS = {
            "СОВЕТ: Стена Пустоты стоит на месте, пока машинист не сдвинет рычаг тяги вперёд.",
            "СОВЕТ: Чтобы вернуться на поезд с виадука, используйте жёлтые стальные лестницы по бокам и сзади.",
            "СОВЕТ: Ресурсы для апгрейдов добываются в контейнерах и шкафах снабжения на боковых станциях.",
            "СОВЕТ: Найдите чёрный ящик в тайнике и вставьте аудиокассету ПКМ в 3D-магнитофон в кабине.",
            "СОВЕТ: Клещ-путеец на корпусе сжигает топливо — сбросьте его песком [SAND] или убейте.",
            "СОВЕТ: Стим-инъектор срабатывает автоматически при получении урона, пока лежит в инвентаре."
    };

    private static long sessionStartMs = 0L;
    private static Field progressFieldCached = null;
    private static boolean progressFieldSearched = false;

    private ExpeditionLoadingScreen() {
    }

    public static boolean isLoadingScreen(Screen s) {
        return s instanceof LevelLoadingScreen
                || s instanceof ProgressScreen
                || s instanceof ReceivingLevelScreen
                || s instanceof GenericDirtMessageScreen;
    }

    public static void resetTimer() {
        sessionStartMs = System.currentTimeMillis();
    }

    public static void renderCustomLoading(GuiGraphics g, Screen screen, int w, int h) {
        if (sessionStartMs == 0L) {
            sessionStartMs = System.currentTimeMillis();
        }
        float t = (System.currentTimeMillis() - sessionStartMs) / 1000.0F;
        Font font = Minecraft.getInstance().font;

        // Animated canyon diorama + deep tint
        DeadReckoningTitleScreen.renderCanyonDiorama(g, w, h, t);
        g.fill(0, 0, w, h, 0x9906080D);

        int cx = w / 2;
        int cy = h / 2;

        // Animated green phosphor radar ring emblem above progress bar
        int radarY = cy - 48;
        int rad = 24;
        for (int a = 0; a < 360; a += 10) {
            double r = Math.toRadians(a);
            int rx = cx + (int) Math.round(Math.cos(r) * rad);
            int ry = radarY + (int) Math.round(Math.sin(r) * rad);
            g.fill(rx, ry, rx + 2, ry + 2, 0x884BE88A);
        }
        for (int a = 0; a < 360; a += 20) {
            double r = Math.toRadians(a);
            int rx = cx + (int) Math.round(Math.cos(r) * (rad / 2));
            int ry = radarY + (int) Math.round(Math.sin(r) * (rad / 2));
            g.fill(rx, ry, rx + 1, ry + 1, 0x554BE88A);
        }
        g.fill(cx - rad, radarY, cx + rad + 1, radarY + 1, 0x334BE88A);
        g.fill(cx, radarY - rad, cx + 1, radarY + rad + 1, 0x334BE88A);
        // Rotating sweep line
        double sweep = t * 2.8D;
        for (int d = 2; d <= rad - 1; d += 2) {
            int sx = cx + (int) Math.round(Math.cos(sweep) * d);
            int sy = radarY + (int) Math.round(Math.sin(sweep) * d);
            g.fill(sx, sy, sx + 2, sy + 2, 0xEE5CFF9D);
        }
        g.fill(cx - 1, radarY - 1, cx + 2, radarY + 2, 0xFFFFCC55);

        // Title & stage readout
        ExpeditionDifficulty diff = PendingExpeditionConfig.getLoadingDifficulty();
        g.drawCenteredString(font, "DEAD RECKONING  //  DR-1047", cx, cy - 10, 0xFFFFB844);
        String stage = resolveStageTitle(screen);
        g.drawCenteredString(font, stage, cx, cy + 4, 0xFFE6EDF5);
        g.drawCenteredString(font, PendingExpeditionConfig.getLoadingStatusSubtitle(), cx, cy + 16, diff.getAccentColor());

        // Crisp industrial progress bar
        int pct = extractProgressPercent(screen, t);
        int barW = Math.min(340, w - 60);
        int barH = 12;
        int bx = cx - barW / 2;
        int by = cy + 34;

        g.fill(bx, by, bx + barW, by + barH, 0xEE0B0E14);
        g.fill(bx, by, bx + barW, by + 1, 0xFF3E4B5E);
        g.fill(bx, by + barH - 1, bx + barW, by + barH, 0xFF3E4B5E);
        g.fill(bx, by, bx + 1, by + barH, 0xFF3E4B5E);
        g.fill(bx + barW - 1, by, bx + barW, by + barH, 0xFF3E4B5E);

        if (pct >= 0) {
            int fillW = (int) ((barW - 4) * Mth.clamp(pct / 100.0F, 0.02F, 1.0F));
            g.fillGradient(bx + 2, by + 2, bx + 2 + fillW, by + barH - 2, 0xFFFFB844, 0xFFD96426);
            // Segmented industrial ticks
            for (int tx = bx + 12; tx < bx + barW - 4; tx += 12) {
                g.fill(tx, by + 2, tx + 1, by + barH - 2, 0x44000000);
            }
            g.drawCenteredString(font, pct + "%", cx, by + barH + 6, 0xFFFFD884);
        } else {
            // Animated indeterminate scanner bar
            int segW = 84;
            float slide = 0.5F + 0.5F * Mth.sin(t * 2.6F);
            int sx = bx + 2 + (int) ((barW - 4 - segW) * slide);
            g.fillGradient(sx, by + 2, sx + segW, by + barH - 2, 0xFF4BE88A, 0xFF28A866);
            String dots = ".".repeat(1 + ((int) (t * 3.0F) % 3));
            g.drawCenteredString(font, "СИНХРОНИЗАЦИЯ" + dots, cx, by + barH + 6, 0xFF84F0B0);
        }

        // Rotating Russian tactical tip at bottom
        int tipIdx = ((int) (t / 4.2F)) % TIPS.length;
        String tip = TIPS[tipIdx];
        int tw = font.width(tip) + 24;
        int tipY = h - 38;
        g.fill(cx - tw / 2, tipY - 5, cx + tw / 2, tipY + 13, 0xCC0A0D13);
        g.fill(cx - tw / 2, tipY - 5, cx - tw / 2 + 3, tipY + 13, 0xFFFFB23C);
        g.drawCenteredString(font, tip, cx, tipY, 0xFFC0CCD8);

        DeadReckoningTitleScreen.renderScanlines(g, w, h);
    }

    private static String resolveStageTitle(Screen screen) {
        if (screen instanceof LevelLoadingScreen) {
            return "ГЕНЕРАЦИЯ КАНЬОНА БЕЗДНЫ И ВИАДУКА...";
        }
        if (screen instanceof ReceivingLevelScreen) {
            return "ПОСАДКА В КАБИНУ БРОНЕПОЕЗДА DR-1047...";
        }
        String raw = screen.getTitle().getString();
        if (raw != null && !raw.isBlank()) {
            return raw.toUpperCase();
        }
        return "ЗАПУСК СИСТЕМ ЛОКОМОТИВА...";
    }

    private static int extractProgressPercent(Screen screen, float t) {
        if (screen instanceof LevelLoadingScreen) {
            try {
                if (!progressFieldSearched) {
                    progressFieldSearched = true;
                    for (Field f : LevelLoadingScreen.class.getDeclaredFields()) {
                        if (StoringChunkProgressListener.class.isAssignableFrom(f.getType())) {
                            f.setAccessible(true);
                            progressFieldCached = f;
                            break;
                        }
                    }
                }
                if (progressFieldCached != null) {
                    Object o = progressFieldCached.get(screen);
                    if (o instanceof StoringChunkProgressListener l) {
                        return Mth.clamp(l.getProgress(), 0, 100);
                    }
                }
            } catch (Throwable ignored) {
            }
            return -1;
        }
        if (screen instanceof ReceivingLevelScreen) {
            return Math.min(99, 88 + (int) (t * 6.0F) % 12);
        }
        return -1;
    }
}
