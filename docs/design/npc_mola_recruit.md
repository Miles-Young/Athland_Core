# NPC-莫拉·角铃 · 战斗 / 招募 / 伙伴（npc_mola_recruit）

> **状态：2026-12-14 已按 §9 定稿施工（战斗 A / 认输 A / 伙伴 A / 入口 B），待实机验收后微调。**
>
> 战斗 / 认输 / 招募 / 三指令伙伴已落到 `Mola.java`；招募入口改走 `recruit_mola` 对话节点
> （对话系统已纳入施工，见 [`npc_mola_dialogue.md`](npc_mola_dialogue.md)），不再右键直连。
>
> 本文只写「战斗 → 招募 → 伙伴」这一条链路。实体本体见 [`npc_mola.md`](npc_mola.md)，
> 交易数据与对话设计见 [`npc_mola_dialogue.md`](npc_mola_dialogue.md)。
>
> 参考对象：`LilRicefield/saints-dragons` 1.20.1 分支的常春藤-夹竹桃
> （`IvyTheDragonMerchant` / `IvyCombatBrain` / `IvyCompanionController`）。
> 用户口径是「**先战斗**」；Ivy 原版是「完成前置任务 → 对话节点招募」，
> 本设计把战斗改成招募前置门槛，属于**主动偏差**，口径见 §9。

---

## 1. 背景

参考模组把同一个 NPC 拆成三层，值得照抄的是**边界**，不是代码：

| 层 | Ivy 的做法 | 关键事实 |
|---|---|---|
| 战斗 | `IvyCombatBrain` 的拳击/剑术状态机（进入姿态 → 绕圈/贴近/闪避/连击 → 撤退恢复 → 退出） | **野生 Ivy 不主动打玩家**（`canTargetForCombat()` 只在已驯服时允许玩家目标）；受击才进入反应目标。倒地/复活只对已驯服生效 |
| 招募 | 对话节点 `type: "recruit_ivy"` → `recruitAsCompanion(player)` | 节点位于 `quest_cindervane_complete.json` 末尾；前置是完成「驯服 Cindervane」任务。不是打赢就收 |
| 伙伴 | `tame / owner_uuid / command` 同步数据 + NBT；`FOLLOW / STAY / WANDER` | Shift+右键循环指令；主人受击时反击；跨维度跟随；章鱼玩偶召回；专属背包；倒地可救援 |

Athland 没有 GeckoLib、没有任务系统、没有伙伴背包基建，也不会为莫拉做 84 个动画。
所以这里只取**机制骨架**：战斗认输 → 玩家获得招募资格 → 招募写入主人与指令 →
伙伴跟随/停留/游荡/护主 → 交易照常。动画沿用现有 `HumanoidModel#setupAnim`。

---

## 2. 目标 / 非目标

**目标**

1. 野生莫拉被攻击时会反击（近战），低血量时**认输**而不是死亡；认输后对该玩家不再敌对。
2. 打赢后玩家可招募莫拉：写入主人 UUID、指令默认 `FOLLOW`、实体持久化不再淡出。
3. 伙伴基础行为：`FOLLOW / STAY / WANDER` 三指令循环、跟随、停留、游荡、主人受击时反击。
4. 战斗 / 认输 / 招募 / 交易之间互斥清晰，不会出现「边打边交易」。
5. 零新增依赖（不引 GeckoLib、Cloth Config）。

**非目标（v1 不做）**

- 不做 Ivy 式的十状态 boxer 状态机、剑术、毒箭、闪避、绕圈、连击、撤退吃喝恢复。
- 不做任务系统；用「战斗认输旗标」替代 Ivy 的前置任务。
- 不做跨维度跟随、玩偶召回、伙伴背包、倒地/救援、伙伴装备栏（v2 再评估）。
- 不做玩家自取名、不做 NPC 之间社交、不做 NPC 主动攻击玩家。
- 不做新动画资源；攻击/认输用原版 humanoid 摆臂 + 姿态切换表达。

---

## 3. 需求与约束

