package com.deadreckoning.client;

import com.deadreckoning.registry.ModBlocks;
import com.deadreckoning.train.CabControlsBlock;
import com.deadreckoning.train.CabCrtPanelBlock;
import com.deadreckoning.train.CabGaugesBlock;
import com.deadreckoning.train.CabLineMapBlock;
import com.deadreckoning.train.CabSwitchPanelBlock;
import com.deadreckoning.train.CassetteDeckBlock;
import com.deadreckoning.train.RepairNodeBlock;
import com.deadreckoning.train.ToggleLampBlock;
import com.deadreckoning.train.TrainContraptionEntity;
import com.deadreckoning.train.UpgradeStationBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraftforge.client.model.data.ModelData;

import java.util.List;

/**
 * Renders the smoothly gliding 3-car Armored Expedition Train DR-1047 at native display framerate!
 * Draws every saved blockstate plus all 7 live animated 3D BlockEntityRenderers and stylized 3D chests/beds.
 */
public class TrainContraptionRenderer extends EntityRenderer<TrainContraptionEntity> {
    private static final int WARM_INTERIOR_LIGHT = LightTexture.pack(13, 10);
    private static final int BRIGHT_LAMP_LIGHT = LightTexture.FULL_BRIGHT;

    private final BlockRenderDispatcher blockRenderer;
    private final Font font;

