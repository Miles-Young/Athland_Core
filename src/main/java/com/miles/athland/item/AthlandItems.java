package com.miles.athland.item;

import com.miles.athland.Athland;
import com.miles.athland.block.AthlandBlocks;
import com.miles.athland.component.AthlandComponents;
import com.miles.athland.component.OxygenRestore;
import com.miles.athland.entity.AthlandEntities;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemNameBlockItem;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Athland 的物品注册。
 */
public final class AthlandItems {
    private AthlandItems() {}

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Athland.MODID);

    /**
     * 水凝胶：钓鱼可得的渔获，食用后补充 300 tick（15 秒）空气槽，即一次回满默认上限。
     *
     * <p>实际到手约 268 tick：补氧在食用动画（32 tick）播完那一刻才结算，期间空气照常消耗。
     */
    public static final DeferredItem<Item> HYDROGEL = ITEMS.register("hydrogel",
        () -> new Item(new Item.Properties()
            .food(new FoodProperties.Builder()
                .nutrition(2)
                .saturationModifier(0.1F)
                .alwaysEdible()
                .build())
            .component(AthlandComponents.OXYGEN_RESTORE.get(), new OxygenRestore(300))));

    /**
     * 煎蛋：由原版鸡蛋烹饪（熔炉 / 烟熏炉 / 营火）得到的料理。
     *
     * <p>数值对标原版熟牛肉（nutrition 8 / saturationModifier 0.8），是本模组加工类食物的基线档。
     * 不加 {@code alwaysEdible}：与原版熟牛肉一致，饱食度满时不可食用。
     */
    public static final DeferredItem<Item> FRIED_EGG = ITEMS.register("fried_egg",
        () -> new Item(new Item.Properties()
            .food(new FoodProperties.Builder()
                .nutrition(8)
                .saturationModifier(0.8F)
                .build())));

    /**
     * 剥壳咸蛋：咸蛋敲开去壳后的形态，可直接食用。
     *
     * <p>数值与煎蛋同档（nutrition 8 / saturationModifier 0.8）。
     */
    public static final DeferredItem<Item> SALTED_EGG_OPENED = ITEMS.register("salted_egg_opened",
        () -> new Item(new Item.Properties()
            .food(new FoodProperties.Builder()
                .nutrition(8)
                .saturationModifier(0.8F)
                .build())));

    /**
     * 咸蛋：工作台用海带 + 蛋合成，需先敲开去壳才能吃。
     *
     * <p>刻意不带 FOOD 组件 —— {@link Item#use} 会因此不进入进食，敲开逻辑得以独占右键。
     */
    public static final DeferredItem<Item> SALTED_EGG = ITEMS.register("salted_egg",
        () -> new OpenableFoodItem(() -> SALTED_EGG_OPENED.get(), new Item.Properties()));

    /**
     * 剥壳皮蛋：皮蛋敲开去壳后的形态，可直接食用。
     *
     * <p>数值与煎蛋同档（nutrition 8 / saturationModifier 0.8）。
     */
    public static final DeferredItem<Item> PIDAN_OPENED = ITEMS.register("pidan_opened",
        () -> new Item(new Item.Properties()
            .food(new FoodProperties.Builder()
                .nutrition(8)
                .saturationModifier(0.8F)
                .build())));

    /**
     * 皮蛋：工作台用下界石英 + 岩浆膏 + 蛋合成，需先敲开去壳才能吃。
     *
     * <p>与咸蛋同理，未开壳形态不带 FOOD 组件。
     */
    public static final DeferredItem<Item> PIDAN = ITEMS.register("pidan",
        () -> new OpenableFoodItem(() -> PIDAN_OPENED.get(), new Item.Properties()));

    /**
     * 混合种子：破坏杂草（短草 / 高草 / 蕨 / 大蕨）时概率获得，右键在耕地上种下一株随机作物。
     *
     * <p>候选作物来自 {@code athland:mixed_seed_pool} 标签。
     */
    public static final DeferredItem<Item> MIXED_SEEDS = ITEMS.register("mixed_seeds",
        () -> new MixedSeedsItem(new Item.Properties()));

    /**
     * 番茄种子：番茄植株方块的 BlockItem（与原版 {@code minecraft:wheat_seeds} 同构）。
     *
     * <p>因此种植规则直接复用原版 {@code BlockItem#place}，也天然能被混合种子委托种植。
     *
     * <p>用 {@link ItemNameBlockItem} 而不是 {@link BlockItem}：普通 BlockItem 的
     * {@code getDescriptionId()} 继承自方块，会导致物品名被显示成方块名；原版的小麦种子同理。
     */
    public static final DeferredItem<Item> TOMATO_SEEDS = ITEMS.register("tomato_seeds",
        () -> new ItemNameBlockItem(AthlandBlocks.TOMATO_CROP.get(), new Item.Properties()));

    /**
     * 番茄：番茄植株成熟收获的果实。
     *
     * <p>营养 4 点（2 格），饱和度 0.3（实际 2.4），对标原版苹果。
     */
    public static final DeferredItem<Item> TOMATO = ITEMS.register("tomato",
        () -> new Item(new Item.Properties()
            .food(new FoodProperties.Builder()
                .nutrition(4)
                .saturationModifier(0.3F)
                .build())));

    /**
     * 金番茄：成熟番茄植株收获时约 2% 概率额外掉落。
     *
     * <p>营养 8 点（4 格），饱和度 0.8（实际 12.8），对标熟牛肉 / 煎蛋档；
     * 额外给生命恢复 II 30 秒。
     */
    public static final DeferredItem<Item> GOLDEN_TOMATO = ITEMS.register("golden_tomato",
        () -> new Item(new Item.Properties()
            .food(new FoodProperties.Builder()
                .nutrition(8)
                .saturationModifier(0.8F)
                .effect(() -> new MobEffectInstance(MobEffects.REGENERATION, 600, 1), 1.0F)
                .build())));

    /**
     * 番茄种子包：原版工作台用 9 个番茄种子合成，右键耕地一次铺满 3×3。
     *
     * <p>一次性消耗；没用上的种子退回玩家背包。
     */
    public static final DeferredItem<Item> TOMATO_SEED_PACKET = ITEMS.register("tomato_seed_packet",
        () -> new TomatoSeedPacketItem(new Item.Properties()));

    /**
     * 莫拉·角铃召唤蛋：调试 / 测试用，用来把 NPC 召唤到身边。
     *
     * <p>用 NeoForge 的 {@link DeferredSpawnEggItem} 而不是原版 {@code SpawnEggItem}：
     * 后者的构造器接受 {@code EntityType} 实例，在注册期取 {@code DeferredHolder.get()}
     * 会拿到未绑定的值；前者接受 {@code Supplier}，可以安全地延迟解析。
     *
     * <p>背景色与高亮色都给 {@code 0xFFFFFF}（纯白）：召唤蛋的贴图会被这两个颜色相乘，
     * 而本模组的召唤蛋图标是美术手绘的彩色图形（兜帽 + 铃铛），一旦被染色就会失真。
     * 贴图本身用普通的 {@code item/generated} 模型，不套原版的蛋形模板。
     */
    public static final DeferredItem<Item> MOLA_SPAWN_EGG = ITEMS.register("mola_spawn_egg",
        () -> new DeferredSpawnEggItem(AthlandEntities.MOLA, 0xFFFFFF, 0xFFFFFF, new Item.Properties()));
}
