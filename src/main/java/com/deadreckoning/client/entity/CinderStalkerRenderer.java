package com.deadreckoning.client.entity;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.entity.CinderStalkerEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

public class CinderStalkerRenderer extends MobRenderer<CinderStalkerEntity, CinderStalkerModel> {
    private static final ResourceLocation TEX = DeadReckoningMod.id("textures/entity/cinder_stalker.png");
    private static final RenderType GLOW = RenderType.eyes(DeadReckoningMod.id("textures/entity/cinder_stalker_glow.png"));

    public CinderStalkerRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new CinderStalkerModel(ctx.bakeLayer(CinderStalkerModel.LAYER_LOCATION)), 0.45F);
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return GLOW;
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(CinderStalkerEntity entity) {
        return TEX;
    }
}
