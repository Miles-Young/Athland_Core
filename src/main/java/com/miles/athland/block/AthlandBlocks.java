package com.miles.athland.block;

import com.miles.athland.Athland;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Athland 的方块注册。
 */
public final class AthlandBlocks {
    private AthlandBlocks() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Athland.MODID);

    /**
     * 番茄植株：8 个生长阶段（age 0~7），只种在耕地上。
     *
     * <p>方块属性照抄原版小麦，手感、破坏速度、音效与原版作物一致。
     */
    public static final DeferredHolder<Block, Block> TOMATO_CROP = BLOCKS.register("tomato_crop",
        () -> new TomatoCropBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.PLANT)
            .noCollission()
            .randomTicks()
            .instabreak()
            .sound(SoundType.CROP)
            .pushReaction(PushReaction.DESTROY)));
}
