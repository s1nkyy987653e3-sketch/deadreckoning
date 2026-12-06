package com.deadreckoning.sonar;

import com.deadreckoning.network.ModNetwork;
import com.deadreckoning.network.SyncSonarDataPacket;
import com.deadreckoning.network.SyncSonarDataPacket.BlipContact;
import com.deadreckoning.network.SyncSonarDataPacket.BlipType;
import com.deadreckoning.network.SyncSonarDataPacket.DiverContact;
import com.deadreckoning.registry.ModBlocks;
import com.deadreckoning.role.IPlayerRoleData;
import com.deadreckoning.role.PlayerRole;
import com.deadreckoning.role.PlayerRoleCapability;
import com.deadreckoning.wall.VoidWallSavedData;
import com.deadreckoning.world.GameStateSavedData;
import com.deadreckoning.world.WalkerBaseBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.Tags;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class SonarScanner {
    public static final int SCAN_RADIUS = 100;
    public static final int HOSTILE_SCAN_RADIUS_AROUND_DIVER = 42;
    public static final int CLIFF_SCAN_DISTANCE_EAST = 30;
    public static final int CLIFF_MIN_DROP_DEPTH = 5;

    private static final int MAX_HOSTILE_BLIPS = 14;
    private static final int MAX_LOOT_BLIPS = 16;
    private static final int MAX_ORE_BLIPS = 10;
    private static final int MAX_FLARE_BLIPS = 16;
    private static final int MAX_CLIFF_BLIPS = 4;

    private static final String[] CARDINALS_RU = {"С", "СВ", "В", "ЮВ", "Ю", "ЮЗ", "З", "СЗ"};

    private SonarScanner() {
    }

    public static BlockPos resolveOrigin(ServerLevel level, ServerPlayer dispatcher) {
        GameStateSavedData gs = GameStateSavedData.get(level);
        if (gs.isTrainBuilt() && gs.getTrainOrigin() != null && (gs.hasVsShip() || gs.isTrainAssembled())) {
            return gs.getTrainOrigin().offset(com.deadreckoning.train.TrainBuilder.OFFSET_SONAR);
        }
        IPlayerRoleData data = PlayerRoleCapability.get(dispatcher).orElse(null);
        if (data != null && data.getLinkedSonarPos() != null) {
            BlockPos linked = data.getLinkedSonarPos();
            if (!com.deadreckoning.compat.ValkyrienCompat.isShipBlock(level, linked)
                    && level.isLoaded(linked) && level.getBlockState(linked).is(ModBlocks.SONAR_CONSOLE.get())) {
                return linked;
            }
        }
        net.minecraft.world.phys.Vec3 wp = com.deadreckoning.compat.ValkyrienCompat.toWorldPos(level, dispatcher.position());
        return BlockPos.containing(wp.x, wp.y, wp.z);
    }

    public static void sendScanToDispatcher(ServerLevel level, ServerPlayer dispatcher, boolean printChatReport) {
        SyncSonarDataPacket packet = scan(level, dispatcher);
        ModNetwork.sendToPlayer(dispatcher, packet);
        if (printChatReport) {
            printTextReport(dispatcher, packet);
        }
    }

    public static SyncSonarDataPacket scan(ServerLevel level, ServerPlayer dispatcher) {
        BlockPos origin = resolveOrigin(level, dispatcher);
        VoidWallSavedData wallData = VoidWallSavedData.get(level);

        // 1. Locate closest online Diver in the same dimension
        ServerPlayer nearestDiver = null;
        double nearestDiverDistSq = Double.POSITIVE_INFINITY;
        for (ServerPlayer candidate : level.players()) {
            if (candidate == dispatcher || !candidate.isAlive() || candidate.isSpectator()) {
                continue;
            }
            if (PlayerRoleCapability.getRole(candidate) == PlayerRole.DIVER) {
                double dSq = origin.distSqr(candidate.blockPosition());
                if (dSq < nearestDiverDistSq) {
                    nearestDiverDistSq = dSq;
                    nearestDiver = candidate;
                }
            }
        }

        DiverContact diverContact = null;
        if (nearestDiver != null) {
            IPlayerRoleData diverData = PlayerRoleCapability.get(nearestDiver).orElse(null);
            float oxygen = diverData != null ? diverData.getOxygen() : 100.0F;
            boolean tethered = diverData != null && diverData.isTethered();
            boolean winching = diverData != null && diverData.isWinching();
            diverContact = new DiverContact(
                    nearestDiver.getScoreboardName(),
                    Mth.floor(nearestDiver.getX()),
                    Mth.floor(nearestDiver.getY()),
                    Mth.floor(nearestDiver.getZ()),
                    (float) Math.sqrt(nearestDiverDistSq),
                    oxygen,
                    tethered,
                    winching
            );
        }

        List<BlipContact> allBlips = new ArrayList<>();

        // 2. Active Radio Flares [FLARE]
        SignalFlareSavedData flareData = SignalFlareSavedData.get(level);
        List<BlipContact> flareBlips = new ArrayList<>();
        for (SignalFlareSavedData.FlareEntry flare : flareData.getFlares()) {
            double dist = Math.sqrt(origin.distSqr(flare.pos()));
            if (dist <= SCAN_RADIUS * 2.5D) {
                flareBlips.add(new BlipContact(
                        BlipType.FLARE,
                        flare.label(),
                        flare.pos().getX(),
                        flare.pos().getY(),
                        flare.pos().getZ(),
                        (float) dist
                ));
            }
        }
        flareBlips.sort(Comparator.comparingDouble(BlipContact::distance));
        appendLimited(allBlips, flareBlips, MAX_FLARE_BLIPS);

        // 3. Hostile mobs near Diver (or around console if no Diver online) [HOSTILE]
        BlockPos hostileCenter = nearestDiver != null ? nearestDiver.blockPosition() : origin;
        int hostileRadius = nearestDiver != null ? HOSTILE_SCAN_RADIUS_AROUND_DIVER : SCAN_RADIUS;
        AABB hostileBox = new AABB(hostileCenter).inflate(hostileRadius, 24.0D, hostileRadius);
        List<Monster> monsters = level.getEntitiesOfClass(Monster.class, hostileBox, m -> m.isAlive() && !m.isRemoved());
        List<BlipContact> hostileBlips = new ArrayList<>(monsters.size());
        for (Monster monster : monsters) {
            double distToCenter = Math.sqrt(hostileCenter.distSqr(monster.blockPosition()));
            if (distToCenter <= hostileRadius) {
                String mobName = monster.getType().getDescription().getString();
                if (mobName.length() > 20) {
                    mobName = mobName.substring(0, 20);
                }
                hostileBlips.add(new BlipContact(
                        BlipType.HOSTILE,
                        mobName,
                        Mth.floor(monster.getX()),
                        Mth.floor(monster.getY()),
                        Mth.floor(monster.getZ()),
                        (float) distToCenter
                ));
            }
        }
        hostileBlips.sort(Comparator.comparingDouble(BlipContact::distance));
        appendLimited(allBlips, hostileBlips, MAX_HOSTILE_BLIPS);

        // 4. Chests & Loot Containers across loaded chunks within 100 blocks [LOOT]
        GameStateSavedData gameState = GameStateSavedData.get(level);
        int effectiveRadius = gameState.getSonarRadius();
        if (gameState.getSonarHp() <= 0) {
            effectiveRadius = 35;
        } else if (gameState.getSonarHp() < 40) {
            effectiveRadius = Math.max(50, effectiveRadius / 2);
        }
        List<BlipContact> lootBlips = scanLoadedContainers(level, origin, gameState.getWalkerOrigin(), gameState.getTrainOrigin(), effectiveRadius);
        appendLimited(allBlips, lootBlips, MAX_LOOT_BLIPS);

        // During VOID_ECHO anomaly, inject 3 shifting phantom hostile blips!
        if (gameState.getAnomalyType() == com.deadreckoning.world.CanyonAnomalyType.VOID_ECHO) {
            long seed = (level.getGameTime() / 35L) * 31337L;
            for (int i = 0; i < 3; i++) {
                double ang = ((seed + i * 2117L) % 360) * Math.PI / 180.0D;
                int r = 18 + (int) Math.abs((seed + i * 733L) % 38);
                int fx = origin.getX() + (int) Math.round(Math.cos(ang) * r);
                int fz = origin.getZ() + (int) Math.round(Math.sin(ang) * r);
                allBlips.add(new BlipContact(BlipType.HOSTILE, "ЭХО???", fx, origin.getY(), fz, r));
            }
        }

        // 5. Exposed/nearby Ores sampled safely around Diver (or origin) [ORE]
        BlockPos oreCenter = nearestDiver != null ? nearestDiver.blockPosition() : origin;
        List<BlipContact> oreBlips = sampleNearbyOres(level, origin, oreCenter, 22);
        appendLimited(allBlips, oreBlips, MAX_ORE_BLIPS);

        // 6. Dangerous cliff drops (or closed viaduct Track Switch gates) ahead along +X [CLIFF]
        CliffScanResult cliff;
        if (gameState.isTrainBuilt() && gameState.getTrainOrigin() != null) {
            int noseX = gameState.getTrainOrigin().getX() + com.deadreckoning.train.TrainBuilder.MAX_REL_X;
            int gateX = gameState.findNearestClosedGateAhead(noseX);
            if (gateX >= 0 && gateX - noseX <= SCAN_RADIUS) {
                int gd = Math.max(1, gateX - noseX);
                List<BlipContact> gateBlips = List.of(new BlipContact(
                        BlipType.CLIFF,
                        "Семафор (закрыт)",
                        gateX,
                        com.deadreckoning.world.AbyssCanyonChunkGenerator.VIADUCT_DECK_Y + 2,
                        0,
                        gd
                ));
                cliff = new CliffScanResult(gd, 1, gateBlips);
            } else {
                cliff = new CliffScanResult(0, 0, List.of());
            }
        } else {
            cliff = scanCliffsAheadEast(level, origin, gameState.getWalkerOrigin());
        }
        appendLimited(allBlips, cliff.blips(), MAX_CLIFF_BLIPS);

        return new SyncSonarDataPacket(
                origin,
                effectiveRadius,
                wallData.isActive(),
                wallData.isInitialized(),
                wallData.getWallX(),
                wallData.getSpeedBlocksPerSecond(),
                diverContact,
                allBlips,
                cliff.nearestDistance(),
                cliff.maxDropDepth(),
                gameState.isWalkerBuilt() || gameState.isTrainBuilt(),
                gameState.getWalkerFuel(),
                gameState.getWalkerMaxFuel(),
                gameState.isAutoDriveEnabled() || gameState.getThrottle() > 0,
                gameState.getDistanceTraveled()
        );
    }

    private static List<BlipContact> scanLoadedContainers(ServerLevel level, BlockPos origin, BlockPos walkerOrigin, BlockPos trainOrigin, int radius) {
        List<BlipContact> found = new ArrayList<>();
        double maxDistSq = (double) radius * (double) radius;
        int minChunkX = (origin.getX() - radius) >> 4;
        int maxChunkX = (origin.getX() + radius) >> 4;
        int minChunkZ = (origin.getZ() - radius) >> 4;
        int maxChunkZ = (origin.getZ() + radius) >> 4;

        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    BlockPos bePos = be.getBlockPos();
                    double dSq = origin.distSqr(bePos);
                    if (dSq > maxDistSq) {
                        continue;
                    }
                    // Skip storage containers belonging to the walker base or expedition train itself
                    if (dSq <= 25.0D
                            || WalkerBaseBuilder.isInsideWalkerFootprint(walkerOrigin, bePos)
                            || com.deadreckoning.train.TrainBuilder.isInsideTrainFootprint(trainOrigin, bePos)) {
                        continue;
                    }
                    BlockState state = be.getBlockState();
                    String label = null;
                    if (be instanceof com.deadreckoning.world.DungeonPortalBlockEntity dp && !dp.isExitPortal()) {
                        label = (dp.isLarge() ? "[МЕГА-ДАНЖ ★] " : "[ДАНЖ] ") + dp.getDungeonType().getDisplayName();
                    } else if (be instanceof com.deadreckoning.train.SupplyLockerBlockEntity) {
                        label = "Шкаф снабжения";
                    } else if (be instanceof com.deadreckoning.train.CargoCrateBlockEntity) {
                        label = "Контейнер";
                    } else if (be instanceof ChestBlockEntity || state.is(Tags.Blocks.CHESTS)) {
                        label = "Ящик";
                    } else if (be instanceof BarrelBlockEntity || state.is(Tags.Blocks.BARRELS)) {
                        label = "Контейнер";
                    } else if (be instanceof ShulkerBoxBlockEntity) {
                        label = "Кейс";
                    }
                    if (label != null) {
                        found.add(new BlipContact(
                                BlipType.LOOT,
                                label,
                                bePos.getX(),
                                bePos.getY(),
                                bePos.getZ(),
                                (float) Math.sqrt(dSq)
                        ));
                    }
                }
            }
        }

        found.sort(Comparator.comparingDouble(BlipContact::distance));
        return found;
    }

    private static List<BlipContact> sampleNearbyOres(ServerLevel level, BlockPos origin, BlockPos center, int radius) {
        List<BlipContact> found = new ArrayList<>();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int minY = Math.max(level.getMinBuildHeight(), center.getY() - 10);
        int maxY = Math.min(level.getMaxBuildHeight() - 1, center.getY() + 10);

        // Stride of 2 keeps the scan fast (~4,000 block lookups max) while catching virtually every ore vein
        for (int dx = -radius; dx <= radius; dx += 2) {
            for (int dz = -radius; dz <= radius; dz += 2) {
                int bx = center.getX() + dx;
                int bz = center.getZ() + dz;
                cursor.set(bx, center.getY(), bz);
                if (!level.isLoaded(cursor)) {
                    continue;
                }
                for (int by = minY; by <= maxY; by += 2) {
                    cursor.set(bx, by, bz);
                    BlockState state = level.getBlockState(cursor);
                    if (!state.is(Tags.Blocks.ORES)) {
                        continue;
                    }
                    // Deduplicate nearby blocks in the same vein (within 5 blocks)
                    boolean tooCloseToExisting = false;
                    for (BlipContact existing : found) {
                        int ex = existing.x() - bx;
                        int ey = existing.y() - by;
                        int ez = existing.z() - bz;
                        if (ex * ex + ey * ey + ez * ez < 25) {
                            tooCloseToExisting = true;
                            break;
                        }
                    }
                    if (tooCloseToExisting) {
                        continue;
                    }

                    double dist = Math.sqrt(origin.distSqr(cursor));
                    String oreName = state.getBlock().getName().getString();
                    if (oreName.length() > 20) {
                        oreName = oreName.substring(0, 20);
                    }
                    found.add(new BlipContact(BlipType.ORE, oreName, bx, by, bz, (float) dist));
                    if (found.size() >= MAX_ORE_BLIPS * 2) {
                        found.sort(Comparator.comparingDouble(BlipContact::distance));
                        return found;
                    }
                }
            }
        }

        found.sort(Comparator.comparingDouble(BlipContact::distance));
        return found;
    }

    private static CliffScanResult scanCliffsAheadEast(ServerLevel level, BlockPos origin, BlockPos walkerOrigin) {
        int baseX = walkerOrigin != null ? walkerOrigin.getX() + WalkerBaseBuilder.HALF_WIDTH + 2 : origin.getX();
        int baseZ = walkerOrigin != null ? walkerOrigin.getZ() : origin.getZ();
        int referenceGroundY = walkerOrigin != null
                ? walkerOrigin.getY() - 2
                : sampleGroundY(level, baseX, origin.getY(), baseZ);

        int nearestCliffDx = 0;
        int worstDrop = 0;
        List<BlipContact> cliffBlips = new ArrayList<>();
        BlockPos.MutableBlockPos checkPos = new BlockPos.MutableBlockPos();

        for (int dz = -6; dz <= 6; dz += 3) {
            int z = baseZ + dz;
            int prevY = referenceGroundY;
            for (int dx = 2; dx <= CLIFF_SCAN_DISTANCE_EAST; dx += 2) {
                int x = baseX + dx;
                checkPos.set(x, origin.getY(), z);
                if (!level.isLoaded(checkPos)) {
                    continue;
                }
                int groundY = sampleGroundY(level, x, referenceGroundY + 2, z);
                int dropFromRef = referenceGroundY - groundY;
                int stepDrop = prevY - groundY;
                int effectiveDrop = Math.max(dropFromRef, stepDrop);

                if (effectiveDrop >= CLIFF_MIN_DROP_DEPTH) {
                    if (nearestCliffDx == 0 || dx < nearestCliffDx) {
                        nearestCliffDx = dx;
                    }
                    if (effectiveDrop > worstDrop) {
                        worstDrop = effectiveDrop;
                    }
                    if (cliffBlips.size() < MAX_CLIFF_BLIPS) {
                        cliffBlips.add(new BlipContact(
                                BlipType.CLIFF,
                                "Обрыв -" + effectiveDrop + "м",
                                x,
                                groundY,
                                z,
                                dx
                        ));
                    }
                    break;
                }
                prevY = groundY;
            }
        }

        return new CliffScanResult(nearestCliffDx, worstDrop, cliffBlips);
    }

    private static int sampleGroundY(ServerLevel level, int x, int referenceY, int z) {
        int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
        // If console is deep inside a cave/underground tunnel, probe downwards from referenceY instead of roof surface
        if (surfaceY - referenceY > 16) {
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            int minScan = Math.max(level.getMinBuildHeight(), referenceY - 32);
            for (int y = referenceY; y >= minScan; y--) {
                cursor.set(x, y, z);
                if (level.getBlockState(cursor).blocksMotion()) {
                    return y;
                }
            }
            return minScan;
        }
        return surfaceY;
    }

    private static void printTextReport(ServerPlayer dispatcher, SyncSonarDataPacket packet) {
        BlockPos origin = packet.getOrigin();
        dispatcher.sendSystemMessage(Component.literal(
                "══════════ [ СОНАР :: ОТЧЁТ (R=" + packet.getScanRadius() + "м) ] ══════════"
        ).withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));

        // Void Wall status
        if (!packet.isWallInitialized()) {
            dispatcher.sendSystemMessage(Component.literal(
                    "• СТЕНА ПУСТОТЫ: не запущена (/dr_wall start)"
            ).withStyle(ChatFormatting.DARK_GREEN));
        } else {
            double dist = origin.getX() - packet.getWallX();
            String eta = formatEta(dist, packet.getWallSpeed(), packet.isWallActive());
            ChatFormatting wallColor = dist < 25.0D ? ChatFormatting.RED
                    : (dist < 60.0D ? ChatFormatting.YELLOW : ChatFormatting.GREEN);
            String stateTag = packet.isWallActive() ? "" : " [ПАУЗА]";
            dispatcher.sendSystemMessage(Component.literal(String.format(
                    Locale.ROOT,
                    "• СТЕНА ПУСТОТЫ: %.1fм позади | До контакта: %s | %.2fм/с%s",
                    dist, eta, packet.getWallSpeed(), stateTag
            )).withStyle(wallColor));
        }

        // Diver contact
        DiverContact diver = packet.getDiver();
        if (diver != null) {
            String dir = formatBearing(diver.x() - origin.getX(), diver.z() - origin.getZ());
            String tetherText = diver.winching() ? "ЛЕБЁДКА!" : (diver.tethered() ? "ТРОС ОК" : "БЕЗ ТРОСА!");
            dispatcher.sendSystemMessage(Component.literal(String.format(
                    Locale.ROOT,
                    "• [DIVER] %s: %.0fм (%s) | O2: %.0f%% | %s",
                    diver.name(), diver.distance(), dir, diver.oxygen(), tetherText
            )).withStyle(ChatFormatting.AQUA));
        } else {
            dispatcher.sendSystemMessage(Component.literal(
                    "• [DIVER] Ныряльщик не обнаружен в этом измерении."
            ).withStyle(ChatFormatting.GRAY));
        }

        // Counts & nearest contacts
        List<BlipContact> hostiles = filter(packet.getBlips(), BlipType.HOSTILE);
        List<BlipContact> flares = filter(packet.getBlips(), BlipType.FLARE);
        List<BlipContact> loot = filter(packet.getBlips(), BlipType.LOOT);
        List<BlipContact> ores = filter(packet.getBlips(), BlipType.ORE);

        if (hostiles.isEmpty()) {
            dispatcher.sendSystemMessage(Component.literal("• [HOSTILE] Угроз рядом не обнаружено.")
                    .withStyle(ChatFormatting.GREEN));
        } else {
            BlipContact closest = hostiles.get(0);
            int refX = diver != null ? diver.x() : origin.getX();
            int refZ = diver != null ? diver.z() : origin.getZ();
            String hDir = formatBearing(closest.x() - refX, closest.z() - refZ);
            dispatcher.sendSystemMessage(Component.literal(String.format(
                    Locale.ROOT,
                    "• [HOSTILE] Обнаружено врагов: %d (ближайший: %s — %.0fм %s)",
                    hostiles.size(), closest.label(), closest.distance(), hDir
            )).withStyle(ChatFormatting.RED));
        }

        if (!flares.isEmpty()) {
            StringBuilder sb = new StringBuilder("• [FLARE] Активные маяки: ");
            int shown = Math.min(3, flares.size());
            for (int i = 0; i < shown; i++) {
                BlipContact f = flares.get(i);
                if (i > 0) {
                    sb.append(", ");
                }
                String fDir = formatBearing(f.x() - origin.getX(), f.z() - origin.getZ());
                sb.append(f.label()).append(" (").append(Math.round(f.distance())).append("м ").append(fDir).append(")");
            }
            dispatcher.sendSystemMessage(Component.literal(sb.toString()).withStyle(ChatFormatting.GOLD));
        }

        String lootLine = "• [LOOT] Сундуков/контейнеров: " + loot.size() + " | Жил руды рядом: " + ores.size();
        if (!loot.isEmpty()) {
            BlipContact c = loot.get(0);
            String lDir = formatBearing(c.x() - origin.getX(), c.z() - origin.getZ());
            lootLine += " (ближ.: " + c.label() + " " + Math.round(c.distance()) + "м " + lDir + ")";
        }
        dispatcher.sendSystemMessage(Component.literal(lootLine).withStyle(ChatFormatting.GREEN));

        if (packet.hasCliffHazard()) {
            dispatcher.sendSystemMessage(Component.literal(
                    "• [КУРС +X] ⚠ ОПАСНЫЙ ОБРЫВ -" + packet.getCliffDropDepth()
                            + "м через " + packet.getCliffDistanceAhead() + "м на Восток!"
            ).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        } else {
            dispatcher.sendSystemMessage(Component.literal(
                    "• [КУРС +X] Опасных обрывов впереди (30м) нет."
            ).withStyle(ChatFormatting.DARK_GREEN));
        }
    }

    public static String formatBearing(int dx, int dz) {
        if (dx == 0 && dz == 0) {
            return "РЯДОМ";
        }
        double deg = Math.toDegrees(Math.atan2(dx, -dz));
        if (deg < 0.0D) {
            deg += 360.0D;
        }
        int sector = ((int) Math.round(deg / 45.0D)) % 8;
        int roundedDeg = ((int) Math.round(deg)) % 360;
        return CARDINALS_RU[sector] + " " + roundedDeg + "°";
    }

    public static String formatEta(double distanceMeters, double speedBps, boolean active) {
        if (distanceMeters <= 0.0D) {
            return "КОНТАКТ!";
        }
        if (!active || speedBps <= 0.001D) {
            return "∞";
        }
        long totalSeconds = Math.round(distanceMeters / speedBps);
        if (totalSeconds < 60L) {
            return totalSeconds + "с";
        }
        long minutes = totalSeconds / 60L;
        long seconds = totalSeconds % 60L;
        return minutes + "м " + seconds + "с";
    }

    private static List<BlipContact> filter(List<BlipContact> source, BlipType type) {
        List<BlipContact> result = new ArrayList<>();
        for (BlipContact contact : source) {
            if (contact.type() == type) {
                result.add(contact);
            }
        }
        return result;
    }

    private static void appendLimited(List<BlipContact> target, List<BlipContact> source, int maxCount) {
        int count = Math.min(source.size(), maxCount);
        for (int i = 0; i < count; i++) {
            target.add(source.get(i));
        }
    }

    private record CliffScanResult(int nearestDistance, int maxDropDepth, List<BlipContact> blips) {
    }
}
