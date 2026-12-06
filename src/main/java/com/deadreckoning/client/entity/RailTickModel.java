package com.deadreckoning.client.entity;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.entity.RailTickEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * 6-legged articulated mechanical saboteur model («Клещ-путеец»).
 */
public class RailTickModel extends EntityModel<RailTickEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(DeadReckoningMod.id("rail_tick"), "main");

    private final ModelPart body;
    private final ModelPart abdomen;
    private final ModelPart pincerL;
    private final ModelPart pincerR;
    private final ModelPart[] legsL = new ModelPart[3];
    private final ModelPart[] legsR = new ModelPart[3];

    public RailTickModel(ModelPart root) {
        this.body = root.getChild("body");
        this.abdomen = this.body.getChild("abdomen");
        this.pincerL = this.body.getChild("pincer_l");
        this.pincerR = this.body.getChild("pincer_r");
        for (int i = 0; i < 3; i++) {
            this.legsL[i] = this.body.getChild("leg_l" + i);
            this.legsR[i] = this.body.getChild("leg_r" + i);
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition body = root.addOrReplaceChild("body",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4.5F, -3.5F, -5.0F, 9.0F, 5.0F, 9.0F)
                        .texOffs(0, 14).addBox(-3.5F, -4.5F, -4.0F, 7.0F, 1.5F, 6.0F),
                PartPose.offset(0.0F, 19.5F, 0.0F));

        // Glowing amber fuel siphon sac behind carapace
        body.addOrReplaceChild("abdomen",
                CubeListBuilder.create()
                        .texOffs(26, 14).addBox(-4.0F, -3.0F, 0.0F, 8.0F, 5.0F, 7.0F)
                        .texOffs(36, 0).addBox(-2.0F, -4.0F, 1.5F, 4.0F, 1.5F, 4.0F),
                PartPose.offset(0.0F, -0.5F, 3.2F));

        // Spark-cutting mandibles
        body.addOrReplaceChild("pincer_l",
                CubeListBuilder.create()
                        .texOffs(0, 24).addBox(-1.0F, -1.0F, -4.5F, 2.0F, 2.0F, 5.0F),
                PartPose.offset(2.4F, 0.2F, -4.5F));
        body.addOrReplaceChild("pincer_r",
                CubeListBuilder.create()
                        .texOffs(0, 24).addBox(-1.0F, -1.0F, -4.5F, 2.0F, 2.0F, 5.0F),
                PartPose.offset(-2.4F, 0.2F, -4.5F));

        // 6 articulated steel tripod legs
        float[] zOff = {-2.8F, 0.2F, 3.0F};
        for (int i = 0; i < 3; i++) {
            body.addOrReplaceChild("leg_l" + i,
                    CubeListBuilder.create()
                            .texOffs(0, 34).addBox(0.0F, -1.0F, -1.0F, 7.0F, 2.0F, 2.0F),
                    PartPose.offsetAndRotation(4.0F, 0.5F, zOff[i], 0.0F, (1 - i) * 0.28F, 0.52F));
            body.addOrReplaceChild("leg_r" + i,
                    CubeListBuilder.create()
                            .texOffs(0, 34).addBox(-7.0F, -1.0F, -1.0F, 7.0F, 2.0F, 2.0F),
                    PartPose.offsetAndRotation(-4.0F, 0.5F, zOff[i], 0.0F, (i - 1) * 0.28F, -0.52F));
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(RailTickEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        boolean latched = entity.isLatchedToTrain();
        float chitter = latched ? Mth.sin(ageInTicks * 1.1F) * 0.42F : Mth.sin(ageInTicks * 0.25F) * 0.14F;
        this.pincerL.yRot = -0.18F + chitter;
        this.pincerR.yRot = 0.18F - chitter;
        this.abdomen.xRot = -0.08F + Mth.sin(ageInTicks * (latched ? 0.55F : 0.18F)) * 0.12F;
        this.body.y = latched ? 18.0F + Mth.sin(ageInTicks * 0.9F) * 0.45F : 19.5F;

        for (int i = 0; i < 3; i++) {
            float phase = (i % 2 == 0) ? 0.0F : (float) Math.PI;
            float swing = latched
                    ? Mth.sin(ageInTicks * 0.8F + phase) * 0.18F
                    : Mth.cos(limbSwing * 1.4F + phase) * 0.55F * limbSwingAmount;
            this.legsL[i].yRot = (1 - i) * 0.28F + swing;
            this.legsR[i].yRot = (i - 1) * 0.28F - swing;
            this.legsL[i].zRot = 0.52F + Math.abs(swing) * 0.35F;
            this.legsR[i].zRot = -0.52F - Math.abs(swing) * 0.35F;
        }
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer vc, int light, int overlay,
                               float r, float g, float b, float a) {
        this.body.render(pose, vc, light, overlay, r, g, b, a);
    }
}
