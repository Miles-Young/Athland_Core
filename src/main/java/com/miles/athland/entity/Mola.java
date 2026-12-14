package com.miles.athland.entity;

import com.miles.athland.npc.memory.NpcMemory;
import com.miles.athland.npc.session.DialogueSessionRegistry;
import com.miles.athland.npc.trade.NpcTradeData;
import com.miles.athland.npc.trade.NpcTradeRegistry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.EnumSet;
import java.util.Optional;
import java.util.UUID;

/**
 * 莫拉·角铃：会说话、能交易、可招募的 NPC。
 *
 * <p>实体只持有状态与交互入口；对话图、交易池、记忆分别在数据层 / 会话层 / 玩家侧。
 * 战斗走原版 {@link MeleeAttackGoal}，低血认输代替死亡——她是招募门槛，不能被打死。
 */
public class Mola extends PathfinderMob implements Merchant {
    private static final EntityDataAccessor<Boolean> DATA_TAMED =
        SynchedEntityData.defineId(Mola.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER =
        SynchedEntityData.defineId(Mola.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Integer> DATA_COMMAND =
        SynchedEntityData.defineId(Mola.class, EntityDataSerializers.INT);

    private static final int TRADE_DATA_VERSION = 1;
    private static final float YIELD_HEALTH = 6.0F;

    public static final ResourceLocation FIRST_DIALOGUE =
        ResourceLocation.fromNamespaceAndPath("athland", "mola_first_meeting");
    public static final ResourceLocation GREETING_DIALOGUE =
        ResourceLocation.fromNamespaceAndPath("athland", "mola_greeting");
    public static final ResourceLocation RECRUIT_DIALOGUE =
        ResourceLocation.fromNamespaceAndPath("athland", "mola_recruit");

    /** 伙伴指令，与参考设计的 FOLLOW / STAY / WANDER 对齐。 */
    public enum Command {
        FOLLOW(0), STAY(1), WANDER(2);

        private final int id;

        Command(int id) {
            this.id = id;
        }

        public int id() {
            return this.id;
        }

        public String translationKey() {
            return "command.athland.mola." + this.id;
        }

        static Command fromId(int id) {
            for (Command command : values()) {
                if (command.id == id) {
                    return command;
                }
            }
            return WANDER;
        }
    }

    @Nullable
    private Player tradingPlayer;
    private MerchantOffers offers = new MerchantOffers();
    private int nextRestockGameTime;
    private int tradeDataVersion;
    private int tradeRevision;

    @Nullable
    private ResourceLocation pendingDialogueId;
    @Nullable
    private String pendingNodeId;
    @Nullable
    private UUID pendingPlayerId;

    /** 本次战斗是否已认输：运行时状态，不落盘；持久事实写在玩家记忆里。 */
    private boolean yielded;

    public Mola(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 20.0)
            .add(Attributes.MOVEMENT_SPEED, 0.25)
            .add(Attributes.FOLLOW_RANGE, 16.0)
            .add(Attributes.ATTACK_DAMAGE, 4.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_TAMED, false);
        builder.define(DATA_OWNER, Optional.empty());
        builder.define(DATA_COMMAND, Command.WANDER.id);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(1, new RandomStrollGoal(this, 0.8) {
            @Override
            public boolean canUse() {
                return super.canUse() && !isBusy() && (!isTamed() || getCommand() == Command.WANDER);
            }

            @Override
            public boolean canContinueToUse() {
                return super.canContinueToUse() && !isBusy() && (!isTamed() || getCommand() == Command.WANDER);
            }
        });
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0D, false) {
            @Override
            public boolean canUse() {
                return !yielded && !isBusy() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !yielded && !isBusy() && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(3, new FollowOwnerGoal());
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new DefendOwnerGoal());
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            return;
        }
        DialogueSessionRegistry.endInvalidSessions(this);
        updateOffers();

        if (isTamed() && getCommand() == Command.STAY) {
            this.getNavigation().stop();
            var motion = this.getDeltaMovement();
            this.setDeltaMovement(0.0D, motion.y, 0.0D);
        } else if (isBusy()) {
            // 说话 / 交易时不挪窝：停导航 + 清水平速度（残速会让 NPC 继续滑行）。
            this.getNavigation().stop();
            var motion = this.getDeltaMovement();
            this.setDeltaMovement(0.0D, motion.y, 0.0D);
        }
        if (this.yielded && this.getHealth() >= this.getMaxHealth()) {
            this.yielded = false;
        }
        LivingEntity target = this.getTarget();
        if (target != null && !this.yielded && this.getHealth() <= YIELD_HEALTH) {
            yieldTo(target);
        }

        // 对话里的「挑战」选项写旗标；这里把它转成实际敌对目标（主动攻击同样会触发 HurtByTargetGoal）。
        if (!isTamed() && !this.yielded && this.getTarget() == null) {
            Player nearest = this.level().getNearestPlayer(this, 8.0D);
            if (nearest instanceof ServerPlayer serverPlayer
                && NpcMemory.hasFlag(serverPlayer, NpcMemory.MOLA, "mola_challenge_requested")
                && !NpcMemory.hasFlag(serverPlayer, NpcMemory.MOLA, "mola_challenge_won")) {
                this.setTarget(nearest);
                this.setAggressive(true);
            }
        }
    }

