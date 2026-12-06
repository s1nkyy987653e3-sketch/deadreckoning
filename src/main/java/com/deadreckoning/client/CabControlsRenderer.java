package com.deadreckoning.client;

import com.deadreckoning.network.CabControlPacket.ControlTarget;
import com.deadreckoning.train.CabControlsBlock;
import com.deadreckoning.train.CabControlsBlockEntity;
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
 * Renders the detailed 3D sloped center locomotive desk with animated black THROTTLE T-lever
 * and crimson BRAKE T-lever, brass notch scales, indicator LEDs, and interactive hover glow.
 */
public class CabControlsRenderer implements BlockEntityRenderer<CabControlsBlockEntity> {
    private final Font font;

    public CabControlsRenderer(BlockEntityRendererProvider.Context ctx) {
        this.font = ctx.getFont();
    }

    @Override
    public void render(CabControlsBlockEntity be, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        Direction facing = be.getBlockState().getValue(CabControlsBlock.FACING);
        CabControlClientHandler.HoveredControl hover = CabControlClientHandler.getHoveredControl();
        boolean matchBlock = hover != null && hover.pos().equals(be.getBlockPos());
        renderModel(facing, font, pose, buffers, packedLight, matchBlock);
    }

    public static void renderModel(Direction facing, Font font, PoseStack pose,
                                   MultiBufferSource buffers, int packedLight, boolean matchBlock) {
        ClientTrainState.stepAnimation();

        CabControlClientHandler.HoveredControl hover = CabControlClientHandler.getHoveredControl();
        boolean hoverThrottle = matchBlock && hover != null && hover.target() == ControlTarget.THROTTLE;
        boolean hoverBrake = matchBlock && hover != null && hover.target() == ControlTarget.BRAKE;

        float smoothThrottle = ClientTrainState.getSmoothThrottle(); // -1 .. +4
        float smoothBrake = ClientTrainState.getSmoothBrake();       // 0 .. 4

        pose.pushPose();
        Render3DUtil.orientToFacing(pose, facing);
        VertexConsumer vc = Render3DUtil.solidWhite(buffers);

        // Main heavy dark charcoal steel base cabinet
        Render3DUtil.drawBox(pose, vc, -0.50F, 0.00F, -0.48F, 0.50F, 0.62F, 0.44F, 0xFF1F2329, packedLight);
        // Side riveted trim rails
        Render3DUtil.drawBox(pose, vc, -0.52F, 0.58F, -0.49F, -0.46F, 0.72F, 0.46F, 0xFF2B3038, packedLight);
        Render3DUtil.drawBox(pose, vc, 0.46F, 0.58F, -0.49F, 0.52F, 0.72F, 0.46F, 0xFF2B3038, packedLight);

        // Upper sloped control deck angled gently toward seated driver
        pose.pushPose();
        pose.translate(0.0F, 0.68F, 0.02F);
        pose.mulPose(Axis.XP.rotationDegrees(18.0F)); // Front (+Z) slopes downward slightly toward hands

        // Steel deck plate
        Render3DUtil.drawBox(pose, vc, -0.48F, -0.06F, -0.44F, 0.48F, 0.04F, 0.44F, 0xFF252A32, packedLight);

        // ── Left quadrant: THROTTLE (black T-handle, REV / N / FWD 1..4) ──
        Render3DUtil.drawBox(pose, vc, -0.42F, 0.04F, -0.34F, -0.05F, 0.085F, 0.30F, 0xFF171A1F, packedLight);
        if (hoverThrottle) {
            Render3DUtil.drawBox(pose, vc, -0.43F, 0.045F, -0.35F, -0.04F, 0.092F, 0.31F, 0xFF33FF77, Render3DUtil.FULL_BRIGHT);
            Render3DUtil.drawBox(pose, vc, -0.415F, 0.046F, -0.335F, -0.055F, 0.094F, 0.295F, 0xFF14181E, packedLight);
        }
        // Recessed lever slot
        Render3DUtil.drawBox(pose, vc, -0.265F, 0.084F, -0.26F, -0.205F, 0.096F, 0.22F, 0xFF07080A, packedLight);
        // 6 glowing notch tick marks along left side of throttle slot
        for (int n = -1; n <= 4; n++) {
            float tz = Mth.lerp((n + 1) / 5.0F, 0.19F, -0.22F);
            boolean active = ClientTrainState.getThrottle() == n;
            int col = active ? (n < 0 ? 0xFFFFAA22 : (n == 0 ? 0xFFFFFFFF : 0xFF3CFF77)) : 0xFF4A5360;
            Render3DUtil.drawBox(pose, vc, -0.35F, 0.088F, tz - 0.014F, -0.285F, 0.099F, tz + 0.014F,
                    col, active ? Render3DUtil.FULL_BRIGHT : packedLight);
        }

        // Animated 3D THROTTLE Lever Shaft + Black T-Grip
        pose.pushPose();
        pose.translate(-0.235F, 0.08F, -0.02F);
        // Pitch lever away (-Z) when throttling forward (+4), toward player (+Z) when REV (-1)
        float throttleAngle = Mth.lerp((smoothThrottle + 1.0F) / 5.0F, 34.0F, -44.0F);
        pose.mulPose(Axis.XP.rotationDegrees(throttleAngle));
        // Brushed steel shaft
        Render3DUtil.drawBox(pose, vc, -0.024F, 0.0F, -0.024F, 0.024F, 0.30F, 0.024F, 0xFF8C96A4, packedLight);
        // Grip collar
        Render3DUtil.drawBox(pose, vc, -0.038F, 0.25F, -0.036F, 0.038F, 0.29F, 0.036F, 0xFF2B3038, packedLight);
        // Heavy ergonomic black T-handle
        int tHandleCol = hoverThrottle ? 0xFF3A4452 : 0xFF15181E;
        Render3DUtil.drawBox(pose, vc, -0.145F, 0.285F, -0.055F, 0.145F, 0.365F, 0.055F, tHandleCol, packedLight);
        // Subtle green detent stripe on top of handle
        Render3DUtil.drawBox(pose, vc, -0.11F, 0.362F, -0.015F, 0.11F, 0.372F, 0.015F,
                ClientTrainState.getThrottle() > 0 ? 0xFF38FF70 : 0xFF707882, Render3DUtil.FULL_BRIGHT);
        pose.popPose();

        // ── Right quadrant: BRAKE (crimson red T-handle, 0..4) ──
        Render3DUtil.drawBox(pose, vc, 0.05F, 0.04F, -0.34F, 0.42F, 0.085F, 0.30F, 0xFF171A1F, packedLight);
        if (hoverBrake) {
            Render3DUtil.drawBox(pose, vc, 0.04F, 0.045F, -0.35F, 0.43F, 0.092F, 0.31F, 0xFFFF5544, Render3DUtil.FULL_BRIGHT);
            Render3DUtil.drawBox(pose, vc, 0.055F, 0.046F, -0.335F, 0.415F, 0.094F, 0.295F, 0xFF14181E, packedLight);
        }
        // Recessed brake slot
        Render3DUtil.drawBox(pose, vc, 0.205F, 0.084F, -0.26F, 0.265F, 0.096F, 0.22F, 0xFF07080A, packedLight);
        // 5 pressure notch ticks (green released -> amber -> pulsing red emergency)
        for (int b = 0; b <= 4; b++) {
            float bz = Mth.lerp(b / 4.0F, -0.22F, 0.19F);
            boolean active = ClientTrainState.getBrake() == b;
            int col = active ? (b == 0 ? 0xFF33FF77 : (b >= 3 ? 0xFFFF3322 : 0xFFFFB833)) : 0xFF5A4040;
            Render3DUtil.drawBox(pose, vc, 0.12F, 0.088F, bz - 0.015F, 0.185F, 0.099F, bz + 0.015F,
                    col, active ? Render3DUtil.FULL_BRIGHT : packedLight);
        }

        // Animated 3D BRAKE Lever Shaft + Iconic Red T-Grip (Photo #1!)
        pose.pushPose();
        pose.translate(0.235F, 0.08F, -0.02F);
        float brakeAngle = Mth.lerp(smoothBrake / 4.0F, -36.0F, 38.0F);
        pose.mulPose(Axis.XP.rotationDegrees(brakeAngle));
        Render3DUtil.drawBox(pose, vc, -0.024F, 0.0F, -0.024F, 0.024F, 0.30F, 0.024F, 0xFF9EA7B3, packedLight);
        Render3DUtil.drawBox(pose, vc, -0.038F, 0.25F, -0.036F, 0.038F, 0.29F, 0.036F, 0xFF322222, packedLight);
        int bHandleCol = hoverBrake ? 0xFFDC3B2E : 0xFFA8241C;
        Render3DUtil.drawBox(pose, vc, -0.145F, 0.285F, -0.058F, 0.145F, 0.370F, 0.058F, bHandleCol, packedLight);
        Render3DUtil.drawBox(pose, vc, -0.11F, 0.366F, -0.016F, 0.11F, 0.376F, 0.016F,
                ClientTrainState.getBrake() >= 3 ? 0xFFFF4433 : 0xFFFFAA66, Render3DUtil.FULL_BRIGHT);
        pose.popPose();

        // Warm backlit square indicator buttons above the levers (Photo #1 center row!)
        int[] btnCols = {
                0xFFFFA833,
                ClientTrainState.isWallActive() ? 0xFFFF2A2A : 0xFF662222,
                ClientTrainState.isHeadlightsOn() ? 0xFFFFD055 : 0xFF443B22,
                ClientTrainState.isSanderActive() ? 0xFF44FF88 : 0xFF284230
        };
        for (int i = 0; i < 4; i++) {
            float bx = -0.36F + i * 0.22F;
            Render3DUtil.drawBox(pose, vc, bx, 0.04F, -0.415F, bx + 0.075F, 0.08F, -0.36F,
                    btnCols[i], Render3DUtil.FULL_BRIGHT);
        }

        // Crisp front plaque labels (laid flat facing upward on deck front rim)
        pose.pushPose();
        pose.translate(0.0F, 0.095F, 0.35F);
        pose.mulPose(Axis.XP.rotationDegrees(-90.0F));
        Render3DUtil.drawText3D(pose, buffers, font, "THROTTLE", -0.235F, 0.03F, 0.004F,
                0.0068F, hoverThrottle ? 0xFF55FF88 : 0xFFD0C4A8, true, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawText3D(pose, buffers, font, "BRAKE", 0.235F, 0.03F, 0.004F,
                0.0068F, hoverBrake ? 0xFFFF6655 : 0xFFD0C4A8, true, Render3DUtil.FULL_BRIGHT);
        pose.popPose();

        pose.popPose(); // end sloped deck
        pose.popPose(); // end facing orient
    }
}
