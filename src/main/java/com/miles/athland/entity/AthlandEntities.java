package com.miles.athland.entity;

import com.miles.athland.Athland;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Athland 的实体注册。
 */
public final class AthlandEntities {
    private AthlandEntities() {}

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
        DeferredRegister.create(Registries.ENTITY_TYPE, Athland.MODID);

    /**
     * 莫拉·角铃：艾瑟兰的行商 NPC。
     *
     * <p>类别取 {@link MobCategory#AMBIENT}：{@code MISC} 被 {@code NaturalSpawner} 排除
     * （永远不会被自然刷出），{@code MONSTER} 在和平难度不生成，{@code CREATURE} 与全部
     * 原版动物共享上限 10 而常年饱和。只有 {@code AMBIENT} 能既自然生成又不抢原版动物的额度。
     *
     * <p>尺寸 0.6 × 1.95 与原版 humanoid 一致，匹配 2 格高的模型。
     */
    public static final DeferredHolder<EntityType<?>, EntityType<Mola>> MOLA =
        ENTITY_TYPES.register("mola", () -> EntityType.Builder.of(Mola::new, MobCategory.AMBIENT)
            .sized(0.6F, 1.95F)
            .clientTrackingRange(32)
            .updateInterval(2)
            .build("mola"));
}
