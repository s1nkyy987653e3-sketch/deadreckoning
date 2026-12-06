package com.deadreckoning.client.entity;

import com.deadreckoning.client.Render3DUtil;
import com.deadreckoning.entity.SlagBoltEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * Renders glowing spinning crimson-orange molten slag bolts fired by {@link com.deadreckoning.entity.RailWraithEntity}.
 */
public class SlagBoltRenderer extends EntityRenderer<SlagBoltEntity> {
    public SlagBoltRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(SlagBoltEntity entity, float entityYaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight) {
        pose.pushPose();
        pose.translate(0.0F, 0.14F, 0.0F);
        float spin = (entity.tickCount + partialTick) * 24.0F;
        pose.mulPose(Axis.YP.rotationDegrees(spin));
        pose.mulPose(Axis.XP.rotationDegrees(spin * 0.7F));
        VertexConsumer vc = Render3DUtil.solidWhite(buffers);
        Render3DUtil.drawBox(pose, vc, -0.11F, -0.11F, -0.11F, 0.11F, 0.11F, 0.11F, 0xFFFF2A1E, Render3DUtil.FULL_BRIGHT);
        Render3DUtil.drawBox(pose, vc, -0.06F, -0.06F, -0.06F, 0.06F, 0.06F, 0.06F, 0xFFFFE680, Render3DUtil.FULL_BRIGHT);
        pose.popPose();
        super.render(entity, entityYaw, partialTick, pose, buffers, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(SlagBoltEntity entity) {
        return Render3DUtil.WHITE_TEX;
    }
}
