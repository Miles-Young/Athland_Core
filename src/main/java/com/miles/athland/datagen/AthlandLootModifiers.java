package com.miles.athland.datagen;

import com.miles.athland.Athland;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.data.GlobalLootModifierProvider;
import net.neoforged.neoforge.common.loot.AddTableLootModifier;
import net.neoforged.neoforge.common.loot.LootTableIdCondition;

/**
 * 产出 Athland 的全局战利品修改器（GLM）。
 *
 * <p>钓鱼：用 {@code neoforge:add_table} 把自建子表挂到原版 {@code minecraft:gameplay/fishing} 上：
 * 原版表加载后冻结、条目列表不可安全改写，而 GLM 是 NeoForge 为此场景提供的官方机制。
 *
 * <p>杂草：同一机制挂到原版草 / 蕨的四张方块战利品表上，让破坏杂草时额外有概率掉混合种子。
 */
public class AthlandLootModifiers extends GlobalLootModifierProvider {
    /** 目标：原版钓鱼总表。 */
    private static final ResourceLocation VANILLA_FISHING =
        ResourceLocation.withDefaultNamespace("gameplay/fishing");

    /** 目标：原版短草 / 高草 / 蕨 / 大蕨的方块战利品表（都是顶层表，GLM 才会生效）。 */
    private static final ResourceLocation VANILLA_SHORT_GRASS =
        ResourceLocation.withDefaultNamespace("blocks/short_grass");
    private static final ResourceLocation VANILLA_TALL_GRASS =
        ResourceLocation.withDefaultNamespace("blocks/tall_grass");
    private static final ResourceLocation VANILLA_FERN =
        ResourceLocation.withDefaultNamespace("blocks/fern");
    private static final ResourceLocation VANILLA_LARGE_FERN =
        ResourceLocation.withDefaultNamespace("blocks/large_fern");

    public AthlandLootModifiers(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries, Athland.MODID);
    }

    @Override
    protected void start() {
        add("add_hydrogel_to_fishing",
            new AddTableLootModifier(
                new LootItemCondition[] {
                    LootTableIdCondition.builder(VANILLA_FISHING).build()
                },
                AthlandLootTableProvider.HYDROGEL_FISHING));

        add("add_mixed_seeds_to_short_grass",
            new AddTableLootModifier(
                new LootItemCondition[] {
                    LootTableIdCondition.builder(VANILLA_SHORT_GRASS).build()
                },
                AthlandLootTableProvider.MIXED_SEEDS_FROM_WEEDS));

        add("add_mixed_seeds_to_tall_grass",
            new AddTableLootModifier(
                new LootItemCondition[] {
                    LootTableIdCondition.builder(VANILLA_TALL_GRASS).build()
                },
                AthlandLootTableProvider.MIXED_SEEDS_FROM_WEEDS));

        add("add_mixed_seeds_to_fern",
            new AddTableLootModifier(
                new LootItemCondition[] {
                    LootTableIdCondition.builder(VANILLA_FERN).build()
                },
                AthlandLootTableProvider.MIXED_SEEDS_FROM_WEEDS));

        add("add_mixed_seeds_to_large_fern",
            new AddTableLootModifier(
                new LootItemCondition[] {
                    LootTableIdCondition.builder(VANILLA_LARGE_FERN).build()
                },
                AthlandLootTableProvider.MIXED_SEEDS_FROM_WEEDS));
    }
}
