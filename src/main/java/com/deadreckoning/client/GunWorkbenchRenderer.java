package com.deadreckoning.client;

import com.deadreckoning.gun.GunWorkbenchBlock;
import com.deadreckoning.gun.GunWorkbenchBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;

/**
 * Detailed 3D industrial Gunsmithing Workbench renderer:
 * steel table, tool drawers, mounted vice clamping a rifle silhouette, ammo box,
 * glowing blueprint pegboard & subtle flickering desk lamp.
 */
public class GunWorkbenchRenderer implements BlockEntityRenderer<GunWorkbenchBlockEntity> {
    public GunWorkbenchRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public void render(GunWorkbenchBlockEntity be, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        Direction facing = be.getBlockState().hasProperty(GunWorkbenchBlock.FACING)
                ? be.getBlockState().getValue(GunWorkbenchBlock.FACING) : Direction.SOUTH;
        renderModel(facing, pose, buffers, packedLight);
    }

    public static void renderModel(Direction facing, PoseStack pose, MultiBufferSource buffers, int packedLight) {
        pose.pushPose();
        Render3DUtil.orientToFacing(pose, facing);
        VertexConsumer vc = Render3DUtil.solidWhite(buffers);

        int darkSteel = 0xFF262B32;
        int midSteel = 0xFF3E4650;
        int tabletop = 0xFF4B4237;
        int crimson = 0xFF8E2424;
        int brass = 0xFFD4A244;
        int greenGlow = 0xFF44FF99;
        int amberGlow = 0xFFFFCC55;

        // 4 heavy legs
        Render3DUtil.drawBox(pose, vc, -0.47F, 0.0F, -0.46F, -0.37F, 0.56F, -0.36F, darkSteel, packedLight);
        Render3DUtil.drawBox(pose, vc, 0.37F, 0.0F, -0.46F, 0.47F, 0.56F, -0.36F, darkSteel, packedLight);
        Render3DUtil.drawBox(pose, vc, -0.47F, 0.0F, 0.36F, -0.37F, 0.56F, 0.46F, darkSteel, packedLight);
        Render3DUtil.drawBox(pose, vc, 0.37F, 0.0F, 0.36F, 0.47F, 0.56F, 0.46F, darkSteel, packedLight);

        // Lower shelf + crimson tool cabinet drawers on right
        Render3DUtil.drawBox(pose, vc, -0.44F, 0.14F, -0.42F, 0.44F, 0.19F, 0.42F, darkSteel, packedLight);
        Render3DUtil.drawBox(pose, vc, 0.06F, 0.19F, -0.40F, 0.42F, 0.55F, 0.41F, crimson, packedLight);
        // Drawer handles
        Render3DUtil.drawBox(pose, vc, 0.16F, 0.27F, 0.41F, 0.32F, 0.30F, 0.44F, brass, packedLight);
        Render3DUtil.drawBox(pose, vc, 0.16F, 0.42F, 0.41F, 0.32F, 0.45F, 0.44F, brass, packedLight);

        // Olive ammo crate on lower left shelf
        Render3DUtil.drawBox(pose, vc, -0.39F, 0.19F, -0.26F, -0.06F, 0.40F, 0.24F, 0xFF3A4D30, packedLight);
        Render3DUtil.drawBox(pose, vc, -0.36F, 0.28F, 0.24F, -0.09F, 0.32F, 0.26F, brass, packedLight);

        // Thick reinforced workbench tabletop
        Render3DUtil.drawBox(pose, vc, -0.49F, 0.56F, -0.48F, 0.49F, 0.64F, 0.48F, tabletop, packedLight);
        Render3DUtil.drawBox(pose, vc, -0.49F, 0.55F, 0.45F, 0.49F, 0.64F, 0.49F, midSteel, packedLight);

        // Back armored pegboard + glowing cyan/green rifle schematic panel
        Render3DUtil.drawBox(pose, vc, -0.48F, 0.64F, -0.48F, 0.48F, 1.00F, -0.40F, darkSteel, packedLight);
        Render3DUtil.drawBox(pose, vc, -0.41F, 0.70F, -0.40F, 0.18F, 0.94F, -0.38F, 0xFF0B221D, Render3DUtil.FULL_BRIGHT);
        // Schematic weapon outline on blueprint board
        Render3DUtil.drawBox(pose, vc, -0.36F, 0.80F, -0.38F, 0.12F, 0.84F, -0.37F, greenGlow, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawBox(pose, vc, -0.22F, 0.74F, -0.38F, -0.14F, 0.80F, -0.37F, greenGlow, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawBox(pose, vc, -0.10F, 0.84F, -0.38F, -0.01F, 0.88F, -0.37F, 0xFF4CEEFF, Render3DUtil.FULL_BRIGHT);

        // Hanging wrench & barrel on right of pegboard
        Render3DUtil.drawBox(pose, vc, 0.24F, 0.72F, -0.40F, 0.29F, 0.93F, -0.36F, midSteel, packedLight);
        Render3DUtil.drawBox(pose, vc, 0.34F, 0.75F, -0.40F, 0.41F, 0.91F, -0.36F, brass, packedLight);

        // Overhead glowing amber worklamp bar
        Render3DUtil.drawBox(pose, vc, -0.40F, 0.96F, -0.40F, 0.40F, 1.00F, -0.22F, midSteel, packedLight);
        Render3DUtil.drawBox(pose, vc, -0.32F, 0.95F, -0.35F, 0.32F, 0.97F, -0.26F, amberGlow, Render3DUtil.FULL_BRIGHT);

        // Mounted bench vice & brass shells on top
        Render3DUtil.drawBox(pose, vc, -0.34F, 0.64F, 0.14F, -0.16F, 0.75F, 0.30F, midSteel, packedLight);
        Render3DUtil.drawBox(pose, vc, -0.20F, 0.64F, -0.12F, 0.26F, 0.70F, -0.02F, 0xFF1F2328, packedLight); // rifle receiver
        Render3DUtil.drawBox(pose, vc, 0.26F, 0.66F, -0.09F, 0.42F, 0.69F, -0.05F, midSteel, packedLight); // barrel
        Render3DUtil.drawBox(pose, vc, 0.14F, 0.64F, 0.18F, 0.19F, 0.70F, 0.23F, brass, packedLight);
        Render3DUtil.drawBox(pose, vc, 0.22F, 0.64F, 0.21F, 0.27F, 0.70F, 0.26F, brass, packedLight);
        Render3DUtil.drawBox(pose, vc, 0.29F, 0.64F, 0.17F, 0.34F, 0.71F, 0.22F, 0xFFB83030, packedLight);

        pose.popPose();
    }
}
