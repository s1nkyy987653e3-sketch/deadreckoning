package com.deadreckoning.train;

import com.deadreckoning.entity.RailTickEntity;
import com.deadreckoning.network.CabControlPacket;
import com.deadreckoning.network.ModNetwork;
import com.deadreckoning.network.OpenSonarScreenPacket;
import com.deadreckoning.network.SyncTrainStatePacket;
import com.deadreckoning.registry.ModEntities;
import com.deadreckoning.role.PlayerRole;
import com.deadreckoning.role.PlayerRoleCapability;
import com.deadreckoning.sonar.SonarScanner;
import com.deadreckoning.tether.TetherManager;
import com.deadreckoning.wall.VoidWallSavedData;
import com.deadreckoning.world.AbyssCanyonChunkGenerator;
import com.deadreckoning.world.CanyonAnomalyType;
import com.deadreckoning.world.GameStateSavedData;
import com.deadreckoning.world.MobScalingHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.Locale;

/**
 * Heavy locomotive DR-1047 physics driving the smooth zero-teleport {@link TrainContraptionEntity},
 * subsystem breakdowns/wear, latched {@link RailTickEntity} sabotage & shake-off,
 * upgrade bonuses, headlight weakening beam, steam plumes, and delayed Void Wall awakening.
 */
public final class TrainPhysicsManager {
    public static final String[] STATION_NAMES = {
            "RIVERDALE DEPOT",
            "IRON FOUNDRY",
            "FALLS WATCH",
            "NORTHGATE",
            "ASHEN CHASM",
            "BLACKWOOD ARCH",
            "SUMMIT RIDGE",
            "VALLEY JCT",
            "EASTMERE",
            "DEEP ABYSS"
    };
    public static final int STATION_SPACING_BLOCKS = 80;

    // Target speeds (blocks/sec) for throttle -1, 0, 1, 2, 3, 4
    private static final float[] THROTTLE_TARGET_BPS = {-1.25F, 0.0F, 0.90F, 1.85F, 3.10F, 4.65F};
    private static final float[] THROTTLE_MAX_KN = {65.0F, 0.0F, 55.0F, 110.0F, 165.0F, 215.0F};
    private static final String[] THROTTLE_NAMES = {"REV", "N", "FWD 1", "FWD 2", "FWD 3", "FWD 4"};
    private static final String[] BRAKE_NAMES = {"0% (ОТПУЩЕН)", "25%", "50%", "75%", "100% (ЭКСТР.)"};

    private TrainPhysicsManager() {
    }

