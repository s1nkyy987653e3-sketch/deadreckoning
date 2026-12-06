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
 * Renders the backlit analog gauge cluster (SPEED km/h, TRACTION kN, BRAKE PRESS BAR),
 * 7-LED status indicator tower (PWR/BRK/SIG/DOOR/FUEL/WALL/ALRM), and animated windshield wipers.
 * Strictly bounded within [-0.485, +0.485] X so the binnacle never clips into adjacent cab hull blocks,
 * and positioned high enough above the Throttle/Brake T-handles for unobstructed readability.
 */
public class CabGaugesRenderer implements BlockEntityRenderer<CabGaugesBlockEntity> {
    private final Font font;

    public CabGaugesRenderer(BlockEntityRendererProvider.Context ctx) {
        this.font = ctx.getFont();
    }

    @Override
    public void render(CabGaugesBlockEntity be, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        Direction facing = be.getBlockState().getValue(CabGaugesBlock.FACING);
        renderModel(facing, font, pose, buffers, packedLight);
    }

    public static void renderModel(Direction facing, Font font, PoseStack pose,
                                   MultiBufferSource buffers, int packedLight) {
        ClientTrainState.stepAnimation();

        long now = System.currentTimeMillis();
        boolean blinkFast = ((now / 280L) & 1L) == 0L;

        float speedKmh = Mth.clamp(ClientTrainState.getSmoothSpeedKmh(), 0.0F, 160.0F);
        float tractionKn = Mth.clamp(ClientTrainState.getSmoothTractionKn(), 0.0F, 220.0F);
        float brakeBar = Mth.clamp(ClientTrainState.getSmoothBrakeBar(), 0.0F, 10.0F);

        pose.pushPose();
        Render3DUtil.orientToFacing(pose, facing);

        VertexConsumer white = Render3DUtil.solidWhite(buffers);

        // Compact steel riser pedestal supporting the elevated binnacle cleanly within the 1-block bay
        Render3DUtil.drawBox(pose, white, -0.44F, 0.42F, -0.22F, 0.44F, 0.62F, 0.14F, 0xFF15191F, packedLight);

        // Elevated tilted instrument hood bounded strictly inside [-0.485, +0.485] — zero side-wall clipping!
        pose.pushPose();
        pose.translate(0.0F, 0.68F, 0.06F);
        pose.mulPose(Axis.XP.rotationDegrees(-15.0F));

        // Outer beveled metal binnacle housing
        Render3DUtil.drawBox(pose, white, -0.475F, -0.09F, -0.22F, 0.475F, 0.34F, 0.16F, 0xFF1A1E24, packedLight);
        // Dark anti-glare top brow overhang
        Render3DUtil.drawBox(pose, white, -0.485F, 0.32F, -0.22F, 0.485F, 0.37F, 0.23F, 0xFF13161B, packedLight);
        // Recessed matte charcoal inner faceplate
        Render3DUtil.drawQuadZ(pose, white, -0.455F, -0.07F, 0.455F, 0.31F, 0.164F, 0xFF0D1014, packedLight);

        // ── 3 Backlit Analog Dials (strictly fitted with clean spacing) ──
        float dialSize = 0.235F;
        float dialY0 = 0.015F;
        float dialY1 = dialY0 + dialSize;
        float[] dialCenters = {-0.320F, -0.065F, 0.190F};

        drawDial(pose, buffers, Render3DUtil.GAUGE_SPEED, dialCenters[0], dialY0, dialY1, dialSize,
                Mth.lerp(speedKmh / 160.0F, -128.0F, 128.0F), 0xFFFF2B22);
        drawDial(pose, buffers, Render3DUtil.GAUGE_TRACTION, dialCenters[1], dialY0, dialY1, dialSize,
                Mth.lerp(tractionKn / 220.0F, -128.0F, 128.0F), 0xFFFF6A22);
        drawDial(pose, buffers, Render3DUtil.GAUGE_BRAKE, dialCenters[2], dialY0, dialY1, dialSize,
                Mth.lerp(brakeBar / 10.0F, -128.0F, 128.0F), 0xFFFF2B22);

        // Label pills below each dial (batch quads first, then text)
        VertexConsumer w2 = Render3DUtil.solidWhite(buffers);
        float pillY = -0.052F;
        float pillH = 0.046F;
        float[] pillWidths = {0.175F, 0.205F, 0.175F};
        int[] pillBg = {0xFF1A4728, 0xFF443310, 0xFF472512};
        for (int i = 0; i < 3; i++) {
            float hw = pillWidths[i] * 0.5F;
            Render3DUtil.drawQuadZ(pose, w2, dialCenters[i] - hw, pillY, dialCenters[i] + hw, pillY + pillH,
                    0.170F, pillBg[i], Render3DUtil.FULL_BRIGHT);
        }

        // Right-side 7-LED Status Tower (x = 0.335 .. 0.445, cleanly inside 0.455 faceplate!)
        float ledX = 0.332F;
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
            float ly = 0.258F - i * 0.048F;
            Render3DUtil.drawQuadZ(pose, w2, ledX, ly - 0.015F, ledX + 0.026F, ly + 0.014F, 0.170F,
                    ledColors[i], Render3DUtil.FULL_BRIGHT);
        }

