package com.deadreckoning.client.entity;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.entity.RailWraithEntity;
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
 * Tall iron-mantled railway sentinel automaton with twin glowing crimson signal eyes,
 * hooded semaphore collar, hovering thruster skirt, and long lance arms.
 */
public class RailWraithModel extends HierarchicalModel<RailWraithEntity> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(DeadReckoningMod.id("rail_wraith"), "main");

    private final ModelPart root;
    private final ModelPart head;
    private final ModelPart body;
    private final ModelPart skirt;
    private final ModelPart rightArm;
    private final ModelPart leftArm;

    public RailWraithModel(ModelPart root) {
        this.root = root;
        this.head = root.getChild("head");
        this.body = root.getChild("body");
        this.skirt = root.getChild("skirt");
        this.rightArm = root.getChild("right_arm");
        this.leftArm = root.getChild("left_arm");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition part = mesh.getRoot();

        // Tall iron signal-lantern head with visor hood & twin antennae
        part.addOrReplaceChild("head",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4.0F, -9.0F, -4.0F, 8.0F, 9.0F, 8.0F, CubeDeformation.NONE)
                        .texOffs(32, 0).addBox(-5.0F, -10.0F, -4.5F, 10.0F, 2.0F, 9.0F, CubeDeformation.NONE)
                        .texOffs(0, 0).addBox(-3.5F, -14.0F, 1.0F, 1.0F, 5.0F, 1.0F, CubeDeformation.NONE)
                        .texOffs(0, 0).addBox(2.5F, -14.0F, 1.0F, 1.0F, 5.0F, 1.0F, CubeDeformation.NONE),
                PartPose.offset(0.0F, -2.0F, 0.0F));

        // Broad dark-steel armored mantle & reactor core chest
        part.addOrReplaceChild("body",
                CubeListBuilder.create()
                        .texOffs(0, 18).addBox(-5.0F, 0.0F, -3.5F, 10.0F, 12.0F, 7.0F, CubeDeformation.NONE)
                        .texOffs(34, 14).addBox(-7.0F, -1.0F, -4.0F, 14.0F, 4.0F, 8.0F, CubeDeformation.NONE),
                PartPose.offset(0.0F, -2.0F, 0.0F));

        // Floating iron-coat lower tail
        part.addOrReplaceChild("skirt",
                CubeListBuilder.create()
                        .texOffs(0, 38).addBox(-4.0F, 0.0F, -3.0F, 8.0F, 11.0F, 6.0F, CubeDeformation.NONE),
                PartPose.offset(0.0F, 10.0F, 0.0F));

        // Slender articulated signal-emitter arms
        part.addOrReplaceChild("right_arm",
                CubeListBuilder.create()
                        .texOffs(30, 30).addBox(-2.5F, 0.0F, -1.5F, 3.0F, 15.0F, 3.0F, CubeDeformation.NONE),
                PartPose.offset(-6.5F, -0.5F, 0.0F));

        part.addOrReplaceChild("left_arm",
                CubeListBuilder.create()
                        .texOffs(30, 30).mirror().addBox(-0.5F, 0.0F, -1.5F, 3.0F, 15.0F, 3.0F, CubeDeformation.NONE),
                PartPose.offset(6.5F, -0.5F, 0.0F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public ModelPart root() {
        return this.root;
    }

    @Override
    public void setupAnim(RailWraithEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        float hover = Mth.sin(ageInTicks * 0.12F) * 1.15F;
        this.head.y = -2.0F + hover;
        this.body.y = -2.0F + hover;
        this.skirt.y = 10.0F + hover;
        this.rightArm.y = -0.5F + hover;
        this.leftArm.y = -0.5F + hover;

        this.head.yRot = netHeadYaw * ((float) Math.PI / 180.0F);
        this.head.xRot = headPitch * ((float) Math.PI / 180.0F);
        this.skirt.xRot = 0.08F + limbSwingAmount * 0.35F + Mth.cos(ageInTicks * 0.1F) * 0.05F;
        this.rightArm.xRot = -0.25F + Mth.sin(ageInTicks * 0.15F) * 0.12F;
        this.leftArm.xRot = -0.25F - Mth.sin(ageInTicks * 0.15F) * 0.12F;
    }
}
