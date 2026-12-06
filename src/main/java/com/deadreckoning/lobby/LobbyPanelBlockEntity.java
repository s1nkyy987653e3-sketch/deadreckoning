package com.deadreckoning.lobby;

import com.deadreckoning.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

public class LobbyPanelBlockEntity extends BlockEntity {
    private static final String TAG_PANEL_TYPE = "PanelType";
    private LobbyPanelType panelType = LobbyPanelType.OPEN_MENU;

    public LobbyPanelBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.LOBBY_PANEL.get(), pos, state);
    }

    public LobbyPanelType getPanelType() {
        return panelType;
    }

    public void setPanelType(LobbyPanelType type) {
        this.panelType = type != null ? type : LobbyPanelType.OPEN_MENU;
        setChanged();
        if (this.level != null && !this.level.isClientSide) {
            BlockState s = getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, s, s, Block.UPDATE_ALL);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putString(TAG_PANEL_TYPE, panelType.getSerializedName());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_PANEL_TYPE)) {
            this.panelType = LobbyPanelType.byName(tag.getString(TAG_PANEL_TYPE));
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        saveAdditional(tag);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt) {
        CompoundTag tag = pkt.getTag();
        if (tag != null) {
            load(tag);
        }
    }

    @Override
    public AABB getRenderBoundingBox() {
        // Large enough for wide glowing START / RULES / INFO / BANNER displays
        return new AABB(this.worldPosition).inflate(3.0D);
    }
}
