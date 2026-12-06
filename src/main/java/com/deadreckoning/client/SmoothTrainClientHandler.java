package com.deadreckoning.client;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.item.LoreCassetteItem;
import com.deadreckoning.network.CassetteAudioPacket;
import com.deadreckoning.registry.ModSounds;
import com.deadreckoning.train.TrainContraptionManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

/**
 * Handles two client-only smoothness pillars:
 * <ol>
 *   <li>Seamless delta-X deck riding for non-seated players walking around inside the moving train
 *       (adjusts both {@code x} and {@code xo} gently without ever resetting velocity or calling teleport!).</li>
 *   <li>Streaming Russian voiced playback & timed subtitles for the 3D animated Cassette Deck.</li>
 * </ol>
 */
@Mod.EventBusSubscriber(modid = DeadReckoningMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class SmoothTrainClientHandler {
    @Nullable
    private static SoundInstance activeTapeSound = null;
    private static int activeTapeId = 0;
    private static long tapeAudioStartMs = 0L;
    private static boolean pendingTapeStart = false;
    private static double lastSeenRenderX = Double.NaN;

    private SmoothTrainClientHandler() {
    }

    public static void handleAudioPacket(CassetteAudioPacket msg) {
        Minecraft mc = Minecraft.getInstance();
        int id = msg.getCassetteId();
        switch (msg.getAction()) {
            case INSERT_AND_PLAY -> {
                stopTapeAudio(mc);
                ClientTrainState.triggerCassetteInsertAnim(id);
                activeTapeId = id;
                // Delay voice playback by 0.85s so the 3D cassette physically slides in & hatch snaps shut first!
                tapeAudioStartMs = System.currentTimeMillis() + 850L;
                pendingTapeStart = true;
            }
            case PLAY_ONLY -> {
                stopTapeAudio(mc);
                activeTapeId = id;
                tapeAudioStartMs = System.currentTimeMillis();
                pendingTapeStart = true;
            }
            case STOP -> {
                stopTapeAudio(mc);
                activeTapeId = 0;
                pendingTapeStart = false;
            }
            case EJECT -> {
                stopTapeAudio(mc);
                ClientTrainState.triggerCassetteEjectAnim(id);
                activeTapeId = 0;
                pendingTapeStart = false;
            }
        }
    }

    public static void stopAll() {
        stopTapeAudio(Minecraft.getInstance());
        activeTapeId = 0;
        pendingTapeStart = false;
        lastSeenRenderX = Double.NaN;
    }

    private static void stopTapeAudio(Minecraft mc) {
        if (activeTapeSound != null) {
            mc.getSoundManager().stop(activeTapeSound);
            activeTapeSound = null;
        }
    }

    /**
     * Returns the current Russian subtitle line & title while a voiced lore cassette is playing, or null.
     */
    @Nullable
    public static SubtitleInfo getActiveSubtitle() {
        if (activeTapeId <= 0 || pendingTapeStart) return null;
        LoreCassetteItem.CassetteMeta meta = LoreCassetteItem.getMeta(activeTapeId);
        long elapsedMs = System.currentTimeMillis() - tapeAudioStartMs;
        double durationMs = meta.durationTicks() * 50.0D;
        if (elapsedMs < 0L || elapsedMs > durationMs + 1400L) {
            return null;
        }
        String[] lines = meta.subtitleLines();
        if (lines.length == 0) return null;
        int idx = (int) Math.min(lines.length - 1, (elapsedMs / durationMs) * lines.length);
        float progress = (float) Math.min(1.0D, Math.max(0.0D, elapsedMs / durationMs));
        return new SubtitleInfo(meta.titleRu(), lines[idx], meta.stripeColor(), progress);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            lastSeenRenderX = Double.NaN;
            return;
        }

        // 1. Trigger delayed cassette voice right when the 3D hatch clicks shut
        if (pendingTapeStart && activeTapeId > 0 && System.currentTimeMillis() >= tapeAudioStartMs) {
            pendingTapeStart = false;
            SoundEvent se = resolveCassetteSound(activeTapeId);
            if (se != null) {
                activeTapeSound = SimpleSoundInstance.forUI(se, 1.0F, 0.92F);
                mc.getSoundManager().play(activeTapeSound);
            }
        }

        // Clear subtitle state after tape finishes
        if (activeTapeId > 0 && !pendingTapeStart) {
            long durMs = LoreCassetteItem.getMeta(activeTapeId).durationTicks() * 50L + 2000L;
            if (System.currentTimeMillis() - tapeAudioStartMs > durMs) {
                activeTapeId = 0;
                activeTapeSound = null;
            }
        }

        // 2. Smoothly carry standing (non-seated) local player with exact contraption delta-X
        if (!ClientTrainState.isTrainAssembled()) {
            lastSeenRenderX = Double.NaN;
            return;
        }
        double curX = ClientTrainState.getRenderTrainX();
        if (Double.isNaN(lastSeenRenderX)) {
            lastSeenRenderX = curX;
            return;
        }
        double dx = curX - lastSeenRenderX;
        lastSeenRenderX = curX;

        LocalPlayer player = mc.player;
        if (Math.abs(dx) > 0.00001D && Math.abs(dx) < 2.5D && !player.isPassenger() && !player.isSpectator()) {
            if (TrainContraptionManager.isStandingOnDeck(player, curX - dx, ClientTrainState.getTrainY(), ClientTrainState.getTrainZ())) {
                double newPx = player.getX() + dx;
                double newPz = player.getZ();
                double relX = newPx - curX;
                boolean inDoorway = ClientTrainState.isDoorsOpen() && relX >= -5.9D && relX <= -4.0D;
                if (!inDoorway && relX >= -9.0D && relX <= 8.5D) {
                    int tz = ClientTrainState.getTrainZ();
                    if (newPz < tz - 1.55D) newPz = tz - 1.55D;
                    if (newPz > tz + 2.55D) newPz = tz + 2.55D;
                }
                // Keep player.xo / xOld at tick-start so Mth.lerp(partialTick, xo, x) glides in exact
                // sub-frame lockstep with TrainContraptionEntity instead of sawtooth-snapping on tick boundary!
                double minY = ClientTrainState.getTrainY() + 1.0D;
                double py = player.getY() < minY ? minY : player.getY();
                player.setPos(newPx, py, newPz);
                if (player.getDeltaMovement().y < 0.0D && py <= minY + 0.04D) {
                    player.setDeltaMovement(player.getDeltaMovement().x, 0.0D, player.getDeltaMovement().z);
                    player.setOnGround(true);
                }
            }
        }
    }

    @Nullable
    private static SoundEvent resolveCassetteSound(int id) {
        return switch (id) {
            case 1 -> ModSounds.CASSETTE_01.get();
            case 2 -> ModSounds.CASSETTE_02.get();
            case 3 -> ModSounds.CASSETTE_03.get();
            case 4 -> ModSounds.CASSETTE_04.get();
            default -> null;
        };
    }

    public record SubtitleInfo(String title, String line, int stripeColor, float progress) {
    }
}
