package com.deadreckoning.client;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.compat.ValkyrienCompat;
import com.deadreckoning.world.DungeonManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/**
 * Renders the **Void Wall** as a colossal, ominous, multi-layered 3D dimensional barrier
 * stretching across the entire Abyssal Canyon sky & chasm — replacing sparse floating particles
 * with a true towering opaque obsidian-void core, rippling translucent violet-crimson plasma curtain,
 * crackling vertical fracture bolts, glowing viaduct impact seam, and rolling forward mist apron.
 * <p>
 * Uses vanilla {@code GameRenderer.getPositionColorShader()} so it renders cleanly both in vanilla
 * and under Oculus / Iris / Embeddium shaders!
 */
@Mod.EventBusSubscriber(modid = DeadReckoningMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class VoidWallRenderer {
    private static final float MIN_Y = -4.0F;
    private static final float MAX_Y = 230.0F;
    private static final float HALF_SPAN_Z = 156.0F;
    private static final int SEGMENTS_Z = 28;
    private static final int SEGMENTS_Y = 18;

    private static double lastSyncedWallX = Double.NaN;
    private static long lastSyncMs = 0L;

    private VoidWallRenderer() {
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        if (!ClientTrainState.isWallActive() && !ClientTrainState.isWallArmed()) {
            lastSyncedWallX = Double.NaN;
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        Vec3 cam = event.getCamera().getPosition();
        Vec3 worldPlayer = ValkyrienCompat.toWorldPos(mc.level, mc.player.position());
        // Hide inside sealed subterranean dungeons far out at z >= 2500
        if (DungeonManager.isInsideDungeon(worldPlayer)) return;

        float wallDist = ClientTrainState.getWallDistance();
        if (wallDist > 500.0F) return;
        double rawWallX = ClientTrainState.getExactTrainX() - wallDist;
        long now = System.currentTimeMillis();
        if (Double.isNaN(lastSyncedWallX) || Math.abs(rawWallX - lastSyncedWallX) > 0.0005D) {
            lastSyncedWallX = rawWallX;
            lastSyncMs = now;
        }
        float dtSec = Mth.clamp((now - lastSyncMs) / 1000.0F, 0.0F, 0.5F);
        double smoothWallX = lastSyncedWallX + (ClientTrainState.isWallActive() ? ClientTrainState.getWallSpeedBps() * dtSec : 0.0D);

        // Skip only if absurdly far out of view range
        if (Math.abs(cam.x - smoothWallX) > 340.0D) return;

        float t = (now % 600_000L) / 1000.0F;
        float centerZ = (float) cam.z;
        float z0 = centerZ - HALF_SPAN_Z;
        float z1 = centerZ + HALF_SPAN_Z;

        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f mat = pose.last().pose();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        Tesselator tess = Tesselator.getInstance();
        BufferBuilder buf = tess.getBuilder();

        // ── LAYER 1: Pitch-black opaque abyss core blocking all light behind the wall ──
        float coreX = (float) (smoothWallX - 2.4D);
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        quadYZ(buf, mat, coreX, MIN_Y, MAX_Y, z0, z1, 0.025F, 0.008F, 0.045F, 0.96F);
        // Dark trailing roof cap behind the wall if looking slightly upward near it
        quadXYBack(buf, mat, coreX - 48.0F, coreX, MAX_Y, z0, z1, 0.02F, 0.006F, 0.04F, 0.90F);
        tess.end();

        // ── LAYER 2: Rippling dimensional violet-indigo plasma curtain ──
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        float dz = (z1 - z0) / SEGMENTS_Z;
        float dy = (MAX_Y - MIN_Y) / SEGMENTS_Y;
        for (int iz = 0; iz < SEGMENTS_Z; iz++) {
            float za = z0 + iz * dz;
            float zb = za + dz;
            for (int iy = 0; iy < SEGMENTS_Y; iy++) {
                float ya = MIN_Y + iy * dy;
                float yb = ya + dy;

                float xa = (float) smoothWallX + waveOffset(ya, za, t);
                float xb = (float) smoothWallX + waveOffset(ya, zb, t);
                float xc = (float) smoothWallX + waveOffset(yb, zb, t);
                float xd = (float) smoothWallX + waveOffset(yb, za, t);

                float midY = (ya + yb) * 0.5F;
                float midZ = (za + zb) * 0.5F;

                float band = 0.5F + 0.5F * Mth.sin(midY * 0.14F - t * 2.3F + Mth.cos(midZ * 0.09F + t * 0.8F) * 1.8F);
                float rift = 0.5F + 0.5F * Mth.sin(midZ * 0.27F + t * 1.4F + Mth.sin(midY * 0.08F - t) * 2.0F);
                float energy = band * 0.55F + rift * 0.45F;

                // Brighter crimson-magenta glow near the viaduct height (y = 64..74) and lava abyss floor!
                float deckBoost = Math.max(0.0F, 1.0F - Math.abs(midY - 67.0F) / 22.0F);
                float lavaBoost = Math.max(0.0F, 1.0F - Math.abs(midY - 12.0F) / 20.0F);

                float r = Mth.clamp(0.16F + energy * 0.44F + deckBoost * 0.30F + lavaBoost * 0.24F, 0.0F, 1.0F);
                float g = Mth.clamp(0.02F + energy * 0.09F + deckBoost * 0.06F, 0.0F, 1.0F);
                float b = Mth.clamp(0.28F + energy * 0.54F + deckBoost * 0.14F, 0.0F, 1.0F);
                float a = Mth.clamp(0.46F + energy * 0.34F + deckBoost * 0.12F, 0.0F, 0.90F);

                buf.vertex(mat, xa, ya, za).color(r, g, b, a).endVertex();
                buf.vertex(mat, xb, ya, zb).color(r, g, b, a).endVertex();
                buf.vertex(mat, xc, yb, zb).color(r, g, b, a).endVertex();
                buf.vertex(mat, xd, yb, za).color(r, g, b, a).endVertex();
            }
        }
        tess.end();

        // ── LAYER 3: Additive glowing vertical rift veins, lightning arcs & viaduct impact seam ──
        RenderSystem.blendFunc(
                com.mojang.blaze3d.platform.GlStateManager.SourceFactor.SRC_ALPHA,
                com.mojang.blaze3d.platform.GlStateManager.DestFactor.ONE
        );
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        // Tall incandescent fracture pillars drifting along the face of the wall
        for (int i = 0; i < 18; i++) {
            float seed = i * 37.13F;
            float zBase = Mth.floor((centerZ - 110.0F) / 14.0F) * 14.0F + i * 14.0F + Mth.sin(t * 0.45F + seed) * 5.0F;
            float pulse = 0.35F + 0.65F * Math.max(0.0F, Mth.sin(t * (1.8F + (i % 4) * 0.55F) + seed));
            float halfW = 0.45F + pulse * 0.95F;
            boolean crimson = (i % 3 == 0);
            float rr = crimson ? 0.95F : 0.68F;
            float gg = crimson ? 0.18F : 0.22F;
            float bb = crimson ? 0.42F : 1.00F;
            float aa = 0.22F * pulse;

            for (int sy = 0; sy < 10; sy++) {
                float ya = MIN_Y + sy * ((MAX_Y - MIN_Y) / 10.0F);
                float yb = ya + ((MAX_Y - MIN_Y) / 10.0F);
                float jagA = Mth.sin(sy * 1.9F + t * 4.0F + seed) * 1.6F;
                float jagB = Mth.sin((sy + 1) * 1.9F + t * 4.0F + seed) * 1.6F;
                float xa = (float) smoothWallX + 0.65F + waveOffset(ya, zBase + jagA, t);
                float xb = (float) smoothWallX + 0.65F + waveOffset(yb, zBase + jagB, t);

                buf.vertex(mat, xa, ya, zBase + jagA - halfW).color(rr, gg, bb, 0.0F).endVertex();
                buf.vertex(mat, xa, ya, zBase + jagA).color(rr, gg, bb, aa).endVertex();
                buf.vertex(mat, xb, yb, zBase + jagB).color(rr, gg, bb, aa).endVertex();
                buf.vertex(mat, xb, yb, zBase + jagB - halfW).color(rr, gg, bb, 0.0F).endVertex();

                buf.vertex(mat, xa, ya, zBase + jagA).color(rr, gg, bb, aa).endVertex();
                buf.vertex(mat, xa, ya, zBase + jagA + halfW).color(rr, gg, bb, 0.0F).endVertex();
                buf.vertex(mat, xb, yb, zBase + jagB + halfW).color(rr, gg, bb, 0.0F).endVertex();
                buf.vertex(mat, xb, yb, zBase + jagB).color(rr, gg, bb, aa).endVertex();
            }
        }

        // Intense horizontal glowing breach band cutting across the railway viaduct deck (y = 63..74)!
        float wx = (float) smoothWallX + 0.85F;
        float seamPulse = 0.65F + 0.35F * Mth.sin(t * 5.2F);
        buf.vertex(mat, wx, 64.2F, -9.0F).color(1.0F, 0.22F, 0.68F, 0.55F * seamPulse).endVertex();
        buf.vertex(mat, wx, 64.2F, 9.0F).color(1.0F, 0.22F, 0.68F, 0.55F * seamPulse).endVertex();
        buf.vertex(mat, wx, 73.5F, 9.0F).color(0.55F, 0.12F, 0.95F, 0.0F).endVertex();
        buf.vertex(mat, wx, 73.5F, -9.0F).color(0.55F, 0.12F, 0.95F, 0.0F).endVertex();

        // Volumetric forward mist/fog sheets radiating +12 blocks east (+X) toward the train
        for (int layer = 1; layer <= 5; layer++) {
            float fx = (float) smoothWallX + layer * 2.4F;
            float fa = (0.14F - layer * 0.023F) * (0.85F + 0.15F * Mth.sin(t * 2.1F - layer));
            quadYZ(buf, mat, fx, MIN_Y, MAX_Y, z0, z1, 0.42F, 0.07F, 0.58F, Math.max(0.01F, fa));
        }

        // Glowing creeping energy apron skimming forward across the viaduct stone deck (+14m ahead!)
        float deckY = 65.18F;
        buf.vertex(mat, (float) smoothWallX, deckY, -4.5F).color(0.85F, 0.15F, 0.95F, 0.48F * seamPulse).endVertex();
        buf.vertex(mat, (float) smoothWallX, deckY, 4.5F).color(0.85F, 0.15F, 0.95F, 0.48F * seamPulse).endVertex();
        buf.vertex(mat, (float) smoothWallX + 14.0F, deckY, 4.5F).color(0.45F, 0.05F, 0.65F, 0.0F).endVertex();
        buf.vertex(mat, (float) smoothWallX + 14.0F, deckY, -4.5F).color(0.45F, 0.05F, 0.65F, 0.0F).endVertex();

        tess.end();

        RenderSystem.defaultBlendFunc();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
        pose.popPose();
    }

    private static float waveOffset(float y, float z, float t) {
        return Mth.sin(y * 0.09F - t * 1.9F) * 0.85F
                + Mth.cos(z * 0.11F + t * 1.3F) * 0.95F
                + Mth.sin((y + z) * 0.05F + t * 2.6F) * 0.45F;
    }

    private static void quadYZ(BufferBuilder buf, Matrix4f mat, float x,
                               float y0, float y1, float z0, float z1,
                               float r, float g, float b, float a) {
        buf.vertex(mat, x, y0, z0).color(r, g, b, a).endVertex();
        buf.vertex(mat, x, y0, z1).color(r, g, b, a).endVertex();
        buf.vertex(mat, x, y1, z1).color(r, g, b, a).endVertex();
        buf.vertex(mat, x, y1, z0).color(r, g, b, a).endVertex();
    }

    private static void quadXYBack(BufferBuilder buf, Matrix4f mat, float x0, float x1, float y,
                                   float z0, float z1, float r, float g, float b, float a) {
        buf.vertex(mat, x0, y, z0).color(r, g, b, a).endVertex();
        buf.vertex(mat, x1, y, z0).color(r, g, b, a).endVertex();
        buf.vertex(mat, x1, y, z1).color(r, g, b, a).endVertex();
        buf.vertex(mat, x0, y, z1).color(r, g, b, a).endVertex();
    }
}
