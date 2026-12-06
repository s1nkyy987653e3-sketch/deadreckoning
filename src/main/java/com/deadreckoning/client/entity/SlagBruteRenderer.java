package com.deadreckoning.client.entity;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.entity.SlagBruteEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

public class SlagBruteRenderer extends MobRenderer<SlagBruteEntity, SlagBruteModel> {
    private static final ResourceLocation TEX = DeadReckoningMod.id("textures/entity/slag_brute.png");
    private static final RenderType GLOW = RenderType.eyes(DeadReckoningMod.id("textures/entity/slag_brute_glow.png"));

    public SlagBruteRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new SlagBruteModel(ctx.bakeLayer(SlagBruteModel.LAYER_LOCATION)), 0.75F);
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return GLOW;
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(SlagBruteEntity entity) {
        return TEX;
    }
}
