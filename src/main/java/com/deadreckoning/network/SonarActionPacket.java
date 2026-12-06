package com.deadreckoning.network;

import com.deadreckoning.role.PlayerRole;
import com.deadreckoning.role.PlayerRoleCapability;
import com.deadreckoning.sonar.SonarScanner;
import com.deadreckoning.tether.TetherManager;
import com.deadreckoning.train.TrainBuilder;
import com.deadreckoning.train.TrainPhysicsManager;
import com.deadreckoning.world.GameStateSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * C2S interactive button actions dispatched from the CRT Sonar Console GUI.
 */
public class SonarActionPacket {
    private final Action action;

    public SonarActionPacket(Action action) {
        this.action = action;
    }

    public static void encode(SonarActionPacket msg, FriendlyByteBuf buf) {
        buf.writeEnum(msg.action);
    }

    public static SonarActionPacket decode(FriendlyByteBuf buf) {
        return new SonarActionPacket(buf.readEnum(Action.class));
    }

    public static void handle(SonarActionPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sender = ctx.getSender();
            if (sender == null) {
                return;
            }
            PlayerRole role = PlayerRoleCapability.getRole(sender);
            if (role == PlayerRole.DIVER && !sender.isCreative()) {
                return;
            }
            ServerLevel level = sender.serverLevel();
            GameStateSavedData state = GameStateSavedData.get(level);
            BlockPos origin = state.getTrainOrigin();

            switch (msg.action) {
                case PING -> {
                    state.setRadarPingTicks(40);
                    sender.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.55F, 1.45F);
                    SonarScanner.sendScanToDispatcher(level, sender, false);
                }
                case WINCH -> {
                    if (origin != null) {
                        TetherManager.triggerEmergencyWinch(level, origin.offset(TrainBuilder.OFFSET_TETHER), sender);
                    }
                }
                case TOGGLE_DOORS -> {
                    if (origin != null) {
                        TrainPhysicsManager.handleCabControl(sender, origin.offset(TrainBuilder.OFFSET_CONTROLS),
                                CabControlPacket.ControlTarget.SW_DOORS, 0);
                    }
                }
                case HORN -> {
                    if (origin != null) {
                        TrainPhysicsManager.handleCabControl(sender, origin.offset(TrainBuilder.OFFSET_CONTROLS),
                                CabControlPacket.ControlTarget.SW_HORN, 0);
                    }
                }
            }
        });
        ctx.setPacketHandled(true);
    }

    public enum Action {
        PING,
        WINCH,
        TOGGLE_DOORS,
        HORN
    }
}
