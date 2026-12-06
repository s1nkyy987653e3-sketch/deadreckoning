package com.deadreckoning.client.entity;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.entity.CinderStalkerEntity;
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
 * Hunched obsidian-armored melee stalker model with glowing molten ribs & elongated claw arms.
 */
public class CinderStalkerModel extends HierarchicalModel<CinderStalkerEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(DeadReckoningMod.id("cinder_stalker"), "main");

    private final ModelPart root;
    private final ModelPart head;
    private final ModelPart torso;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public CinderStalkerModel(ModelPart root) {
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

        // Low hunched angular visor head with dorsal obsidian crest
        PartDefinition head = part.addOrReplaceChild("head",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-3.5F, -5.0F, -5.0F, 7.0F, 6.0F, 7.0F, CubeDeformation.NONE)
                        .texOffs(28, 0).addBox(-1.0F, -7.5F, -2.5F, 2.0F, 3.0F, 6.0F, CubeDeformation.NONE),
                PartPose.offset(0.0F, 5.5F, -2.5F));
        head.addOrReplaceChild("jaw",
                CubeListBuilder.create()
                        .texOffs(28, 9).addBox(-2.5F, 0.5F, -4.5F, 5.0F, 2.0F, 4.0F, CubeDeformation.NONE),
                PartPose.ZERO);

        // Hunched armored ribcage with ember furnace core + shoulder plates
        part.addOrReplaceChild("torso",
                CubeListBuilder.create()
                        .texOffs(0, 14).addBox(-4.5F, 0.0F, -3.0F, 9.0F, 10.0F, 6.0F, CubeDeformation.NONE)
                        .texOffs(30, 16).addBox(-5.5F, -1.0F, -3.5F, 11.0F, 4.0F, 7.0F, CubeDeformation.NONE),
                PartPose.offsetAndRotation(0.0F, 5.0F, -1.5F, 0.28F, 0.0F, 0.0F));

        // Long jagged claw arms
        part.addOrReplaceChild("right_arm",
                CubeListBuilder.create()
                        .texOffs(0, 31).addBox(-2.5F, -1.0F, -1.5F, 3.0F, 13.0F, 3.0F, CubeDeformation.NONE)
                        .texOffs(12, 31).addBox(-2.0F, 11.5F, -3.5F, 2.0F, 3.0F, 4.0F, CubeDeformation.NONE),
                PartPose.offset(-5.5F, 6.5F, -1.0F));

        part.addOrReplaceChild("left_arm",
                CubeListBuilder.create()
                        .texOffs(0, 31).mirror().addBox(-0.5F, -1.0F, -1.5F, 3.0F, 13.0F, 3.0F, CubeDeformation.NONE)
                        .texOffs(12, 31).mirror().addBox(0.0F, 11.5F, -3.5F, 2.0F, 3.0F, 4.0F, CubeDeformation.NONE),
                PartPose.offset(5.5F, 6.5F, -1.0F));

        // Digitigrade crouched legs
        part.addOrReplaceChild("right_leg",
                CubeListBuilder.create()
                        .texOffs(26, 30).addBox(-1.8F, 0.0F, -2.0F, 3.5F, 10.0F, 4.0F, CubeDeformation.NONE),
                PartPose.offset(-2.4F, 14.0F, 1.0F));

        part.addOrReplaceChild("left_leg",
                CubeListBuilder.create()
                        .texOffs(26, 30).mirror().addBox(-1.7F, 0.0F, -2.0F, 3.5F, 10.0F, 4.0F, CubeDeformation.NONE),
                PartPose.offset(2.4F, 14.0F, 1.0F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public ModelPart root() {
        return this.root;
    }

    @Override
    public void setupAnim(CinderStalkerEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        this.head.yRot = netHeadYaw * ((float) Math.PI / 180.0F);
        this.head.xRot = headPitch * ((float) Math.PI / 180.0F);

        float idle = Mth.sin(ageInTicks * 0.14F) * 0.06F;
        this.torso.xRot = 0.28F + idle;

        this.rightLeg.xRot = Mth.cos(limbSwing * 0.75F) * 0.95F * limbSwingAmount;
        this.leftLeg.xRot = Mth.cos(limbSwing * 0.75F + (float) Math.PI) * 0.95F * limbSwingAmount;

        this.rightArm.xRot = -0.35F + Mth.cos(limbSwing * 0.75F + (float) Math.PI) * 0.85F * limbSwingAmount - idle;
        this.leftArm.xRot = -0.35F + Mth.cos(limbSwing * 0.75F) * 0.85F * limbSwingAmount + idle;
    }
}
