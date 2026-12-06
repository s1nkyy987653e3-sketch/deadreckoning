package com.deadreckoning.tether;

import com.deadreckoning.registry.ModBlocks;
import com.deadreckoning.role.IPlayerRoleData;
import com.deadreckoning.role.PlayerRole;
import com.deadreckoning.role.PlayerRoleCapability;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public final class TetherManager {
    public static final double MAX_TETHER_LENGTH = 72.0D;
    public static final double SNAP_TETHER_LENGTH = 92.0D;

    public static final float OXYGEN_MAX = 100.0F;
    public static final float OXYGEN_MIN = 0.0F;
    public static final float OXYGEN_DRAIN_PER_SECOND = 0.85F;
    public static final float OXYGEN_REGEN_PER_SECOND = 7.5F;
    public static final float SUFFOCATION_DAMAGE = 2.0F;

    public static final int WINCH_MAX_TICKS = 140;
    public static final double WINCH_ARRIVAL_DISTANCE = 3.0D;
    public static final double WINCH_PULL_SPEED = 1.65D;

    private static final double CABLE_PARTICLE_VIEW_DIST = 140.0D;

    private TetherManager() {
    }

    public static void attachDiver(ServerPlayer diver, IPlayerRoleData data, ServerLevel level, BlockPos anchorPos) {
        BlockPos previousPos = data.getTetherPos();
        ResourceKey<Level> previousDim = data.getTetherDimension();

        // Always normalize train tether anchor coords to live world trainOrigin + OFFSET_TETHER
        // so VS2 shipyard coordinates or smooth contraption movement NEVER break tether/winch!
        com.deadreckoning.world.GameStateSavedData gs = com.deadreckoning.world.GameStateSavedData.get(level);
        BlockPos canonicalPos = (gs.isTrainBuilt() && gs.getTrainOrigin() != null)
                ? gs.getTrainOrigin().offset(com.deadreckoning.train.TrainBuilder.OFFSET_TETHER)
                : anchorPos;

        data.attachTether(canonicalPos, level.dimension());
        data.setOxygenTickCounter(0);
        data.setSuffocationTickCounter(0);

        setAnchorActiveState(level, anchorPos, true);
        if (previousPos != null && previousDim != null && (!previousPos.equals(canonicalPos) || !previousDim.equals(level.dimension()))) {
            MinecraftServer server = level.getServer();
            ServerLevel prevLevel = server.getLevel(previousDim);
            if (prevLevel != null) {
                refreshAnchorActiveState(prevLevel, previousPos);
            }
        }

        Vec3 soundPos = com.deadreckoning.compat.ValkyrienCompat.toWorldPos(level, Vec3.atCenterOf(anchorPos));
        level.playSound(null, BlockPos.containing(soundPos), SoundEvents.LEASH_KNOT_PLACE, SoundSource.BLOCKS, 1.0F, 0.9F);
        level.playSound(null, BlockPos.containing(soundPos), SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.9F, 1.15F);

        diver.displayClientMessage(Component.literal("⛓ Трос закреплён · O2 активен (Shift+ПКМ — отцепить)")
                .withStyle(ChatFormatting.AQUA), true);

        PlayerRoleCapability.sync(diver);
    }

    public static void manualDetach(ServerPlayer diver, IPlayerRoleData data, ServerLevel level, BlockPos anchorPos) {
        data.detachTether();
        refreshAnchorActiveState(level, anchorPos);

        level.playSound(null, anchorPos, SoundEvents.LEASH_KNOT_BREAK, SoundSource.BLOCKS, 1.0F, 1.0F);
        diver.displayClientMessage(Component.literal("⛓ Трос отстёгнут · запас O2 ограничен")
                .withStyle(ChatFormatting.YELLOW), true);

        PlayerRoleCapability.sync(diver);
    }

    public static void detachAndUpdateAnchor(ServerPlayer player, IPlayerRoleData data) {
        BlockPos oldPos = data.getTetherPos();
        ResourceKey<Level> oldDim = data.getTetherDimension();
        data.detachTether();
        if (oldPos != null && oldDim != null) {
            ServerLevel oldLevel = player.serverLevel().getServer().getLevel(oldDim);
            if (oldLevel != null) {
                refreshAnchorActiveState(oldLevel, oldPos);
            }
        }
    }

    public static void onAnchorBroken(ServerLevel level, BlockPos brokenPos) {
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            IPlayerRoleData data = PlayerRoleCapability.get(player).orElse(null);
            if (data == null || !data.isTethered()) {
                continue;
            }
            if (brokenPos.equals(data.getTetherPos()) && level.dimension().equals(data.getTetherDimension())) {
                data.detachTether();
                player.playNotifySound(SoundEvents.LEASH_KNOT_BREAK, SoundSource.PLAYERS, 1.0F, 0.7F);
                player.playNotifySound(SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1.0F, 0.8F);
                player.sendSystemMessage(Component.literal(
                        "⚠ Якорь-лебёдка разрушен! Кислородный трос оборван!"
                ).withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
                PlayerRoleCapability.sync(player);
            }
        }
    }

    public static void triggerEmergencyWinch(ServerLevel level, BlockPos anchorPos, ServerPlayer dispatcher) {
        com.deadreckoning.world.GameStateSavedData gs = com.deadreckoning.world.GameStateSavedData.get(level);
        boolean onTrain = gs.isTrainBuilt() && gs.getTrainOrigin() != null;
        BlockPos liveTrainAnchor = onTrain
                ? gs.getTrainOrigin().offset(com.deadreckoning.train.TrainBuilder.OFFSET_TETHER)
                : anchorPos;

        List<ServerPlayer> pulledDivers = new ArrayList<>();
        for (ServerPlayer candidate : level.players()) {
            if (!candidate.isAlive() || candidate.isSpectator() || candidate == dispatcher) {
                continue;
            }
            if (com.deadreckoning.lobby.LobbyBuilder.isInsideLobby(candidate.blockPosition())
                    || com.deadreckoning.world.DungeonManager.isInsideDungeon(candidate)) {
                continue;
            }
            IPlayerRoleData data = PlayerRoleCapability.get(candidate).orElse(null);
            if (data == null || !data.isTethered()) {
                continue;
            }
            // Match exact anchorPos for standalone anchors, OR any tethered Diver on DR-1047 regardless of
            // train movement offset / VS2 shipyard coordinate!
            boolean sameDim = level.dimension().equals(data.getTetherDimension());
            boolean matchAnchor = sameDim && (onTrain || anchorPos.equals(data.getTetherPos()));
            if (matchAnchor && data.getRole() == PlayerRole.DIVER) {
                if (onTrain) {
                    data.attachTether(liveTrainAnchor, level.dimension());
                }
                data.setWinching(true);
                data.setWinchTicksRemaining(WINCH_MAX_TICKS);
                candidate.stopRiding();
                candidate.resetFallDistance();
                PlayerRoleCapability.sync(candidate);
                pulledDivers.add(candidate);
            }
        }

        if (pulledDivers.isEmpty()) {
            dispatcher.displayClientMessage(Component.literal("⛓ Нет пристёгнутого Ныряльщика (Ныряльщик должен прицепиться ПКМ к лебёдке в хвосте)")
                    .withStyle(ChatFormatting.YELLOW), true);
            dispatcher.playNotifySound(SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 0.5F, 0.7F);
            return;
        }

        level.playSound(null, liveTrainAnchor, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 1.0F, 1.25F);
        level.playSound(null, liveTrainAnchor, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.8F, 1.4F);

        for (ServerPlayer diver : pulledDivers) {
            diver.playNotifySound(SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 1.0F, 0.75F);
            diver.playNotifySound(SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 0.9F, 1.3F);
            diver.displayClientMessage(Component.literal("⚡ Лебёдка! Вас вытягивают на поезд")
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
        }

        dispatcher.displayClientMessage(Component.literal("⚡ Лебёдка запущена (" + pulledDivers.size() + ")")
                .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD), true);
    }

    public static void tickDiver(ServerPlayer diver, IPlayerRoleData data) {
        ServerLevel level = diver.serverLevel();
        // Safe sanctuary inside the Start Lobby or pressurized underground Dungeon airlocks!
        if (com.deadreckoning.lobby.LobbyBuilder.isInsideLobby(diver.blockPosition())
                || com.deadreckoning.world.DungeonManager.isInsideDungeon(diver)) {
            if (data.getOxygen() < 100.0F) {
                data.setOxygen(100.0F);
                PlayerRoleCapability.sync(diver);
            }
            return;
        }
        float previousOxygen = data.getOxygen();
        boolean wasTethered = data.isTethered();
        boolean wasWinching = data.isWinching();

        boolean connectedInSameDim = false;
        double distance = -1.0D;
        boolean tensionActive = false;

        if (data.isTethered()) {
            BlockPos anchorPos = data.getTetherPos();
            ResourceKey<Level> anchorDim = data.getTetherDimension();
            com.deadreckoning.world.GameStateSavedData gs = com.deadreckoning.world.GameStateSavedData.get(level);
            double maxLen = gs.getMaxTetherLength();
            double snapLen = gs.getSnapTetherLength();
            boolean isTrainActive = gs.isTrainBuilt() && gs.getTrainOrigin() != null;
            boolean isTrainAssembled = (gs.isTrainAssembled() || gs.hasVsShip()) && gs.getTrainOrigin() != null;

            if (anchorPos != null && anchorDim != null && level.dimension().equals(anchorDim)) {
                // Skip real-block check whenever DR-1047 is active (parked, contraption, OR VS2 shipyard!)
                // so assembling or smoothly gliding NEVER disconnects the Diver's tether!
                boolean missingStandalone = !isTrainActive
                        && !isTrainAssembled
                        && level.isLoaded(anchorPos)
                        && !level.getBlockState(anchorPos).is(ModBlocks.TETHER_ANCHOR.get());
                if (missingStandalone) {
                    data.detachTether();
                    diver.playNotifySound(SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1.0F, 0.75F);
                    diver.sendSystemMessage(Component.literal(
                            "⚠ Якорь-лебёдка исчез! Трос отсоединён."
                    ).withStyle(ChatFormatting.RED));
                } else {
                    BlockPos effectiveAnchorPos = isTrainActive
                            ? gs.getTrainOrigin().offset(com.deadreckoning.train.TrainBuilder.OFFSET_TETHER)
                            : anchorPos;
                    Vec3 anchorPoint = isTrainActive
                            ? new Vec3(
                                    gs.getExactTrainX() + com.deadreckoning.train.TrainBuilder.OFFSET_TETHER.getX() + 0.5D,
                                    gs.getTrainOrigin().getY() + com.deadreckoning.train.TrainBuilder.OFFSET_TETHER.getY() + 0.75D,
                                    gs.getTrainOrigin().getZ() + com.deadreckoning.train.TrainBuilder.OFFSET_TETHER.getZ() + 0.5D)
                            : new Vec3(anchorPos.getX() + 0.5D, anchorPos.getY() + 0.65D, anchorPos.getZ() + 0.5D);
                    Vec3 worldDiver = com.deadreckoning.compat.ValkyrienCompat.toWorldPos(level, diver.position());
                    Vec3 diverPoint = new Vec3(worldDiver.x, worldDiver.y + 1.0D, worldDiver.z);
                    distance = diverPoint.distanceTo(anchorPoint);

                    if (data.isWinching()) {
                        connectedInSameDim = true;
                        tickEmergencyWinch(diver, data, level, effectiveAnchorPos, anchorPoint, diverPoint, distance);
                    } else if (distance > snapLen) {
                        snapTether(diver, data, level, effectiveAnchorPos, distance);
                        distance = -1.0D;
                    } else if (distance > maxLen) {
                        connectedInSameDim = true;
                        tensionActive = true;
                        applyElasticPull(diver, anchorPoint, diverPoint, distance, maxLen, snapLen);

                        if (diver.tickCount % 3 == 0) {
                            spawnCableParticles(level, anchorPoint, diverPoint, true, false);
                        }
                        if (diver.tickCount % 20 == 0) {
                            diver.playNotifySound(SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 0.4F, 1.5F);
                        }
                    } else {
                        connectedInSameDim = true;
                        if (diver.tickCount % 4 == 0) {
                            spawnCableParticles(level, anchorPoint, diverPoint, false, false);
                        }
                        int oxTicks = data.getOxygenTickCounter() + 1;
                        if (oxTicks >= 20) {
                            oxTicks = 0;
                            if (data.getOxygen() < OXYGEN_MAX) {
                                data.addOxygen(OXYGEN_REGEN_PER_SECOND);
                            }
                        }
                        data.setOxygenTickCounter(oxTicks);
                        data.setSuffocationTickCounter(0);
                    }
                }
            }
        }

        if (!connectedInSameDim) {
            // Untethered (or in another dimension): drain oxygen scaled by Oxygen Compressor upgrade!
            if (!diver.isCreative()) {
                int oxTicks = data.getOxygenTickCounter() + 1;
                if (oxTicks >= 20) {
                    oxTicks = 0;
                    float drainMult = com.deadreckoning.world.GameStateSavedData.get(level).getOxygenDrainMultiplier();
                    if (com.deadreckoning.item.ExpeditionArmorItem.hasFullSet(diver, com.deadreckoning.item.ModArmorMaterials.ABYSS_EXO)) {
                        drainMult *= 0.60F; // −40% oxygen consumption with full Tier 2 Abyss Exo-Rig!
                    }
                    data.addOxygen(-OXYGEN_DRAIN_PER_SECOND * drainMult);
                }
                data.setOxygenTickCounter(oxTicks);

                if (data.getOxygen() <= OXYGEN_MIN) {
                    int suffTicks = data.getSuffocationTickCounter() + 1;
                    if (suffTicks >= 20) {
                        suffTicks = 0;
                        diver.hurt(level.damageSources().drown(), SUFFOCATION_DAMAGE);
                        diver.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 40, 0, false, false, true));
                    }
                    data.setSuffocationTickCounter(suffTicks);
                } else {
                    data.setSuffocationTickCounter(0);
                }
            } else {
                data.setOxygenTickCounter(0);
                data.setSuffocationTickCounter(0);
            }
        }

        // Update Diver Action Bar HUD every 10 ticks
        if (diver.tickCount % 10 == 0 || wasTethered != data.isTethered() || wasWinching != data.isWinching()) {
            sendActionBarStatus(diver, data, connectedInSameDim, distance, tensionActive);
        }

        // Sync capability to client only when meaningful state changed
        boolean oxygenChanged = Math.round(previousOxygen) != Math.round(data.getOxygen());
        if (oxygenChanged || wasTethered != data.isTethered() || wasWinching != data.isWinching()) {
            PlayerRoleCapability.sync(diver);
        }
    }

    private static void tickEmergencyWinch(
            ServerPlayer diver,
            IPlayerRoleData data,
            ServerLevel level,
            BlockPos anchorPos,
            Vec3 anchorPoint,
            Vec3 diverPoint,
            double distance
    ) {
        diver.resetFallDistance();

        int remaining = data.getWinchTicksRemaining() - 1;
        data.setWinchTicksRemaining(remaining);

        Vec3 target = new Vec3(anchorPoint.x + 0.45D, anchorPoint.y + 0.55D, anchorPoint.z);
        Vec3 worldDiver = com.deadreckoning.compat.ValkyrienCompat.toWorldPos(level, diver.position());
        Vec3 toAnchor = target.subtract(worldDiver);
        double distToTarget = toAnchor.length();

        com.deadreckoning.world.GameStateSavedData gs = com.deadreckoning.world.GameStateSavedData.get(level);
        double trainBpt = gs.isTrainBuilt() ? (gs.getVelocityBps() / 20.0D) : 0.0D;

        if (distToTarget <= WINCH_ARRIVAL_DISTANCE || remaining <= 0) {
            data.setWinching(false);
            if (distToTarget <= WINCH_ARRIVAL_DISTANCE && gs.isTrainBuilt()) {
                // Land the Diver safely onto the moving rear observation deck
                diver.teleportTo(level, target.x, target.y, target.z, diver.getYRot(), diver.getXRot());
                diver.setDeltaMovement(trainBpt, 0.0D, 0.0D);
            } else {
                diver.setDeltaMovement(Vec3.ZERO);
            }
            diver.resetFallDistance();
            diver.hurtMarked = true;

            if (distToTarget <= WINCH_ARRIVAL_DISTANCE) {
                level.playSound(null, anchorPos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.0F, 0.85F);
                diver.displayClientMessage(Component.literal("✓ Доставлен на поезд лебёдкой!")
                        .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD), true);
            } else {
                diver.displayClientMessage(Component.literal("[Лебёдка] Цикл подмотки завершён.")
                        .withStyle(ChatFormatting.YELLOW), true);
            }
            return;
        }

        Vec3 dir = toAnchor.normalize();
        double pullMult = gs.getWinchSpeedMultiplier();
        double minChase = Math.abs(trainBpt) + 1.05D;
        double baseSpeed = Math.max(WINCH_PULL_SPEED * pullMult, minChase);
        double speed = Math.min(baseSpeed, Math.max(0.75D, distToTarget * 0.42D));
        double verticalLift = dir.y * speed;
        if (worldDiver.y < anchorPoint.y + 0.35D && verticalLift < 0.32D) {
            // Keep the diver lifted cleanly above viaduct deck & rear platform lip while train is rolling!
            verticalLift = 0.32D;
        }

        diver.setDeltaMovement(dir.x * speed, Mth.clamp(verticalLift, -0.55D, 1.25D), dir.z * speed);
        diver.hurtMarked = true;

        // Bright reeling cable visuals + air trail
        spawnCableParticles(level, anchorPoint, diverPoint, true, true);
        level.sendParticles(ParticleTypes.CLOUD, diver.getX(), diver.getY() + 0.4D, diver.getZ(), 2, 0.2D, 0.2D, 0.2D, 0.02D);

        if (remaining % 6 == 0) {
            diver.playNotifySound(SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 0.5F, 1.35F);
        }
    }

    private static void applyElasticPull(ServerPlayer diver, Vec3 anchorPoint, Vec3 diverPoint, double distance,
                                         double maxLen, double snapLen) {
        if (diver.isCreative() && diver.getAbilities().flying) {
            return;
        }
        double overExtension = Mth.clamp((distance - maxLen) / Math.max(1.0D, snapLen - maxLen), 0.0D, 1.0D);
        double pullStrength = 0.06D + overExtension * 0.16D;

        Vec3 direction = anchorPoint.subtract(diverPoint).normalize();
        Vec3 currentVel = diver.getDeltaMovement();
        Vec3 added = direction.scale(pullStrength);

        double newY = currentVel.y + added.y;
        if (diver.onGround() && direction.y > -0.1D && overExtension > 0.35D) {
            newY = Math.max(newY, 0.08D);
        }

        diver.setDeltaMovement(currentVel.x + added.x, newY, currentVel.z + added.z);
        diver.hurtMarked = true;
    }

    private static void snapTether(
            ServerPlayer diver,
            IPlayerRoleData data,
            ServerLevel level,
            BlockPos anchorPos,
            double distance
    ) {
        data.detachTether();
        if (level.isLoaded(anchorPos)) {
            refreshAnchorActiveState(level, anchorPos);
            level.playSound(null, anchorPos, SoundEvents.LEASH_KNOT_BREAK, SoundSource.BLOCKS, 1.0F, 0.65F);
            level.playSound(null, anchorPos, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1.0F, 0.7F);
        }

        diver.playNotifySound(SoundEvents.LEASH_KNOT_BREAK, SoundSource.PLAYERS, 1.0F, 0.65F);
        diver.playNotifySound(SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1.0F, 0.7F);

        int roundedDist = Mth.floor(distance);
        diver.sendSystemMessage(Component.literal(
                "✖ ОБРЫВ ТРОСА! Дистанция превысила 70м (" + roundedDist + "м). Кислород падает!"
        ).withStyle(ChatFormatting.RED, ChatFormatting.BOLD));

        notifyDispatchers(level, Component.literal(
                "✖ ВНИМАНИЕ! У Ныряльщика " + diver.getScoreboardName()
                        + " оборвался трос на дистанции " + roundedDist + "м!"
        ).withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
    }

    private static void spawnCableParticles(
            ServerLevel level,
            Vec3 start,
            Vec3 end,
            boolean tautWarning,
            boolean winching
    ) {
        double length = start.distanceTo(end);
        if (length < 0.25D) {
            return;
        }

        int segments = Mth.clamp((int) Math.ceil(length * (winching ? 1.1D : 0.75D)), 4, 52);
        // Subtle catenary sag when cable has slack; straight rigid line when taut or winching
        double slackRatio = tautWarning || winching ? 0.0D : Mth.clamp(1.0D - (length / MAX_TETHER_LENGTH), 0.0D, 1.0D);
        double maxSag = slackRatio * Math.min(2.6D, length * 0.08D);

        Vec3 mid = start.add(end).scale(0.5D);
        List<ServerPlayer> viewers = new ArrayList<>();
        for (ServerPlayer player : level.players()) {
            if (player.position().distanceToSqr(mid) <= CABLE_PARTICLE_VIEW_DIST * CABLE_PARTICLE_VIEW_DIST
                    || player.position().distanceToSqr(end) <= CABLE_PARTICLE_VIEW_DIST * CABLE_PARTICLE_VIEW_DIST) {
                viewers.add(player);
            }
        }
        if (viewers.isEmpty()) {
            return;
        }

        for (int i = 0; i <= segments; i++) {
            double t = (double) i / (double) segments;
            double x = Mth.lerp(t, start.x, end.x);
            double y = Mth.lerp(t, start.y, end.y) - 4.0D * maxSag * t * (1.0D - t);
            double z = Mth.lerp(t, start.z, end.z);

            for (ServerPlayer viewer : viewers) {
                if (tautWarning || winching) {
                    level.sendParticles(viewer, ParticleTypes.CRIT, true, x, y, z, 1, 0.03D, 0.03D, 0.03D, 0.0D);
                    if (i % 2 == 0) {
                        level.sendParticles(viewer, ParticleTypes.ELECTRIC_SPARK, true, x, y, z, 1, 0.04D, 0.04D, 0.04D, 0.0D);
                    }
                } else {
                    level.sendParticles(viewer, ParticleTypes.ELECTRIC_SPARK, true, x, y, z, 1, 0.01D, 0.01D, 0.01D, 0.0D);
                }
            }
        }
    }

    private static void sendActionBarStatus(
            ServerPlayer diver,
            IPlayerRoleData data,
            boolean connected,
            double distance,
            boolean tension
    ) {
        int oxPercent = Math.round(data.getOxygen());
        ChatFormatting color;
        if (oxPercent <= 20) {
            color = ChatFormatting.RED;
        } else if (oxPercent <= 50 || tension) {
            color = ChatFormatting.YELLOW;
        } else if (data.isWinching()) {
            color = ChatFormatting.GOLD;
        } else {
            color = ChatFormatting.AQUA;
        }

        String text;
        if (connected && distance >= 0.0D) {
            int meters = Math.round((float) distance);
            if (data.isWinching()) {
                text = "[Кислород: " + oxPercent + "% | Дистанция: " + meters + "м | ЛЕБЁДКА]";
            } else if (tension) {
                text = "[Кислород: " + oxPercent + "% | Дистанция: " + meters + "м | НАТЯЖЕНИЕ!]";
            } else {
                text = "[Кислород: " + oxPercent + "% | Дистанция: " + meters + "м]";
            }
        } else {
            if (oxPercent <= 0) {
                text = "[Кислород: 0% | УДУШЬЕ! | ТРОС ОТКЛЮЧЕН]";
            } else {
                text = "[Кислород: " + oxPercent + "% | Дистанция: -- (ТРОС ОТКЛЮЧЕН)]";
            }
        }

        diver.displayClientMessage(Component.literal(text).withStyle(color), true);
    }

    public static void refreshAnchorActiveState(ServerLevel level, BlockPos anchorPos) {
        if (!level.isLoaded(anchorPos)) {
            return;
        }
        boolean anyAttached = false;
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            IPlayerRoleData data = PlayerRoleCapability.get(player).orElse(null);
            if (data != null
                    && data.isTethered()
                    && anchorPos.equals(data.getTetherPos())
                    && level.dimension().equals(data.getTetherDimension())) {
                anyAttached = true;
                break;
            }
        }
        setAnchorActiveState(level, anchorPos, anyAttached);
    }

    private static void setAnchorActiveState(ServerLevel level, BlockPos pos, boolean active) {
        if (!level.isLoaded(pos)) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (state.is(ModBlocks.TETHER_ANCHOR.get()) && state.getValue(TetherAnchorBlock.ACTIVE) != active) {
            level.setBlock(pos, state.setValue(TetherAnchorBlock.ACTIVE, active), Block.UPDATE_ALL);
        }
    }

    private static void notifyDispatchers(ServerLevel level, Component message) {
        for (ServerPlayer player : level.players()) {
            if (PlayerRoleCapability.getRole(player) == PlayerRole.DISPATCHER) {
                player.sendSystemMessage(message);
            }
        }
    }

    private static String formatPos(BlockPos pos) {
        return pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
    }
}
