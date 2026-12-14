package com.miles.athland.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * 莫拉·角铃：艾瑟兰的行商 NPC。
 *
 * <p>本轮只做「召唤测试」所需的最小实现：实体本身 + 模型渲染 + 召唤蛋。
 * 对话、交易、记忆、闲聊等系统见 {@code docs/design/npc_mola.md}，待设计确认后另行实现。
 *
 * <p>没有攻击目标，也没有 {@code MeleeAttackGoal}——莫拉不主动攻击；
 * {@code ATTACK_DAMAGE} 设为 0，被近战打到也不还手。
 */
public class Mola extends PathfinderMob {
    public Mola(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 20.0)
            .add(Attributes.MOVEMENT_SPEED, 0.25)
            .add(Attributes.FOLLOW_RANGE, 16.0)
            .add(Attributes.ATTACK_DAMAGE, 0.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(2, new RandomStrollGoal(this, 0.8));
    }

    /**
     * 不做持久化：沿用原版 ambient 生物的淡出规则，玩家走远后 NPC 自然消失。
     *
     * <p>NPC 的跨会话记忆存在玩家身上（见设计文档 §4.5），所以实体消失不丢记忆。
     */
    @Override
    public boolean isPersistenceRequired() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return true;
    }
}
