package com.deadreckoning.client;

import com.deadreckoning.train.TrainUpgradeType;
import com.deadreckoning.train.UpgradeStationBlock;
import com.deadreckoning.train.UpgradeStationBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;

/**
 * 3D amber-lit workshop Upgrade Terminal inside Car 2 showing live tier LEDs for all 5 upgrades.
 */
public class UpgradeStationRenderer implements BlockEntityRenderer<UpgradeStationBlockEntity> {
    private final Font font;

    public UpgradeStationRenderer(BlockEntityRendererProvider.Context ctx) {
        this.font = ctx.getFont();
    }

    @Override
    public void render(UpgradeStationBlockEntity be, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        Direction facing = be.getBlockState().getValue(UpgradeStationBlock.FACING);
        renderModel(facing, font, pose, buffers, packedLight);
    }

    public static void renderModel(Direction facing, Font font, PoseStack pose,
                                   MultiBufferSource buffers, int packedLight) {
        pose.pushPose();
        Render3DUtil.orientToFacing(pose, facing);
        VertexConsumer vc = Render3DUtil.solidWhite(buffers);

        // Heavy steel base cabinet with drawer pulls
        Render3DUtil.drawBox(pose, vc, -0.46F, 0.00F, -0.42F, 0.46F, 0.56F, 0.34F, 0xFF1F232A, packedLight);
        Render3DUtil.drawBox(pose, vc, -0.40F, 0.08F, 0.34F, 0.40F, 0.24F, 0.37F, 0xFF2B313A, packedLight);
        Render3DUtil.drawBox(pose, vc, -0.40F, 0.29F, 0.34F, 0.40F, 0.46F, 0.37F, 0xFF2B313A, packedLight);
        Render3DUtil.drawBox(pose, vc, -0.14F, 0.15F, 0.37F, 0.14F, 0.18F, 0.40F, 0xFFD29B3A, packedLight);
        Render3DUtil.drawBox(pose, vc, -0.14F, 0.36F, 0.37F, 0.14F, 0.39F, 0.40F, 0xFFD29B3A, packedLight);

        // Workbench brass rim lip
        Render3DUtil.drawBox(pose, vc, -0.48F, 0.55F, -0.44F, 0.48F, 0.61F, 0.40F, 0xFF3E4550, packedLight);
        // Back gantry uprights supporting tilted blueprint console
        Render3DUtil.drawBox(pose, vc, -0.44F, 0.61F, -0.40F, -0.36F, 1.00F, -0.28F, 0xFF272C34, packedLight);
        Render3DUtil.drawBox(pose, vc, 0.36F, 0.61F, -0.40F, 0.44F, 1.00F, -0.28F, 0xFF272C34, packedLight);

        // Sloped amber-cyan upgrade terminal screen
        pose.pushPose();
        pose.translate(0.0F, 0.84F, -0.18F);
        pose.mulPose(Axis.XP.rotationDegrees(-22.0F));
        Render3DUtil.drawBox(pose, vc, -0.42F, -0.22F, -0.10F, 0.42F, 0.24F, 0.04F, 0xFF15191F, packedLight);
        Render3DUtil.drawQuadZ(pose, vc, -0.37F, -0.17F, 0.37F, 0.19F, 0.044F, 0xFF191206, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawBorderZ(pose, vc, -0.38F, -0.18F, 0.38F, 0.20F, 0.046F, 0.012F, 0xFFE5A132, Render3DUtil.FULL_BRIGHT);

        // 5 vertical tier pip columns representing Tether, Boiler, Light, Hull, O2
        TrainUpgradeType[] all = TrainUpgradeType.values();
        for (int i = 0; i < all.length; i++) {
            int lvl = ClientTrainState.getUpgradeLevel(all[i]);
            float cx = -0.28F + i * 0.14F;
            for (int pip = 0; pip < 3; pip++) {
                float py0 = -0.13F + pip * 0.068F;
                int col = pip < lvl ? 0xFFFFB830 : 0xFF332614;
                Render3DUtil.drawQuadZ(pose, vc, cx - 0.042F, py0, cx + 0.042F, py0 + 0.048F, 0.048F,
                        col, Render3DUtil.FULL_BRIGHT);
            }
        }
        Render3DUtil.drawText3D(pose, buffers, font, "АПГРЕЙД DR-1047", 0.0F, 0.165F, 0.050F,
                0.0056F, 0xFFFFCB60, true, Render3DUtil.FULL_BRIGHT);
        pose.popPose();

        pose.popPose();
    }
}
