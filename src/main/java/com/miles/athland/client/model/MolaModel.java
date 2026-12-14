package com.miles.athland.client.model;

import com.google.common.collect.ImmutableList;
import com.miles.athland.entity.Mola;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;

/**
 * 莫拉·角铃的实体模型。
 *
 * <p>网格来自 {@code tools/bbmodel-tools/bbmodel-to-model-definition.mjs} 转换 Blockbench
 * {@code modded_entity} 模型，部件名与原版 humanoid 一致（head / body / right_arm / …），
 * 因此可以直接继承 {@link HumanoidModel}，复用原版的行走、摆臂、转头、游泳、攻击动画。
 *
 * <p>本模型比原版 humanoid 多几层：头饰（{@code hat}）、外套（{@code jacket}）、
 * 袖（{@code *_sleeve}）、裤（{@code *_pants}）。这四层的 pivot 与它们依附的主部件
 * 完全相同，所以每帧直接 {@link ModelPart#copyFrom} 主部件的变换即可贴合，不会穿模。
 *
 * <p>耳朵与胸部特征在 Blockbench 里是 {@code head} / {@code body} 的子部件，
 * 由 {@code ModelPart} 的父子变换天然跟随，不需要额外处理。
 */
public class MolaModel extends HumanoidModel<Mola> {
    private final ModelPart jacket;
    private final ModelPart leftSleeve;
    private final ModelPart rightSleeve;
    private final ModelPart leftPants;
    private final ModelPart rightPants;

    public MolaModel(ModelPart root) {
        super(root);
        this.jacket = root.getChild("jacket");
        this.leftSleeve = root.getChild("left_sleeve");
        this.rightSleeve = root.getChild("right_sleeve");
        this.leftPants = root.getChild("left_pants");
        this.rightPants = root.getChild("right_pants");
    }

    @Override
    protected Iterable<ModelPart> bodyParts() {
        return ImmutableList.of(
            this.body,
            this.rightArm,
            this.leftArm,
            this.rightLeg,
            this.leftLeg,
            this.hat,
            this.jacket,
            this.rightSleeve,
            this.leftSleeve,
            this.rightPants,
            this.leftPants
        );
    }

    @Override
    public void setupAnim(Mola entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                          float netHeadYaw, float headPitch) {
        super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        // 附加层跟随主部件：这四层的 pivot 与主部件相同，直接复制位移与旋转。
        this.jacket.copyFrom(this.body);
        this.rightSleeve.copyFrom(this.rightArm);
        this.leftSleeve.copyFrom(this.leftArm);
        this.rightPants.copyFrom(this.rightLeg);
        this.leftPants.copyFrom(this.leftLeg);
    }
}
