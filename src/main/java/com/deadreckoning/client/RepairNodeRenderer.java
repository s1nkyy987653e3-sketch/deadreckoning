package com.deadreckoning.client;

import com.deadreckoning.train.RepairNodeBlock;
import com.deadreckoning.train.RepairNodeBlockEntity;
import com.deadreckoning.train.RepairNodeType;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;

/**
 * 3D industrial subsystem junction box ({@code КОТЁЛ}, {@code ТОРМОЗА}, {@code СОНАР})
 * with 10-segment glowing health meter and flashing fault strobe below 40% integrity.
 */
public class RepairNodeRenderer implements BlockEntityRenderer<RepairNodeBlockEntity> {
    private final Font font;

    public RepairNodeRenderer(BlockEntityRendererProvider.Context ctx) {
        this.font = ctx.getFont();
    }

    @Override
    public void render(RepairNodeBlockEntity be, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        Direction facing = be.getBlockState().getValue(RepairNodeBlock.FACING);
        RepairNodeType type = be.getBlockState().getValue(RepairNodeBlock.NODE_TYPE);
        renderModel(facing, type, font, pose, buffers, packedLight);
    }

    public static void renderModel(Direction facing, RepairNodeType type, Font font,
                                   PoseStack pose, MultiBufferSource buffers, int packedLight) {
        int hp = ClientTrainState.getSystemHp(type);
        boolean critical = hp <= 35;
        boolean blink = ((System.currentTimeMillis() / 240L) & 1L) == 0L;

        pose.pushPose();
        Render3DUtil.orientToFacing(pose, facing);
        VertexConsumer vc = Render3DUtil.solidWhite(buffers);

        // Steel conduit pipes top & bottom
        Render3DUtil.drawBox(pose, vc, -0.26F, 0.00F, -0.34F, -0.18F, 0.98F, -0.26F, 0xFF3E444D, packedLight);
        Render3DUtil.drawBox(pose, vc, 0.18F, 0.00F, -0.34F, 0.26F, 0.98F, -0.26F, 0xFF3E444D, packedLight);

        // Main armored junction box
        Render3DUtil.drawBox(pose, vc, -0.38F, 0.14F, -0.38F, 0.38F, 0.86F, 0.18F, 0xFF252A32, packedLight);
        // Hazard yellow-black bottom & top trim strip
        int accent = 0xFF000000 | type.getAccentColor();
        Render3DUtil.drawBox(pose, vc, -0.39F, 0.82F, -0.37F, 0.39F, 0.88F, 0.20F, accent, packedLight);
        Render3DUtil.drawBox(pose, vc, -0.39F, 0.12F, -0.37F, 0.39F, 0.17F, 0.20F, 0xFF14171C, packedLight);

        // Recessed faceplate screen
        Render3DUtil.drawQuadZ(pose, vc, -0.32F, 0.24F, 0.32F, 0.76F, 0.184F, 0xFF0C1015, packedLight);
        Render3DUtil.drawBorderZ(pose, vc, -0.33F, 0.23F, 0.33F, 0.77F, 0.186F, 0.014F,
                (critical && blink) ? 0xFFFF2B22 : 0xFF4B535E,
                (critical && blink) ? Render3DUtil.FULL_BRIGHT : packedLight);

        // Top warning beacon dome
        int beaconCol = hp <= 0 ? (blink ? 0xFFFF1A1A : 0xFF550808)
                : (critical ? (blink ? 0xFFFF8818 : 0xFF552808) : 0xFF2EE86A);
        Render3DUtil.drawBox(pose, vc, -0.07F, 0.88F, -0.14F, 0.07F, 0.96F, 0.02F, beaconCol, Render3DUtil.FULL_BRIGHT);

        // 10 segmented health LEDs
        int litSegs = Math.round(hp / 10.0F);
        for (int i = 0; i < 10; i++) {
            float x0 = -0.28F + i * 0.057F;
            int segCol;
            if (i < litSegs) {
                segCol = hp <= 30 ? 0xFFFF3322 : (hp <= 65 ? 0xFFFFB22A : 0xFF39FF6E);
            } else {
                segCol = 0xFF1A2026;
            }
            Render3DUtil.drawQuadZ(pose, vc, x0, 0.33F, x0 + 0.044F, 0.45F, 0.188F, segCol,
                    i < litSegs ? Render3DUtil.FULL_BRIGHT : packedLight);
        }

        // Side rotary maintenance valve handle
        Render3DUtil.drawBox(pose, vc, 0.38F, 0.46F, -0.14F, 0.44F, 0.54F, -0.06F, 0xFF8892A0, packedLight);
        Render3DUtil.drawBox(pose, vc, 0.42F, 0.36F, -0.18F, 0.46F, 0.64F, -0.02F, 0xFFC03A2B, packedLight);

        // Crisp 3D Russian labels
        int textCol = hp <= 30 ? 0xFFFF4A3D : (hp <= 65 ? 0xFFFFC848 : 0xFF5AFF88);
        Render3DUtil.drawText3D(pose, buffers, font, type.getLabelRu(), 0.0F, 0.725F, 0.190F,
                0.0086F, 0xFFFFFFFF, true, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawText3D(pose, buffers, font, hp + "%", 0.0F, 0.595F, 0.190F,
                0.0110F, textCol, true, Render3DUtil.FULL_BRIGHT);
        if (hp < 100) {
            Render3DUtil.drawText3D(pose, buffers, font, "ПКМ: ЛОМ", 0.0F, 0.295F, 0.190F,
                    0.0052F, 0xFFE6C87A, true, Render3DUtil.FULL_BRIGHT);
        }
        pose.popPose();
    }
}
