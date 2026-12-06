package com.deadreckoning.client;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.lobby.LobbyBuilder;
import com.deadreckoning.registry.ModWorldGen;
import com.deadreckoning.train.SeatEntity;
import com.mojang.blaze3d.shaders.FogShape;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Adds cinematic moody atmosphere matching the Abyssal Rail aesthetic:
 * <ul>
 *   <li>Dark crimson-charcoal cathedral mist inside the Start Lobby.</li>
 *   <li>Cold slate-blue industrial canyon mist along the elevated railway viaduct.</li>
 *   <li>Eerie pulsing purple-red terror fog as the Void Wall approaches within 55m.</li>
 *   <li>Subtle realistic steel rail-clack camera sway when driving the moving locomotive.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = DeadReckoningMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class AtmosphereClientHandler {
    private AtmosphereClientHandler() {
    }

    private static boolean isInAbyssAtmosphere(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            return false;
        }
        return mc.level.dimension().equals(ModWorldGen.ABYSS_CANYON_LEVEL)
                || ClientTrainState.isTrainBuilt()
                || LobbyBuilder.isInsideLobby(mc.player.blockPosition());
    }

    @SubscribeEvent
    public static void onComputeFogColor(ViewportEvent.ComputeFogColor event) {
        Minecraft mc = Minecraft.getInstance();
        if (!isInAbyssAtmosphere(mc)) {
            return;
        }

        BlockPos pos = mc.player.blockPosition();
        if (LobbyBuilder.isInsideLobby(pos)) {
            // Moody wet deepslate cathedral fog with faint crimson redstone tint
            event.setRed(0.08F);
            event.setGreen(0.045F);
            event.setBlue(0.055F);
            return;
        }

        // Base cold slate-blue abyssal canyon mist (Photo #2 sky/fog palette)
        float r = 0.13F;
        float g = 0.165F;
        float b = 0.215F;

        // Subtle warm orange lava underglow when player looks/walks onto the left (-Z) cavern wall
        if (mc.player.getZ() < -8.0D) {
            float lavaMix = Mth.clamp((float) ((-mc.player.getZ() - 8.0D) / 14.0D), 0.0F, 0.45F);
            r = Mth.lerp(lavaMix, r, 0.36F);
            g = Mth.lerp(lavaMix, g, 0.14F);
            b = Mth.lerp(lavaMix, b, 0.08F);
        }

        // Eerie dark purple-crimson dread tint when Void Wall closes within 55m
        if (ClientTrainState.isWallActive() && ClientTrainState.getWallDistance() < 55.0F) {
            float threat = Mth.clamp(1.0F - (ClientTrainState.getWallDistance() / 55.0F), 0.0F, 1.0F);
            float pulse = 0.85F + 0.15F * Mth.sin((System.currentTimeMillis() % 4000L) * 0.008F);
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
        if (!isInAbyssAtmosphere(mc)) {
            return;
        }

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
        if (ClientTrainState.isWallActive() && ClientTrainState.getWallDistance() < 40.0F) {
            float threat = Mth.clamp(1.0F - (ClientTrainState.getWallDistance() / 40.0F), 0.0F, 1.0F);
            far = Mth.lerp(threat, far, 42.0F);
            near = Mth.lerp(threat, near, 6.0F);
        }
        event.setNearPlaneDistance(near);
        event.setFarPlaneDistance(far);
        event.setFogShape(FogShape.CYLINDER);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !ClientTrainState.isTrainBuilt()) {
            return;
        }
        float speed = Math.abs(ClientTrainState.getVelocityBps());
        if (speed < 0.15F) {
            return;
        }
        boolean seated = mc.player.getVehicle() instanceof SeatEntity;
        if (!seated) {
            return;
        }
        // Gentle subtle cab sway while driving (kept smooth so gauges & horizon stay steady)
        double t = System.currentTimeMillis() * 0.001D;
        float amp = Mth.clamp(speed / 5.0F, 0.0F, 1.0F);
        float roll = (float) Math.sin(t * (2.2D + speed * 0.45D)) * 0.14F * amp;
        float pitchBump = (float) Math.sin(t * (4.4D + speed * 0.9D)) * 0.05F * amp;
        event.setRoll(event.getRoll() + roll);
        event.setPitch(event.getPitch() + pitchBump);
    }
}
