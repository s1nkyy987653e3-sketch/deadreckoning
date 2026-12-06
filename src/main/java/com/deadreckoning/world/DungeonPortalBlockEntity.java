package com.deadreckoning.world;

import com.deadreckoning.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class DungeonPortalBlockEntity extends BlockEntity {
    private int dungeonId = 0;
    private int dungeonTypeIndex = 0;
    private boolean exitPortal = false;
    private boolean built = false;
    private boolean large = false;
    private BlockPos returnPos = BlockPos.ZERO;
    private int threatTier = 1;

    public DungeonPortalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DUNGEON_PORTAL.get(), pos, state);
    }

    public void configureEntrance(int dungeonId, DungeonType type, int threatTier) {
        configureEntrance(dungeonId, type, threatTier, false);
    }

    public void configureEntrance(int dungeonId, DungeonType type, int threatTier, boolean large) {
        this.dungeonId = dungeonId;
        this.dungeonTypeIndex = type.getIndex();
        this.exitPortal = false;
        this.threatTier = Math.max(1, threatTier);
        this.large = large;
        setChanged();
    }

    public void configureExit(int dungeonId, DungeonType type, BlockPos returnPos) {
        this.dungeonId = dungeonId;
        this.dungeonTypeIndex = type.getIndex();
        this.exitPortal = true;
        this.built = true;
        this.returnPos = returnPos.immutable();
        setChanged();
    }

    public int getDungeonId() { return dungeonId; }
    public DungeonType getDungeonType() { return DungeonType.byIndex(dungeonTypeIndex); }
    public boolean isExitPortal() { return exitPortal; }
    public boolean isBuilt() { return built; }
    public void setBuilt(boolean built) { this.built = built; setChanged(); }
    public boolean isLarge() { return large; }
    public BlockPos getReturnPos() { return returnPos; }
    public int getThreatTier() { return threatTier; }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("DungeonId", dungeonId);
        tag.putInt("DungeonType", dungeonTypeIndex);
        tag.putBoolean("ExitPortal", exitPortal);
        tag.putBoolean("Built", built);
        tag.putBoolean("Large", large);
        tag.putInt("ThreatTier", threatTier);
        tag.putInt("RetX", returnPos.getX());
        tag.putInt("RetY", returnPos.getY());
        tag.putInt("RetZ", returnPos.getZ());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.dungeonId = tag.getInt("DungeonId");
        this.dungeonTypeIndex = tag.getInt("DungeonType");
        this.exitPortal = tag.getBoolean("ExitPortal");
        this.built = tag.getBoolean("Built");
        this.large = tag.getBoolean("Large");
        this.threatTier = Math.max(1, tag.getInt("ThreatTier"));
        this.returnPos = new BlockPos(tag.getInt("RetX"), tag.getInt("RetY"), tag.getInt("RetZ"));
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
