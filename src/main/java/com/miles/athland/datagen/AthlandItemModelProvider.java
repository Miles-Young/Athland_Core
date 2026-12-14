package com.miles.athland.datagen;

import com.miles.athland.item.AthlandItems;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

/**
 * 产出 Athland 的物品模型。
 */
public class AthlandItemModelProvider extends ItemModelProvider {
    public AthlandItemModelProvider(PackOutput output, String modid, ExistingFileHelper existingFileHelper) {
        super(output, modid, existingFileHelper);
    }

    @Override
    protected void registerModels() {
        basicItem(AthlandItems.HYDROGEL.get());
        basicItem(AthlandItems.FRIED_EGG.get());
        basicItem(AthlandItems.SALTED_EGG.get());
        basicItem(AthlandItems.SALTED_EGG_OPENED.get());
        basicItem(AthlandItems.PIDAN.get());
        basicItem(AthlandItems.PIDAN_OPENED.get());
        basicItem(AthlandItems.MIXED_SEEDS.get());
        basicItem(AthlandItems.TOMATO.get());
        basicItem(AthlandItems.GOLDEN_TOMATO.get());
        basicItem(AthlandItems.TOMATO_SEEDS.get());
        basicItem(AthlandItems.TOMATO_SEED_PACKET.get());
        // 召唤蛋用普通的 generated 模型：原版的 item/template_spawn_egg 会强制使用
        // 白色蛋形贴图 + 斑点覆盖层，而本作的召唤蛋图标是美术手绘的彩色图形，
        // 用 generated 模型才能原样显示（染色已在物品注册时设为纯白）。
        basicItem(AthlandItems.MOLA_SPAWN_EGG.get());
    }
}
