package com.deadreckoning.client.entity;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.entity.CryoShadeEntity;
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
 * Tall crystalline hovering cryo-specter with jagged shoulder shards and glowing frost scythes.
 */
public class CryoShadeModel extends HierarchicalModel<CryoShadeEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(DeadReckoningMod.id("cryo_shade"), "main");

    private final ModelPart root;
    private final ModelPart head;
    private final ModelPart cloak;
    private final ModelPart rightArm;
    private final ModelPart leftArm;

    public CryoShadeModel(ModelPart root) {
        this.root = root;
        this.head = root.getChild("head");
        this.cloak = root.getChild("cloak");
        this.rightArm = root.getChild("right_arm");
        this.leftArm = root.getChild("left_arm");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition part = mesh.getRoot();

        // Pointed ice-hood head
        part.addOrReplaceChild("head",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-3.5F, -7.0F, -3.5F, 7.0F, 7.0F, 7.0F, CubeDeformation.NONE)
                        .texOffs(28, 0).addBox(-2.0F, -10.5F, -1.5F, 4.0F, 4.0F, 4.0F, CubeDeformation.NONE),
                PartPose.offset(0.0F, 1.0F, 0.0F));

        // Tapered floating frost cloak + crystalline dorsal horns
        part.addOrReplaceChild("cloak",
                CubeListBuilder.create()
                        .texOffs(0, 15).addBox(-4.5F, 0.0F, -3.0F, 9.0F, 14.0F, 6.0F, CubeDeformation.NONE)
                        .texOffs(30, 15).addBox(-3.0F, 14.0F, -2.0F, 6.0F, 6.0F, 4.0F, CubeDeformation.NONE)
                        .texOffs(44, 0).addBox(-6.5F, -2.0F, -1.5F, 3.0F, 6.0F, 3.0F, CubeDeformation.NONE)
                        .texOffs(44, 0).mirror().addBox(3.5F, -2.0F, -1.5F, 3.0F, 6.0F, 3.0F, CubeDeformation.NONE),
                PartPose.offset(0.0F, 1.0F, 0.0F));

        // Long ice-blade arms
        part.addOrReplaceChild("right_arm",
                CubeListBuilder.create()
                        .texOffs(0, 36).addBox(-2.0F, -1.0F, -1.5F, 3.0F, 13.0F, 3.0F, CubeDeformation.NONE)
                        .texOffs(12, 36).addBox(-1.5F, 11.0F, -4.5F, 2.0F, 3.0F, 6.0F, CubeDeformation.NONE),
                PartPose.offset(-5.5F, 2.5F, 0.0F));

        part.addOrReplaceChild("left_arm",
                CubeListBuilder.create()
                        .texOffs(0, 36).mirror().addBox(-1.0F, -1.0F, -1.5F, 3.0F, 13.0F, 3.0F, CubeDeformation.NONE)
                        .texOffs(12, 36).mirror().addBox(-0.5F, 11.0F, -4.5F, 2.0F, 3.0F, 6.0F, CubeDeformation.NONE),
                PartPose.offset(5.5F, 2.5F, 0.0F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(CryoShadeEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        float hover = Mth.sin(ageInTicks * 0.14F) * 1.4F;
        this.head.y = 1.0F + hover;
        this.cloak.y = 1.0F + hover;
        this.rightArm.y = 2.5F + hover;
        this.leftArm.y = 2.5F + hover;

        this.head.yRot = netHeadYaw * ((float) Math.PI / 180.0F);
        this.head.xRot = headPitch * ((float) Math.PI / 180.0F);
        this.cloak.xRot = 0.12F + limbSwingAmount * 0.25F;
        this.rightArm.xRot = -0.65F + Mth.cos(ageInTicks * 0.18F) * 0.16F;
        this.leftArm.xRot = -0.65F - Mth.cos(ageInTicks * 0.18F) * 0.16F;
    }
}
