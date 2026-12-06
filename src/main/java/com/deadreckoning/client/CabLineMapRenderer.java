package com.deadreckoning.client;

import com.deadreckoning.train.CabLineMapBlock;
import com.deadreckoning.train.CabLineMapBlockEntity;
import com.deadreckoning.train.TrainPhysicsManager;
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
 * Renders the left-side Dispatcher cab suite directly inspired by Photo #1:
 * <ul>
 *   <li>Tall glowing vertical <b>LINE MAP</b> with live named canyon stations, moving train cursor,
 *       and pulsing red Void Wall progress marker.</li>
 *   <li>Status LED stack (<b>POWER / BRAKE / SIGNAL / DOORS / AUX</b>).</li>
 *   <li>Lower <b>CH 1 DISPATCH 128.600 MHz</b> glowing green radio box.</li>
 *   <li>Iconic <b>3D Ceramic Creeper Mug</b> & folded Operations Manual on the desk!</li>
 * </ul>
 */
public class CabLineMapRenderer implements BlockEntityRenderer<CabLineMapBlockEntity> {
    private final Font font;

    public CabLineMapRenderer(BlockEntityRendererProvider.Context ctx) {
        this.font = ctx.getFont();
    }

    @Override
    public void render(CabLineMapBlockEntity be, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        Direction facing = be.getBlockState().getValue(CabLineMapBlock.FACING);
        renderModel(facing, font, pose, buffers, packedLight);
    }