| 项 | 值 | 来源 |
|---|---|---|
| MC / 加载器 / Java | 1.21.1 / NeoForge 21.1.251 / 21 | AGENTS.md §2 |
| 实体 | `athland:mola`，现为 `PathfinderMob` | [`npc_mola.md`](npc_mola.md) |
| 交易 | 实现 `Merchant`，数据格式见 `npc_mola_dialogue.md` §4.3 | 本文不重复交易数据设计 |
| 战斗 AI | `MeleeAttackGoal` + `HurtByTargetGoal`（原版，固定 ~20 tick 攻击间隔） | 本地 1.21.1 sources jar |
| 同步状态 | `SynchedEntityData.defineId(Class, EntityDataSerializer)`；`BOOLEAN` / `INT` / `OPTIONAL_UUID` | 本地 1.21.1 sources jar |
| 实体存档 | `addAdditionalSaveData(CompoundTag)` / `readAdditionalSaveData(CompoundTag)`；**没有** `ValueInput/ValueOutput` | AGENTS.md §5 |
| 玩家记忆 | `IEntityExtension#getPersistentData()`，键 `athland:npc_memory` → `athland:mola` → `Flags` | `npc_mola_dialogue.md` §4.5 |
| 事件 | 独立 `@EventBusSubscriber` + `static` 方法 | AGENTS.md §5 |
| 新增依赖 | 无 | AGENTS.md §4 |

---

## 4. 设计思路

### 4.1 对 Ivy 的取舍

| 维度 | Ivy | 莫拉 v1 | 理由 |
|---|---|---|---|
| 野生攻击性 | 不主动打玩家，受击才反击 | 同 | 商人 NPC 不该主动袭击玩家 |
| 战斗实现 | `IvyCombatBrain` 十状态机 + GeckoLib 动画 | `MeleeAttackGoal` + `HurtByTargetGoal`，低血认输 | 不引 GeckoLib；先验证「能打、能认输」闭环 |
| 战斗产物 | 无投降；低血撤退吃喝；已驯服才倒地 | 低血认输，不掉落、不死亡 | 用户口径「先战斗」，战斗是招募门槛，不能把 NPC 打死 |
| 招募触发 | 任务完成后对话节点 `recruit_ivy` | 认输旗标 + 对话节点 `recruit_mola` | 对话系统已纳入施工（§9 入口 B），右键只负责开对话 |
| 伙伴状态 | `Tame` + `OwnerUUID` + `Command` 同步数据/NBT | 同 | 原版 `TamableAnimal` 语义可照搬字段，但不继承它（莫拉是 `PathfinderMob`） |
| 指令 | `FOLLOW(0) / STAY(1) / WANDER(2)`，Shift+右键循环 | 同 | 交互方式零学习成本 |
| 护主 | 读 `owner.getLastHurtByMobTimestamp()` 定向反击 | 同（简化版：只认「最近打过主人的生物」） | 比 `NearestAttackableTargetGoal` 精准，且不误伤 |
| 跨维度 | `followOwnerAcrossDimension()` + `summonNear()` | 不做 | 需要维度切换事件与传送落点校验，v2 |
| 倒地/救援 | 驯服后致死转倒地，主人右键累计复活 | 不做 | 依赖动画与仇恨清理，v2 |
| 背包/玩偶 | 32 格伙伴背包 + 绑定玩偶召回 | 不做 | 需要 Menu/Screen + Data Component，v2 |

### 4.2 状态与存储

**实体同步数据**（`SynchedEntityData`）

| 字段 | 类型 | 默认 | 说明 |
|---|---|---|---|
| `DATA_TAMED` | `BOOLEAN` | false | 是否已招募 |
| `DATA_OWNER_UUID` | `OPTIONAL_UUID` | empty | 主人 UUID |
| `DATA_COMMAND` | `INT` | `WANDER(2)` | 当前指令；招募时置 `FOLLOW(0)` |
| `DATA_YIELDED` | `BOOLEAN` | false | 本次战斗是否已认输（运行时状态，不落盘） |

**NBT**（实体）

```
Tamed       = 1
OwnerUUID   = <UUID>
Command     = 0
TradeDataVersion / NextRestockGameTime   ← 交易系统字段，见 npc_mola_dialogue.md §4.3
```

`DATA_YIELDED` 不落盘：认输的**持久事实**写在玩家侧记忆里，实体重载后再由旗标推导招募资格。

