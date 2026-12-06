package com.deadreckoning.client;

import com.deadreckoning.train.CabGaugesBlock;
import com.deadreckoning.train.CabGaugesBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

/**
 * Renders the 3D backlit analog gauge cluster (SPEED km/h, TRACTION kN, BRAKE PRESS BAR)
 * using crisp 128x128 dial textures + live smoothly rotating red 3D needles, a 7-LED status
 * indicator tower (PWR/BRK/SIG/DOOR/FUEL/WALL/ALARM), and two animated 3D windshield wipers
 * sweeping across the panoramic locomotive front glass!
 */
public class CabGaugesRenderer implements BlockEntityRenderer<CabGaugesBlockEntity> {
    private final Font font;

    public CabGaugesRenderer(BlockEntityRendererProvider.Context ctx) {
        this.font = ctx.getFont();
    }

    @Override
    public void render(CabGaugesBlockEntity be, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        ClientTrainState.stepAnimation();

        Direction facing = be.getBlockState().getValue(CabGaugesBlock.FACING);
        long now = System.currentTimeMillis();
        boolean blinkFast = ((now / 280L) & 1L) == 0L;

        float speedKmh = Mth.clamp(ClientTrainState.getSmoothSpeedKmh(), 0.0F, 160.0F);
        float tractionKn = Mth.clamp(ClientTrainState.getSmoothTractionKn(), 0.0F, 220.0F);
        float brakeBar = Mth.clamp(ClientTrainState.getSmoothBrakeBar(), 0.0F, 10.0F);

        pose.pushPose();
        Render3DUtil.orientToFacing(pose, facing);

        VertexConsumer white = Render3DUtil.solidWhite(buffers);

        // Wide heavy steel instrument hood spanning cleanly across [-0.68, +0.68]
        pose.pushPose();
        pose.translate(0.0F, 0.56F, 0.02F);
        pose.mulPose(Axis.XP.rotationDegrees(-18.0F)); // Tilted gently upward toward seated driver's eyes!

        // Outer beveled metal binnacle housing
        Render3DUtil.drawBox(pose, white, -0.70F, -0.14F, -0.26F, 0.70F, 0.44F, 0.16F, 0xFF1A1E24, packedLight);
        // Dark anti-glare top brow overhang (matches Photo #1 dashboard hood!)
        Render3DUtil.drawBox(pose, white, -0.72F, 0.41F, -0.26F, 0.72F, 0.48F, 0.24F, 0xFF13161B, packedLight);
        // Recessed matte charcoal inner faceplate
        Render3DUtil.drawQuadZ(pose, white, -0.66F, -0.10F, 0.66F, 0.40F, 0.164F, 0xFF0D1014, packedLight);

        // ── 3 Backlit Analog Dials (128x128 high-res textures) ──
        float dialSize = 0.34F;
        float dialY0 = 0.01F;
        float dialY1 = dialY0 + dialSize;
        float[] dialCenters = {-0.46F, -0.09F, 0.28F};

        drawDial(pose, buffers, Render3DUtil.GAUGE_SPEED, dialCenters[0], dialY0, dialY1, dialSize,
                Mth.lerp(speedKmh / 160.0F, -128.0F, 128.0F), 0xFFFF2B22);
        drawDial(pose, buffers, Render3DUtil.GAUGE_TRACTION, dialCenters[1], dialY0, dialY1, dialSize,
                Mth.lerp(tractionKn / 220.0F, -128.0F, 128.0F), 0xFFFF6A22);
        drawDial(pose, buffers, Render3DUtil.GAUGE_BRAKE, dialCenters[2], dialY0, dialY1, dialSize,
                Mth.lerp(brakeBar / 10.0F, -128.0F, 128.0F), 0xFFFF2B22);

        // Re-fetch solid white buffer cleanly for bottom pills & LEDs
        drawGaugePill(pose, buffers, dialCenters[0], -0.075F, 0.23F, "SPEED", 0xFF1A4728, 0xFF5CFF8E);
        drawGaugePill(pose, buffers, dialCenters[1], -0.075F, 0.25F, "TRACTION", 0xFF443310, 0xFFFFCC55);
        drawGaugePill(pose, buffers, dialCenters[2], -0.075F, 0.26F, "BRAKE", 0xFF472512, 0xFFFFAA44);

        // Small amber accent studs flanking each pill
        VertexConsumer w2 = Render3DUtil.solidWhite(buffers);
        for (float dc : dialCenters) {
            Render3DUtil.drawQuadZ(pose, w2, dc - 0.155F, -0.064F, dc - 0.135F, -0.042F, 0.171F, 0xFFFFB844, Render3DUtil.FULL_BRIGHT);
            Render3DUtil.drawQuadZ(pose, w2, dc + 0.135F, -0.064F, dc + 0.155F, -0.042F, 0.171F, 0xFFFFB844, Render3DUtil.FULL_BRIGHT);
        }

        // ── Right-side 7-LED Status Tower (ATS/PWR, BRK, SIG, DOOR, FUEL, WALL, ALARM) ──
        float ledX = 0.49F;
        boolean lowFuel = ClientTrainState.getFuel() <= 45;
        boolean gateBlocked = ClientTrainState.getGateBlockedDist() > 0 && ClientTrainState.getGateBlockedDist() <= 45;
        boolean wallDanger = ClientTrainState.isWallActive() && ClientTrainState.getWallDistance() < 60.0F;

        String[] ledNames = {"PWR", "BRK", "SIG", "DOOR", "FUEL", "WALL", "ALRM"};
        int[] ledColors = {
                ClientTrainState.getFuel() > 0 ? 0xFF3BFF66 : 0xFF332222,
                ClientTrainState.getBrake() > 0 ? 0xFFFFB833 : 0xFF28422C,
                gateBlocked ? (blinkFast ? 0xFFFF2222 : 0xFF661111) : 0xFF3BFF66,
                ClientTrainState.isDoorsOpen() ? 0xFFFFCC33 : 0xFF2B4230,
                lowFuel ? (blinkFast ? 0xFFFF6622 : 0xFF552211) : 0xFF3BFF66,
                ClientTrainState.isWallActive() ? 0xFFFF3366 : (ClientTrainState.isWallArmed() ? 0xFFFFB833 : 0xFF2B2E36),
                (wallDanger || gateBlocked) && blinkFast ? 0xFFFF1A1A : 0xFF4A1414
        };

        for (int i = 0; i < ledNames.length; i++) {
            float ly = 0.34F - i * 0.064F;
            Render3DUtil.drawQuadZ(pose, Render3DUtil.solidWhite(buffers), ledX, ly - 0.02F, ledX + 0.036F, ly + 0.018F, 0.170F,
                    ledColors[i], Render3DUtil.FULL_BRIGHT);
        }
        for (int i = 0; i < ledNames.length; i++) {
            float ly = 0.34F - i * 0.064F;
            Render3DUtil.drawText3D(pose, buffers, font, ledNames[i], ledX + 0.048F, ly + 0.016F, 0.172F,
                    0.0046F, 0xFFC8D2DC, false, Render3DUtil.FULL_BRIGHT);
        }

        // Digital numeric speed micro-readout top-center above dials
        String readout = String.format("%03d km/h  |  %.0f kN  |  %.1f BAR",
                Math.round(speedKmh), tractionKn, brakeBar);
        Render3DUtil.drawText3D(pose, buffers, font, readout, -0.09F, 0.392F, 0.172F,
                0.0044F, 0xFFFFD88A, true, Render3DUtil.FULL_BRIGHT);

        pose.popPose(); // end tilted gauge hood

        // ── Animated 3D Windshield Wipers sweeping across front panoramic glass (Photo #1!) ──
        float wiperAngle = (float) Math.sin(ClientTrainState.getWiperPhase()) * 32.0F;
        VertexConsumer ww = Render3DUtil.solidWhite(buffers);
        for (float wx : new float[]{-0.48F, 0.48F}) {
            pose.pushPose();
            pose.translate(wx, 1.04F, -0.52F);
            pose.mulPose(Axis.ZP.rotationDegrees(wiperAngle + (wx < 0 ? -8.0F : 8.0F)));
            // Pivot joint
            Render3DUtil.drawBox(pose, ww, -0.03F, -0.02F, -0.02F, 0.03F, 0.04F, 0.03F, 0xFF101317, packedLight);
            // Slender dark steel wiper arm
            Render3DUtil.drawBox(pose, ww, -0.014F, 0.02F, -0.012F, 0.014F, 0.56F, 0.014F, 0xFF14181E, packedLight);
            // Rubber squeegee blade
            Render3DUtil.drawBox(pose, ww, -0.022F, 0.42F, -0.018F, 0.022F, 0.78F, 0.016F, 0xFF0A0C0F, packedLight);
            pose.popPose();
        }

        pose.popPose();
    }