    public static void handleCabControl(ServerPlayer sender, BlockPos consolePos,
                                        CabControlPacket.ControlTarget target, int delta) {
        ServerLevel level = sender.serverLevel();
        GameStateSavedData state = GameStateSavedData.get(level);
        if (!state.isTrainBuilt() || state.getTrainOrigin() == null) {
            sender.displayClientMessage(Component.literal("Поезд ещё не на рельсах! Запустите игру из лобби [K].")
                    .withStyle(ChatFormatting.YELLOW), true);
            return;
        }
        // Allow slightly generous distance check (converting VS2 shipyard seated coords -> world space!)
        BlockPos origin = state.getTrainOrigin();
        net.minecraft.world.phys.Vec3 senderWorld = com.deadreckoning.compat.ValkyrienCompat.toWorldPos(level, sender.position());
        double cabX = state.getExactTrainX() + TrainBuilder.OFFSET_CONTROLS.getX() + 0.5D;
        double cabY = origin.getY() + 1.5D;
        double cabZ = origin.getZ() + 0.5D;
        if (senderWorld.distanceToSqr(cabX, cabY, cabZ) > 81.0D
                && sender.distanceToSqr(consolePos.getX() + 0.5D, consolePos.getY() + 0.5D, consolePos.getZ() + 0.5D) > 64.0D) {
            return;
        }
        PlayerRole role = PlayerRoleCapability.getRole(sender);
        if (role == PlayerRole.DIVER && !sender.isCreative()) {
            sender.displayClientMessage(Component.literal("✖ Пульт локомотива доступен только Диспетчеру!")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        BlockPos sfxPos = sender.blockPosition();

        switch (target) {
            case THROTTLE -> {
                int step = delta == 0 ? 1 : (delta > 0 ? 1 : -1);
                int prev = state.getThrottle();
                int next = Mth.clamp(prev + step, -1, 4);
                if (next != prev) {
                    state.setThrottle(next);
                    if (next != 0 && state.getBrake() >= 1 && state.getBrake() <= 3 && Math.abs(state.getVelocityBps()) < 0.08F) {
                        state.setBrake(0);
                    }
                    float pitch = 0.72F + (next + 1) * 0.11F;
                    level.playSound(null, sfxPos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.75F, pitch);
                    level.playSound(null, sfxPos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.25F, pitch * 0.9F);
                    sender.displayClientMessage(Component.literal("⚙ ТЯГА: [" + THROTTLE_NAMES[next + 1] + "]")
                            .withStyle(next > 0 ? ChatFormatting.GREEN : (next < 0 ? ChatFormatting.GOLD : ChatFormatting.GRAY)), true);
                }
            }
            case BRAKE -> {
                int step = delta == 0 ? 1 : (delta > 0 ? 1 : -1);
                int prev = state.getBrake();
                int next = Mth.clamp(prev + step, 0, 4);
                if (next != prev) {
                    state.setBrake(next);
                    if (next == 4) {
                        if (state.getThrottle() != 0) state.setThrottle(0);
                        if (Math.abs(state.getVelocityBps()) > 1.2F) {
                            int shaken = shakeOffLatchedTicks(level, state);
                            if (shaken > 0) {
                                sender.displayClientMessage(Component.literal("🛑 Экстренный сброс! Стряхнуто клещей: " + shaken)
                                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
                            }
                        }
                    }
                    level.playSound(null, sfxPos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS,
                            0.20F + next * 0.09F, 1.55F - next * 0.14F);
                    level.playSound(null, sfxPos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.65F, 0.65F + next * 0.08F);
                    sender.displayClientMessage(Component.literal("🛑 ТОРМОЗ: [" + BRAKE_NAMES[next] + "]")
                            .withStyle(next == 0 ? ChatFormatting.GREEN : (next >= 3 ? ChatFormatting.RED : ChatFormatting.YELLOW)), true);
                }
            }
            case SW_HEADLIGHTS -> {
                boolean on = !state.isHeadlightsOn();
                state.setHeadlightsOn(on);
                BlockPos blockOrigin = state.getTrainBlockOrigin();
                if (!state.isTrainAssembled() && blockOrigin != null) {
                    TrainBuilder.applyHeadlights(level, blockOrigin, on);
                }
                playSwitch(level, sfxPos, on);
                sender.displayClientMessage(Component.literal("💡 ФАРЫ: " + (on ? "ВКЛ" : "ВЫКЛ"))
                        .withStyle(on ? ChatFormatting.YELLOW : ChatFormatting.GRAY), true);
            }
            case SW_CAB_LIGHT -> {
                boolean on = !state.isCabLightOn();
                state.setCabLightOn(on);
                BlockPos blockOrigin = state.getTrainBlockOrigin();
                if (!state.isTrainAssembled() && blockOrigin != null) {
                    TrainBuilder.applyCabLights(level, blockOrigin, on);
                }
                playSwitch(level, sfxPos, on);
                sender.displayClientMessage(Component.literal("🕯 СВЕТ КАБИНЫ: " + (on ? "ВКЛ" : "ВЫКЛ"))
                        .withStyle(on ? ChatFormatting.GOLD : ChatFormatting.GRAY), true);
            }
            case SW_WIPER -> {
                boolean on = !state.isWiperOn();
                state.setWiperOn(on);
                playSwitch(level, sfxPos, on);
                sender.displayClientMessage(Component.literal("🌧 ДВОРНИКИ: " + (on ? "ВКЛ" : "ВЫКЛ"))
                        .withStyle(on ? ChatFormatting.AQUA : ChatFormatting.GRAY), true);
            }
            case SW_HORN -> {
                if (state.getHornTicks() > 10) return;
                state.setHornTicks(36);
                blastTrainHorn(level, origin, sender);
            }
            case SW_SAND -> {
                state.setSanderTicks(160);
                playSwitch(level, sfxPos, true);
                level.playSound(null, origin.offset(6, 0, 0), SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.55F, 1.8F);
                int shaken = shakeOffLatchedTicks(level, state);
                if (shaken > 0) {
                    sender.displayClientMessage(Component.literal("⚡ ПЕСОЧНИЦЫ: сброшено клещей (" + shaken + ") + тяга 8с!")
                            .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
                } else {
                    sender.displayClientMessage(Component.literal("⚡ ПЕСОЧНИЦЫ АКТИВИРОВАНЫ (+40% тяги на 8с)")
                            .withStyle(ChatFormatting.GOLD), true);
                }
            }
            case SW_DOORS -> {
                boolean open = !state.isDoorsOpen();
                state.setDoorsOpen(open);
                BlockPos blockOrigin = state.getTrainBlockOrigin();
                if (!state.isTrainAssembled() && blockOrigin != null) {
                    TrainBuilder.applyAirlockDoors(level, blockOrigin, open);
                }
                BlockPos doorCenter = origin.offset(-5, 1, 0);
                level.playSound(null, doorCenter,
                        open ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE,
                        SoundSource.BLOCKS, 1.0F, 0.85F);
                level.playSound(null, sfxPos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.4F, open ? 1.2F : 0.75F);
                for (ServerPlayer sp : level.players()) {
                    sp.displayClientMessage(Component.literal(
                            open ? "🚪 [ШЛЮЗ] Двери вагона ОТКРЫТЫ" : "🔒 [ШЛЮЗ] Двери вагона ЗАКРЫТЫ"
                    ).withStyle(open ? ChatFormatting.GREEN : ChatFormatting.YELLOW), true);
                }
            }
            case SW_WINCH -> {
                playSwitch(level, sfxPos, true);
                BlockPos anchorPos = origin.offset(TrainBuilder.OFFSET_TETHER);
                TetherManager.triggerEmergencyWinch(level, anchorPos, sender);
            }
            case SW_RADAR, CRT_SCREEN -> {
                state.setRadarPingTicks(40);
                playSwitch(level, sfxPos, true);
                level.playSound(null, sfxPos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.65F, 1.35F);
                if (state.getAnomalyType() == CanyonAnomalyType.ASH_STORM) {
                    state.addSystemWear(RepairNodeType.SONAR, 1.2F);
                }
                SonarScanner.sendScanToDispatcher(level, sender, false);
                ModNetwork.sendToPlayer(sender, new OpenSonarScreenPacket());
            }
        }

        syncTrainStateToAll(level, state);
    }

    public static int shakeOffLatchedTicks(ServerLevel level, GameStateSavedData state) {
        if (!state.isTrainBuilt() || state.getTrainOrigin() == null) return 0;
        double ex = state.getExactTrainX();
        int y = state.getTrainOrigin().getY();
        int z = state.getTrainOrigin().getZ();
        AABB box = new AABB(ex - 18, y - 3, z - 6, ex + 13, y + 6, z + 6);
        List<RailTickEntity> ticks = level.getEntitiesOfClass(RailTickEntity.class, box, RailTickEntity::isLatchedToTrain);
        int count = 0;
        for (RailTickEntity rt : ticks) {
            rt.shakeOff(level);
            count++;
        }
        state.setLatchedTickCount(0);
        return count;
    }

    public static void tick(ServerLevel level, GameStateSavedData state) {
        if (!state.isTrainBuilt() || state.getTrainOrigin() == null) {
            return;
        }
        long gameTime = level.getGameTime();
        BlockPos origin = state.getTrainOrigin();
        double exactX = state.getExactTrainX();

        // Advance audio cassette playback timer seamlessly across moving/stopped transitions
        state.tickCassette();

        // Cooldowns
        if (state.getSanderTicks() > 0) state.setSanderTicks(state.getSanderTicks() - 1);
        if (state.getHornTicks() > 0) state.setHornTicks(state.getHornTicks() - 1);
        if (state.getRadarPingTicks() > 0) state.setRadarPingTicks(state.getRadarPingTicks() - 1);

        // Count latched Rail Tick saboteurs every 10 ticks
        if (gameTime % 10L == 0L) {
            AABB scanBox = new AABB(exactX - 18, origin.getY() - 3, origin.getZ() - 5,
                    exactX + 13, origin.getY() + 6, origin.getZ() + 5);
            int latched = level.getEntitiesOfClass(RailTickEntity.class, scanBox,
                    rt -> rt.isAlive() && rt.isLatchedToTrain()).size();
            int prev = state.getLatchedTickCount();
            state.setLatchedTickCount(latched);
            if (latched > prev) {
                for (ServerPlayer sp : level.players()) {
                    sp.displayClientMessage(Component.literal(
                            "🕷 КЛЕЩ НА КОРПУСЕ (" + latched + ")! Сбросьте песком [SAND] или убейте!"
                    ).withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
                    sp.playNotifySound(SoundEvents.GRINDSTONE_USE, SoundSource.HOSTILE, 0.55F, 1.5F);
                }
            }
        }

        // Occasional ambient Rail Tick ambush along the viaduct deep inside the canyon
        if (state.isTrapsEnabled() && !state.isWallArmedPendingMove()
                && state.getDistanceTraveled() >= 65 && gameTime % 900L == 0L) {
            if (level.random.nextFloat() < 0.60F) {
                int spawnX = (int) exactX + 26 + level.random.nextInt(14);
                int spawnZ = level.random.nextBoolean() ? -2 : 2;
                BlockPos sp = new BlockPos(spawnX, AbyssCanyonChunkGenerator.VIADUCT_DECK_Y + 1, spawnZ);
                if (level.isLoaded(sp)) {
                    RailTickEntity rt = ModEntities.RAIL_TICK.get().create(level);
                    if (rt != null) {
                        rt.moveTo(spawnX + 0.5, sp.getY() + 0.1, spawnZ + 0.5, 90.0F, 0.0F);
                        MobScalingHelper.applyScaling(level, rt, spawnX);
                        level.addFreshEntity(rt);
                    }
                }
            }
        }

        // Arc Headlight Upgrade weakens hostiles standing inside the beam ahead of the locomotive
        int hlLvl = state.getUpgradeLevel(TrainUpgradeType.HEADLIGHT);
        if (state.isHeadlightsOn() && hlLvl > 0 && gameTime % 20L == 0L) {
            AABB beam = new AABB(exactX + 10, origin.getY() - 2, origin.getZ() - 5,
                    exactX + 16 + hlLvl * 8, origin.getY() + 5, origin.getZ() + 6);
            for (Monster m : level.getEntitiesOfClass(Monster.class, beam, Monster::isAlive)) {
                m.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 35, hlLvl >= 3 ? 1 : 0, true, false));
                if (hlLvl >= 2) {
                    m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 35, 0, true, false));
                }
            }
        }

        int latched = state.getLatchedTickCount();
        boolean sanding = state.getSanderTicks() > 0;
        float gripMult = sanding ? 1.42F : 1.0F;

        int boilerHp = state.getBoilerHp();
        int brakesHp = state.getBrakesHp();
        float boilerMult = boilerHp <= 0 ? 0.30F : (boilerHp < 35 ? 0.62F : 1.0F);
        float brakesMult = brakesHp <= 0 ? 0.35F : (brakesHp < 35 ? 0.65F : 1.0F);
        float tickDrag = Math.max(0.45F, 1.0F - latched * 0.18F);

        int throttle = state.getThrottle();
        int brake = state.getBrake();
        boolean hasFuel = state.getWalkerFuel() > 0;
        float vel = state.getVelocityBps();

        // Target velocity incorporating Boiler upgrade, Boiler damage & latched Rail Ticks
        float targetVel = hasFuel
                ? THROTTLE_TARGET_BPS[throttle + 1] * state.getBoilerSpeedMultiplier() * boilerMult * tickDrag
                : 0.0F;
        if (sanding && targetVel > 0.0F) {
            targetVel *= 1.15F;
        }

        float accelPerSec;
        float targetKn = 0.0F;
        if (throttle != 0 && hasFuel && brake < 4) {
            float diff = targetVel - vel;
            float basePower = (0.44F + Math.abs(throttle) * 0.25F) * gripMult * boilerMult;
            accelPerSec = Math.abs(diff) > 0.04F
                    ? Math.signum(diff) * Math.min(Math.abs(diff) * 2.0F, basePower)
                    : 0.0F;
            targetKn = THROTTLE_MAX_KN[throttle + 1] * (0.45F + 0.55F * Mth.clamp(Math.abs(diff) / 2.5F, 0.0F, 1.0F));
            if (sanding) targetKn = Math.min(220.0F, targetKn * 1.18F);
        } else {
            accelPerSec = -Math.signum(vel) * 0.16F;
            if (Math.abs(vel) < 0.025F) vel = 0.0F;
        }

        float brakeBar = state.getBrakeBar();
        if (brake > 0) {
            float brakeDecel = brake * 0.80F * gripMult * brakesMult * (brake == 4 ? 1.68F : 1.0F);
            if (Math.abs(vel) > 0.01F) {
                float sign = Math.signum(vel);
                vel -= sign * brakeDecel * 0.05F;
                if (Math.signum(vel) != sign) vel = 0.0F;
            }
            float targetBar = 8.6F - brake * 1.45F;
            brakeBar = Mth.lerp(0.10F, brakeBar, Math.max(1.8F, targetBar));
        } else {
            brakeBar = Mth.lerp(0.045F, brakeBar, 8.6F);
        }

        vel += accelPerSec * 0.05F;
        vel = Mth.clamp(vel, -1.7F, 6.8F);
        if (throttle == 0 && Math.abs(vel) < 0.025F) {
            vel = 0.0F;
        }

        // Prevent reversing past viaduct start
        if (vel < 0.0F && exactX <= -110.0D) {
            vel = 0.0F;
            state.setThrottle(0);
        }

        if (!hasFuel && throttle != 0) {
            state.setThrottle(0);
            for (ServerPlayer sp : level.players()) {
                sp.displayClientMessage(Component.literal("⚠ Топливо исчерпано — заправьте топку!")
                        .withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
                sp.playNotifySound(SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.65F, 0.55F);
            }
        }

        state.setTractionKn(Mth.lerp(0.14F, state.getTractionKn(), targetKn));
        state.setBrakeBar(brakeBar);

        // Closed signal gate barricade safety stop
        int noseX = (int) Math.floor(exactX) + TrainBuilder.MAX_REL_X;
        int nearestGateX = state.findNearestClosedGateAhead(noseX);
        int gateDist = nearestGateX >= 0 ? (nearestGateX - noseX) : -1;
        if (vel > 0.0F && gateDist >= 0 && gateDist <= 2) {
            vel = 0.0F;
            state.setThrottle(0);
            state.setBrake(3);
            level.playSound(null, origin.offset(8, 1, 0), SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.9F, 0.6F);
            for (ServerPlayer sp : level.players()) {
                sp.displayClientMessage(Component.literal(
                        "⛔ [СЕМАФОР] ПУТЬ ЗАКРЫТ (X=" + nearestGateX + ")! Переведите стрелку на боковой башне!"
                ).withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
            }
        }

        // Finite Map Mode — Check Final Extraction Victory + Launch Full Voiced Ending Cutscene!
        if (!state.isInfiniteMode() && !state.isVictoryReached()
                && state.getDistanceTraveled() >= state.getTargetDistanceMeters()) {
            state.setVictoryReached(true);
            state.setThrottle(0);
            state.setBrake(3);
            vel = 0.0F;
            VoidWallSavedData wall = VoidWallSavedData.get(level);
            wall.stop();
            int dist = state.getDistanceTraveled();
            int target = state.getTargetDistanceMeters();
            String diffTitle = state.getDifficulty().getTitleRu();
            int crew = Math.max(1, level.getServer().getPlayerCount());
            com.deadreckoning.network.PlayEndingCutscenePacket cutscenePkt =
                    new com.deadreckoning.network.PlayEndingCutscenePacket(dist, target, diffTitle, crew);
            for (ServerPlayer sp : level.getServer().getPlayerList().getPlayers()) {
                sp.sendSystemMessage(Component.literal(""));
                sp.sendSystemMessage(Component.literal("════════════════════════════════════════════")
                        .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
                sp.sendSystemMessage(Component.literal("  ★ ПОБЕДА! СТАНЦИЯ ЭВАКУАЦИИ ДОСТИГНУТА! ★")
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                sp.sendSystemMessage(Component.literal("  Пройдено: " + dist
                        + " м из " + target + " м · Стена Пустоты остановлена!")
                        .withStyle(ChatFormatting.AQUA));
                sp.sendSystemMessage(Component.literal("  Повторить финал: /dr_ending · Новый рейс: [K]")
                        .withStyle(ChatFormatting.GRAY));
                sp.sendSystemMessage(Component.literal("════════════════════════════════════════════")
                        .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
                // Quiet brake steam release so the calm tired ending narration starts cleanly!
                sp.playNotifySound(SoundEvents.FIRE_EXTINGUISH, SoundSource.AMBIENT, 0.35F, 0.55F);
                ModNetwork.sendToPlayer(sp, cutscenePkt);
            }
            com.deadreckoning.lobby.LobbyManager.syncLobbyToAll(level.getServer());
        }

        state.setVelocityBps(vel);

        // Fuel burn + Rail Tick siphon + Boiler damage penalty + Boiler upgrade savings + difficulty scaling
        if ((throttle != 0 && hasFuel) || (latched > 0 && hasFuel)) {
            float dmgPenalty = boilerHp < 35 ? 1.45F : 1.0F;
            float diffBurn = state.getDifficulty().getFuelBurnMult();
            float baseBurn = throttle != 0
                    ? (0.060F + Math.abs(throttle) * 0.052F) * state.getBoilerFuelBurnMultiplier() * dmgPenalty * diffBurn
                    : 0.0F;
            float tickBurn = latched * 0.095F * diffBurn;
            float burnAcc = state.getFuelBurnAccumulator() + baseBurn + tickBurn;
            if (burnAcc >= 1.0F) {
                int used = (int) burnAcc;
                state.consumeFuel(used);
                burnAcc -= used;
            }
            state.setFuelBurnAccumulator(burnAcc);
        }

        // Cooperative subsystem wear & breakdowns (very fair, scaled by Hull upgrade!)
        if (!state.isWallArmedPendingMove()) {
            boolean warnBoiler = false;
            boolean warnBrakes = false;
            boolean warnSonar = false;
            if (Math.abs(throttle) >= 3) {
                warnBoiler |= state.addSystemWear(RepairNodeType.BOILER, Math.abs(throttle) == 4 ? 0.018F : 0.009F);
            }
            if (brake >= 3 && Math.abs(vel) > 0.8F) {
                warnBrakes |= state.addSystemWear(RepairNodeType.BRAKES, brake == 4 ? 0.065F : 0.025F);
            }
            if (state.getAnomalyType() == CanyonAnomalyType.ASH_STORM || state.getAnomalyType() == CanyonAnomalyType.VOID_ECHO) {
                warnSonar |= state.addSystemWear(RepairNodeType.SONAR, 0.011F);
            }
            if (latched > 0) {
                warnBoiler |= state.addSystemWear(RepairNodeType.BOILER, latched * 0.022F);
                warnBrakes |= state.addSystemWear(RepairNodeType.BRAKES, latched * 0.018F);
                warnSonar |= state.addSystemWear(RepairNodeType.SONAR, latched * 0.012F);
            }
            if (warnBoiler) broadcastBreakdown(level, RepairNodeType.BOILER, state.getBoilerHp());
            if (warnBrakes) broadcastBreakdown(level, RepairNodeType.BRAKES, state.getBrakesHp());
            if (warnSonar) broadcastBreakdown(level, RepairNodeType.SONAR, state.getSonarHp());
        }

        // ═══════════════════════════════════════════════════════════════════════
        // SMOOTH RAIL MOVEMENT:
        // 1) Native Valkyrien Skies 2 persistent ServerShip (when VS2 is installed)
        // 2) Upgraded built-in floating-point contraption entity (standalone fallback)
        // ═══════════════════════════════════════════════════════════════════════
        if (state.hasVsShip() && com.deadreckoning.compat.ValkyrienCompat.isLoaded()) {
            double deltaX = Math.abs(vel) > 0.001F ? vel * 0.05D : 0.0D;
            if (com.deadreckoning.compat.ValkyrienCompat.tickTrainShip(level, state, vel, deltaX)) {
                exactX = state.getExactTrainX();
                origin = state.getTrainOrigin();
                if (state.isWallArmedPendingMove() && exactX >= state.getStartX() + 1.5D) {
                    awakenVoidWall(level, state, origin);
                }
            } else {
                state.clearVsShip();
            }
        } else {
            boolean wantsMove = Math.abs(vel) >= 0.025F || (throttle != 0 && hasFuel && brake < 4);
            if (wantsMove) {
                state.setStopHoldTicks(0);
                if (!state.isTrainAssembled()) {
                    // If VS2 is installed on an older world whose train wasn't yet converted, assemble it once now!
                    if (com.deadreckoning.compat.ValkyrienCompat.isLoaded()
                            && com.deadreckoning.compat.ValkyrienCompat.assembleTrainShip(level, origin, state)) {
                        com.deadreckoning.compat.ValkyrienCompat.tickTrainShip(level, state, vel, vel * 0.05D);
                        exactX = state.getExactTrainX();
                        origin = state.getTrainOrigin();
                    } else {
                        TrainContraptionManager.assemble(level, state);
                    }
                }
                if (state.isTrainAssembled() && Math.abs(vel) > 0.001F) {
                    double deltaX = vel * 0.05D;
                    TrainContraptionManager.advanceSmooth(level, state, deltaX);
                    exactX = state.getExactTrainX();
                    origin = state.getTrainOrigin();

                    // Awaken Void Wall once the train glides forward past 1.5 blocks
                    if (state.isWallArmedPendingMove() && exactX >= state.getStartX() + 1.5D) {
                        awakenVoidWall(level, state, origin);
                    }
                }
            } else if (state.isTrainAssembled()) {
                // Brief settle delay (8 ticks = 0.4s) before snapping cleanly back into world blocks
                int hold = state.getStopHoldTicks() + 1;
                state.setStopHoldTicks(hold);
                if (hold >= 8) {
                    state.setStopHoldTicks(0);
                    TrainContraptionManager.disassemble(level, state);
                    origin = state.getTrainOrigin();
                    exactX = state.getExactTrainX();
                }
            }
        }

        // Atmospheric particles following exactX smoothly!
        if (origin != null) {
            double speedAbs = Math.abs(vel);
            if (gameTime % (speedAbs > 1.5D ? 2L : 5L) == 0L) {
                double sx = exactX + TrainBuilder.OFFSET_SMOKESTACK.getX() + 0.5D;
                double sy = origin.getY() + TrainBuilder.OFFSET_SMOKESTACK.getY() + 1.15D;
                double sz = origin.getZ() + 0.5D;
                level.sendParticles(boilerHp < 35 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.CAMPFIRE_COSY_SMOKE,
                        sx, sy, sz, throttle > 0 ? 3 : 1, 0.16D, 0.12D, 0.16D, 0.025D);
                if (speedAbs > 0.6D) {
                    level.sendParticles(ParticleTypes.CLOUD, sx - 0.6D, sy + 0.3D, sz,
                            2, 0.35D, 0.25D, 0.35D, 0.02D);
                }
            }

            // Broken subsystem warning sparks inside the train
            if (gameTime % 10L == 0L) {
                if (boilerHp < 35) {
                    level.sendParticles(ParticleTypes.FLAME, exactX + 3.5, origin.getY() + 1.6, origin.getZ() - 0.5, 2, 0.2, 0.2, 0.2, 0.02);
                }
                if (brakesHp < 35) {
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK, exactX - 5.5, origin.getY() + 1.6, origin.getZ() + 1.5, 3, 0.2, 0.2, 0.2, 0.03);
                }
                if (state.getSonarHp() < 35) {
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK, exactX + 2.5, origin.getY() + 2.5, origin.getZ() + 1.5, 3, 0.2, 0.2, 0.2, 0.03);
                }
            }

            if (speedAbs > 0.5D && (sanding || brake >= 3 || brakesHp < 25) && gameTime % 3L == 0L) {
                for (int dz : new int[]{-1, 1}) {
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                            exactX + 7.5D, origin.getY() - 0.7D, origin.getZ() + dz + 0.5D,
                            3, 0.3D, 0.05D, 0.08D, 0.06D);
                }
            }

            if (speedAbs > 0.25D) {
                int clackPeriod = Mth.clamp((int) Math.round(28.0D / Math.max(0.45D, speedAbs)), 6, 36);
                if (gameTime % clackPeriod == 0L) {
                    level.playSound(null, origin.offset(4, 0, 0),
                            SoundEvents.IRON_GOLEM_STEP, SoundSource.BLOCKS,
                            0.18F + (float) Math.min(0.22D, speedAbs * 0.05D),
                            0.48F + (float) Math.min(0.32D, speedAbs * 0.06D));
                }
            }

            if (hasFuel && gameTime % 45L == 0L) {
                level.playSound(null, origin.offset(TrainBuilder.OFFSET_FIREBOX),
                        SoundEvents.BLASTFURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 0.35F, 0.9F);
            }
        }

        if (gameTime % 20L == 0L) {
            state.setDirty();
        }
        // Broadcast every 2 ticks while smoothly gliding (built-in OR VS2 ship!) for crisp gauge & HUD sync!
        long syncPeriod = (state.isTrainAssembled() || (state.hasVsShip() && Math.abs(vel) > 0.01F)) ? 2L : 6L;
        if (gameTime % syncPeriod == 0L) {
            syncTrainStateToAll(level, state);
        }
    }

    private static void broadcastBreakdown(ServerLevel level, RepairNodeType type, int hp) {
        Component msg = Component.literal(
                (hp <= 0 ? "✖ ОТКАЗ УЗЛА [" : "⚠ ПОВРЕЖДЕНИЕ [") + type.getLabelRu() + ": " + hp + "%] — почините Ломом!"
        ).withStyle(hp <= 0 ? ChatFormatting.DARK_RED : ChatFormatting.GOLD, ChatFormatting.BOLD);
        for (ServerPlayer sp : level.players()) {
            sp.displayClientMessage(msg, true);
            sp.playNotifySound(SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.6F, hp <= 0 ? 0.55F : 0.85F);
        }
    }

    private static void awakenVoidWall(ServerLevel level, GameStateSavedData state, BlockPos trainOrigin) {
        state.setWallArmedPendingMove(false);
        VoidWallSavedData wall = VoidWallSavedData.get(level);
        double startWallX = trainOrigin.getX() - 92.0D;
        wall.startAt(startWallX);

        Component alert = Component.literal(String.format(
                Locale.ROOT,
                "☠ Стена Пустоты пробудилась (92м позади, %.2f м/с).",
                wall.getSpeedBlocksPerSecond()
        )).withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);

        for (ServerPlayer sp : level.players()) {
            sp.sendSystemMessage(alert);
            sp.displayClientMessage(Component.literal("☠ СТЕНА ПУСТОТЫ НАЧАЛА ПОГОНЮ!")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
            sp.playNotifySound(SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 0.95F, 0.55F);
            sp.playNotifySound(SoundEvents.BELL_RESONATE, SoundSource.AMBIENT, 0.85F, 0.50F);
        }
    }

    private static void blastTrainHorn(ServerLevel level, BlockPos origin, ServerPlayer sender) {
        BlockPos hornPos = origin.offset(7, 4, 0);
        for (ServerPlayer sp : level.players()) {
            double d = Math.sqrt(sp.blockPosition().distSqr(hornPos));
            if (d <= 160.0D) {
                float vol = Mth.clamp((float) (1.0D - d / 160.0D), 0.15F, 1.0F);
                sp.playNotifySound(SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, vol, 0.42F);
                sp.playNotifySound(SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, vol * 0.9F, 0.52F);
                sp.playNotifySound(SoundEvents.RAVAGER_ROAR, SoundSource.BLOCKS, vol * 0.28F, 0.48F);
                if (sp != sender) {
                    sp.displayClientMessage(Component.literal("📯 [ГУДОК DR-1047] Сигнал возвращения на поезд!")
                            .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
                }
            }
        }
        sender.displayClientMessage(Component.literal("📯 ГУДОК! Сигнал передан по всему каньону.")
                .withStyle(ChatFormatting.GOLD), true);
    }

    private static void playSwitch(ServerLevel level, BlockPos pos, boolean on) {
        level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.65F, on ? 1.35F : 0.85F);
    }

    public static void syncTrainStateToAll(ServerLevel level, GameStateSavedData state) {
        VoidWallSavedData wall = VoidWallSavedData.get(level);
        BlockPos origin = state.getTrainOrigin();
        int tx = origin != null ? origin.getX() : 0;
        int ty = origin != null ? origin.getY() : 66;
        int tz = origin != null ? origin.getZ() : 0;
        double exactX = state.getExactTrainX();

        float wallDist = wall.isInitialized() ? (float) (exactX - wall.getWallX()) : 999.0F;
        int noseX = (int) Math.floor(exactX) + TrainBuilder.MAX_REL_X;
        int gateX = state.isTrainBuilt() ? state.findNearestClosedGateAhead(noseX) : -1;
        int gateDist = gateX >= 0 ? Math.max(0, gateX - noseX) : -1;

        int dist = Math.max(0, tx - state.getStartX());
        int stationIdx = Math.max(0, dist / STATION_SPACING_BLOCKS);
        int nextStationX = (stationIdx + 1) * STATION_SPACING_BLOCKS;
        int nextStationDist = Math.max(0, nextStationX - dist);
        String nextStation = STATION_NAMES[(stationIdx + 1) % STATION_NAMES.length];
        if (!state.isInfiniteMode()) {
            int remFinish = Math.max(0, state.getTargetDistanceMeters() - dist);
            nextStation = remFinish <= 0 ? "★ ФИНИШ!" : "★ ФИНИШ " + state.getTargetDistanceMeters() + "м";
            nextStationDist = remFinish;
        }
        boolean wallPausedInDungeon = com.deadreckoning.world.DungeonManager.anyPlayerInDungeon(level);
        float effectiveWallSpeed = wallPausedInDungeon ? 0.0F : (float) wall.getSpeedBlocksPerSecond();

        SyncTrainStatePacket pkt = new SyncTrainStatePacket(
                state.isTrainBuilt(),
                state.isTrainAssembled(),
                exactX,
                tx, ty, tz,
                state.getThrottle(),
                state.getBrake(),
                state.getVelocityBps(),
                state.getTractionKn(),
                state.getBrakeBar(),
                state.getWalkerFuel(),
                state.getWalkerMaxFuel(),
                state.getDistanceTraveled(),
                wall.isActive(),
                state.isWallArmedPendingMove(),
                wallDist,
                effectiveWallSpeed,
                state.isHeadlightsOn(),
                state.isCabLightOn(),
                state.isWiperOn(),
                state.isDoorsOpen(),
                state.getSanderTicks() > 0,
                state.getHornTicks() > 0,
                state.getRadarPingTicks() > 0,
                gateDist,
                nextStation,
                nextStationDist,
                stationIdx,
                state.getBoilerHp(),
                state.getBrakesHp(),
                state.getSonarHp(),
                state.getLatchedTickCount(),
                state.getAnomalyType().getId(),
                state.getAnomalyTicksRemaining(),
                state.getUpgradeLevelsCopy(),
                state.getLoadedCassetteId(),
                state.isCassettePlaying(),
                state.getCassettePlayTick(),
                MobScalingHelper.computeTier(state.getDistanceTraveled())
        );
        ModNetwork.sendToLevel(level, pkt);
    }
}
