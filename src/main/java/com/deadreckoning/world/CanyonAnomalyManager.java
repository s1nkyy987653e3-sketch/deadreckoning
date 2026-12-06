package com.deadreckoning.world;

import com.deadreckoning.lobby.LobbyBuilder;
import com.deadreckoning.train.TrainPhysicsManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * Drives dynamic weather & anomaly events inside the Abyssal Canyon once the expedition moves:
 * <ul>
 *   <li>{@link CanyonAnomalyType#ASH_STORM}: thick ash particles, radar static noise, reduced visibility.</li>
 *   <li>{@link CanyonAnomalyType#LAVA_SURGE}: intense heat on side catwalks (|z| >= 11), rising lava embers.</li>
 *   <li>{@link CanyonAnomalyType#VOID_ECHO}: phantom radar blips, violet haze, eerie darkness flicker.</li>
 * </ul>
 */
public final class CanyonAnomalyManager {
    private static final int MIN_COOLDOWN_TICKS = 95 * 20;
    private static final int MAX_COOLDOWN_TICKS = 145 * 20;

    private CanyonAnomalyManager() {
    }

    private static int nextCooldown(RandomSource rnd, GameStateSavedData state) {
        int base = MIN_COOLDOWN_TICKS + rnd.nextInt(MAX_COOLDOWN_TICKS - MIN_COOLDOWN_TICKS);
        float mult = state.getDifficulty().getAnomalyCooldownMult() * state.getAnomalyPreset().getCooldownMult();
        return Math.max(35 * 20, Math.round(base * mult));
    }

    public static void tick(ServerLevel level, GameStateSavedData state) {
        if (!state.isGameStarted() || !state.isTrainBuilt() || state.isWallArmedPendingMove()) {
            if (state.getAnomalyType() != CanyonAnomalyType.NONE) {
                state.setAnomaly(CanyonAnomalyType.NONE, 0);
            }
            return;
        }

        long gameTime = level.getGameTime();
        RandomSource rnd = level.getRandom();
        CanyonAnomalyType active = state.getAnomalyType();

        if (active == CanyonAnomalyType.NONE) {
            int cd = state.getAnomalyCooldownTicks();
            if (cd <= 0) {
                state.setAnomalyCooldownTicks(nextCooldown(rnd, state));
                return;
            }
            cd--;
            state.setAnomalyCooldownTicks(cd);
            if (cd == 0) {
                CanyonAnomalyType[] pool = {CanyonAnomalyType.ASH_STORM, CanyonAnomalyType.LAVA_SURGE, CanyonAnomalyType.VOID_ECHO};
                CanyonAnomalyType pick = pool[rnd.nextInt(pool.length)];
                int dur = switch (pick) {
                    case ASH_STORM -> 45 * 20;
                    case LAVA_SURGE -> 34 * 20;
                    case VOID_ECHO -> 40 * 20;
                    default -> 0;
                };
                state.setAnomaly(pick, dur);
                announceAnomaly(level, pick, true);
                TrainPhysicsManager.syncTrainStateToAll(level, state);
            }
            return;
        }

        // Tick active anomaly
        int rem = state.getAnomalyTicksRemaining() - 1;
        if (rem <= 0) {
            announceAnomaly(level, active, false);
            state.setAnomaly(CanyonAnomalyType.NONE, 0);
            state.setAnomalyCooldownTicks(nextCooldown(rnd, state));
            TrainPhysicsManager.syncTrainStateToAll(level, state);
            return;
        }
        state.setAnomalyTicksRemaining(rem);

        if (gameTime % 5L == 0L) {
            spawnAnomalyParticles(level, active, rnd);
        }

        if (active == CanyonAnomalyType.LAVA_SURGE && gameTime % 55L == 0L) {
            for (ServerPlayer sp : level.players()) {
                if (sp.isCreative() || sp.isSpectator() || LobbyBuilder.isInsideLobby(sp.blockPosition())) continue;
                // Side canyon bridges & alcoves heat up fiercely during a Lava Surge!
                if (Math.abs(sp.getZ()) >= 11.0D && sp.getY() <= AbyssCanyonChunkGenerator.VIADUCT_DECK_Y + 3.5D) {
                    sp.hurt(level.damageSources().onFire(), 2.0F);
                    sp.setSecondsOnFire(2);
                    sp.displayClientMessage(Component.literal("🔥 ЛАВОВЫЙ ПРИЛИВ! Срочно на виадук или к лебёдке!")
                            .withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
                }
            }
        } else if (active == CanyonAnomalyType.VOID_ECHO && gameTime % 110L == 0L) {
            for (ServerPlayer sp : level.players()) {
                if (sp.isCreative() || sp.isSpectator() || LobbyBuilder.isInsideLobby(sp.blockPosition())) continue;
                sp.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.AMBIENT, 0.45F, 0.65F);
                net.minecraft.world.phys.Vec3 wp = com.deadreckoning.compat.ValkyrienCompat.toWorldPos(level, sp.position());
                if (!com.deadreckoning.compat.ValkyrienCompat.isMountedOnShip(sp)
                        && !state.isInsideTrainShelter(wp.x, wp.y, wp.z)) {
                    sp.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 45, 0, false, false, true));
                }
            }
        } else if (active == CanyonAnomalyType.ASH_STORM && gameTime % 80L == 0L) {
            for (ServerPlayer sp : level.players()) {
                if (!LobbyBuilder.isInsideLobby(sp.blockPosition())) {
                    sp.playNotifySound(SoundEvents.ELYTRA_FLYING, SoundSource.WEATHER, 0.25F, 0.55F);
                }
            }
        }
    }

    private static void spawnAnomalyParticles(ServerLevel level, CanyonAnomalyType type, RandomSource rnd) {
        for (ServerPlayer sp : level.players()) {
            if (LobbyBuilder.isInsideLobby(sp.blockPosition())) continue;
            double px = sp.getX();
            double py = sp.getY();
            double pz = sp.getZ();
            switch (type) {
                case ASH_STORM -> {
                    for (int i = 0; i < 10; i++) {
                        level.sendParticles(sp, ParticleTypes.WHITE_ASH, false,
                                px + (rnd.nextDouble() - 0.5) * 26.0,
                                py + rnd.nextDouble() * 10.0 - 2.0,
                                pz + (rnd.nextDouble() - 0.5) * 26.0,
                                2, 0.8, 0.4, 0.8, 0.04);
                    }
                    level.sendParticles(sp, ParticleTypes.LARGE_SMOKE, false,
                            px + (rnd.nextDouble() - 0.5) * 22.0, py + 2.0, pz + (rnd.nextDouble() - 0.5) * 22.0,
                            2, 1.5, 0.6, 1.5, 0.02);
                }
                case LAVA_SURGE -> {
                    for (int i = 0; i < 8; i++) {
                        level.sendParticles(sp, ParticleTypes.LAVA, false,
                                px + (rnd.nextDouble() - 0.5) * 28.0,
                                AbyssCanyonChunkGenerator.VIADUCT_DECK_Y - 2.0 + rnd.nextDouble() * 3.0,
                                pz + (rnd.nextDouble() - 0.5) * 28.0,
                                1, 0.5, 0.4, 0.5, 0.02);
                        level.sendParticles(sp, ParticleTypes.FLAME, false,
                                px + (rnd.nextDouble() - 0.5) * 26.0,
                                py + rnd.nextDouble() * 6.0 - 2.0,
                                pz + (rnd.nextDouble() - 0.5) * 26.0,
                                1, 0.3, 0.3, 0.3, 0.03);
                    }
                }
                case VOID_ECHO -> {
                    for (int i = 0; i < 8; i++) {
                        level.sendParticles(sp, ParticleTypes.PORTAL, false,
                                px + (rnd.nextDouble() - 0.5) * 24.0,
                                py + rnd.nextDouble() * 7.0 - 1.0,
                                pz + (rnd.nextDouble() - 0.5) * 24.0,
                                2, 0.5, 0.5, 0.5, 0.2);
                    }
                }
                default -> {}
            }
        }
    }

    private static void announceAnomaly(ServerLevel level, CanyonAnomalyType type, boolean starting) {
        ChatFormatting col = switch (type) {
            case ASH_STORM -> ChatFormatting.GOLD;
            case LAVA_SURGE -> ChatFormatting.RED;
            case VOID_ECHO -> ChatFormatting.LIGHT_PURPLE;
            default -> ChatFormatting.GRAY;
        };
        Component bar = starting
                ? Component.literal("⚠ " + type.getTitleRu() + " — " + type.getDescRu()).withStyle(col, ChatFormatting.BOLD)
                : Component.literal("✓ Аномалия стихла (" + type.getTitleRu() + ")").withStyle(ChatFormatting.GRAY);
        for (ServerPlayer sp : level.players()) {
            if (LobbyBuilder.isInsideLobby(sp.blockPosition())) continue;
            sp.displayClientMessage(bar, true);
            if (starting) {
                sp.playNotifySound(SoundEvents.BELL_RESONATE, SoundSource.AMBIENT, 0.6F,
                        type == CanyonAnomalyType.VOID_ECHO ? 0.55F : 0.78F);
            }
        }
    }
}
