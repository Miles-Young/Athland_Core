package com.miles.athland.tag;

import com.miles.athland.Athland;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/**
 * Athland 的标签键。
 */
public final class AthlandTags {
    private AthlandTags() {}

    /**
     * 混合种子右键时可能种下的候选种子池。
     *
     * <p>池内物品必须能在耕地上种下（脚下方块是耕地）；种不了的物品被选中时不会消耗混合种子。
     * 本模组自有作物落地后，往这个标签里加一条即可接入，种植逻辑不用改。
     */
    public static final TagKey<Item> MIXED_SEED_POOL =
        TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(Athland.MODID, "mixed_seed_pool"));
}
