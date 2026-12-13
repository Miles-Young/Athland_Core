package com.miles.athland.datagen;

import com.miles.athland.Athland;
import com.miles.athland.block.AthlandBlocks;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.CropBlock;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

/**
 * 产出 Athland 的方块状态与方块模型。
 *
 * <p>番茄植株有 8 个生长阶段（{@code age} 0~7），每个阶段一张贴图、一个模型，
 * 与美术的 8 张阶段图一一对应。模型沿用原版 {@code minecraft:block/crop} 的十字交叉结构，
 * 与原版小麦 / 胡萝卜同构。
 */
public class AthlandBlockStateProvider extends BlockStateProvider {
    /** 番茄植株的阶段数，与 {@code CropBlock.AGE_7} 的取值数一致。 */
    private static final int STAGES = 8;

    public AthlandBlockStateProvider(PackOutput output, ExistingFileHelper existingFileHelper) {
        super(output, Athland.MODID, existingFileHelper);
    }

    @Override
    protected void registerStatesAndModels() {
        ModelFile[] stageModels = new ModelFile[STAGES];
        for (int stage = 0; stage < STAGES; stage++) {
            // 美术阶段图是 1~8，方块状态 age 是 0~7，这里做一次偏移。
            int artStage = stage + 1;
            stageModels[stage] = models().crop("tomato_crop_stage" + artStage,
                    ResourceLocation.fromNamespaceAndPath(Athland.MODID, "block/tomato_crop_stage" + artStage))
                // 必须显式声明 cutout：模组方块不在客户端的 ItemBlockRenderTypes 表里，
                // 默认按 solid 渲染，贴图的透明区会带着 RGB(0,0,0) 被画成黑块。
                // 原版小麦 / 胡萝卜由客户端预登记为 cutout，模组方块得自己在模型里声明。
                .renderType("minecraft:cutout");
        }

        getVariantBuilder(AthlandBlocks.TOMATO_CROP.get())
            .forAllStates(state -> ConfiguredModel.builder()
                .modelFile(stageModels[state.getValue(CropBlock.AGE)])
                .build());
    }
}
