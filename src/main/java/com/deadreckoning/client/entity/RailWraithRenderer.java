package com.deadreckoning.client.entity;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.entity.RailWraithEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

public class RailWraithRenderer extends MobRenderer<RailWraithEntity, RailWraithModel> {
    private static final ResourceLocation TEX = DeadReckoningMod.id("textures/entity/rail_wraith.png");
    private static final RenderType GLOW = RenderType.eyes(DeadReckoningMod.id("textures/entity/rail_wraith_glow.png"));

    public RailWraithRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new RailWraithModel(ctx.bakeLayer(RailWraithModel.LAYER_LOCATION)), 0.5F);
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return GLOW;
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(RailWraithEntity entity) {
        return TEX;
    }
}