        // Draw all text labels after solid quads
        String[] pillLabels = {"SPEED", "TRACTION", "BRAKE"};
        int[] pillFg = {0xFF5CFF8E, 0xFFFFCC55, 0xFFFFAA44};
        for (int i = 0; i < 3; i++) {
            Render3DUtil.drawText3D(pose, buffers, font, pillLabels[i], dialCenters[i], pillY + 0.037F, 0.173F,
                    0.0034F, pillFg[i], true, Render3DUtil.FULL_BRIGHT);
        }
        for (int i = 0; i < ledNames.length; i++) {
            float ly = 0.258F - i * 0.048F;
            Render3DUtil.drawText3D(pose, buffers, font, ledNames[i], ledX + 0.034F, ly + 0.012F, 0.172F,
                    0.0033F, 0xFFC8D2DC, false, Render3DUtil.FULL_BRIGHT);
        }

        // Digital numeric speed micro-readout top-center above dials
        String readout = String.format("%03d km/h  |  %.0f kN  |  %.1f BAR",
                Math.round(speedKmh), tractionKn, brakeBar);
        Render3DUtil.drawText3D(pose, buffers, font, readout, -0.065F, 0.295F, 0.172F,
                0.0034F, 0xFFFFD88A, true, Render3DUtil.FULL_BRIGHT);

        pose.popPose(); // end tilted gauge hood

        // ── Animated Windshield Wipers sweeping across front panoramic glass ──
        float wiperAngle = (float) Math.sin(ClientTrainState.getWiperPhase()) * 28.0F;
        VertexConsumer ww = Render3DUtil.solidWhite(buffers);
        for (float wx : new float[]{-0.38F, 0.38F}) {
            pose.pushPose();
            pose.translate(wx, 1.06F, -0.52F);
            pose.mulPose(Axis.ZP.rotationDegrees(wiperAngle + (wx < 0 ? -6.0F : 6.0F)));
            Render3DUtil.drawBox(pose, ww, -0.025F, -0.02F, -0.02F, 0.025F, 0.04F, 0.03F, 0xFF101317, packedLight);
            Render3DUtil.drawBox(pose, ww, -0.012F, 0.02F, -0.012F, 0.012F, 0.54F, 0.014F, 0xFF14181E, packedLight);
            Render3DUtil.drawBox(pose, ww, -0.020F, 0.40F, -0.018F, 0.020F, 0.74F, 0.016F, 0xFF0A0C0F, packedLight);
            pose.popPose();
        }

        pose.popPose();
    }

    private static void drawDial(PoseStack pose, MultiBufferSource buffers, net.minecraft.resources.ResourceLocation tex,
                          float cx, float y0, float y1, float size, float needleDeg, int needleColor) {
        float half = size * 0.5F;
        VertexConsumer tv = Render3DUtil.textured(buffers, tex);
        Render3DUtil.drawTexQuadZ(pose, tv, cx - half, y0, cx + half, y1, 0.169F, Render3DUtil.FULL_BRIGHT);

        VertexConsumer nv = Render3DUtil.solidWhite(buffers);
        Render3DUtil.drawNeedle(pose, nv, cx, (y0 + y1) * 0.5F, 0.176F, half * 0.68F, 0.0068F, needleDeg,
                needleColor, Render3DUtil.FULL_BRIGHT);
    }
}
