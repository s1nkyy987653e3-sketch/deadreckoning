package com.deadreckoning.client;

import com.deadreckoning.world.ExpeditionDifficulty;
import com.deadreckoning.world.PendingExpeditionConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

/**
 * Post-join chunk & physics warm-up screen displayed seamlessly right after entering the world,
 * BEFORE the voiced {@link IntroCutsceneScreen} starts! Gives Minecraft & Valkyrien Skies 2
 * several calm seconds to stream nearby canyon chunks and compile meshes so the intro mini-film
 * and first cab frames play smoothly without lag spikes.
 */
public class WorldWarmupScreen extends Screen {
    private static final float MIN_WARMUP_SEC = 5.5F;
    private static final float MAX_WARMUP_SEC = 8.0F;
    private static final int CHECK_CHUNK_RADIUS = 5;

    private final boolean launchCutsceneAfter;
    private final long startedMs = System.currentTimeMillis();
    private float smoothProgress = 0.0F;
    private boolean finished = false;

    public WorldWarmupScreen(boolean launchCutsceneAfter) {
        super(Component.literal("ПРОГРЕВ МИРА"));
        this.launchCutsceneAfter = launchCutsceneAfter;
    }

    @Override
    public boolean isPauseScreen() {
        return false; // Let integrated server & client chunk builder run at full speed!
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public void tick() {
        if (finished) return;
        float elapsed = (System.currentTimeMillis() - startedMs) / 1000.0F;
        float chunkFrac = measureLoadedChunkFraction();
        float timeFrac = Mth.clamp(elapsed / MIN_WARMUP_SEC, 0.0F, 1.0F);
        float target = Math.min(timeFrac, 0.25F + 0.75F * chunkFrac);
        if (elapsed >= MAX_WARMUP_SEC) {
            target = 1.0F;
        }
        smoothProgress = Mth.lerp(0.18F, smoothProgress, target);

        boolean chunksReady = chunkFrac >= 0.86F;
        if ((elapsed >= MIN_WARMUP_SEC && chunksReady) || elapsed >= MAX_WARMUP_SEC) {
            proceed();
        }
    }

    private float measureLoadedChunkFraction() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) return 0.0F;
        int pcx = mc.player.chunkPosition().x;
        int pcz = mc.player.chunkPosition().z;
        int total = 0;
        int loaded = 0;
        for (int dx = -CHECK_CHUNK_RADIUS; dx <= CHECK_CHUNK_RADIUS; dx++) {
            for (int dz = -CHECK_CHUNK_RADIUS; dz <= CHECK_CHUNK_RADIUS; dz++) {
                total++;
                if (level.getChunkSource().hasChunk(pcx + dx, pcz + dz)) {
                    loaded++;
                }
            }
        }
        return total > 0 ? (float) loaded / (float) total : 1.0F;
    }

    private void proceed() {
        if (finished) return;
        finished = true;
        Minecraft mc = Minecraft.getInstance();
        if (launchCutsceneAfter) {
            mc.setScreen(new IntroCutsceneScreen());
        } else {
            mc.setScreen(null);
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        float elapsed = (System.currentTimeMillis() - startedMs) / 1000.0F;
        if (elapsed >= 2.2F && (keyCode == GLFW.GLFW_KEY_SPACE || keyCode == GLFW.GLFW_KEY_ENTER)) {
            proceed();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        float t = (System.currentTimeMillis() - startedMs) / 1000.0F;
        int w = this.width;
        int h = this.height;
        int cx = w / 2;
        int cy = h / 2;

        // Seamless continuation of ExpeditionLoadingScreen's industrial canyon backdrop!
        DeadReckoningTitleScreen.renderCanyonDiorama(g, w, h, t + 4.0F);
        g.fill(0, 0, w, h, 0xAA06080D);

        // Smooth animated fade-out in final 0.45s
        int radarY = cy - 48;
        int rad = 24;
        for (int a = 0; a < 360; a += 10) {
            double r = Math.toRadians(a);
            int rx = cx + (int) Math.round(Math.cos(r) * rad);
            int ry = radarY + (int) Math.round(Math.sin(r) * rad);
            g.fill(rx, ry, rx + 2, ry + 2, 0x884BE88A);
        }
        g.fill(cx - rad, radarY, cx + rad + 1, radarY + 1, 0x334BE88A);
        g.fill(cx, radarY - rad, cx + 1, radarY + rad + 1, 0x334BE88A);
        double sweep = t * 3.1D;
        for (int d = 2; d <= rad - 1; d += 2) {
            int sx = cx + (int) Math.round(Math.cos(sweep) * d);
            int sy = radarY + (int) Math.round(Math.sin(sweep) * d);
            g.fill(sx, sy, sx + 2, sy + 2, 0xEE5CFF9D);
        }
        g.fill(cx - 1, radarY - 1, cx + 2, radarY + 2, 0xFFFFCC55);

        int pct = Mth.clamp(Math.round(smoothProgress * 100.0F), 0, 100);
        int chunksPct = Mth.clamp(Math.round(measureLoadedChunkFraction() * 100.0F), 0, 100);
        String stage;
        if (pct < 38) {
            stage = "ПРОГРЕВ ЧАНКОВ КАНЬОНА БЕЗДНЫ (" + chunksPct + "%)...";
        } else if (pct < 75) {
            stage = "СТАБИЛИЗАЦИЯ ФИЗИКИ И ДАВЛЕНИЯ В КОТЛЕ DR-1047...";
        } else {
            stage = launchCutsceneAfter ? "ЗАПУСК БОРТОВОГО БРИФИНГА..." : "ГОТОВО К ОТПРАВЛЕНИЮ...";
        }

        ExpeditionDifficulty diff = PendingExpeditionConfig.getLoadingDifficulty();
        g.drawCenteredString(this.font, "DEAD RECKONING  //  DR-1047", cx, cy - 10, 0xFFFFB844);
        g.drawCenteredString(this.font, stage, cx, cy + 4, 0xFFE6EDF5);
        g.drawCenteredString(this.font, PendingExpeditionConfig.getLoadingStatusSubtitle(), cx, cy + 16, diff.getAccentColor());

        int barW = Math.min(340, w - 60);
        int barH = 12;
        int bx = cx - barW / 2;
        int by = cy + 34;

        g.fill(bx, by, bx + barW, by + barH, 0xEE0B0E14);
        g.fill(bx, by, bx + barW, by + 1, 0xFF3E4B5E);
        g.fill(bx, by + barH - 1, bx + barW, by + barH, 0xFF3E4B5E);
        g.fill(bx, by, bx + 1, by + barH, 0xFF3E4B5E);
        g.fill(bx + barW - 1, by, bx + barW, by + barH, 0xFF3E4B5E);

        int fillW = (int) ((barW - 4) * Mth.clamp(smoothProgress, 0.03F, 1.0F));
        g.fillGradient(bx + 2, by + 2, bx + 2 + fillW, by + barH - 2, 0xFF4BE88A, 0xFFFFB844);
        for (int tx = bx + 12; tx < bx + barW - 4; tx += 12) {
            g.fill(tx, by + 2, tx + 1, by + barH - 2, 0x44000000);
        }
        g.drawCenteredString(this.font, pct + "%  ·  уменьшаем фризы при старте", cx, by + barH + 6, 0xFF9FB8CC);

        if (t >= 2.2F) {
            g.drawCenteredString(this.font, "[ПРОБЕЛ] — продолжить раньше", cx, h - 24, 0xFF6B7B8E);
        }

        DeadReckoningTitleScreen.renderScanlines(g, w, h);
    }
}