**玩家记忆**（`getPersistentData()`，沿用 `npc_mola_dialogue.md` §4.5 的结构）

```
athland:npc_memory
└─ athland:mola
   └─ Flags = ["mola_challenge_won", ...]
```

旗标按玩家存，所以 A 打赢不影响 B 的挑战；实体侧 `DATA_YIELDED` 只是当前战斗表现。

### 4.3 战斗（v1 最小闭环）

- 属性：`MAX_HEALTH = 20`（不改动）、`ATTACK_DAMAGE` 从 0 改为 **4.0**（平衡值待实机调）、`FOLLOW_RANGE = 16`。
- Goal（优先级从高到低）：
  1. `LookAtPlayerGoal`（对话/交易时仍看向玩家）
  2. 交易/对话/认输状态下禁用的 `RandomStrollGoal`
  3. `MeleeAttackGoal(this, 1.0D, false)`——仅在有 `target` 时启用
  4. 玩家/伙伴移动目标（见 §4.5）
- Target：
  - `HurtByTargetGoal(this)`——谁打她，她把谁设为目标。
  - 覆写 `canAttack(LivingEntity)`：未认输时允许对攻击她的玩家/生物反击；**绝不主动把玩家设为目标**；认输后对已打赢的玩家返回 false。
- 认输条件：`tick()` 中若处于战斗且 `getHealth() <= 6.0F`（30%），触发 `yield()`：
  - `setTarget(null)`、`setAggressive(false)`、`getNavigation().stop()`、清交易玩家；
  - `DATA_YIELDED = true`，不再攻击；
  - 给攻击者写玩家记忆旗标 `mola_challenge_won`；
  - action bar 播一句认输提示（不进聊天框，沿用闲聊呈现方式）。
- 认输后：**不死亡、不掉落、不重置血量到满**（保留残血，靠时间/治疗恢复，v1 不做吃喝恢复）。
- 玩家死亡 / 退出 / 走远：不留会话，认输旗标仍在记忆里，下次右键可直接招募。

> 与 Ivy 的差异：Ivy 没有投降，只有「野生不把玩家当目标」和「已驯服倒地」。
> 我们把低血认输作为招募门槛，是有意设计，不是照搬。

### 4.4 招募与入口

**招募动作**（对应 Ivy 的 `recruitAsCompanion()`）：

```java
entityData.set(DATA_TAMED, true);
entityData.set(DATA_OWNER_UUID, Optional.of(player.getUUID()));
setCommand(CompanionCommand.FOLLOW.id);
setPersistenceRequired();     // 不因距离淡出
```

**右键分流**（`mobInteract()`，服务端权威）：

| 状态 | 行为 |
|---|---|
| 正在交易 | 忽略交互 |
| 未招募 + 有 `mola_challenge_won` 旗标 | 打开招募对话（`recruit_mola` 节点） |
| 未招募 + 无旗标 | 打开对话（首次见面 / 招呼，按记忆里的 `met_mola` 分流） |
| 已招募 + 主人 + 潜行右键 | 循环指令 |
| 已招募（主人或访客）+ 普通右键 | 打开对话（招呼） |

> **入口**：与 Ivy 一致，交易与招募都从对话节点进入（`open_trade` / `recruit_mola`），
> 右键只负责「开对话」；交易关闭后由 `setTradingPlayer(null)` 回调回到原对话节点。

### 4.5 伙伴行为

- 指令枚举：`FOLLOW(0) / STAY(1) / WANDER(2)`；`cycleCompanionCommand()` 按序循环。
- 公共门槛：已招募 + 主人同维度 + 无当前战斗目标 + 不在交易/对话中。
- `FOLLOW`：`FollowOwnerGoal`——距离 > 3.16 格开始跟随，≤ 2.24 格停止；用 `getNavigation().moveTo(owner, speed)`，路径失败时直线兜底。v1 **不**做跨维度迁移。
- `STAY`：停导航、清水平速度、清攻击目标；视觉上用 `setupAnim` 的待机/坐姿表达（无新动画）。
- `WANDER`：恢复 `RandomStrollGoal`。
- 护主：读取主人 `getLastHurtByMob()`，命中且在莫拉 12 格内则 `setTarget(...)` 并走战斗 Goal；主人是创造/旁观模式时由 `canAttack` 统一拒绝。
- 已招募后 `removeWhenFarAway()` 返回 false；未招募时沿用现有 ambient 淡出规则。

