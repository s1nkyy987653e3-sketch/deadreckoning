package com.deadreckoning.train;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.network.ModNetwork;
import com.deadreckoning.network.OpenSonarScreenPacket;
import com.deadreckoning.network.SyncTrainContraptionPacket;
import com.deadreckoning.network.TrainInteractPacket;
import com.deadreckoning.registry.ModBlocks;
import com.deadreckoning.role.IPlayerRoleData;
import com.deadreckoning.role.PlayerRole;
import com.deadreckoning.role.PlayerRoleCapability;
import com.deadreckoning.sonar.SonarScanner;
import com.deadreckoning.tether.TetherManager;
import com.deadreckoning.world.BaseDriveBlock;
import com.deadreckoning.world.GameStateSavedData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Clearable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Manages lossless conversion of Armored Train DR-1047 between:
 * <ul>
 *   <li><b>Parked (world blocks):</b> full native chests, crafting table, blast furnace, beds, levers.</li>
 *   <li><b>Gliding ({@link TrainContraptionEntity}):</b> continuous 60–240 FPS floating-point movement with
 *       ZERO teleporting, ZERO chunk rebuild jitter, live animated 3D instruments, and full virtual controls!</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = DeadReckoningMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class TrainContraptionManager {
    private static final int SILENT_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private TrainContraptionManager() {
    }

    /**
     * Converts the parked world-block train into a smoothly gliding {@link TrainContraptionEntity}.
     */
    public static boolean assemble(ServerLevel level, GameStateSavedData state) {
        if (state.isTrainAssembled() || !state.isTrainBuilt() || state.getTrainOrigin() == null) {
            return false;
        }
        BlockPos origin = state.getTrainOrigin();
        level.increaseMaxEntityRadius(18.0D);

        TrainBuilder.setMovingFlag(true);
        try {
            // Clear dynamic headlight LightBlocks ahead on the viaduct
            TrainBuilder.updateHeadlightBeam(level, origin, false);

            // Capture seated driver (if sitting in SeatEntity)
            List<ServerPlayer> seatedPlayers = new ArrayList<>();
            AABB searchBox = new AABB(
                    origin.getX() + TrainBuilder.MIN_REL_X - 1, origin.getY(), origin.getZ() + TrainBuilder.MIN_REL_Z - 1,
                    origin.getX() + TrainBuilder.MAX_REL_X + 2, origin.getY() + TrainBuilder.MAX_REL_Y + 2, origin.getZ() + TrainBuilder.MAX_REL_Z + 2
            );
            List<SeatEntity> oldSeats = level.getEntitiesOfClass(SeatEntity.class, searchBox);
            for (SeatEntity s : oldSeats) {
                for (Entity p : new ArrayList<>(s.getPassengers())) {
                    if (p instanceof ServerPlayer sp) {
                        seatedPlayers.add(sp);
                    }
                    p.stopRiding();
                }
                s.discard();
            }

            // Snapshot every non-air block & BlockEntity NBT inside train bounds (including hanging boarding ladders!)
            ListTag savedList = new ListTag();
            List<SyncTrainContraptionPacket.BlockEntry> clientEntries = new ArrayList<>();
            for (int dx = TrainBuilder.MIN_REL_X - 1; dx <= TrainBuilder.MAX_REL_X; dx++) {
                for (int dy = -1; dy <= TrainBuilder.MAX_REL_Y; dy++) {
                    for (int dz = TrainBuilder.MIN_REL_Z - 1; dz <= TrainBuilder.MAX_REL_Z + 1; dz++) {
                        BlockPos bp = origin.offset(dx, dy, dz);
                        BlockState bs = level.getBlockState(bp);
                        if (bs.isAir() || bs.getBlock() instanceof LightBlock) {
                            continue;
                        }
                        if ((dy == -1 || Math.abs(dz) > TrainBuilder.MAX_REL_Z || dx < TrainBuilder.MIN_REL_X)
                                && !(bs.getBlock() instanceof TrainLadderBlock)) {
                            continue;
                        }
                        CompoundTag entry = new CompoundTag();
                        entry.putByte("dx", (byte) dx);
                        entry.putByte("dy", (byte) dy);
                        entry.putByte("dz", (byte) dz);
                        entry.put("state", NbtUtils.writeBlockState(bs));
                        BlockEntity be = level.getBlockEntity(bp);
                        if (be != null) {
                            CompoundTag beTag = be.saveWithFullMetadata();
                            beTag.remove("x");
                            beTag.remove("y");
                            beTag.remove("z");
                            entry.put("nbt", beTag);
                        }
                        savedList.add(entry);
                        clientEntries.add(new SyncTrainContraptionPacket.BlockEntry(dx, dy, dz, Block.getId(bs)));
                    }
                }
            }

            // Spawn the smooth contraption entity FIRST so players have solid footing on the very same tick
            TrainContraptionEntity entity = new TrainContraptionEntity(level, origin.getX(), origin.getY(), origin.getZ());
            level.addFreshEntity(entity);

            // Re-seat driver seamlessly on the contraption entity!
            for (ServerPlayer sp : seatedPlayers) {
                sp.startRiding(entity, true);
            }

            // Clear old block positions cleanly without dropping inventory contents
            BlockState air = Blocks.AIR.defaultBlockState();
            for (int i = savedList.size() - 1; i >= 0; i--) {
                CompoundTag e = savedList.getCompound(i);
                BlockPos bp = origin.offset(e.getByte("dx"), e.getByte("dy"), e.getByte("dz"));
                BlockEntity be = level.getBlockEntity(bp);
                if (be != null) {
                    Clearable.tryClear(be);
                    level.removeBlockEntity(bp);
                }
                level.setBlock(bp, air, SILENT_FLAGS);
            }

            state.setTrainAssembled(true, entity.getUUID(), origin.getX(), savedList);

            // Send lightweight snapshot to all players in the level so renderer draws the full train immediately
            ModNetwork.sendToLevel(level, new SyncTrainContraptionPacket(clientEntries));
            TrainPhysicsManager.syncTrainStateToAll(level, state);
            return true;
        } finally {
            TrainBuilder.setMovingFlag(false);
        }
    }

    /**
     * Converts the gliding {@link TrainContraptionEntity} back into real Minecraft blocks at {@code round(exactX)}.
     */
    public static void disassemble(ServerLevel level, GameStateSavedData state) {
        if (!state.isTrainAssembled() || state.getTrainOrigin() == null) {
            return;
        }
        int newX = (int) Math.round(state.getExactTrainX());
        int y = state.getTrainOrigin().getY();
        int z = state.getTrainOrigin().getZ();
        BlockPos oldOrigin = state.getTrainOrigin();
        BlockPos newOrigin = new BlockPos(newX, y, z);

        // Pre-load chunks under destination train footprint
        for (int cx = (newX + TrainBuilder.MIN_REL_X - 1) >> 4; cx <= (newX + TrainBuilder.MAX_REL_X + 1) >> 4; cx++) {
            for (int cz = (z - 3) >> 4; cz <= (z + 3) >> 4; cz++) {
                level.getChunk(cx, cz);
            }
        }

        TrainBuilder.setMovingFlag(true);
        try {
            // Find active entity & preserve seated driver
            TrainContraptionEntity entity = findEntity(level, state);
            ServerPlayer driver = null;
            List<ServerPlayer> otherRiders = new ArrayList<>();
            if (entity != null) {
                List<Entity> pax = new ArrayList<>(entity.getPassengers());
                for (int i = 0; i < pax.size(); i++) {
                    Entity p = pax.get(i);
                    p.stopRiding();
                    if (p instanceof ServerPlayer sp) {
                        if (i == 0) driver = sp;
                        else otherRiders.add(sp);
                    }
                }
            }

            // Ensure solid viaduct rails underneath destination
            BlockState rail = ModBlocks.VIADUCT_RAIL.get().defaultBlockState();
            for (int dx = TrainBuilder.MIN_REL_X - 2; dx <= TrainBuilder.MAX_REL_X + 2; dx++) {
                for (int dz : new int[]{-1, 1}) {
                    BlockPos rp = newOrigin.offset(dx, -1, dz);
                    if (level.getBlockState(rp).isAir()) {
                        level.setBlock(rp, rail, SILENT_FLAGS);
                    }
                }
            }

            // Re-materialize every saved block + BlockEntity NBT (with live doors/lamp states!)
            ListTag saved = state.getSavedTrainBlocks();
            List<CompoundTag> deferredDoorsAndBeds = new ArrayList<>();
            for (int i = 0; i < saved.size(); i++) {
                CompoundTag entry = saved.getCompound(i);
                BlockState bs = NbtUtils.readBlockState(level.holderLookup(net.minecraft.core.registries.Registries.BLOCK),
                        entry.getCompound("state"));
                if (bs.getBlock() instanceof DoorBlock && bs.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER) {
                    deferredDoorsAndBeds.add(entry);
                    continue;
                }
                placeRestoredBlock(level, newOrigin, entry, bs, state);
            }
            for (CompoundTag entry : deferredDoorsAndBeds) {
                BlockState bs = NbtUtils.readBlockState(level.holderLookup(net.minecraft.core.registries.Registries.BLOCK),
                        entry.getCompound("state"));
                placeRestoredBlock(level, newOrigin, entry, bs, state);
            }

            // Sync live door, headlight & cab lamp states
            TrainBuilder.applyAirlockDoors(level, newOrigin, state.isDoorsOpen());
            TrainBuilder.applyHeadlights(level, newOrigin, state.isHeadlightsOn());
            TrainBuilder.applyCabLights(level, newOrigin, state.isCabLightOn());

            if (entity != null) {
                entity.discard();
            }

            state.setTrainOrigin(newOrigin);
            state.setExactTrainX(newX);
            state.updateDistanceFromOriginX(newX);
            state.clearTrainAssembled();

            // Re-seat driver smoothly onto the restored CabSeatBlock
            if (driver != null && driver.isAlive()) {
                BlockPos seatPos = newOrigin.offset(TrainBuilder.OFFSET_SEAT);
                SeatEntity seat = new SeatEntity(level, seatPos);
                level.addFreshEntity(seat);
                driver.startRiding(seat, true);
                driver.resetFallDistance();
            }
            for (ServerPlayer sp : otherRiders) {
                sp.resetFallDistance();
            }

            // Update sonar links, tether anchors & safe respawn points
            updatePlayerLinks(level, oldOrigin, newOrigin);

            ModNetwork.sendToLevel(level, new SyncTrainContraptionPacket(List.of()));
            TrainPhysicsManager.syncTrainStateToAll(level, state);
        } finally {
            TrainBuilder.setMovingFlag(false);
        }
    }

    private static void placeRestoredBlock(ServerLevel level, BlockPos origin, CompoundTag entry,
                                           BlockState bs, GameStateSavedData state) {
        BlockPos bp = origin.offset(entry.getByte("dx"), entry.getByte("dy"), entry.getByte("dz"));
        if (bs.is(ModBlocks.TRAIN_HEADLIGHT.get())) {
            bs = bs.setValue(ToggleLampBlock.LIT, state.isHeadlightsOn());
        } else if (bs.is(ModBlocks.CAB_LAMP.get())) {
            bs = bs.setValue(ToggleLampBlock.LIT, state.isCabLightOn());
        } else if (bs.getBlock() instanceof DoorBlock) {
            bs = bs.setValue(DoorBlock.OPEN, state.isDoorsOpen());
        }
        level.setBlock(bp, bs, SILENT_FLAGS);
        if (entry.contains("nbt", Tag.TAG_COMPOUND)) {
            BlockEntity be = level.getBlockEntity(bp);
            if (be != null) {
                CompoundTag tag = entry.getCompound("nbt").copy();
                tag.putInt("x", bp.getX());
                tag.putInt("y", bp.getY());
                tag.putInt("z", bp.getZ());
                be.load(tag);
                be.setChanged();
            }
        }
    }

    /**
     * Advances the gliding {@link TrainContraptionEntity} by {@code deltaX} smoothly every server tick.
     */
    public static void advanceSmooth(ServerLevel level, GameStateSavedData state, double deltaX) {
        if (!state.isTrainAssembled() || state.getTrainOrigin() == null) return;
        double oldX = state.getExactTrainX();
        double newX = oldX + deltaX;
        int y = state.getTrainOrigin().getY();
        int z = state.getTrainOrigin().getZ();
        state.setExactTrainX(newX);

        int rounded = (int) Math.round(newX);
        BlockPos prevOrigin = state.getTrainOrigin();
        if (rounded != prevOrigin.getX()) {
            BlockPos nextOrigin = new BlockPos(rounded, y, z);
            state.setTrainOrigin(nextOrigin);
            state.updateDistanceFromOriginX(rounded);
            updatePlayerLinks(level, prevOrigin, nextOrigin);
        }

        TrainContraptionEntity entity = findEntity(level, state);
        if (entity == null) {
            // Re-spawn if somehow unloaded/discarded
            entity = new TrainContraptionEntity(level, newX, y, z);
            level.addFreshEntity(entity);
            state.setTrainEntityUuid(entity.getUUID());
            sendSnapshotToAll(level, state);
        } else {
            entity.setServerExactX(newX, y, z);
        }

        // Gently carry non-seated players standing on the train deck WITHOUT calling connection.teleport()!
        for (ServerPlayer sp : level.players()) {
            if (sp.isSpectator() || sp.isPassenger()) continue;
            if (isStandingOnDeck(sp, oldX, y, z)) {
                double px = sp.getX() + deltaX;
                double pz = sp.getZ();
                // Keep player inside solid walls unless stepping out an open side airlock door (dx in [-5.8, -4.2])
                double relX = px - newX;
                boolean inDoorway = state.isDoorsOpen() && relX >= -5.9D && relX <= -4.0D;
                if (!inDoorway && relX >= -9.0D && relX <= 8.5D) {
                    if (pz < z - 1.55D) pz = z - 1.55D;
                    if (pz > z + 2.55D) pz = z + 2.55D;
                }
                sp.setPos(px, Math.max(sp.getY(), y + 1.0D), pz);
                sp.resetFallDistance();
                sp.setOnGround(true);
            }
        }
    }

    public static boolean isStandingOnDeck(Entity entity, double trainX, double trainY, double trainZ) {
        double relX = entity.getX() - trainX;
        double relY = entity.getY() - trainY;
        double relZ = entity.getZ() - trainZ;
        return relX >= -15.4D && relX <= 10.4D
                && relY >= 0.4D && relY <= 4.2D
                && relZ >= -2.1D && relZ <= 3.1D;
    }

    /**
     * Routes virtual right-click interactions from {@link TrainInteractPacket} while gliding smoothly.
     */
    public static void handleVirtualInteract(ServerPlayer player, TrainInteractPacket.Target target, InteractionHand hand) {
        ServerLevel level = player.serverLevel();
        GameStateSavedData state = GameStateSavedData.get(level);
        if (!state.isTrainBuilt() || state.getTrainOrigin() == null) return;
        BlockPos origin = state.getTrainOrigin();

        switch (target) {
            case SEAT -> {
                TrainContraptionEntity entity = findEntity(level, state);
                if (entity != null && !player.isPassenger()) {
                    player.startRiding(entity, false);
                }
            }
            case SONAR -> {
                PlayerRole role = PlayerRoleCapability.getRole(player);
                if (role == PlayerRole.DIVER && !player.isCreative()) {
                    player.displayClientMessage(Component.literal("Консоль сонара доступна только Диспетчеру")
                            .withStyle(ChatFormatting.RED), true);
                    return;
                }
                SonarScanner.sendScanToDispatcher(level, player, false);
                ModNetwork.sendToPlayer(player, new OpenSonarScreenPacket());
                player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.55F, 1.35F);
            }
            case FIREBOX -> {
                ItemStack held = player.getItemInHand(hand);
                int val = BaseDriveBlock.getFuelValue(held);
                if (val > 0) {
                    int space = state.getWalkerMaxFuel() - state.getWalkerFuel();
                    if (space <= 0) {
                        player.displayClientMessage(Component.literal("🔥 Топка полна (" + state.getWalkerFuel() + "/" + state.getWalkerMaxFuel() + ")")
                                .withStyle(ChatFormatting.YELLOW), true);
                        return;
                    }
                    int count = player.isShiftKeyDown() ? Math.min(held.getCount(), Math.max(1, (space + val - 1) / val)) : 1;
                    int added = Math.min(space, count * val);
                    state.addFuel(added);
                    if (!player.getAbilities().instabuild) {
                        held.shrink(count);
                    }
                    level.playSound(null, player.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.55F, 1.2F);
                    player.displayClientMessage(Component.literal("⛽ +" + added + " | Топливо: " + state.getWalkerFuel() + "/" + state.getWalkerMaxFuel())
                            .withStyle(ChatFormatting.GOLD), true);
                    TrainPhysicsManager.syncTrainStateToAll(level, state);
                } else {
                    player.displayClientMessage(Component.literal("🔥 Топливо: " + state.getWalkerFuel() + "/" + state.getWalkerMaxFuel() + " (ПКМ брикетом/ячейкой)")
                            .withStyle(ChatFormatting.GOLD), true);
                }
            }
            case CASSETTE_DECK -> CassetteDeckBlock.handleInteraction(level, player, hand, player.blockPosition());
            case REPAIR_BOILER -> RepairNodeBlock.handleRepair(level, player, hand, RepairNodeType.BOILER, player.blockPosition());
            case REPAIR_BRAKES -> RepairNodeBlock.handleRepair(level, player, hand, RepairNodeType.BRAKES, player.blockPosition());
            case REPAIR_SONAR -> RepairNodeBlock.handleRepair(level, player, hand, RepairNodeType.SONAR, player.blockPosition());
            case UPGRADE_STATION -> UpgradeStationBlock.openForPlayer(level, player);
            case GUN_WORKBENCH -> com.deadreckoning.gun.GunWorkbenchBlock.openFor(player);
            case TETHER -> {
                BlockPos anchor = origin.offset(TrainBuilder.OFFSET_TETHER);
                IPlayerRoleData data = PlayerRoleCapability.get(player).orElse(null);
                if (data == null) return;
                if (data.getRole() == PlayerRole.DISPATCHER) {
                    TetherManager.triggerEmergencyWinch(level, anchor, player);
                } else if (data.getRole() == PlayerRole.DIVER) {
                    if (data.isTethered() && player.isShiftKeyDown()) {
                        TetherManager.manualDetach(player, data, level, anchor);
                    } else {
                        TetherManager.attachDiver(player, data, level, anchor);
                    }
                }
            }
            case STORAGE_HINT -> player.displayClientMessage(
                    Component.literal("📦 Остановите поезд для доступа к шкафам (или установите Valkyrien Skies 2)").withStyle(ChatFormatting.GRAY), true);
            case BOARD -> {
                double ex = state.getExactTrainX();
                double ty = origin.getY() + 1.15D;
                double tz = origin.getZ() + 0.5D;
                double targetX = Math.max(ex - 13.0D, Math.min(ex + 2.5D, player.getX()));
                player.teleportTo(level, targetX, ty, tz, player.getYRot(), player.getXRot());
                player.resetFallDistance();
                player.playNotifySound(SoundEvents.LADDER_STEP, SoundSource.BLOCKS, 0.8F, 1.0F);
                player.displayClientMessage(Component.literal("▸ Вы поднялись на борт DR-1047").withStyle(ChatFormatting.GREEN), true);
            }
        }
    }

    @Nullable
    public static TrainContraptionEntity findEntity(ServerLevel level, GameStateSavedData state) {
        UUID id = state.getTrainEntityUuid();
        if (id != null) {
            Entity e = level.getEntity(id);
            if (e instanceof TrainContraptionEntity t && t.isAlive()) {
                return t;
            }
        }
        for (Entity e : level.getAllEntities()) {
            if (e instanceof TrainContraptionEntity t && t.isAlive()) {
                state.setTrainEntityUuid(t.getUUID());
                return t;
            }
        }
        return null;
    }

    public static void sendSnapshotToPlayer(ServerLevel level, ServerPlayer player, GameStateSavedData state) {
        if (!state.isTrainAssembled()) {
            ModNetwork.sendToPlayer(player, new SyncTrainContraptionPacket(List.of()));
            return;
        }
        ModNetwork.sendToPlayer(player, new SyncTrainContraptionPacket(buildClientEntries(level, state)));
    }

    public static void sendSnapshotToAll(ServerLevel level, GameStateSavedData state) {
        ModNetwork.sendToLevel(level, new SyncTrainContraptionPacket(buildClientEntries(level, state)));
    }

    private static List<SyncTrainContraptionPacket.BlockEntry> buildClientEntries(ServerLevel level, GameStateSavedData state) {
        ListTag saved = state.getSavedTrainBlocks();
        List<SyncTrainContraptionPacket.BlockEntry> entries = new ArrayList<>(saved.size());
        var lookup = level.holderLookup(net.minecraft.core.registries.Registries.BLOCK);
        for (int i = 0; i < saved.size(); i++) {
            CompoundTag e = saved.getCompound(i);
            BlockState bs = NbtUtils.readBlockState(lookup, e.getCompound("state"));
            entries.add(new SyncTrainContraptionPacket.BlockEntry(e.getByte("dx"), e.getByte("dy"), e.getByte("dz"), Block.getId(bs)));
        }
        return entries;
    }

    private static void updatePlayerLinks(ServerLevel level, BlockPos oldOrigin, BlockPos newOrigin) {
        BlockPos oldSonar = oldOrigin.offset(TrainBuilder.OFFSET_SONAR);
        BlockPos newSonar = newOrigin.offset(TrainBuilder.OFFSET_SONAR);
        BlockPos oldAnchor = oldOrigin.offset(TrainBuilder.OFFSET_TETHER);
        BlockPos newAnchor = newOrigin.offset(TrainBuilder.OFFSET_TETHER);
        BlockPos newDispSpawn = newOrigin.offset(TrainBuilder.OFFSET_DISPATCHER_SPAWN);
        BlockPos newDiverSpawn = newOrigin.offset(TrainBuilder.OFFSET_DIVER_SPAWN);

        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            IPlayerRoleData data = PlayerRoleCapability.get(player).orElse(null);
            if (data == null) continue;
            boolean changed = false;
            if (oldSonar.equals(data.getLinkedSonarPos())) {
                data.setLinkedSonarPos(newSonar);
                changed = true;
            }
            if (data.isTethered() && oldAnchor.equals(data.getTetherPos())
                    && level.dimension().equals(data.getTetherDimension())) {
                data.attachTether(newAnchor, level.dimension());
                changed = true;
            }
            if (data.getRole() == PlayerRole.DISPATCHER && level.dimension().equals(player.level().dimension())) {
                player.setRespawnPosition(level.dimension(), newDispSpawn, -90.0F, true, false);
            } else if (data.getRole() == PlayerRole.DIVER && level.dimension().equals(player.level().dimension())) {
                player.setRespawnPosition(level.dimension(), newDiverSpawn, -90.0F, true, false);
            }
            if (changed) {
                PlayerRoleCapability.sync(player);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            ServerLevel sl = sp.serverLevel();
            GameStateSavedData state = GameStateSavedData.get(sl);
            if (state.isTrainAssembled()) {
                sendSnapshotToPlayer(sl, sp, state);
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        for (ServerLevel sl : event.getServer().getAllLevels()) {
            GameStateSavedData state = GameStateSavedData.get(sl);
            if (state.isTrainAssembled()) {
                state.setThrottle(0);
                state.setVelocityBps(0.0F);
                disassemble(sl, state);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerTickPreventFall(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER) return;
        if (!(event.player instanceof ServerPlayer sp) || sp.isSpectator()) return;
        GameStateSavedData state = GameStateSavedData.get(sp.serverLevel());
        if (state.isTrainAssembled() && state.getTrainOrigin() != null) {
            if (sp.getVehicle() instanceof TrainContraptionEntity
                    || isStandingOnDeck(sp, state.getExactTrainX(), state.getTrainOrigin().getY(), state.getTrainOrigin().getZ())) {
                sp.resetFallDistance();
            }
        }
    }
}
