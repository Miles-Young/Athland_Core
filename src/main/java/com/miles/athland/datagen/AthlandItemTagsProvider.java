package com.miles.athland.datagen;

import com.miles.athland.Athland;
import com.miles.athland.item.AthlandItems;
import com.miles.athland.tag.AthlandTags;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

/**
 * 产出 Athland 的物品标签。
 *
 * <p>{@code athland:mixed_seed_pool}：混合种子右键时可能种下的候选作物。
 * 全部是原版耕地可种的作物；本模组自有作物落地后往这个标签里加一条即可接入。
 */
public class AthlandItemTagsProvider extends ItemTagsProvider {
    public AthlandItemTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries,
        ExistingFileHelper existingFileHelper) {
        // 本模组没有方块标签需求，方块标签查找器给空的即可（不使用 copy()）。
        super(output, registries, CompletableFuture.completedFuture(TagsProvider.TagLookup.empty()),
            Athland.MODID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        this.tag(AthlandTags.MIXED_SEED_POOL)
            .add(Items.WHEAT_SEEDS)
            .add(Items.CARROT)
            .add(Items.POTATO)
            .add(Items.BEETROOT_SEEDS)
            .add(Items.MELON_SEEDS)
            .add(Items.PUMPKIN_SEEDS)
            .add(AthlandItems.TOMATO_SEEDS.get());
    }
}
