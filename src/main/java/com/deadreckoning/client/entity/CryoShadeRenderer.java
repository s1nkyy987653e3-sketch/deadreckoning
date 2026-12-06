package com.deadreckoning.client.entity;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.entity.CryoShadeEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

public class CryoShadeRenderer extends MobRenderer<CryoShadeEntity, CryoShadeModel> {
    private static final ResourceLocation TEX = DeadReckoningMod.id("textures/entity/cryo_shade.png");
    private static final RenderType GLOW = RenderType.eyes(DeadReckoningMod.id("textures/entity/cryo_shade_glow.png"));

    public CryoShadeRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new CryoShadeModel(ctx.bakeLayer(CryoShadeModel.LAYER_LOCATION)), 0.45F);
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return GLOW;
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(CryoShadeEntity entity) {
        return TEX;
    }
}