    /** 认输后不再受伤：招募门槛不能被打死，血量也不会被继续清空。 */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        return !this.yielded && super.hurt(source, amount);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (held.is(Items.NAME_TAG)) {
            return InteractionResult.PASS;
        }
        boolean ownerCommand = isTamed() && isOwner(player) && player.isCrouching();
        if (!(player instanceof ServerPlayer serverPlayer)) {
            // 客户端只表态，逻辑全在服务端；两边都 SUCCESS 才不会出现「挥了手没反应」。
            return InteractionResult.SUCCESS;
        }
        if (this.tradingPlayer != null) {
            return InteractionResult.PASS;
        }
        if (ownerCommand) {
            cycleCommand();
            serverPlayer.displayClientMessage(Component.translatable(getCommand().translationKey()), true);
            return InteractionResult.SUCCESS;
        }

        ResourceLocation dialogueId;
        if (!isTamed()
            && NpcMemory.hasFlag(serverPlayer, NpcMemory.MOLA, "mola_challenge_won")) {
            dialogueId = RECRUIT_DIALOGUE;
        } else if (NpcMemory.hasFlag(serverPlayer, NpcMemory.MOLA, "met_mola")) {
            dialogueId = GREETING_DIALOGUE;
        } else {
            dialogueId = FIRST_DIALOGUE;
        }
        DialogueSessionRegistry.start(serverPlayer, this, dialogueId);
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        if (this.yielded || this.tradingPlayer != null) {
            return false;
        }
        if (target instanceof Player player && (player.isCreative() || player.isSpectator())) {
            return false;
        }
        return super.canAttack(target);
    }

    private void yieldTo(LivingEntity attacker) {
        this.setTarget(null);
        this.setAggressive(false);
        this.getNavigation().stop();
        this.yielded = true;
        if (attacker instanceof ServerPlayer serverPlayer) {
            NpcMemory.setFlag(serverPlayer, NpcMemory.MOLA, "mola_challenge_won");
            serverPlayer.displayClientMessage(Component.translatable("message.athland.mola.yield"), true);
        }
    }

    /** 对应参考设计的 recruitAsCompanion；由 recruit_mola 对话节点调用。 */
    public void recruitAsCompanion(ServerPlayer player) {
        if (isTamed()) {
            return;
        }
        this.entityData.set(DATA_TAMED, true);
        this.entityData.set(DATA_OWNER, Optional.of(player.getUUID()));
        setCommand(Command.FOLLOW);
        setPersistenceRequired();
        this.yielded = false;
        this.setTarget(null);
        NpcMemory.setFlag(player, NpcMemory.MOLA, "mola_recruited");
        player.displayClientMessage(Component.translatable("message.athland.mola.recruited"), false);
    }

    public boolean isTamed() {
        return this.entityData.get(DATA_TAMED);
    }

    public Optional<UUID> getOwnerUUID() {
        return this.entityData.get(DATA_OWNER);
    }

    @Nullable
    public Player getOwner() {
        return this.getOwnerUUID().map(this.level()::getPlayerByUUID).orElse(null);
    }

    public boolean isOwner(Player player) {
        return this.getOwnerUUID().filter(player.getUUID()::equals).isPresent();
    }

    public Command getCommand() {
        return Command.fromId(this.entityData.get(DATA_COMMAND));
    }

    public void setCommand(Command command) {
        this.entityData.set(DATA_COMMAND, command.id);
        if (command == Command.STAY) {
            this.getNavigation().stop();
            this.setTarget(null);
        }
    }

    private void cycleCommand() {
        Command[] commands = Command.values();
        setCommand(commands[(getCommand().ordinal() + 1) % commands.length]);
    }

    @Override
    public boolean isPersistenceRequired() {
        return isTamed();
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return !isTamed();
    }

    /** 正在对话或正在交易：这两种时候 NPC 站住别乱走。 */
    private boolean isBusy() {
        return this.tradingPlayer != null || DialogueSessionRegistry.isTalkingWith(this);
    }

    // ---------------------------------------------------------------- 交易

    private void updateOffers() {
        if (this.tradingPlayer != null) {
            // 交易界面开着时不换货架：客户端持有的是旧副本，换了会出现「看得见买不到」。
            return;
        }
        NpcTradeData data = NpcTradeRegistry.get(NpcMemory.MOLA);
        if (data == null) {
            if (!this.offers.isEmpty()) {
                this.offers = new MerchantOffers();
            }
            return;
        }
        boolean versionChanged = this.tradeDataVersion != TRADE_DATA_VERSION;
        boolean revisionChanged = this.tradeRevision != NpcTradeRegistry.revision();
        boolean restockDue = this.nextRestockGameTime <= this.level().getGameTime();
        if (versionChanged || revisionChanged || restockDue) {
            this.tradeDataVersion = TRADE_DATA_VERSION;
            this.tradeRevision = NpcTradeRegistry.revision();
            this.offers = NpcTradeRegistry.roll(data, this.getRandom());
            this.nextRestockGameTime = (int) (this.level().getGameTime() + data.restockIntervalTicks());
        }
    }

    /** 对话节点 open_trade 的落点；挂起信息不落盘。 */
    public void openDialogueTrade(ServerPlayer player, ResourceLocation dialogueId, String nodeId) {
        if (this.offers.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.athland.trade.empty"), false);
            return;
        }
        this.pendingDialogueId = dialogueId;
        this.pendingNodeId = nodeId;
        this.pendingPlayerId = player.getUUID();
        setTradingPlayer(player);
        openTradingScreen(player, getDisplayName(), 1);
    }

    @Override
    public void setTradingPlayer(@Nullable Player player) {
        this.tradingPlayer = player;
        if (this.level().isClientSide() || player != null || this.pendingPlayerId == null) {
            return;
        }
        ServerPlayer serverPlayer = this.level().getServer().getPlayerList().getPlayer(this.pendingPlayerId);
        ResourceLocation dialogueId = this.pendingDialogueId;
        String nodeId = this.pendingNodeId;
        this.pendingDialogueId = null;
        this.pendingNodeId = null;
        this.pendingPlayerId = null;
        if (serverPlayer != null && dialogueId != null && nodeId != null) {
            DialogueSessionRegistry.resume(serverPlayer, this, dialogueId, nodeId);
        }
    }

    @Override
    @Nullable
    public Player getTradingPlayer() {
        return this.tradingPlayer;
    }

    @Override
    public MerchantOffers getOffers() {
        return this.offers;
    }

    @Override
    public void overrideOffers(MerchantOffers offers) {
        this.offers = offers;
    }

    @Override
    public void notifyTrade(MerchantOffer offer) {
        offer.increaseUses();
    }

    @Override
    public void notifyTradeUpdated(ItemStack stack) {
        // 不播村民交易音；莫拉的反馈走对话 / 动作条。
    }

    @Override
    public int getVillagerXp() {
        return 0;
    }

    @Override
    public void overrideXp(int xp) {
        // 不给交易经验。
    }

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Override
    @Nullable
    public SoundEvent getNotifyTradeSound() {
        return null;
    }

    @Override
    public boolean isClientSide() {
        return this.level().isClientSide();
    }

    @Override
    @Nullable
    public SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    public void playSound(SoundEvent sound, float volume, float pitch) {
        if (sound == SoundEvents.VILLAGER_YES || sound == SoundEvents.VILLAGER_NO
            || sound == SoundEvents.VILLAGER_TRADE || sound == SoundEvents.VILLAGER_CELEBRATE
            || sound == SoundEvents.VILLAGER_AMBIENT) {
            return;
        }
        super.playSound(sound, volume, pitch);
    }

    @Override
    public void setCustomName(@Nullable Component name) {
        // 固定名字是设定的一部分，禁止改名牌。
    }

    @Override
    @Nullable
    public Component getCustomName() {
        return null;
    }

    @Override
    public boolean hasCustomName() {
        return false;
    }

    // ---------------------------------------------------------------- 存档

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Tamed", isTamed());
        this.getOwnerUUID().ifPresent(uuid -> tag.putString("OwnerUUID", uuid.toString()));
        tag.putInt("Command", getCommand().id);
        tag.putInt("TradeDataVersion", this.tradeDataVersion);
        tag.putInt("NextRestockGameTime", this.nextRestockGameTime);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(DATA_TAMED, tag.getBoolean("Tamed"));
        if (tag.contains("OwnerUUID")) {
            UUID uuid = java.util.UUID.fromString(tag.getString("OwnerUUID"));
            this.entityData.set(DATA_OWNER, Optional.of(uuid));
        }
        setCommand(Command.fromId(tag.getInt("Command")));
        this.tradeDataVersion = tag.getInt("TradeDataVersion");
        this.nextRestockGameTime = tag.getInt("NextRestockGameTime");
        this.tradeRevision = NpcTradeRegistry.revision();
        this.yielded = false;
    }

    /** 护主：主人刚被谁打了，就短暂把对方当目标；认输 / 交易中停用。 */
    private final class DefendOwnerGoal extends Goal {
        @Nullable
        private LivingEntity attacker;

        private DefendOwnerGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            Player owner = getOwner();
            if (owner == null || !isTamed() || yielded || isBusy()) {
                return false;
            }
            LivingEntity suspect = owner.getLastHurtByMob();
            if (suspect == null || suspect == Mola.this || !suspect.isAlive()) {
                return false;
            }
            this.attacker = suspect;
            return Mola.this.distanceToSqr(suspect) < 144.0D;
        }

        @Override
        public boolean canContinueToUse() {
            return this.attacker != null && this.attacker.isAlive() && isTamed() && !yielded && !isBusy();
        }

        @Override
        public void start() {
            Mola.this.setTarget(this.attacker);
            Mola.this.setAggressive(true);
        }

        @Override
        public void stop() {
            this.attacker = null;
        }
    }

    /** FOLLOW：同维度跟随主人；不做跨维度迁移（v2）。 */
    private final class FollowOwnerGoal extends Goal {
        private int ticksUntilPath;

        private FollowOwnerGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            Player owner = getOwner();
            return owner != null && isTamed() && getCommand() == Command.FOLLOW
                && !yielded && !isBusy() && getTarget() == null
                && owner.level() == Mola.this.level()
                && Mola.this.distanceToSqr(owner) > 10.0D;
        }

        @Override
        public boolean canContinueToUse() {
            Player owner = getOwner();
            return owner != null && isTamed() && getCommand() == Command.FOLLOW
                && !yielded && !isBusy() && getTarget() == null
                && owner.level() == Mola.this.level()
                && Mola.this.distanceToSqr(owner) > 4.0D;
        }

        @Override
        public void start() {
            this.ticksUntilPath = 0;
        }

        @Override
        public void tick() {
            if (--this.ticksUntilPath > 0) {
                return;
            }
            this.ticksUntilPath = 10;
            Player owner = getOwner();
            if (owner != null) {
                Mola.this.getNavigation().moveTo(owner, 1.0D);
            }
        }

        @Override
        public void stop() {
            Mola.this.getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }
    }
}