### 4.6 与交易的互斥

- 战斗、认输未处理的交互、对话期间不允许开交易界面。
- 招募时清掉战斗目标和交易玩家。
- `Merchant#setTradingPlayer` 覆写两用：交易玩家从有变无时**回到挂起的对话节点**（`npc_mola_dialogue.md` §4.7）；其余情况只做清理。
- 交易实现完全按 `npc_mola_dialogue.md` §4.3：原版 `MerchantMenu`、原版 `MerchantScreen`、数据包交易池。

---

## 5. 文件规划（确认后施工）

**修改**

```
src/main/java/com/miles/athland/entity/Mola.java                 战斗/认输/招募/伙伴状态与交互，并实现 Merchant
src/main/java/com/miles/athland/event/AthlandEntityEvents.java   属性表（ATTACK_DAMAGE 调整）
src/main/resources/assets/athland/lang/en_us.json                 指令提示 / 认输提示
src/main/resources/assets/athland/lang/zh_cn.json                 同上
```

**新建**

```
src/main/java/com/miles/athland/npc/memory/NpcMemory.java          玩家侧旗标读写（与对话系统共用）
src/main/java/com/miles/athland/npc/trade/NpcTradeRegistry.java     交易池 + revision
src/main/java/com/miles/athland/npc/trade/NpcTradeReloadListener.java
src/main/resources/data/athland/npc_trades/mola.json                原版物品兑换货架
src/main/resources/data/athland/dialogues/mola_recruit.json        招募对话（recruit_mola 节点）
```

> 伙伴的 Goal（跟随 / 停留 / 游荡 / 护主）最终落在 `Mola.java` 的内部类里
> （`FollowOwnerGoal` / `DefendOwnerGoal`），没有单独的 `MolaCompanionController`：
> 状态（`DATA_COMMAND` / `DATA_OWNER`）本来就在实体上，拆成外部类反而要来回传状态。
>
> 语言条目走 DataGen 的 `AthlandLanguageProvider`，不手写 `src/main/resources/assets/.../lang/`。

交易相关代码与数据以 `npc_mola_dialogue.md` §5 为准；本节只列与战斗/招募重叠的部分。

---

## 6. 验收标准

1. `.\gradlew.bat build --console=plain -q` 通过，无新增依赖。
2. 召唤蛋生成野生莫拉：不主动攻击玩家；玩家攻击后她会反击。
3. 把她打到 30% 血：触发认输，不死亡、不掉落，之后不再攻击该玩家。
4. 认输后右键 → 招募对话 → 选「跟我走吧」→ 招募成功；退出重进后仍是伙伴（主人 UUID / 指令读档正确）。
5. Shift+右键在 `FOLLOW / STAY / WANDER` 间循环；`STAY` 时停止移动且清目标。
6. 主人被怪物攻击时，伙伴状态下莫拉会转而攻击那个怪物。
7. 已招募后玩家走远 128 格，莫拉不淡出；未招募个体仍按 ambient 规则淡出。
8. 战斗/交易/招募互相排斥：战斗中右键无效；交易中不会触发招募。
9. 原版交易界面可用，数据包 `mola.json` 可 `/reload` 热更新，按 `npc_mola_dialogue.md` §6 #9–10 验收。

---

## 7. 风险

| 风险 | 应对 |
|---|---|
| `MeleeAttackGoal` 攻击间隔固定 20 tick，节奏单一 | v1 接受；`IvyCombatBrain` 的多段攻击留 v2，且需要动画支持 |
| 原版 humanoid 模型没有攻击/认输专用动画 | 用 `setupAnim` 的挥臂与头部姿态表达，不引 GeckoLib |
| 已招募个体不淡出导致世界积累实体 | 与 Ivy 同代价；v1 只招募玩家主动打赢的那只，数量可控 |
| 多个玩家同时挑战同一只莫拉 | 认输是实体级运行时状态，旗标是玩家级；v1 以「先认输者获得招募资格」处理 |
| 覆写 `canAttack` 误伤正常被动生物 | 只放行「本实体已将其设为 target」的对象；不做范围攻击 |
| 认输后玩家继续输出把 NPC 打死 | `hurt()` 在认输状态下直接返回 false：不掉血、不清空、不死亡 |
| NBT 旧档缺少新字段 | `readAdditionalSaveData` 对缺失字段给默认值，不抛异常 |

