package com.deadreckoning.client.entity;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.entity.BroodMatriarchEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Large 6-legged bioluminescent chitin spider-matriarch with bulbous glowing egg sac & mandibles.
 */
public class BroodMatriarchModel extends HierarchicalModel<BroodMatriarchEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(DeadReckoningMod.id("brood_matriarch"), "main");

    private final ModelPart root;
    private final ModelPart head;
    private final ModelPart abdomen;
    private final ModelPart[] leftLegs = new ModelPart[3];
    private final ModelPart[] rightLegs = new ModelPart[3];

    public BroodMatriarchModel(ModelPart root) {
        this.root = root;
        this.head = root.getChild("head");
        this.abdomen = root.getChild("abdomen");
        for (int i = 0; i < 3; i++) {
            this.leftLegs[i] = root.getChild("left_leg_" + i);
            this.rightLegs[i] = root.getChild("right_leg_" + i);
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition part = mesh.getRoot();

        // Chitin thorax
        part.addOrReplaceChild("thorax",
                CubeListBuilder.create()
                        .texOffs(0, 16).addBox(-6.0F, -4.0F, -5.0F, 12.0F, 7.0F, 10.0F, CubeDeformation.NONE),
                PartPose.offset(0.0F, 14.0F, -1.0F));

        // Mandible head cluster
        part.addOrReplaceChild("head",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4.5F, -3.5F, -6.0F, 9.0F, 6.0F, 7.0F, CubeDeformation.NONE)
                        .texOffs(34, 0).addBox(-4.0F, 0.5F, -9.0F, 2.0F, 2.5F, 4.0F, CubeDeformation.NONE)
                        .texOffs(34, 0).mirror().addBox(2.0F, 0.5F, -9.0F, 2.0F, 2.5F, 4.0F, CubeDeformation.NONE),
                PartPose.offset(0.0F, 14.5F, -6.0F));

        // Bulbous glowing brood sac
        part.addOrReplaceChild("abdomen",
                CubeListBuilder.create()
                        .texOffs(0, 34).addBox(-8.0F, -6.0F, 0.0F, 16.0F, 11.0F, 14.0F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(0.0F, 12.5F, 3.0F, 0.14F, 0.0F, 0.0F));

        float[] zOff = {-4.0F, 0.0F, 4.0F};
        for (int i = 0; i < 3; i++) {
            part.addOrReplaceChild("right_leg_" + i,
                    CubeListBuilder.create()
                            .texOffs(44, 16).addBox(-13.0F, -1.5F, -1.5F, 13.0F, 3.0F, 3.0F, CubeDeformation.NONE),
                    PartPose.offsetAndRotation(-5.5F, 15.0F, zOff[i], 0.0F, (1 - i) * 0.35F, -0.68F));
            part.addOrReplaceChild("left_leg_" + i,
                    CubeListBuilder.create()
                            .texOffs(44, 16).mirror().addBox(0.0F, -1.5F, -1.5F, 13.0F, 3.0F, 3.0F, CubeDeformation.NONE),
                    PartPose.offsetAndRotation(5.5F, 15.0F, zOff[i], 0.0F, (i - 1) * 0.35F, 0.68F));
        }

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(BroodMatriarchEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        this.head.yRot = netHeadYaw * ((float) Math.PI / 180.0F) * 0.6F;
        this.head.xRot = headPitch * ((float) Math.PI / 180.0F) * 0.5F;
        this.abdomen.xRot = 0.14F + Mth.sin(ageInTicks * 0.16F) * 0.05F;
        for (int i = 0; i < 3; i++) {
            float phase = (i % 2 == 0) ? 0.0F : (float) Math.PI;
            float swing = Mth.cos(limbSwing * 0.9F + phase) * 0.45F * limbSwingAmount;
            this.rightLegs[i].yRot = (1 - i) * 0.35F + swing;
            this.leftLegs[i].yRot = (i - 1) * 0.35F - swing;
        }
    }
}
