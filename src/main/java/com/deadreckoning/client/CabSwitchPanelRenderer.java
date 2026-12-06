package com.deadreckoning.client;

import com.deadreckoning.train.CabSwitchPanelBlock;
import com.deadreckoning.train.CabSwitchPanelBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;

/**
 * Renders the ergonomic right-side 3D backlit switchboard panel right beside the driver's seat.
 * Features 8 large glowing industrial push-rockers with crisp Russian labels and live status LEDs.
 */
public class CabSwitchPanelRenderer implements BlockEntityRenderer<CabSwitchPanelBlockEntity> {
    private static final String[] SHORT_LABELS = {
            "ФАРЫ", "СВЕТ", "ДВОРН", "ГУДОК",
            "ПЕСОК", "ДВЕРИ", "ЛЕБЁД", "СОНАР"
    };

    private final Font font;

    public CabSwitchPanelRenderer(BlockEntityRendererProvider.Context ctx) {
        this.font = ctx.getFont();
    }

    @Override
    public void render(CabSwitchPanelBlockEntity be, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        Direction facing = be.getBlockState().getValue(CabSwitchPanelBlock.FACING);
        CabControlClientHandler.HoveredControl hover = CabControlClientHandler.getHoveredControl();
        boolean isHovered = hover != null && hover.pos().equals(be.getBlockPos());
        renderModel(facing, font, pose, buffers, packedLight, isHovered);
    }

    public static void renderModel(Direction facing, Font font, PoseStack pose,
                                   MultiBufferSource buffers, int packedLight, boolean isHoveredBlock) {
        CabControlClientHandler.HoveredControl hover = CabControlClientHandler.getHoveredControl();
        if (hover == null) isHoveredBlock = false;

        pose.pushPose();
        Render3DUtil.orientToFacing(pose, facing);
        VertexConsumer vc = Render3DUtil.solidWhite(buffers);

        // Flush armored side pedestal tucked against the right carriage wall (-Z local is against wall)
        Render3DUtil.drawBox(pose, vc, -0.47F, 0.00F, -0.49F, 0.47F, 0.42F, 0.04F, 0xFF191D23, packedLight);
        // Crimson DR-1047 horizontal trim bar on pedestal front
        Render3DUtil.drawBox(pose, vc, -0.47F, 0.16F, 0.03F, 0.47F, 0.25F, 0.06F, 0xFF8C2520, packedLight);
        // Side corner mounting struts
        Render3DUtil.drawBox(pose, vc, -0.48F, 0.00F, -0.49F, -0.42F, 0.92F, -0.22F, 0xFF232933, packedLight);
        Render3DUtil.drawBox(pose, vc, 0.42F, 0.00F, -0.49F, 0.48F, 0.92F, -0.22F, 0xFF232933, packedLight);

        // Ergonomically angled upper faceplate facing upward & straight at the seated driver!
        pose.pushPose();
        pose.translate(0.0F, 0.67F, -0.14F);
        pose.mulPose(Axis.XP.rotationDegrees(-28.0F));

        // Heavy beveled housing & dark recessed panel plate
        Render3DUtil.drawBox(pose, vc, -0.47F, -0.32F, -0.18F, 0.47F, 0.34F, 0.02F, 0xFF20262F, packedLight);
        Render3DUtil.drawBorderZ(pose, vc, -0.45F, -0.30F, 0.45F, 0.32F, 0.023F, 0.022F, 0xFF394452, packedLight);
        Render3DUtil.drawQuadZ(pose, vc, -0.43F, -0.28F, 0.43F, 0.30F, 0.025F, 0xFF0E1116, packedLight);
        // Amber hazard top header bar
        Render3DUtil.drawQuadZ(pose, vc, -0.43F, 0.23F, 0.43F, 0.30F, 0.027F, 0xFF2A2114, packedLight);
        Render3DUtil.drawQuadZ(pose, vc, -0.43F, 0.225F, 0.43F, 0.235F, 0.028F, 0xFFE8A228, Render3DUtil.FULL_BRIGHT);

        boolean[] states = {
                ClientTrainState.isHeadlightsOn(),
                ClientTrainState.isCabLightOn(),
                ClientTrainState.isWiperOn(),
                ClientTrainState.isHornActive(),
                ClientTrainState.isSanderActive(),
                ClientTrainState.isDoorsOpen(),
                false,
                ClientRoleState.isSonarHudEnabled() || ClientTrainState.isRadarPingActive()
        };
        int[] onColors = {
                0xFFFFD452, 0xFFFF9F38, 0xFF4CEEFF, 0xFFFF4433,
                0xFFFFCC33, 0xFF44FF77, 0xFFFF6633, 0xFF38FF70
        };

        // 8 large chunky 3D illuminated push-rocker switches (4 cols x 2 rows)
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 4; col++) {
                int idx = row * 4 + col;
                float sx = -0.315F + col * 0.210F;
                float sy = row == 0 ? 0.085F : -0.155F;
                boolean active = states[idx];
                boolean swHov = isHoveredBlock && hover.target() == CabControlClientHandler.SWITCH_GRID[idx];

                // Protective bezel collar
                int frameCol = swHov ? 0xFFFFFFFF : 0xFF323A46;
                Render3DUtil.drawBox(pose, vc, sx - 0.088F, sy - 0.078F, 0.024F,
                        sx + 0.088F, sy + 0.078F, 0.056F, frameCol,
                        swHov ? Render3DUtil.FULL_BRIGHT : packedLight);
                // Recessed socket
                Render3DUtil.drawQuadZ(pose, vc, sx - 0.072F, sy - 0.062F, sx + 0.072F, sy + 0.062F, 0.058F,
                        0xFF07090C, packedLight);
                // Glowing tactile rocker cap
                int capCol = active ? onColors[idx] : (swHov ? 0xFF6A6458 : 0xFF3A3E46);
                float tiltY = active ? 0.015F : -0.015F;
                Render3DUtil.drawBox(pose, vc, sx - 0.058F, sy - 0.042F + tiltY, 0.054F,
                        sx + 0.058F, sy + 0.042F + tiltY, 0.092F, capCol,
                        active || swHov ? Render3DUtil.FULL_BRIGHT : packedLight);
                // Crisp mini status LED dot above each button
                int ledCol = active ? onColors[idx] : 0xFF20242A;
                Render3DUtil.drawQuadZ(pose, vc, sx - 0.022F, sy + 0.086F, sx + 0.022F, sy + 0.104F, 0.030F,
                        ledCol, active ? Render3DUtil.FULL_BRIGHT : packedLight);
            }
        }

        // Header text & Russian switch labels
        Render3DUtil.drawText3D(pose, buffers, font, "ПУЛЬТ СИСТЕМ  DR-1047", 0.0F, 0.280F, 0.032F,
                0.0040F, 0xFFFFCA66, true, Render3DUtil.FULL_BRIGHT);

        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 4; col++) {
                int idx = row * 4 + col;
                float sx = -0.315F + col * 0.210F;
                float sy = row == 0 ? 0.085F : -0.155F;
                boolean active = states[idx];
                boolean swHov = isHoveredBlock && hover.target() == CabControlClientHandler.SWITCH_GRID[idx];
                Render3DUtil.drawText3D(pose, buffers, font, SHORT_LABELS[idx], sx, sy - 0.088F, 0.034F,
                        0.0038F, swHov ? 0xFFFFFF88 : (active ? 0xFFF2E8CC : 0xFF9AA5B4), true, Render3DUtil.FULL_BRIGHT);
            }
        }

        pose.popPose();
        pose.popPose();
    }
}