    private void drawDial(PoseStack pose, MultiBufferSource buffers, net.minecraft.resources.ResourceLocation tex,
                          float cx, float y0, float y1, float size, float needleDeg, int needleColor) {
        float half = size * 0.5F;
        VertexConsumer tv = Render3DUtil.textured(buffers, tex);
        Render3DUtil.drawTexQuadZ(pose, tv, cx - half, y0, cx + half, y1, 0.169F, Render3DUtil.FULL_BRIGHT);

        VertexConsumer nv = Render3DUtil.solidWhite(buffers);
        Render3DUtil.drawNeedle(pose, nv, cx, (y0 + y1) * 0.5F, 0.176F, half * 0.68F, 0.0085F, needleDeg,
                needleColor, Render3DUtil.FULL_BRIGHT);
    }

    private void drawGaugePill(PoseStack pose, MultiBufferSource buffers,
                               float cx, float y, float w, String label, int bg, int fg) {
        Render3DUtil.drawQuadZ(pose, Render3DUtil.solidWhite(buffers), cx - w * 0.5F, y, cx + w * 0.5F, y + 0.056F, 0.170F, bg, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawText3D(pose, buffers, font, label, cx, y + 0.047F, 0.173F, 0.0044F, fg, true, Render3DUtil.FULL_BRIGHT);
    }
}
