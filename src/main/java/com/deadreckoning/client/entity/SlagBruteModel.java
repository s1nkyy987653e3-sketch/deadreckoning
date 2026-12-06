package com.deadreckoning.client.entity;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.entity.SlagBruteEntity;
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
 * Hulking furnace-armored reactor juggernaut model with broad shoulder exhaust stacks & giant slag fists.
 */
public class SlagBruteModel extends HierarchicalModel<SlagBruteEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(DeadReckoningMod.id("slag_brute"), "main");

    private final ModelPart root;
    private final ModelPart head;
    private final ModelPart torso;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public SlagBruteModel(ModelPart root) {
        this.root = root;
        this.head = root.getChild("head");
        this.torso = root.getChild("torso");
        this.rightArm = root.getChild("right_arm");
        this.leftArm = root.getChild("left_arm");
        this.rightLeg = root.getChild("right_leg");
        this.leftLeg = root.getChild("left_leg");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition part = mesh.getRoot();

        // Compact recessed visor helmet
        part.addOrReplaceChild("head",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4.0F, -6.5F, -4.5F, 8.0F, 7.0F, 8.0F, CubeDeformation.NONE),
                PartPose.offset(0.0F, -2.0F, -2.5F));

        // Massive riveted furnace chest + dual smokestack pauldrons
        part.addOrReplaceChild("torso",
                CubeListBuilder.create()
                        .texOffs(0, 16).addBox(-8.5F, -2.0F, -5.5F, 17.0F, 14.0F, 11.0F, CubeDeformation.NONE)
                        .texOffs(32, 0).addBox(-10.0F, -6.5F, -2.0F, 4.0F, 6.0F, 4.0F, CubeDeformation.NONE)
                        .texOffs(32, 0).mirror().addBox(6.0F, -6.5F, -2.0F, 4.0F, 6.0F, 4.0F, CubeDeformation.NONE),
                PartPose.offset(0.0F, 0.0F, 0.0F));

        // Oversized pneumatic crusher arms
        part.addOrReplaceChild("right_arm",
                CubeListBuilder.create()
                        .texOffs(0, 42).addBox(-5.5F, -1.5F, -3.0F, 6.0F, 16.0F, 6.0F, CubeDeformation.NONE),
                PartPose.offset(-9.0F, 0.5F, 0.0F));

        part.addOrReplaceChild("left_arm",
                CubeListBuilder.create()
                        .texOffs(0, 42).mirror().addBox(-0.5F, -1.5F, -3.0F, 6.0F, 16.0F, 6.0F, CubeDeformation.NONE),
                PartPose.offset(9.0F, 0.5F, 0.0F));

        // Heavy stomping pillar legs
        part.addOrReplaceChild("right_leg",
                CubeListBuilder.create()
                        .texOffs(26, 42).addBox(-3.0F, 0.0F, -3.5F, 6.0F, 12.0F, 7.0F, CubeDeformation.NONE),
                PartPose.offset(-4.5F, 12.0F, 0.0F));

        part.addOrReplaceChild("left_leg",
                CubeListBuilder.create()
                        .texOffs(26, 42).mirror().addBox(-3.0F, 0.0F, -3.5F, 6.0F, 12.0F, 7.0F, CubeDeformation.NONE),
                PartPose.offset(4.5F, 12.0F, 0.0F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(SlagBruteEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        this.head.yRot = netHeadYaw * ((float) Math.PI / 180.0F);
        this.head.xRot = headPitch * ((float) Math.PI / 180.0F);
        this.torso.xRot = 0.08F + Mth.sin(ageInTicks * 0.09F) * 0.03F;
        this.rightLeg.xRot = Mth.cos(limbSwing * 0.55F) * 0.72F * limbSwingAmount;
        this.leftLeg.xRot = Mth.cos(limbSwing * 0.55F + (float) Math.PI) * 0.72F * limbSwingAmount;
        this.rightArm.xRot = Mth.cos(limbSwing * 0.55F + (float) Math.PI) * 0.85F * limbSwingAmount - 0.15F;
        this.leftArm.xRot = Mth.cos(limbSwing * 0.55F) * 0.85F * limbSwingAmount - 0.15F;
    }
}
