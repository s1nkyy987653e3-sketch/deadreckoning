package com.deadreckoning.sonar;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.role.IPlayerRoleData;
import com.deadreckoning.role.PlayerRole;
import com.deadreckoning.role.PlayerRoleCapability;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

@Mod.EventBusSubscriber(modid = DeadReckoningMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SonarEventHandler {
    private static final double FLARE_PING_HEAR_RADIUS_SQ = 128.0D * 128.0D;

    private SonarEventHandler() {
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER) {
            return;
        }
        if (!(event.level instanceof ServerLevel serverLevel)) {
            return;
        }

        List<ServerPlayer> players = serverLevel.players();
        if (players.isEmpty()) {
            return;
        }

        long gameTime = serverLevel.getGameTime();
        SignalFlareSavedData flareData = SignalFlareSavedData.get(serverLevel);

        if (gameTime % 40L == 0L) {
            flareData.pruneExpired(gameTime);
        }

        List<SignalFlareSavedData.FlareEntry> activeFlares = flareData.getFlares();
        if (!activeFlares.isEmpty()) {
            if (gameTime % 10L == 0L) {
                renderFlareBeacons(serverLevel, players, activeFlares);
            }
            if (gameTime % 50L == 0L) {
                emitFlarePings(serverLevel, players, activeFlares);
            }
        }

        // Refresh each Dispatcher's live 3D CRT cab monitor & optional HUD radar once per second
        if (gameTime % 20L == 0L) {
            for (ServerPlayer player : players) {
                if (!player.isAlive() || player.isSpectator()) {
                    continue;
                }
                IPlayerRoleData data = PlayerRoleCapability.get(player).orElse(null);
                if (data != null && data.getRole() == PlayerRole.DISPATCHER) {
                    SonarScanner.sendScanToDispatcher(serverLevel, player, false);
                }
            }
        }
    }

    private static void renderFlareBeacons(
            ServerLevel level,
            List<ServerPlayer> players,
            List<SignalFlareSavedData.FlareEntry> flares
    ) {
        for (SignalFlareSavedData.FlareEntry flare : flares) {
            BlockPos pos = flare.pos();
            double cx = pos.getX() + 0.5D;
            double cy = pos.getY() + 1.0D;
            double cz = pos.getZ() + 0.5D;

            // Subtle spark above the marked block for nearby Divers
            if (level.isLoaded(pos)) {
                level.sendParticles(ParticleTypes.FLAME, cx, cy + 0.2D, cz, 2, 0.1D, 0.2D, 0.1D, 0.01D);
                level.sendParticles(ParticleTypes.END_ROD, cx, cy + 0.8D, cz, 2, 0.08D, 0.6D, 0.08D, 0.01D);
            }

            // Tall long-distance glowing beacon pillar highlighted specifically for Dispatchers
            for (ServerPlayer player : players) {
                if (PlayerRoleCapability.getRole(player) != PlayerRole.DISPATCHER) {
                    continue;
                }
                if (player.blockPosition().distSqr(pos) > 220.0D * 220.0D) {
                    continue;
                }
                for (int yOff = 1; yOff <= 28; yOff += 4) {
                    level.sendParticles(
                            player,
                            ParticleTypes.END_ROD,
                            true,
                            cx, cy + yOff, cz,
                            2,
                            0.12D, 1.2D, 0.12D,
                            0.0D
                    );
                }
                level.sendParticles(
                        player,
                        ParticleTypes.GLOW,
                        true,
                        cx, cy + 1.5D, cz,
                        5,
                        0.3D, 0.8D, 0.3D,
                        0.01D
                );
            }
        }
    }

    private static void emitFlarePings(
            ServerLevel level,
            List<ServerPlayer> players,
            List<SignalFlareSavedData.FlareEntry> flares
    ) {
        for (SignalFlareSavedData.FlareEntry flare : flares) {
            BlockPos pos = flare.pos();
            if (level.isLoaded(pos)) {
                level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.35F, 1.95F);
            }
        }

        // Play a single quiet radar beep for each Dispatcher if at least one flare is in range
        for (ServerPlayer player : players) {
            if (PlayerRoleCapability.getRole(player) != PlayerRole.DISPATCHER) {
                continue;
            }
            boolean anyInRange = false;
            for (SignalFlareSavedData.FlareEntry flare : flares) {
                if (player.blockPosition().distSqr(flare.pos()) <= FLARE_PING_HEAR_RADIUS_SQ) {
                    anyInRange = true;
                    break;
                }
            }
            if (anyInRange) {
                player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.AMBIENT, 0.22F, 1.9F);
            }
        }
    }
}
