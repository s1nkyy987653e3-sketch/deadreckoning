package com.deadreckoning.client;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.lobby.LobbyBuilder;
import com.deadreckoning.registry.ModWorldGen;
import com.deadreckoning.train.SeatEntity;
import com.deadreckoning.train.TrainContraptionEntity;
import com.deadreckoning.world.CanyonAnomalyType;
import com.mojang.blaze3d.shaders.FogShape;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Adds cinematic moody atmosphere & dynamic anomaly weather fog palettes:
 * <ul>
 *   <li>Cold slate-blue industrial canyon mist along the elevated railway viaduct.</li>
 *   <li>{@link CanyonAnomalyType#ASH_STORM}: thick dusty ochre ash fog with sharply reduced visibility.</li>
 *   <li>{@link CanyonAnomalyType#LAVA_SURGE}: smoldering crimson-orange magma glow rising from below.</li>
 *   <li>{@link CanyonAnomalyType#VOID_ECHO}: eerie pulsing deep-violet acoustic dread haze.</li>
 *   <li>Ultra-smooth micro cab sway while seated aboard the gliding DR-1047 contraption.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = DeadReckoningMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class AtmosphereClientHandler {
    private AtmosphereClientHandler() {
    }

    private static boolean isInAbyssAtmosphere(Minecraft mc) {
        if (mc.level == null || mc.player == null) return false;
        return mc.level.dimension().equals(ModWorldGen.ABYSS_CANYON_LEVEL)
                || ClientTrainState.isTrainBuilt()
                || LobbyBuilder.isInsideLobby(mc.player.blockPosition());
    }

    @SubscribeEvent
    public static void onComputeFogColor(ViewportEvent.ComputeFogColor event) {
        Minecraft mc = Minecraft.getInstance();
        if (!isInAbyssAtmosphere(mc)) return;

        BlockPos pos = mc.player.blockPosition();
        if (LobbyBuilder.isInsideLobby(pos)) {
            event.setRed(0.08F);
            event.setGreen(0.045F);
            event.setBlue(0.055F);
            return;
        }

        float r = 0.13F;
        float g = 0.165F;
        float b = 0.215F;

        if (mc.player.getZ() < -8.0D) {
            float lavaMix = Mth.clamp((float) ((-mc.player.getZ() - 8.0D) / 14.0D), 0.0F, 0.45F);
            r = Mth.lerp(lavaMix, r, 0.36F);
            g = Mth.lerp(lavaMix, g, 0.14F);
            b = Mth.lerp(lavaMix, b, 0.08F);
        }

        // Dynamic anomaly weather palettes!
        CanyonAnomalyType anomaly = ClientTrainState.getAnomalyType();
        float pulse = 0.85F + 0.15F * Mth.sin((System.currentTimeMillis() % 4000L) * 0.008F);
        if (anomaly == CanyonAnomalyType.ASH_STORM) {
            r = Mth.lerp(0.65F, r, 0.34F);
            g = Mth.lerp(0.65F, g, 0.29F);
            b = Mth.lerp(0.65F, b, 0.23F);
        } else if (anomaly == CanyonAnomalyType.LAVA_SURGE) {
            r = Mth.lerp(0.62F, r, 0.48F * pulse);
            g = Mth.lerp(0.62F, g, 0.16F);
            b = Mth.lerp(0.62F, b, 0.06F);
        } else if (anomaly == CanyonAnomalyType.VOID_ECHO) {
            r = Mth.lerp(0.68F, r, 0.20F * pulse);
            g = Mth.lerp(0.68F, g, 0.07F);
            b = Mth.lerp(0.68F, b, 0.32F * pulse);
        }

        if (ClientTrainState.isWallActive() && ClientTrainState.getWallDistance() < 55.0F) {
            float threat = Mth.clamp(1.0F - (ClientTrainState.getWallDistance() / 55.0F), 0.0F, 1.0F);
            r = Mth.lerp(threat * 0.72F, r, 0.34F * pulse);
            g = Mth.lerp(threat * 0.72F, g, 0.04F);
            b = Mth.lerp(threat * 0.72F, b, 0.22F * pulse);
        }

        event.setRed(r);
        event.setGreen(g);
        event.setBlue(b);
    }

    @SubscribeEvent
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        Minecraft mc = Minecraft.getInstance();
        if (!isInAbyssAtmosphere(mc)) return;

        BlockPos pos = mc.player.blockPosition();
        if (LobbyBuilder.isInsideLobby(pos)) {
            event.setNearPlaneDistance(5.0F);
            event.setFarPlaneDistance(36.0F);
            event.setFogShape(FogShape.SPHERE);
            event.setCanceled(true);
            return;
        }

        float far = Math.min(event.getFarPlaneDistance(), 118.0F);
        float near = 16.0F;

        CanyonAnomalyType anomaly = ClientTrainState.getAnomalyType();
        if (anomaly == CanyonAnomalyType.ASH_STORM) {
            far = Math.min(far, 44.0F);
            near = 5.0F;
        } else if (anomaly == CanyonAnomalyType.LAVA_SURGE) {
            far = Math.min(far, 68.0F);
            near = 9.0F;
        } else if (anomaly == CanyonAnomalyType.VOID_ECHO) {
            far = Math.min(far, 54.0F);
            near = 7.0F;
        }

        if (ClientTrainState.isWallActive() && ClientTrainState.getWallDistance() < 40.0F) {
            float threat = Mth.clamp(1.0F - (ClientTrainState.getWallDistance() / 40.0F), 0.0F, 1.0F);
            far = Mth.lerp(threat, far, 40.0F);
            near = Mth.lerp(threat, near, 5.5F);
        }
        event.setNearPlaneDistance(near);
        event.setFarPlaneDistance(far);
        event.setFogShape(FogShape.CYLINDER);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !ClientTrainState.isTrainBuilt()) return;
        float speed = Math.abs(ClientTrainState.getVelocityBps());
        if (speed < 0.25F) return;
        boolean seated = mc.player.getVehicle() instanceof SeatEntity
                || mc.player.getVehicle() instanceof TrainContraptionEntity;
        if (!seated) return;

        double t = System.currentTimeMillis() * 0.001D;
        float amp = Mth.clamp(speed / 5.5F, 0.0F, 1.0F);
        float roll = (float) Math.sin(t * (2.1D + speed * 0.35D)) * 0.09F * amp;
        event.setRoll(event.getRoll() + roll);
    }
}
