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
    }
}