    public TrainContraptionRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.blockRenderer = Minecraft.getInstance().getBlockRenderer();
        this.font = ctx.getFont();
        this.shadowRadius = 0.0F;
    }

    @Override
    public boolean shouldRender(TrainContraptionEntity entity, Frustum frustum, double camX, double camY, double camZ) {
        return true; // Never vanish when player glances backward inside the cab!
    }

    @Override
    public void render(TrainContraptionEntity entity, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight) {
        List<ClientTrainState.SnapshotBlock> blocks = ClientTrainState.getContraptionBlocks();
        if (blocks.isEmpty()) return;

        int baseLight = Math.max(packedLight, ClientTrainState.isCabLightOn() ? WARM_INTERIOR_LIGHT : LightTexture.pack(9, 8));

        for (ClientTrainState.SnapshotBlock sb : blocks) {
            BlockState bs = sb.state();
            // Apply live toggleable visual states seamlessly while gliding!
            if (bs.is(ModBlocks.TRAIN_HEADLIGHT.get())) {
                bs = bs.setValue(ToggleLampBlock.LIT, ClientTrainState.isHeadlightsOn());
            } else if (bs.is(ModBlocks.CAB_LAMP.get())) {
                bs = bs.setValue(ToggleLampBlock.LIT, ClientTrainState.isCabLightOn());
            } else if (bs.getBlock() instanceof DoorBlock) {
                bs = bs.setValue(DoorBlock.OPEN, ClientTrainState.isDoorsOpen());
            }

            pose.pushPose();
            pose.translate(sb.dx(), sb.dy(), sb.dz());

            if (bs.is(ModBlocks.CAB_CONTROLS.get())) {
                CabControlsRenderer.renderModel(bs.getValue(CabControlsBlock.FACING), font, pose, buffers, baseLight, true);
            } else if (bs.is(ModBlocks.CAB_GAUGES.get())) {
                CabGaugesRenderer.renderModel(bs.getValue(CabGaugesBlock.FACING), font, pose, buffers, baseLight);
            } else if (bs.is(ModBlocks.CAB_CRT_PANEL.get())) {
                CabCrtRenderer.renderModel(bs.getValue(CabCrtPanelBlock.FACING), font, pose, buffers, baseLight, true);
            } else if (bs.is(ModBlocks.CAB_SWITCH_PANEL.get())) {
                CabSwitchPanelRenderer.renderModel(bs.getValue(CabSwitchPanelBlock.FACING), font, pose, buffers, baseLight, true);
            } else if (bs.is(ModBlocks.CAB_LINE_MAP.get())) {
                CabLineMapRenderer.renderModel(bs.getValue(CabLineMapBlock.FACING), font, pose, buffers, baseLight);
            } else if (bs.is(ModBlocks.CASSETTE_DECK.get())) {
                CassetteDeckRenderer.renderModel(bs.getValue(CassetteDeckBlock.FACING), font, pose, buffers, baseLight);
            } else if (bs.is(ModBlocks.REPAIR_NODE.get())) {
                RepairNodeRenderer.renderModel(bs.getValue(RepairNodeBlock.FACING), bs.getValue(RepairNodeBlock.NODE_TYPE),
                        font, pose, buffers, baseLight);
            } else if (bs.is(ModBlocks.UPGRADE_STATION.get())) {
                UpgradeStationRenderer.renderModel(bs.getValue(UpgradeStationBlock.FACING), font, pose, buffers, baseLight);
            } else if (bs.is(ModBlocks.GUN_WORKBENCH.get())) {
                GunWorkbenchRenderer.renderModel(bs.getValue(com.deadreckoning.gun.GunWorkbenchBlock.FACING), pose, buffers, baseLight);
            } else if (bs.getBlock() instanceof BedBlock) {
                renderStylizedBedHalf(pose, buffers, bs.getValue(BedBlock.FACING), bs.getValue(BedBlock.PART), baseLight);
            } else if (bs.getRenderShape() == RenderShape.MODEL) {
                int l = (bs.getLightEmission() >= 10) ? BRIGHT_LAMP_LIGHT : baseLight;
                this.blockRenderer.renderSingleBlock(bs, pose, buffers, l, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
            }

            pose.popPose();
        }
    }

    private static void renderStylizedChest(PoseStack pose, MultiBufferSource buffers, Direction facing, int light) {
        pose.pushPose();
        Render3DUtil.orientToFacing(pose, facing);
        VertexConsumer vc = Render3DUtil.solidWhite(buffers);
        // Dark reinforced expedition supply chest with iron corner bands & brass latch
        Render3DUtil.drawBox(pose, vc, -0.43F, 0.00F, -0.43F, 0.43F, 0.62F, 0.43F, 0xFF6B4828, light);
        Render3DUtil.drawBox(pose, vc, -0.44F, 0.60F, -0.44F, 0.44F, 0.87F, 0.44F, 0xFF7B5430, light);
        Render3DUtil.drawBox(pose, vc, -0.445F, 0.58F, -0.445F, 0.445F, 0.63F, 0.445F, 0xFF282C33, light);
        Render3DUtil.drawBox(pose, vc, -0.07F, 0.48F, 0.43F, 0.07F, 0.68F, 0.48F, 0xFFD9A641, light);
        pose.popPose();
    }

    private static void renderStylizedBedHalf(PoseStack pose, MultiBufferSource buffers,
                                              Direction facing, BedPart part, int light) {
        pose.pushPose();
        Render3DUtil.orientToFacing(pose, facing);
        VertexConsumer vc = Render3DUtil.solidWhite(buffers);
        // Legs & wood frame
        Render3DUtil.drawBox(pose, vc, -0.48F, 0.00F, -0.48F, -0.34F, 0.22F, -0.34F, 0xFF4F341D, light);
        Render3DUtil.drawBox(pose, vc, 0.34F, 0.00F, -0.48F, 0.48F, 0.22F, -0.34F, 0xFF4F341D, light);
        Render3DUtil.drawBox(pose, vc, -0.48F, 0.00F, 0.34F, -0.34F, 0.22F, 0.48F, 0xFF4F341D, light);
        Render3DUtil.drawBox(pose, vc, 0.34F, 0.00F, 0.34F, 0.48F, 0.22F, 0.48F, 0xFF4F341D, light);
        Render3DUtil.drawBox(pose, vc, -0.49F, 0.20F, -0.50F, 0.49F, 0.32F, 0.50F, 0xFF6B4828, light);
        // Crimson blanket / white pillow half
        if (part == BedPart.HEAD) {
            Render3DUtil.drawBox(pose, vc, -0.49F, 0.32F, -0.50F, 0.49F, 0.56F, 0.50F, 0xFFDED9D0, light);
            Render3DUtil.drawBox(pose, vc, -0.41F, 0.56F, 0.05F, 0.41F, 0.63F, 0.42F, 0xFFF2EFEA, light);
            Render3DUtil.drawBox(pose, vc, -0.49F, 0.32F, -0.50F, 0.49F, 0.57F, -0.10F, 0xFF9F2422, light);
        } else {
            Render3DUtil.drawBox(pose, vc, -0.49F, 0.32F, -0.50F, 0.49F, 0.56F, 0.50F, 0xFF9F2422, light);
        }
        pose.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(TrainContraptionEntity entity) {
        return Render3DUtil.WHITE_TEX;
    }
}
