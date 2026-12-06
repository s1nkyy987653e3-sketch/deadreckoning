package com.deadreckoning.wall;

import com.deadreckoning.DeadReckoningMod;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

@Mod.EventBusSubscriber(modid = DeadReckoningMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class VoidWallEventHandler {
    private static final int WALL_MIN_Y = -64;
    private static final int WALL_MAX_Y = 320;

    private static final double PARTICLE_VIEW_DISTANCE = 180.0D;
    private static final double AMBIENT_SOUND_DISTANCE = 95.0D;
    private static final double HEARTBEAT_SOUND_DISTANCE = 55.0D;
    private static final double CORRUPTION_VIEW_DISTANCE = 96.0D;

    private static final float VOID_WALL_DAMAGE = 4.0F;
    private static final int CORRUPT_ATTEMPTS_PER_PLAYER = 56;
    private static final int MAX_CORRUPT_REPLACEMENTS_PER_TICK = 120;

    private VoidWallEventHandler() {
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER) {
            return;
        }
        if (!(event.level instanceof ServerLevel serverLevel)) {
            return;
        }

        VoidWallSavedData data = VoidWallSavedData.get(serverLevel);
        if (!data.isActive()) {
            return;
        }

        long gameTime = serverLevel.getGameTime();

        // v2.5: Completely PAUSE the Void Wall (0% speed) while ANY player is inside a subterranean dungeon!
        boolean dungeonPaused = com.deadreckoning.world.DungeonManager.anyPlayerInDungeon(serverLevel);
        double step = dungeonPaused ? 0.0D : data.getSpeedBlocksPerTick();
        boolean persistThisTick = (gameTime % 20L == 0L);
        if (step > 0.0D) {
            data.advance(step, persistThisTick);
        }

        double wallX = data.getWallX();
        List<ServerPlayer> players = serverLevel.players();

        if (!players.isEmpty()) {
            // Subtle accent particles complementing the colossal 3D volumetric VoidWallRenderer
            if (gameTime % 4L == 0L) {
                spawnWallParticles(serverLevel, players, wallX);
            }
            if (gameTime % 40L == 0L) {
                playAmbientHum(players, wallX);
            }
            if (gameTime % 25L == 0L) {
                playHeartbeat(players, wallX, gameTime);
            }
            if (gameTime % 4L == 0L) {
                corruptBlocksBehindWall(serverLevel, players, wallX);
            }
        }

        if (gameTime % 10L == 0L) {
            damageEntitiesBehindWall(serverLevel, wallX);
        }
    }

    private static void spawnWallParticles(ServerLevel level, List<ServerPlayer> players, double wallX) {
        RandomSource random = level.getRandom();
        int minY = Math.max(WALL_MIN_Y, level.getMinBuildHeight());
        int maxY = Math.min(WALL_MAX_Y, level.getMaxBuildHeight());

        for (ServerPlayer player : players) {
            if (com.deadreckoning.world.DungeonManager.isInsideDungeon(player)) continue;
            net.minecraft.world.phys.Vec3 wp = com.deadreckoning.compat.ValkyrienCompat.toWorldPos(level, player.position());
            double distX = Math.abs(wp.x - wallX);
            if (distX > PARTICLE_VIEW_DISTANCE) {
                continue;
            }

            double baseZ = wp.z;
            int localMinY = Mth.clamp((int) wp.y - 26, minY, maxY);
            int localMaxY = Mth.clamp((int) wp.y + 38, minY, maxY);
            int localSpanY = Math.max(1, localMaxY - localMinY);

            // Light atmospheric rift sparks around the 3D volumetric Void Wall shader face
            for (int i = 0; i < 6; i++) {
                double pz = baseZ + (random.nextDouble() * 64.0D - 32.0D);
                double py = localMinY + random.nextDouble() * localSpanY;
                double px = wallX + 0.9D + (random.nextDouble() - 0.3D) * 1.4D;

                level.sendParticles(
                        player,
                        ParticleTypes.SQUID_INK,
                        true,
                        px, py, pz,
                        1,
                        0.25D, 1.4D, 1.0D,
                        0.01D
                );
            }

            for (int i = 0; i < 16; i++) {
                double pz = baseZ + (random.nextDouble() * 84.0D - 42.0D);
                double py = localMinY + random.nextDouble() * localSpanY;
                double px = wallX + (random.nextDouble() - 0.5D) * 1.2D;

                level.sendParticles(
                        player,
                        ParticleTypes.LARGE_SMOKE,
                        true,
                        px, py, pz,
                        2,
                        0.3D, 2.5D, 1.6D,
                        0.02D
                );
            }

            for (int i = 0; i < 12; i++) {
                double pz = baseZ + (random.nextDouble() * 76.0D - 38.0D);
                double py = localMinY + random.nextDouble() * localSpanY;
                double px = wallX + (random.nextDouble() - 0.5D) * 1.4D;

                level.sendParticles(
                        player,
                        ParticleTypes.PORTAL,
                        true,
                        px, py, pz,
                        3,
                        0.4D, 1.8D, 1.2D,
                        0.35D
                );
            }

            // Full-height streaks spanning Y=-64 to Y=320 so the wall stretches from bedrock to sky ceiling
            for (int y = minY; y <= maxY; y += 24) {
                double pz = baseZ + (random.nextDouble() * 96.0D - 48.0D);
                level.sendParticles(
                        player,
                        ParticleTypes.SQUID_INK,
                        true,
                        wallX, y + random.nextDouble() * 12.0D, pz,
                        3,
                        0.35D, 5.0D, 3.0D,
                        0.01D
                );
                level.sendParticles(
                        player,
                        ParticleTypes.LARGE_SMOKE,
                        true,
                        wallX, y + random.nextDouble() * 12.0D, pz,
                        2,
                        0.35D, 5.0D, 3.0D,
                        0.015D
                );
            }
        }
    }

    private static void playAmbientHum(List<ServerPlayer> players, double wallX) {
        for (ServerPlayer player : players) {
            double px = com.deadreckoning.compat.ValkyrienCompat.toWorldPos(player.level(), player.position()).x;
            double signedDist = px - wallX;
            double dist = signedDist < 0.0D ? 0.0D : signedDist;
            if (dist > AMBIENT_SOUND_DISTANCE) {
                continue;
            }
            float ratio = (float) (1.0D - (dist / AMBIENT_SOUND_DISTANCE));
            float volume = Mth.clamp(0.15F + ratio * 0.85F, 0.15F, 1.0F);
            player.playNotifySound(SoundEvents.BEACON_AMBIENT, SoundSource.AMBIENT, volume, 0.5F);
        }
    }

    private static void playHeartbeat(List<ServerPlayer> players, double wallX, long gameTime) {
        for (ServerPlayer player : players) {
            if (com.deadreckoning.world.DungeonManager.isInsideDungeon(player)) continue;
            double px = com.deadreckoning.compat.ValkyrienCompat.toWorldPos(player.level(), player.position()).x;
            double signedDist = px - wallX;
            double dist = signedDist < 0.0D ? 0.0D : signedDist;
            if (dist > HEARTBEAT_SOUND_DISTANCE) {
                continue;
            }
            // Slower beat when farther away, rapid beat when dangerously close or inside
            if (dist > 25.0D && (gameTime % 50L != 0L)) {
                continue;
            }
            float ratio = (float) (1.0D - (dist / HEARTBEAT_SOUND_DISTANCE));
            float volume = Mth.clamp(0.25F + ratio * 0.75F, 0.25F, 1.0F);
            float pitch = 0.55F + ratio * 0.15F;
            player.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, volume, pitch);
        }
    }

    private static void damageEntitiesBehindWall(ServerLevel level, double wallX) {
        // Collect first to prevent ConcurrentModificationException when deaths spawn drops/entities
        List<LivingEntity> victims = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof LivingEntity living && living.isAlive()) {
                if (com.deadreckoning.world.DungeonManager.isInsideDungeon(living)) continue;
                double ex = com.deadreckoning.compat.ValkyrienCompat.toWorldPos(level, living.position()).x;
                if (ex < wallX) {
                    victims.add(living);
                }
            }
        }

        for (LivingEntity victim : victims) {
            if (!victim.isAlive()) {
                continue;
            }
            if (victim instanceof ServerPlayer serverPlayer) {
                if (serverPlayer.isCreative() || serverPlayer.isSpectator()
                        || com.deadreckoning.lobby.LobbyBuilder.isInsideLobby(serverPlayer.blockPosition())) {
                    continue;
                }
                serverPlayer.displayClientMessage(
                        Component.literal("☠ ВЫ ВНУТРИ СТЕНЫ ПУСТОТЫ! Бегите на ВОСТОК (+X)!")
                                .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD),
                        true
                );
            }

            victim.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, false, true));
            victim.hurt(level.damageSources().fellOutOfWorld(), VOID_WALL_DAMAGE);
        }
    }

    private static void corruptBlocksBehindWall(ServerLevel level, List<ServerPlayer> players, double wallX) {
        RandomSource random = level.getRandom();
        int wallBlockX = Mth.floor(wallX);
        int minY = Math.max(WALL_MIN_Y + 1, level.getMinBuildHeight() + 1);
        int maxY = Math.min(WALL_MAX_Y - 1, level.getMaxBuildHeight() - 1);
        int replacedTotal = 0;

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockState blackConcrete = Blocks.BLACK_CONCRETE.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        for (ServerPlayer player : players) {
            if (com.deadreckoning.world.DungeonManager.isInsideDungeon(player)) continue;
            if (replacedTotal >= MAX_CORRUPT_REPLACEMENTS_PER_TICK) {
                break;
            }
            double px = com.deadreckoning.compat.ValkyrienCompat.toWorldPos(level, player.position()).x;
            if (Math.abs(px - wallX) > CORRUPTION_VIEW_DISTANCE) {
                continue;
            }

            int centerZ = Mth.floor(player.getZ());
            int centerY = Mth.floor(player.getY());
            int yLow = Mth.clamp(centerY - 14, minY, maxY);
            int yHigh = Mth.clamp(centerY + 20, minY, maxY);
            int yRange = Math.max(1, yHigh - yLow + 1);

            for (int attempt = 0; attempt < CORRUPT_ATTEMPTS_PER_PLAYER; attempt++) {
                if (replacedTotal >= MAX_CORRUPT_REPLACEMENTS_PER_TICK) {
                    break;
                }

                // Bias corruption heavily right behind the moving edge (0..18 blocks west of wallX)
                int backOffset = random.nextInt(3) == 0 ? random.nextInt(18) : random.nextInt(6);
                int bx = wallBlockX - 1 - backOffset;
                int bz = centerZ + random.nextInt(57) - 28;
                int by = yLow + random.nextInt(yRange);

                pos.set(bx, by, bz);
                if (!level.isLoaded(pos) || com.deadreckoning.lobby.LobbyBuilder.isInsideLobby(pos)) {
                    continue;
                }

                BlockState state = level.getBlockState(pos);
                if (state.isAir() || state.is(Blocks.BLACK_CONCRETE) || state.is(Blocks.BEDROCK)) {
                    continue;
                }
                if (state.getDestroySpeed(level, pos) < 0.0F) {
                    // Never destroy unbreakable blocks (bedrock, barriers, end portal frames, command blocks)
                    continue;
                }

                // Clear fluids, plants, torches and fragile decorations; turn solid terrain into black concrete
                boolean removeToAir = !state.blocksMotion() || !state.getFluidState().isEmpty() || random.nextInt(8) == 0;
                level.setBlock(pos, removeToAir ? air : blackConcrete, Block.UPDATE_CLIENTS);
                replacedTotal++;
            }
        }
    }
}
