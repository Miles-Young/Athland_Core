package com.miles.athland.datagen;

import com.miles.athland.block.AthlandBlocks;
import com.miles.athland.item.AthlandItems;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import net.minecraft.advancements.critereon.StatePropertiesPredicate;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.data.loot.LootTableSubProvider;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.EmptyLootItem;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.ApplyBonusCount;
import net.minecraft.world.level.storage.loot.functions.ApplyExplosionDecay;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.predicates.LootItemBlockStatePropertyCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;

/**
 * 产出 Athland 自己的战利品表。
 *
 * <p>钓鱼子表 {@code athland:gameplay/fishing/hydrogel}：一次 roll，
 * 权重 5 给水凝胶、权重 95 给空条目，等价于每次钓鱼 5% 概率额外多一件水凝胶。
 *
 * <p>杂草子表 {@code athland:blocks/mixed_seeds_from_weeds}：一次 roll，
 * 12.5% 概率给混合种子。参数逐字段对齐原版 {@code minecraft:blocks/short_grass}
 * 里小麦种子那个条目（幸运加成用 {@code uniform_bonus_count} + {@code bonusMultiplier 2}）。
 */
public class AthlandLootTableProvider extends LootTableProvider {
    /** 自建钓鱼子表。由 {@link AthlandLootModifiers} 挂到原版钓鱼总表上。 */
    public static final ResourceKey<LootTable> HYDROGEL_FISHING =
        ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("athland", "gameplay/fishing/hydrogel"));

    /** 自建杂草子表。由 {@link AthlandLootModifiers} 挂到原版草 / 蕨战利品表上。 */
    public static final ResourceKey<LootTable> MIXED_SEEDS_FROM_WEEDS =
        ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("athland", "blocks/mixed_seeds_from_weeds"));

    /** 番茄植株的战利品表。 */
    public static final ResourceKey<LootTable> TOMATO_CROP =
        ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("athland", "blocks/tomato_crop"));

    /** 混合种子的掉落概率，与原版草丛掉小麦种子同档。 */
    private static final float MIXED_SEEDS_CHANCE = 0.125F;

    /** 成熟番茄植株额外掉金番茄的概率。 */
    private static final float GOLDEN_TOMATO_CHANCE = 0.02F;

    public AthlandLootTableProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, Set.of(HYDROGEL_FISHING, MIXED_SEEDS_FROM_WEEDS, TOMATO_CROP),
            List.of(
                new SubProviderEntry(AthlandFishingLoot::new, LootContextParamSets.FISHING),
                new SubProviderEntry(AthlandWeedsLoot::new, LootContextParamSets.BLOCK),
                new SubProviderEntry(AthlandTomatoCropLoot::new, LootContextParamSets.BLOCK)),
            registries);
    }

    private record AthlandFishingLoot(HolderLookup.Provider registries) implements LootTableSubProvider {
        @Override
        public void generate(BiConsumer<ResourceKey<LootTable>, LootTable.Builder> output) {
            output.accept(
                HYDROGEL_FISHING,
                LootTable.lootTable()
                    .withPool(
                        LootPool.lootPool()
                            .setRolls(ConstantValue.exactly(1.0F))
                            .add(LootItem.lootTableItem(AthlandItems.HYDROGEL.get()).setWeight(5))
                            .add(EmptyLootItem.emptyItem().setWeight(95))
                    )
            );
        }
    }

    private record AthlandWeedsLoot(HolderLookup.Provider registries) implements LootTableSubProvider {
        @Override
        public void generate(BiConsumer<ResourceKey<LootTable>, LootTable.Builder> output) {
            Holder<Enchantment> fortune = registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE);

            output.accept(
                MIXED_SEEDS_FROM_WEEDS,
                LootTable.lootTable()
                    .withPool(
                        LootPool.lootPool()
                            .setRolls(ConstantValue.exactly(1.0F))
                            .add(LootItem.lootTableItem(AthlandItems.MIXED_SEEDS.get())
                                .when(LootItemRandomChanceCondition.randomChance(MIXED_SEEDS_CHANCE))
                                .apply(ApplyBonusCount.addUniformBonusCount(fortune, 2))
                                .apply(ApplyExplosionDecay.explosionDecay()))
                    )
            );
        }
    }

    /**
     * 番茄植株的收获。
     *
     * <p>未成熟只掉种子（类比原版小麦），成熟额外掉果实，并有小概率掉金番茄。
     * 产量用 {@code rolls} 区间而非 {@code set_count} 函数，这样幸运附魔的 {@code bonus_rolls} 同样生效。
     */
    private record AthlandTomatoCropLoot(HolderLookup.Provider registries) implements LootTableSubProvider {
        @Override
        public void generate(BiConsumer<ResourceKey<LootTable>, LootTable.Builder> output) {
            output.accept(
                TOMATO_CROP,
                LootTable.lootTable()
                    .withPool(
                        LootPool.lootPool()
                            .setRolls(UniformGenerator.between(1.0F, 2.0F))
                            .add(LootItem.lootTableItem(AthlandItems.TOMATO_SEEDS.get()))
                    )
                    .withPool(
                        LootPool.lootPool()
                            .setRolls(UniformGenerator.between(1.0F, 3.0F))
                            .when(matureCondition())
                            .add(LootItem.lootTableItem(AthlandItems.TOMATO.get()))
                    )
                    .withPool(
                        LootPool.lootPool()
                            .setRolls(ConstantValue.exactly(1.0F))
                            .when(matureCondition())
                            .when(LootItemRandomChanceCondition.randomChance(GOLDEN_TOMATO_CHANCE))
                            .add(LootItem.lootTableItem(AthlandItems.GOLDEN_TOMATO.get()))
                    )
            );
        }

        /** 成熟（age = 7）条件。两个 pool 各建一次，避免复用同一个 builder。 */
        private static LootItemCondition.Builder matureCondition() {
            return LootItemBlockStatePropertyCondition
                .hasBlockStateProperties(AthlandBlocks.TOMATO_CROP.get())
                .setProperties(StatePropertiesPredicate.Builder.properties()
                    .hasProperty(BlockStateProperties.AGE_7, CropBlock.MAX_AGE));
        }
    }
}