    public static void renderModel(Direction facing, Font font, PoseStack pose,
                                   MultiBufferSource buffers, int packedLight) {
        long now = System.currentTimeMillis();
        boolean pulse = ((now / 360L) & 1L) == 0L;

        pose.pushPose();
        Render3DUtil.orientToFacing(pose, facing);
        // Angle slightly inward toward the driver's chair
        pose.mulPose(Axis.YP.rotationDegrees(22.0F));

        VertexConsumer vc = Render3DUtil.solidWhite(buffers);

        // Dark metal left desk cabinet
        Render3DUtil.drawBox(pose, vc, -0.46F, 0.00F, -0.42F, 0.46F, 0.68F, 0.34F, 0xFF1C2026, packedLight);

        // ── CH 1 DISPATCH 128.600 MHz Radio Unit on front of desk ──
        Render3DUtil.drawBox(pose, vc, -0.02F, 0.42F, 0.22F, 0.42F, 0.68F, 0.38F, 0xFF14181D, packedLight);
        Render3DUtil.drawQuadZ(pose, vc, 0.02F, 0.46F, 0.38F, 0.64F, 0.384F, 0xFF041C0D, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawText3D(pose, buffers, font, "CH 1", 0.05F, 0.625F, 0.387F, 0.0044F, 0xFF55FF88, false, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawText3D(pose, buffers, font, "DISPATCH", 0.05F, 0.568F, 0.387F, 0.0040F, 0xFF32C964, false, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawText3D(pose, buffers, font, "128.600 MHz", 0.05F, 0.512F, 0.387F, 0.0038F, 0xFF70FF9E, false, Render3DUtil.FULL_BRIGHT);

        // ── 5-LED Power / Brake / Signal / Doors / Aux Box (mid-left desk) ──
        VertexConsumer v2 = Render3DUtil.solidWhite(buffers);
        Render3DUtil.drawBox(pose, v2, -0.44F, 0.68F, -0.10F, 0.02F, 1.06F, 0.14F, 0xFF13161B, packedLight);
        String[] labels = {"POWER", "BRAKE", "SIGNAL", "DOORS", "AUX"};
        int[] cols = {
                ClientTrainState.getFuel() > 0 ? 0xFF38FF6E : 0xFFFF3322,
                ClientTrainState.getBrake() > 0 ? 0xFFFFAA22 : 0xFF38FF6E,
                ClientTrainState.getGateBlockedDist() > 0 ? 0xFFFF2A2A : 0xFF38FF6E,
                ClientTrainState.isDoorsOpen() ? 0xFFFFCC33 : 0xFF45554A,
                ClientTrainState.isSanderActive() ? 0xFFFFCC33 : 0xFF38FF6E
        };
        for (int i = 0; i < 5; i++) {
            float ly = 0.99F - i * 0.064F;
            Render3DUtil.drawQuadZ(pose, v2, -0.39F, ly - 0.020F, -0.34F, ly + 0.020F, 0.144F, cols[i], Render3DUtil.FULL_BRIGHT);
        }
        for (int i = 0; i < 5; i++) {
            float ly = 0.99F - i * 0.064F;
            Render3DUtil.drawText3D(pose, buffers, font, labels[i], -0.31F, ly + 0.017F, 0.147F,
                    0.0048F, 0xFFC5CDD6, false, Render3DUtil.FULL_BRIGHT);
        }

        // ── Tall Glowing Vertical LINE MAP Display (upper left wall, Photo #1!) ──
        VertexConsumer vm = Render3DUtil.solidWhite(buffers);
        float mx0 = -0.46F, mx1 = 0.24F;
        float my0 = 1.12F, my1 = 2.04F;
        Render3DUtil.drawBox(pose, vm, mx0 - 0.03F, my0 - 0.03F, -0.14F, mx1 + 0.03F, my1 + 0.03F, 0.08F, 0xFF15191F, packedLight);
        Render3DUtil.drawQuadZ(pose, vm, mx0, my0, mx1, my1, 0.083F, 0xFF070C0E, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawBorderZ(pose, vm, mx0, my0, mx1, my1, 0.085F, 0.010F, 0xFF284836, Render3DUtil.FULL_BRIGHT);

        Render3DUtil.drawText3D(pose, buffers, font, "LINE MAP", mx0 + 0.05F, my1 - 0.035F, 0.089F,
                0.0064F, 0xFF55FF88, false, Render3DUtil.FULL_BRIGHT);

        // Route vertical spine + glowing station dots
        VertexConsumer vl = Render3DUtil.solidWhite(buffers);
        float trackX = mx0 + 0.12F;
        int baseIdx = Math.max(0, ClientTrainState.getStationIndex() - 1);
        int visible = 7;
        float topY = my1 - 0.16F;
        float botY = my0 + 0.08F;

        // Vertical rail spine
        Render3DUtil.drawQuadZ(pose, vl, trackX - 0.010F, botY, trackX + 0.010F, topY, 0.087F, 0xFF1D6E3B, Render3DUtil.FULL_BRIGHT);
        // Subtle red branch line evoking Photo #1's route diagram
        Render3DUtil.drawQuadZ(pose, vl, trackX + 0.010F, botY + 0.22F, trackX + 0.065F, botY + 0.236F, 0.087F, 0xFF8C2424, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawQuadZ(pose, vl, trackX + 0.055F, botY + 0.22F, trackX + 0.070F, topY - 0.10F, 0.087F, 0xFF8C2424, Render3DUtil.FULL_BRIGHT);

        String[] names = TrainPhysicsManager.STATION_NAMES;
        for (int i = 0; i < visible; i++) {
            float t = i / (float) (visible - 1);
            float sy = Mth.lerp(t, botY, topY);
            int stIdx = baseIdx + i;
            boolean passed = stIdx <= ClientTrainState.getStationIndex();
            boolean isNext = stIdx == ClientTrainState.getStationIndex() + 1;
            int dotCol = isNext ? (pulse ? 0xFFFF4433 : 0xFFFFAA33) : (passed ? 0xFF4CFF7E : 0xFF6B8074);
            Render3DUtil.drawQuadZ(pose, vl, trackX - 0.022F, sy - 0.020F, trackX + 0.022F, sy + 0.020F, 0.089F,
                    dotCol, Render3DUtil.FULL_BRIGHT);
        }
        // Pulsing RED Void Wall line sweeping upward behind train
        if (ClientTrainState.isWallActive()) {
            float wallFrac = Mth.clamp(1.0F - (ClientTrainState.getWallDistance() / 160.0F), 0.0F, 0.35F);
            float wy = Mth.lerp(wallFrac, botY - 0.02F, topY);
            Render3DUtil.drawQuadZ(pose, vl, mx0 + 0.02F, wy - 0.010F, mx1 - 0.02F, wy + 0.010F, 0.091F,
                    pulse ? 0xFFFF1A44 : 0xFFAA1133, Render3DUtil.FULL_BRIGHT);
        }
        for (int i = 0; i < visible; i++) {
            float t = i / (float) (visible - 1);
            float sy = Mth.lerp(t, botY, topY);
            int stIdx = baseIdx + i;
            boolean passed = stIdx <= ClientTrainState.getStationIndex();
            boolean isNext = stIdx == ClientTrainState.getStationIndex() + 1;
            String label = names[stIdx % names.length];
            if (label.length() > 11) label = label.substring(0, 11);
            Render3DUtil.drawText3D(pose, buffers, font, label, trackX + 0.095F, sy + 0.019F, 0.090F,
                    0.0044F, isNext ? 0xFFFFE499 : (passed ? 0xFF88FFAA : 0xFF8A969C), false, Render3DUtil.FULL_BRIGHT);
        }

        // ── 3D Ceramic Creeper Mug sitting on the desk corner (Photo #1 signature detail!) ──
        VertexConsumer vp = Render3DUtil.solidWhite(buffers);
        float cx = 0.24F, cy = 0.68F, cz = 0.16F;
        // White ceramic body
        Render3DUtil.drawBox(pose, vp, cx - 0.08F, cy, cz - 0.08F, cx + 0.08F, cy + 0.19F, cz + 0.08F, 0xFFDAD5CA, packedLight);
        // Coffee inside rim
        Render3DUtil.drawBox(pose, vp, cx - 0.062F, cy + 0.175F, cz - 0.062F, cx + 0.062F, cy + 0.194F, cz + 0.062F, 0xFF2B180C, packedLight);
        // Handle loop
        Render3DUtil.drawBox(pose, vp, cx - 0.125F, cy + 0.04F, cz - 0.018F, cx - 0.08F, cy + 0.15F, cz + 0.018F, 0xFFC6C0B4, packedLight);
        // Cute black pixel Creeper face facing the driver (+Z)!
        float fz = cz + 0.083F;
        Render3DUtil.drawQuadZ(pose, vp, cx - 0.052F, cy + 0.115F, cx - 0.018F, cy + 0.149F, fz, 0xFF141814, packedLight);
        Render3DUtil.drawQuadZ(pose, vp, cx + 0.018F, cy + 0.115F, cx + 0.052F, cy + 0.149F, fz, 0xFF141814, packedLight);
        Render3DUtil.drawQuadZ(pose, vp, cx - 0.022F, cy + 0.075F, cx + 0.022F, cy + 0.115F, fz, 0xFF141814, packedLight);
        Render3DUtil.drawQuadZ(pose, vp, cx - 0.042F, cy + 0.048F, cx - 0.016F, cy + 0.095F, fz, 0xFF141814, packedLight);
        Render3DUtil.drawQuadZ(pose, vp, cx + 0.016F, cy + 0.048F, cx + 0.042F, cy + 0.095F, fz, 0xFF141814, packedLight);

        // Folded "ABYSSAL RAIL" paper manual resting flat on right side of desk
        Render3DUtil.drawBox(pose, vp, -0.05F, 0.68F, 0.02F, 0.16F, 0.705F, 0.25F, 0xFFCFC8B8, packedLight);

        pose.popPose();
    }
}
