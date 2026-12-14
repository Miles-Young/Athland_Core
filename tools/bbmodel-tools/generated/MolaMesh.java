// 由 tools/bbmodel-to-model-definition.mjs 自动生成 —— 不要手改。
// 源模型: 魔物娘-莫拉·角铃-BB模型.bbmodel
package com.miles.athland.client.model;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

public final class MolaMesh {
    public static final ModelLayerLocation LAYER =
        new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("athland", "mola"), "main");

    private MolaMesh() {}

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), 128, 128);
    }

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

    PartDefinition part_head = root.addOrReplaceChild(
        "head",
        CubeListBuilder.create()
        .mirror(false)
        .addBox("head", -4.0F, -8.0F, -4.0F, 8, 8, 8, 0, 0)
        .mirror(false)
        .addBox("left_bron", 4.0F, -9.0F, -3.0F, 2, 4, 2, 0, 39)
        .mirror(false)
        .addBox("right_born", -6.0F, -9.0F, -3.0F, 2, 4, 2, 9, 39),
        PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0F, 0F, 0F)
    );
        PartDefinition part_Left_Ear = part_head.addOrReplaceChild(
            "Left_Ear",
            CubeListBuilder.create()
            .mirror(false)
            .addBox("left_ear", 0.0F, -1.0F, -3.0F, 4, 1, 3, 0, 34)
            .mirror(false)
            .addBox("cube", 2.0F, -1.5F, -1.5F, 1, 2, 2, 104, 58),
            PartPose.offsetAndRotation(3.0F, -2.0F, 0.0F, 0F, 0F, 0.3490658503988659F)
        );
        PartDefinition part_Right_Ear = part_head.addOrReplaceChild(
            "Right_Ear",
            CubeListBuilder.create()
            .mirror(false)
            .addBox("right_ear", -4.0F, -1.0F, -3.0F, 4, 1, 3, 15, 34),
            PartPose.offsetAndRotation(-3.0F, -2.0F, 0.0F, 0F, 0F, -0.3490658503988659F)
        );
    PartDefinition part_hat = root.addOrReplaceChild(
        "hat",
        CubeListBuilder.create()
        .mirror(false)
        .addBox("headwear", -4.0F, -8.0F, -4.0F, 8, 8, 8, new CubeDeformation(0.5F), 32, 0),
        PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0F, 0F, 0F)
    );
    PartDefinition part_body = root.addOrReplaceChild(
        "body",
        CubeListBuilder.create()
        .mirror(false)
        .addBox("body", -4.0F, 0.0F, -2.0F, 8, 12, 4, 0, 17),
        PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0F, 0F, 0F)
    );
        PartDefinition part_Left_Chest = part_body.addOrReplaceChild(
            "Left_Chest",
            CubeListBuilder.create()
            .mirror(false)
            .addBox("left_chest", -2.0F, -4.0F, -5.0F, 4, 4, 5, 25, 24),
            PartPose.offsetAndRotation(2.0F, 3.0F, 1.5F, 1.0471975511965976F, 0F, 0F)
        );
        PartDefinition part_Right_Chest = part_body.addOrReplaceChild(
            "Right_Chest",
            CubeListBuilder.create()
            .mirror(true)
            .addBox("right_chest", -2.0F, -4.0F, -5.0F, 4, 4, 5, 44, 24),
            PartPose.offsetAndRotation(-2.0F, 3.0F, 1.5F, 1.0471975511965976F, 0F, 0F)
        );
    PartDefinition part_jacket = root.addOrReplaceChild(
        "jacket",
        CubeListBuilder.create()
        .mirror(false)
        .addBox("jacket", -4.0F, 0.0F, -2.0F, 8, 12, 4, new CubeDeformation(0.25F), 0, 112),
        PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0F, 0F, 0F)
    );
    PartDefinition part_left_arm = root.addOrReplaceChild(
        "left_arm",
        CubeListBuilder.create()
        .mirror(false)
        .addBox("left_arm", -1.0F, -2.0F, -2.0F, 3, 12, 4, 78, 17),
        PartPose.offsetAndRotation(5.0F, 2.0F, 0.0F, 0F, 0F, 0F)
    );
    PartDefinition part_left_sleeve = root.addOrReplaceChild(
        "left_sleeve",
        CubeListBuilder.create()
        .mirror(false)
        .addBox("left_sleeve", -1.0F, -2.0F, -2.0F, 3, 12, 4, new CubeDeformation(0.25F), 63, 34),
        PartPose.offsetAndRotation(5.0F, 2.0F, 0.0F, 0F, 0F, 0F)
    );
    PartDefinition part_right_arm = root.addOrReplaceChild(
        "right_arm",
        CubeListBuilder.create()
        .mirror(false)
        .addBox("right_arm", -2.0F, -2.0F, -2.0F, 3, 12, 4, 63, 17),
        PartPose.offsetAndRotation(-5.0F, 2.0F, 0.0F, 0F, 0F, 0F)
    );
    PartDefinition part_right_sleeve = root.addOrReplaceChild(
        "right_sleeve",
        CubeListBuilder.create()
        .mirror(false)
        .addBox("right_sleeve", -2.0F, -2.0F, -2.0F, 3, 12, 4, new CubeDeformation(0.25F), 78, 34),
        PartPose.offsetAndRotation(-5.0F, 2.0F, 0.0F, 0F, 0F, 0F)
    );
    PartDefinition part_left_leg = root.addOrReplaceChild(
        "left_leg",
        CubeListBuilder.create()
        .mirror(false)
        .addBox("left_leg", -2.0F, 0.0F, -2.0F, 4, 12, 4, 110, 17),
        PartPose.offsetAndRotation(2.0F, 12.0F, 0.0F, 0F, 0F, 0F)
    );
    PartDefinition part_left_pants = root.addOrReplaceChild(
        "left_pants",
        CubeListBuilder.create()
        .mirror(false)
        .addBox("left_pants", -2.0F, 0.0F, -2.0F, 4, 12, 4, new CubeDeformation(0.25F), 93, 34),
        PartPose.offsetAndRotation(2.0F, 12.0F, 0.0F, 0F, 0F, 0F)
    );
    PartDefinition part_right_leg = root.addOrReplaceChild(
        "right_leg",
        CubeListBuilder.create()
        .mirror(false)
        .addBox("right_leg", -2.0F, 0.0F, -2.0F, 4, 12, 4, 93, 17),
        PartPose.offsetAndRotation(-2.0F, 12.0F, 0.0F, 0F, 0F, 0F)
    );
    PartDefinition part_right_pants = root.addOrReplaceChild(
        "right_pants",
        CubeListBuilder.create()
        .mirror(false)
        .addBox("right_pants", -2.0F, 0.0F, -2.0F, 4, 12, 4, new CubeDeformation(0.25F), 110, 34),
        PartPose.offsetAndRotation(-2.0F, 12.0F, 0.0F, 0F, 0F, 0F)
    );

        return mesh;
    }
}