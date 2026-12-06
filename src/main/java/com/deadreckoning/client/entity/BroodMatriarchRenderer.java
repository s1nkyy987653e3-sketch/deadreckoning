package com.deadreckoning.client.entity;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.entity.BroodMatriarchEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

public class BroodMatriarchRenderer extends MobRenderer<BroodMatriarchEntity, BroodMatriarchModel> {
    private static final ResourceLocation TEX = DeadReckoningMod.id("textures/entity/brood_matriarch.png");
    private static final RenderType GLOW = RenderType.eyes(DeadReckoningMod.id("textures/entity/brood_matriarch_glow.png"));

    public BroodMatriarchRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new BroodMatriarchModel(ctx.bakeLayer(BroodMatriarchModel.LAYER_LOCATION)), 0.85F);
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return GLOW;
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(BroodMatriarchEntity entity) {
        return TEX;
    }
}