---

## 8. 决策记录

| 日期 | 决策 | 原因 |
|---|---|---|
| 2026-12-14 | 以 saints-dragons 1.20.1 的 Ivy 为参考，但只取机制骨架 | 其战斗/伙伴/动画强依赖 GeckoLib 与 1.20.1 Forge API；本项目零新增依赖 |
| 2026-12-14 | 按用户口径「先战斗」把战斗设为招募前置门槛 | Ivy 原版用任务 + 对话节点招募；这是主动偏差，需人确认 |
| 2026-12-14 | 低血认输而不是死亡/倒地 | 战斗是招募门槛，不能把唯一 NPC 打死；倒地救援留 v2 |
| 2026-12-14 | 伙伴 v1 只做 FOLLOW / STAY / WANDER + 护主 | 跨维度、玩偶、背包、倒地都需要额外基建，与「先战斗」主线无关 |
| 2026-12-14 | v1 右键直连招募/交易，不接对话节点（**已被下一条覆盖**） | 对话/记忆系统当时暂缓；交易机制本身完全按 `npc_mola_dialogue.md` §4.3 实现 |
| 2026-12-14 | 对话系统纳入本次施工；入口改走 `open_trade` / `recruit_mola` 节点 | 用户选择 §9 入口 B；右键只负责「开对话」，交易和招募都由对话节点驱动 |

---

## 9. 口径定稿（2026-12-14，已编码）

1. **战斗触发 → A**：玩家攻击后才反击，野生莫拉不主动打人。对话里的「挑战」选项只写一个旗标，由实体在附近把它转成敌对目标，等价于玩家主动发起；不新增物品。
2. **认输阈值与后果 → A**：血量 ≤ 30%（20 心的 6 点）认输；认输后不再受伤、不清空血量、不死亡。运行时 `yielded` 不落盘，持久事实是玩家记忆里的 `mola_challenge_won`。
3. **伙伴 v1 范围 → A**：FOLLOW / STAY / WANDER + 护主；跨维度、倒地救援、背包留 v2。
4. **入口偏差 → B（用户选择，覆盖原推荐 A）**：右键打开对话；交易走 `open_trade`，招募走 `recruit_mola`。原先「右键直连」的偏差已废弃。

---

## 10. 参考对照（saints-dragons 1.20.1）

| 本文 | Ivy 实现 |
|---|---|
| §4.3 战斗 | `IvyCombatBrain.java`（状态机 `CombatState`、目标优先级 `selectPriorityTarget()`、`applyImpact()`）· `IvyTheDragonMerchant.java:1560-1605`（`hurt()`）· `:1880-1907`（`canTargetForCombat()`） |
| §4.3 认输 | 无对应；Ivy 的低血行为是 `tryStartRetreatRecovery()`（`IvyCombatBrain.java:661-697`）和已驯服倒地（`IvyTheDragonMerchant.java:1643-1664`） |
| §4.4 招募 | `DialogueDefinition.Type.RECRUIT_IVY` · `DialogueSessionRegistry.java:529-534` · `IvyTheDragonMerchant.java:373-379` |
| §4.5 伙伴状态 | `IvyTheDragonMerchant.java:151-156`（同步数据）· `:2337-2449`（NBT）· `:3060-3079`（指令枚举） |
| §4.5 跟随/停留/护主 | `IvyCompanionController.java:86-100`（Goal 工厂）· `:220-308`（Follow）· `:183-218`（Stay）· `:118-138`（护主目标） |
| §4.5 跨维度（v2） | `IvyTheDragonMerchant.java:446-529` |
| §4.6 交易 | `IvyTheDragonMerchant.java:2817-2889` · `DialogueSessionRegistry.java:156-166` |

> 参考模组为 1.20.1 + Forge/Fabric 双加载器，其 API 与本项目（1.21.1 + NeoForge）**不可直接沿用**。
> 所有签名以本地 `build/moddev/artifacts/neoforge-21.1.251-sources.jar` 为准。
