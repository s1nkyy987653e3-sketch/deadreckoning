package com.deadreckoning.train;

import com.deadreckoning.network.CabControlPacket;
import com.deadreckoning.network.ModNetwork;
import com.deadreckoning.network.SyncTrainStatePacket;
import com.deadreckoning.role.IPlayerRoleData;
import com.deadreckoning.role.PlayerRole;
import com.deadreckoning.role.PlayerRoleCapability;
import com.deadreckoning.sonar.SonarScanner;
import com.deadreckoning.tether.TetherManager;
import com.deadreckoning.wall.VoidWallSavedData;
import com.deadreckoning.world.GameStateSavedData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

import java.util.Locale;

/**
 * Simulates heavy locomotive DR-1047 physics (throttle notches, braking, air reservoir BAR,
 * traction kN, coasting momentum, sander boost, fuel burn, steam plumes, rail-clack sounds,
 * delayed Void Wall awakening on first drive, and trackside switch-gate collision safety).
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
        if (sender.distanceToSqr(consolePos.getX() + 0.5D, consolePos.getY() + 0.5D, consolePos.getZ() + 0.5D) > 42.0D) {
            return;
        }
        PlayerRole role = PlayerRoleCapability.getRole(sender);
        if (role == PlayerRole.DIVER && !sender.isCreative()) {
            sender.displayClientMessage(Component.literal("✖ Пульт локомотива доступен только Диспетчеру!")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }

        GameStateSavedData state = GameStateSavedData.get(level);
        if (!state.isTrainBuilt() || state.getTrainOrigin() == null) {
            sender.displayClientMessage(Component.literal("Поезд ещё не на рельсах! Запустите игру из лобби [K].")
                    .withStyle(ChatFormatting.YELLOW), true);
            return;
        }
        BlockPos origin = state.getTrainOrigin();

        switch (target) {
            case THROTTLE -> {
                int step = delta == 0 ? 1 : (delta > 0 ? 1 : -1);
                int prev = state.getThrottle();
                int next = Mth.clamp(prev + step, -1, 4);
                if (next != prev) {
                    state.setThrottle(next);
                    // Auto-release parking brake lightly if player throttles up from standstill at brake=1
                    if (next > 0 && state.getBrake() == 1 && Math.abs(state.getVelocityBps()) < 0.05F) {
                        state.setBrake(0);
                    }
                    float pitch = 0.72F + (next + 1) * 0.11F;
                    level.playSound(null, consolePos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.75F, pitch);
                    level.playSound(null, consolePos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.25F, pitch * 0.9F);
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
                    // Emergency brake automatically drops throttle to neutral
                    if (next == 4 && state.getThrottle() != 0) {
                        state.setThrottle(0);
                    }
                    // Pneumatic brake air hiss!
                    level.playSound(null, consolePos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS,
                            0.20F + next * 0.09F, 1.55F - next * 0.14F);
                    level.playSound(null, consolePos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.65F, 0.65F + next * 0.08F);
                    sender.displayClientMessage(Component.literal("🛑 ТОРМОЗ: [" + BRAKE_NAMES[next] + "]")
                            .withStyle(next == 0 ? ChatFormatting.GREEN : (next >= 3 ? ChatFormatting.RED : ChatFormatting.YELLOW)), true);
                }
            }
            case SW_HEADLIGHTS -> {
                boolean on = !state.isHeadlightsOn();
                state.setHeadlightsOn(on);
                TrainBuilder.applyHeadlights(level, origin, on);
                playSwitch(level, consolePos, on);
                sender.displayClientMessage(Component.literal("💡 ФАРЫ: " + (on ? "ВКЛ" : "ВЫКЛ"))
                        .withStyle(on ? ChatFormatting.YELLOW : ChatFormatting.GRAY), true);
            }
            case SW_CAB_LIGHT -> {
                boolean on = !state.isCabLightOn();
                state.setCabLightOn(on);
                TrainBuilder.applyCabLights(level, origin, on);
                playSwitch(level, consolePos, on);
                sender.displayClientMessage(Component.literal("🕯 СВЕТ КАБИНЫ: " + (on ? "ВКЛ" : "ВЫКЛ"))
                        .withStyle(on ? ChatFormatting.GOLD : ChatFormatting.GRAY), true);
            }
            case SW_WIPER -> {
                boolean on = !state.isWiperOn();
                state.setWiperOn(on);
                playSwitch(level, consolePos, on);
                sender.displayClientMessage(Component.literal("🌧 ДВОРНИКИ: " + (on ? "ВКЛ" : "ВЫКЛ"))
                        .withStyle(on ? ChatFormatting.AQUA : ChatFormatting.GRAY), true);
            }
            case SW_HORN -> {
                if (state.getHornTicks() > 10) {
                    return;
                }
                state.setHornTicks(36);
                blastTrainHorn(level, origin, sender);
            }
            case SW_SAND -> {
                state.setSanderTicks(160); // 8 seconds of track sand boost
                playSwitch(level, consolePos, true);
                level.playSound(null, origin.offset(6, 0, 0), SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.45F, 1.8F);
                sender.displayClientMessage(Component.literal("⚡ ПЕСОЧНИЦЫ АКТИВИРОВАНЫ (+40% тяги и торможения на 8с)")
                        .withStyle(ChatFormatting.GOLD), true);
            }
            case SW_DOORS -> {
                boolean open = !state.isDoorsOpen();
                state.setDoorsOpen(open);
                TrainBuilder.applyAirlockDoors(level, origin, open);
                BlockPos doorCenter = origin.offset(-5, 1, 0);
                level.playSound(null, doorCenter,
                        open ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE,
                        SoundSource.BLOCKS, 1.0F, 0.85F);
                level.playSound(null, consolePos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.4F, open ? 1.2F : 0.75F);
                for (ServerPlayer sp : level.players()) {
                    sp.displayClientMessage(Component.literal(
                            open ? "🚪 [ШЛЮЗ] Двери вагона ОТКРЫТЫ — можно выходить на виадук!"
                                    : "🔒 [ШЛЮЗ] Двери вагона ЗАКРЫТЫ и заблокированы."
                    ).withStyle(open ? ChatFormatting.GREEN : ChatFormatting.YELLOW), true);
                }
            }
            case SW_WINCH -> {
                playSwitch(level, consolePos, true);
                BlockPos anchorPos = origin.offset(TrainBuilder.OFFSET_TETHER);
                TetherManager.triggerEmergencyWinch(level, anchorPos, sender);
            }
            case SW_RADAR, CRT_SCREEN -> {
                state.setRadarPingTicks(40);
                playSwitch(level, consolePos, true);
                IPlayerRoleData data = PlayerRoleCapability.get(sender).orElse(null);
                if (data != null && target == CabControlPacket.ControlTarget.SW_RADAR) {
                    boolean nextHud = !data.isSonarHudEnabled();
                    data.setSonarHudEnabled(nextHud);
                    PlayerRoleCapability.sync(sender);
                    sender.displayClientMessage(Component.literal("📡 HUD-СОНАР: " + (nextHud ? "РАЗВЁРНУТ" : "СВЁРНУТ (смотрите на 3D CRT)"))
                            .withStyle(ChatFormatting.GREEN), true);
                }
                level.playSound(null, consolePos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.7F, 1.35F);
                SonarScanner.sendScanToDispatcher(level, sender, target == CabControlPacket.ControlTarget.CRT_SCREEN);
            }
        }

        syncTrainStateToAll(level, state);
    }

    public static void tick(ServerLevel level, GameStateSavedData state) {
        if (!state.isTrainBuilt() || state.getTrainOrigin() == null) {
            return;
        }
        long gameTime = level.getGameTime();
        BlockPos origin = state.getTrainOrigin();

        // Cooldowns
        if (state.getSanderTicks() > 0) state.setSanderTicks(state.getSanderTicks() - 1);
        if (state.getHornTicks() > 0) state.setHornTicks(state.getHornTicks() - 1);
        if (state.getRadarPingTicks() > 0) state.setRadarPingTicks(state.getRadarPingTicks() - 1);

        boolean sanding = state.getSanderTicks() > 0;
        float gripMult = sanding ? 1.42F : 1.0F;

        int throttle = state.getThrottle();
        int brake = state.getBrake();
        boolean hasFuel = state.getWalkerFuel() > 0;
        float vel = state.getVelocityBps();

        // Compute target velocity & acceleration (per tick, dt = 0.05s)
        float targetVel = (hasFuel ? THROTTLE_TARGET_BPS[throttle + 1] : 0.0F);
        if (sanding && targetVel > 0.0F) {
            targetVel *= 1.15F;
        }

        float accelPerSec = 0.0F;
        float targetKn = 0.0F;
        if (throttle != 0 && hasFuel && brake < 4) {
            float diff = targetVel - vel;
            float basePower = (0.42F + Math.abs(throttle) * 0.24F) * gripMult;
            if (Math.abs(diff) > 0.04F) {
                accelPerSec = Math.signum(diff) * Math.min(Math.abs(diff) * 2.0F, basePower);
            }
            targetKn = THROTTLE_MAX_KN[throttle + 1] * (0.45F + 0.55F * Mth.clamp(Math.abs(diff) / 2.5F, 0.0F, 1.0F));
            if (sanding) targetKn = Math.min(220.0F, targetKn * 1.18F);
        } else {
            // Subtle rolling resistance when coasting in Neutral
            accelPerSec = -Math.signum(vel) * 0.14F;
            if (Math.abs(vel) < 0.02F) vel = 0.0F;
        }

        // Apply air brake force
        float brakeBar = state.getBrakeBar();
        if (brake > 0) {
            float brakeDecel = brake * 0.78F * gripMult * (brake == 4 ? 1.65F : 1.0F);
            if (Math.abs(vel) > 0.01F) {
                float sign = Math.signum(vel);
                vel -= sign * brakeDecel * 0.05F;
                if (Math.signum(vel) != sign) {
                    vel = 0.0F;
                }
            }
            float targetBar = 8.6F - brake * 1.45F;
            brakeBar = Mth.lerp(0.10F, brakeBar, Math.max(1.8F, targetBar));
        } else {
            // Air compressor slowly refills brake pipe back to 8.6 BAR
            brakeBar = Mth.lerp(0.045F, brakeBar, 8.6F);
        }

        vel += accelPerSec * 0.05F;
        vel = Mth.clamp(vel, -1.6F, 5.4F);
        if (throttle == 0 && Math.abs(vel) < 0.03F) {
            vel = 0.0F;
        }

        // Stop if fuel just hit 0 while throttle was active
        if (!hasFuel && throttle != 0) {
            state.setThrottle(0);
            for (ServerPlayer sp : level.players()) {
                sp.sendSystemMessage(Component.literal(
                        "⚠ [DR-1047] ТОПЛИВО ИСЧЕРПАНО! Заправьте топку позади кабины углём, деревом или стержнями ифрита!"
                ).withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
                sp.playNotifySound(SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.65F, 0.55F);
            }
        }

        // Smoothly interpolate traction kN needle
        float smoothKn = Mth.lerp(0.14F, state.getTractionKn(), targetKn);
        state.setTractionKn(smoothKn);
        state.setBrakeBar(brakeBar);

        // Check closed signal gate barricade ahead on +X (when SWITCHES setting is ON)
        int noseX = origin.getX() + TrainBuilder.MAX_REL_X;
        int nearestGateX = state.findNearestClosedGateAhead(noseX);
        int gateDist = nearestGateX >= 0 ? (nearestGateX - noseX) : -1;
        if (vel > 0.0F && gateDist >= 0 && gateDist <= 2) {
            // Safely stop train right in front of the closed red gate!
            vel = 0.0F;
            state.setThrottle(0);
            state.setBrake(3);
            state.setMoveAccumulator(0.0F);
            level.playSound(null, origin.offset(8, 1, 0), SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.9F, 0.6F);
            for (ServerPlayer sp : level.players()) {
                sp.displayClientMessage(Component.literal(
                        "⛔ [СЕМАФОР] ПУТЬ ЗАКРЫТ (X=" + nearestGateX + ")! Ныряльщик должен перевести стрелку на боковой башне!"
                ).withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
            }
        }

        state.setVelocityBps(vel);

        // Burn fuel proportional to active throttle notch (coasting on N burns zero fuel!)
        if (throttle != 0 && hasFuel) {
            float burnRate = (0.045F + Math.abs(throttle) * 0.040F); // ~0.08..0.20 fuel/tick => lasts minutes!
            float burnAcc = state.getFuelBurnAccumulator() + burnRate;
            if (burnAcc >= 1.0F) {
                int used = (int) burnAcc;
                state.consumeFuel(used);
                burnAcc -= used;
            }
            state.setFuelBurnAccumulator(burnAcc);
        }

        // Accumulate travel distance & shift the 3-car train along the viaduct rails!
        float acc = state.getMoveAccumulator() + (vel / 20.0F);
        int maxStepsPerTick = 1;
        int stepsMoved = 0;
        while (acc >= 1.0F && stepsMoved < maxStepsPerTick) {
            if (TrainBuilder.moveTrain(level, state, 1)) {
                acc -= 1.0F;
                stepsMoved++;
                origin = state.getTrainOrigin();

                // CRITICAL FEATURE: Awaken the Void Wall the VERY FIRST TIME the Dispatcher moves forward!
                if (state.isWallArmedPendingMove()) {
                    awakenVoidWall(level, state, origin);
                }
            } else {
                acc = 0.0F;
                break;
            }
        }
        while (acc <= -1.0F && stepsMoved < maxStepsPerTick) {
            // Prevent reversing back past viaduct start (-115)
            if (origin.getX() <= -110) {
                vel = 0.0F;
                state.setVelocityBps(0.0F);
                state.setThrottle(0);
                acc = 0.0F;
                break;
            }
            if (TrainBuilder.moveTrain(level, state, -1)) {
                acc += 1.0F;
                stepsMoved++;
                origin = state.getTrainOrigin();
            } else {
                acc = 0.0F;
                break;
            }
        }
        state.setMoveAccumulator(acc);

        // Atmospheric particles: billowing white locomotive smokestack steam plume (Photo #2!)
        if (origin != null) {
            double speedAbs = Math.abs(vel);
            if (gameTime % (speedAbs > 1.5D ? 2L : 5L) == 0L) {
                BlockPos stack = origin.offset(TrainBuilder.OFFSET_SMOKESTACK);
                double sx = stack.getX() + 0.5D;
                double sy = stack.getY() + 1.15D;
                double sz = stack.getZ() + 0.5D;
                level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, sx, sy, sz,
                        throttle > 0 ? 3 : 1, 0.16D, 0.12D, 0.16D, 0.025D);
                if (speedAbs > 0.6D) {
                    level.sendParticles(ParticleTypes.CLOUD, sx - 0.6D, sy + 0.3D, sz,
                            2, 0.35D, 0.25D, 0.35D, 0.02D);
                }
            }

            // Wheel sparks when sanding or slamming heavy brakes!
            if (speedAbs > 0.5D && (sanding || brake >= 3) && gameTime % 3L == 0L) {
                for (int dz : new int[]{-1, 1}) {
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                            origin.getX() + 7.5D, origin.getY() - 0.8D, origin.getZ() + dz + 0.5D,
                            3, 0.3D, 0.05D, 0.08D, 0.06D);
                }
            }

            // Rhythmic steel rail-clack sound proportional to speed
            if (speedAbs > 0.25D) {
                int clackPeriod = Mth.clamp((int) Math.round(28.0D / Math.max(0.45D, speedAbs)), 6, 36);
                if (gameTime % clackPeriod == 0L) {
                    level.playSound(null, origin.offset(4, 0, 0),
                            SoundEvents.IRON_GOLEM_STEP, SoundSource.BLOCKS,
                            0.18F + (float) Math.min(0.22D, speedAbs * 0.05D),
                            0.48F + (float) Math.min(0.32D, speedAbs * 0.06D));
                }
            }

            // Subtle warm boiler firebox crackle inside locomotive
            if (hasFuel && gameTime % 45L == 0L) {
                level.playSound(null, origin.offset(TrainBuilder.OFFSET_FIREBOX),
                        SoundEvents.BLASTFURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 0.35F, 0.9F);
            }
        }

        // Persist periodic physics telemetry every second and broadcast smooth sync every 4 ticks
        if (gameTime % 20L == 0L) {
            state.setDirty();
        }
        if (gameTime % 4L == 0L || stepsMoved > 0) {
            syncTrainStateToAll(level, state);
        }
    }

    private static void awakenVoidWall(ServerLevel level, GameStateSavedData state, BlockPos trainOrigin) {
        state.setWallArmedPendingMove(false);
        VoidWallSavedData wall = VoidWallSavedData.get(level);
        double startWallX = trainOrigin.getX() - 92.0D;
        wall.startAt(startWallX);

        Component header = Component.literal("☠ ═══ ТРЕВОГА :: СТЕНА ПУСТОТЫ ПРОБУДИЛАСЬ! ═══ ☠")
                .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
        Component body = Component.literal(String.format(
                Locale.ROOT,
                "Локомотив тронулся! Чёрная Стена появилась в 92м позади (%.2f бл/с). Держите ход на ВОСТОК (+X)!",
                wall.getSpeedBlocksPerSecond()
        )).withStyle(ChatFormatting.LIGHT_PURPLE);

        for (ServerPlayer sp : level.players()) {
            sp.sendSystemMessage(header);
            sp.sendSystemMessage(body);
            sp.displayClientMessage(Component.literal("☠ СТЕНА ПУСТОТЫ НАЧАЛА ПОГОНЮ!")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
            sp.playNotifySound(SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 0.95F, 0.55F);
            sp.playNotifySound(SoundEvents.BELL_RESONATE, SoundSource.AMBIENT, 0.85F, 0.50F);
        }
    }

    private static void blastTrainHorn(ServerLevel level, BlockPos origin, ServerPlayer sender) {
        BlockPos hornPos = origin.offset(7, 4, 0);
        // Deep dual-tone industrial locomotive horn heard far down the canyon!
        for (ServerPlayer sp : level.players()) {
            double d = Math.sqrt(sp.blockPosition().distSqr(hornPos));
            if (d <= 160.0D) {
                float vol = Mth.clamp((float) (1.0D - d / 160.0D), 0.15F, 1.0F);
                sp.playNotifySound(SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, vol, 0.42F);
                sp.playNotifySound(SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, vol * 0.9F, 0.52F);
                sp.playNotifySound(SoundEvents.RAVAGER_ROAR, SoundSource.BLOCKS, vol * 0.28F, 0.48F);
                if (sp != sender) {
                    sp.displayClientMessage(Component.literal("📯 [ГУДОК ПОЕЗДА DR-1047] Диспетчер подаёт сигнал возвращения!")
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

        float wallDist = wall.isInitialized() ? (float) (tx - wall.getWallX()) : 999.0F;
        int noseX = tx + TrainBuilder.MAX_REL_X;
        int gateX = state.isTrainBuilt() ? state.findNearestClosedGateAhead(noseX) : -1;
        int gateDist = gateX >= 0 ? Math.max(0, gateX - noseX) : -1;

        int dist = Math.max(0, tx - state.getStartX());
        int stationIdx = Math.max(0, dist / STATION_SPACING_BLOCKS);
        int nextStationX = (stationIdx + 1) * STATION_SPACING_BLOCKS;
        int nextStationDist = Math.max(0, nextStationX - dist);
        String nextStation = STATION_NAMES[(stationIdx + 1) % STATION_NAMES.length];

        SyncTrainStatePacket pkt = new SyncTrainStatePacket(
                state.isTrainBuilt(),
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
                (float) wall.getSpeedBlocksPerSecond(),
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
                stationIdx
        );
        ModNetwork.sendToLevel(level, pkt);
    }
}
