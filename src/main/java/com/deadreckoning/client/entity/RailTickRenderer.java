package com.deadreckoning.client.entity;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.entity.RailTickEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

public class RailTickRenderer extends MobRenderer<RailTickEntity, RailTickModel> {
    private static final ResourceLocation TEX = DeadReckoningMod.id("textures/entity/rail_tick.png");
    private static final RenderType GLOW = RenderType.eyes(DeadReckoningMod.id("textures/entity/rail_tick_glow.png"));

    public RailTickRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new RailTickModel(ctx.bakeLayer(RailTickModel.LAYER_LOCATION)), 0.42F);
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return GLOW;
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(RailTickEntity entity) {
        return TEX;
    }
}
