package com.deadreckoning.client.entity;

import com.deadreckoning.client.Render3DUtil;
import com.deadreckoning.gun.BulletEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

/**
 * Renders bright full-bright tracer core for fired {@link BulletEntity} rounds.
 */
public class BulletRenderer extends EntityRenderer<BulletEntity> {
    public BulletRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        this.shadowRadius = 0.0F;
    }

    @Override
    public void render(BulletEntity entity, float yaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight) {
        pose.pushPose();
        VertexConsumer vc = Render3DUtil.solidWhite(buffers);
        int col = 0xFF000000 | (entity.getTracerRgb() & 0x00FFFFFF);
        float s = entity.isPlasma() ? 0.095F : 0.055F;
        Render3DUtil.drawBox(pose, vc, -s, -s, -s, s, s, s, col, Render3DUtil.FULL_BRIGHT);
        pose.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(BulletEntity entity) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
