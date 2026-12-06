package com.deadreckoning.network;

import com.deadreckoning.client.ClientPacketHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * S2C packet launching the full-screen illustrated & voiced Ending Lore Cutscene mini-film
 * when the crew reaches the Finish Terminal (or manually via {@code /dr_ending}).
 */
public class PlayEndingCutscenePacket {
    private final int distanceMeters;
    private final int targetMeters;
    private final String difficultyLabel;
    private final int crewCount;

    public PlayEndingCutscenePacket(int distanceMeters, int targetMeters, String difficultyLabel, int crewCount) {
        this.distanceMeters = distanceMeters;
        this.targetMeters = targetMeters;
        this.difficultyLabel = difficultyLabel == null ? "ЭКСПЕДИЦИЯ" : difficultyLabel;
        this.crewCount = Math.max(1, crewCount);
    }

    public int getDistanceMeters() { return distanceMeters; }
    public int getTargetMeters() { return targetMeters; }
    public String getDifficultyLabel() { return difficultyLabel; }
    public int getCrewCount() { return crewCount; }

    public static void encode(PlayEndingCutscenePacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.distanceMeters);
        buf.writeVarInt(msg.targetMeters);
        buf.writeUtf(msg.difficultyLabel, 64);
        buf.writeVarInt(msg.crewCount);
    }

    public static PlayEndingCutscenePacket decode(FriendlyByteBuf buf) {
        return new PlayEndingCutscenePacket(
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readUtf(64),
                buf.readVarInt()
        );
    }

    public static void handle(PlayEndingCutscenePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientPacketHandlers.startEndingCutscene(msg)));
        ctx.setPacketHandled(true);
    }
}
