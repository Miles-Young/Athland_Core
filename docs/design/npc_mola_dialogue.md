# NPC-莫拉·角铃 · 对话 / 交易 / 记忆系统（npc_mola_dialogue）

> **状态：2026-12-14 更新——对话 / 交易 / 记忆已进入施工；闲聊 / 自然生成 / 配置仍暂缓。**
>
> 交易按 §4.3 的 `Merchant` + 原版交易界面 + JSON 交易池实现，初始货架用原版物品兑换（§9 选项 A）。
> 对话按 §4.4 / §4.6 / §4.7 / §4.11 / §4.12 实现：数据驱动对话图、服务端权威会话、三个 payload、底部对话框。
> 战斗 / 招募 / 伙伴（含「先战斗」口径）另立 [`npc_mola_recruit.md`](npc_mola_recruit.md)。
>
> 本文档同时保留暂缓部分的完整设计（调研结论、机制取舍、数据格式、踩过的坑），
> 排期时可直接施工，不需要重新调研。
>
> 实体本体（模型 / 渲染 / 召唤蛋）已实现，见 [`npc_mola.md`](npc_mola.md)。

## 1. 背景

Athland 目前只有**静态内容**：物品、作物、方块。玩家在艾瑟兰遇到的一切都是「捡起来 / 合成 / 种下去」，没有会说话的角色、没有世界观具象化的载体、没有除原版村民与流浪商人以外的角色。

这与 style.md §1 的定位有一处缺口：Athland 把「新奇」压在**材料**与**装备**两个方向上，但材料与装备目前只能靠「打怪掉落 / 挖矿」这类通用渠道获得——**缺少有性格的来源**。一个能记住你、能跟你说话、拿得出稀有东西的角色，是补上这一层的最短路径。

参考对象：SaintsDragons 模组的「常春藤-夹竹桃」（Ivy the Dragon Merchant，实体 ID `saintsdragons:ivy_oleander`）。它是该模组完成度最高的 NPC，核心结构是：

1. **对话是数据**——一张 JSON 对话图（节点 / 选项 / 条件旗标 / 跨文件跳转），不是硬编码分支；
2. **交易是数据**——JSON 交易池（权重 / roll 次数 / 定期补货）；
3. **对话与交易能互相跳转**——对话里开交易界面，关掉后回到原对话节点；
4. **NPC 记得玩家**——跨会话记住「谁来过、对我的印象如何、聊到哪一步」，据此换一套招呼；
5. **闲聊是另一套东西**——按情境分的短句池，随机播报，和对话完全解耦。

本文取其精华，按 Athland 的技术栈（MC 1.21.1 / NeoForge 21.1.251 / Java 21）与项目约束做减法，落成一份可直接施工的设计。

> **命名说明**：style.md §3（世界观）与 §5（命名规范）仍未定稿。本文用「莫拉·角铃」/ `athland:mola`
> 作为工作名，最终名称与对话文本待 style.md 定稿后统一替换（见 §9）。


---

## 2. 目标 / 非目标（暂缓范围）

**目标**

1. 一个能在世界里自然遇到、会说话、能交易的 NPC（首个实例：莫拉）。
2. **数据驱动的分支对话**：条件选项、跨对话跳转、记忆分流、断点续谈，全部由数据包表达，不写死在代码里。
3. **数据驱动的交易**：交易池按权重抽取、定期补货，数据包重载后立即生效。
4. **跨会话记忆**：NPC 记得玩家的名字、对他的印象、聊过的进度。
5. **情境闲聊**：不进入对话时，按情境随机说一两句。
6. **零新增依赖**：不引入 Geckolib、Cloth Config 等第三方库（AGENTS.md §4）。

**非目标**

- 不做跨维度跟随 / 伙伴背包 / 指令键位（基础招募与 `FOLLOW / STAY / WANDER` 见 [`npc_mola_recruit.md`](npc_mola_recruit.md)）。
- 不做战斗 AI（NPC 受击只会逃跑，不主动攻击、不反击）。
- 不做任务（quest）系统、不做主线剧情、不做 NPC 之间的社交。
- 不做自定义 NPC 渲染模型（不引 Geckolib），沿用原版人形模型。
- 不做 NPC 生成建筑（结构模板），只用生物群系自然刷新。
- 不做「玩家自取名」机制（Ivy 的 anchor name）：v1 的对话文本不以名字称呼玩家，名字只用于闲聊。
- 不做多人同屏对话：同一 NPC 同时只服务一名玩家。

---

## 3. 需求与约束

| 项 | 值 | 来源 |
|---|---|---|
| MC / 加载器 / Java | 1.21.1 / NeoForge 21.1.251 / 21 | AGENTS.md §2 |
| 包名 / 模组 ID | `com.miles.athland` / `athland` | AGENTS.md §2.5 |
| 实体注册名 | `athland:mola`（占位） | AGENTS.md §2.5 |
| 对话数据路径 | `data/athland/dialogues/<name>.json` | 本文 |
| 交易数据路径 | `data/athland/npc_trades/<name>.json` | 本文 |
| 闲聊数据路径 | `data/athland/npc_chatter/<npc>/<pool>.txt` | 本文 |
| 资源产出 | 对话 / 交易 / 闲聊是**运行时数据包**，不产出静态资源；<br>生物群系标签由 DataGen 产出 | AGENTS.md §5 |
| 事件订阅 | 独立 `@EventBusSubscriber(modid=...)` + `static` 方法 | AGENTS.md §5 |
| 网络 | `CustomPacketPayload` + `RegisterPayloadHandlersEvent`（mod bus） | 本文 |
| 物品数据 | 无新增物品；如需，用 Data Components | AGENTS.md §5 |
| 命名 / 文本 | style.md §5 未定稿；本轮 en_us + zh_cn 双语，key 规则见 §4.13 | style.md §5 TODO |
| 世界观 / NPC 身份 | style.md §3 未定稿；本轮只定**机制**，身份与文本留占位 | style.md §3 TODO |

**硬约束（踩过就编译不过 / 线上出事）**

- 实体存档用 1.21.1 的 `addAdditionalSaveData(CompoundTag)` / `readAdditionalSaveData(CompoundTag)`；**没有** `ValueInput` / `ValueOutput`（AGENTS.md §5）。
- 玩家侧持久数据用 NeoForge 的 `IEntityExtension#getPersistentData()`（落在实体 NBT 的 `NeoForgeData` 下，玩家死亡不清空、跨维度保留）。
- 服务端持有全部权威状态；客户端只回传「选了第几个选项」，**不回传目标节点 ID**（§4.6）。
- 注册：实体用 `DeferredRegister.create(Registries.ENTITY_TYPE, MODID)`，菜单 / 物品类型按各自注册表注册（AGENTS.md §5）。

---

## 4. 设计思路

### 4.1 总体分层，以及对 saints-dragons 的取舍

```
Mola (Entity)          实体：交互入口、状态、持久化
  implements Merchant             交易接口 → 复用原版 MerchantMenu 交易界面
  ├─ MolaGoals          目标：游荡 / 看向玩家 / 逃跑
  └─ NpcTradeState                补货计时、当前商品表

DialogueRegistry        ← 静态    对话定义表（数据包重载，原子替换）
DialogueSessionRegistry ← 静态    会话表（player UUID → 会话）
NpcTradeRegistry        ← 静态    交易池表（数据包重载，带 revision）
NpcChatterRegistry      ← 静态    闲聊池表（数据包重载）
PlayerMemory            ← 玩家侧  对每个 NPC 的记忆（名字 / 印象 / 旗标 / 断点）
```

**原则**：实体只管状态与交互；内容全在数据里；会话状态单独一张表；跨会话记忆挂在玩家身上。

对参考模组的取舍如下（每一条都是「少做一点，但少踩一个坑」）：

| 维度 | saints-dragons 的做法 | Athland 的取舍 | 理由 |
|---|---|---|---|
| 渲染 | Geckolib 自定义 geo 模型 + 动画状态机 | 原版 `MeshDefinition` + 自写 `EntityModel`（`.bbmodel` 的 UV 就是标准 box UV 布局，可无损转成 `texOffs`） | 不引新依赖、不引美术管线；模型本身就是标准 humanoid 布局，GeckoLib 没有收益 |
| 动画 | 84 个 GeckoLib 动画 + 骨骼级混合控制器 | `setupAnim` 现算：照搬原版 humanoid 的摆臂 / 转头公式 + 附加层跟随 | `.bbmodel` 里本来就没有动画；先把「会走会看人」做出来，角色感留到 v2 |
| 实体基类 | `extends AbstractVillager`（带职业 / POI / XP 全套） | `extends PathfinderMob implements Merchant` | 1.21.1 `Merchant` 已是**接口**，`MerchantMenu` 接受任意 `Merchant`；不背村民包袱 |
| 配置 | Cloth Config | NeoForge `ModConfigSpec` | 少一个依赖 |
| 对话数据 | 手写 Gson + `GsonHelper` | `RecordCodecBuilder` + `JsonOps` | 类型安全、可选字段显式化；与本项目 `OxygenRestore` 的 Codec 风格一致 |
| 对话 UI | 全屏 Screen（打字机 + 相机转场 + 语音 blip + 表情动画） | 底部对话框 Screen（打字机 + 选项列表） | 保留信息密度与手感，去掉高成本特效 |
| 闲聊呈现 | 实体渲染器里画世界空间气泡 | action bar（服务端广播给附近玩家） | 不改渲染器，与原版模型共存 |
| 记忆存放 | NPC 实体 NBT，每玩家一份 | 玩家侧 `getPersistentData()`，键 = NPC 注册名 | 记忆主体是玩家；NPC 卸载 / 更换不失忆；避免实体 NBT 膨胀 |
| 会话载体 | 纯 Screen + 静态会话表 | 同（纯 Screen），但服务端主动做失效检查并关界面 | 比 `AbstractContainerMenu` 少一层注册；失效检测由 NPC tick 主动做（§4.6） |
| 伙伴 / 战斗 AI | 有 | 无 | 非目标 |
| 名字输入 | 有（玩家自取名，NPC 记住并称呼） | 无（名字只用于闲聊） | v1 减负；机制留口，见 §4.5 |

### 4.2 前置：实体本体

实体本身（注册、属性、模型、渲染器、召唤蛋）**已实现**，设计见 [`npc_mola.md`](npc_mola.md)。

本文档要加的东西挂在实体上，落地时的前提：

| 前提 | 现状 |
|---|---|
| 实体已注册（`athland:mola`） | ✅ 已完成 |
| 实体类别 `MobCategory.AMBIENT`（可自然生成、和平难度也刷） | ✅ 已完成（分类取舍见 `npc_mola.md`） |
| 模型 / 渲染器就绪 | ✅ 已完成 |
| 实体要 `implements Merchant`（交易界面复用原版） | ⬜ 待做 |
| 实体要 `implements OwnableEntity` 之类（伙伴系统） | ❌ 非目标 |
| 实体右键要接对话入口 | ⬜ 待做 |

### 4.3 交易：直接复用原版商人

1.21.1 的 `net.minecraft.world.item.trading.Merchant` 是**接口**，`MerchantMenu(int, Inventory, Merchant)` 接受任意实现。因此 NPC **不需要**继承 `AbstractVillager`，只需实现：

| 方法 | 实现 |
|---|---|
| `getOffers()` | 返回当前商品表（服务端由交易池填充） |
| `overrideOffers(MerchantOffers)` | 覆盖本地副本。**注意**：客户端的交易界面由原版 `ClientSideMerchant` 承载（`MenuType.MERCHANT` 的工厂就是 `new MerchantMenu(id, inv)`），商品表通过 `ClientboundMerchantOffersPacket` 交给 `ClientSideMerchant`，本方法在客户端**不会**被调用；保留实现只为满足接口 |
| `setTradingPlayer(Player)` / `getTradingPlayer()` | 存字段。**开界面前必须自己 `setTradingPlayer(player)`**——`Merchant#openTradingScreen` 这个 default 方法不负责设，原版 `AbstractVillager` 是自己额外设的；漏了会导致 `MerchantMenu#stillValid` 立刻判负、界面秒关 |
| `notifyTrade(MerchantOffer)` | `offer.increaseUses()` |
| `getVillagerXp()` / `overrideXp(int)` | 0 / 忽略 |
| `showProgressBar()` | false |
| `getNotifyTradeSound()` | 返回 null（不播村民交易音） |
| `isClientSide()` | `level().isClientSide` |

另有几个 `Mob` / `Entity` 层面的覆写（不是 `Merchant` 接口的一部分，但同样属于「别当村民」）：`getAmbientSound()` 返回 null（无环境音）、`playSound(SoundEvent, float, float)` 吞掉 `VILLAGER_YES` / `VILLAGER_NO` / `VILLAGER_AMBIENT` / `VILLAGER_TRADE` / `VILLAGER_CELEBRATE`、受击与死亡音改用玩家音。

交易界面因此**完全是原版**：`Merchant#openTradingScreen(player, displayName, level)` → 原版 `MerchantMenu` + 原版 `MerchantScreen`，交易结果由原版服务端逻辑校验。

**交易数据**（`data/athland/npc_trades/mola.json`）：

```json
{
  "restock_interval_ticks": 2400,
  "pools": [
    {
      "rolls": 3,
      "entries": [
        {
          "weight": 1,
          "trade": {
            "cost_a": { "item": "minecraft:emerald", "count": 8 },
            "result": { "item": "minecraft:cooked_beef", "count": 2 },
            "max_uses": 8,
            "xp": 0,
            "price_multiplier": 0.0
          }
        },
        {
          "weight": 1,
          "trade": {
            "cost_a": { "item": "minecraft:iron_ingot", "count": 4 },
            "results": [
              { "item": "minecraft:iron_sword", "count": 1,
                "components": { "minecraft:enchantments": { "entries": [ { "id": "minecraft:sharpness", "level": 3 } ] } } },
              { "item": "minecraft:iron_axe", "count": 1 }
            ],
            "max_uses": 1,
            "xp": 0,
            "price_multiplier": 0.0
          }
        }
      ]
    }
  ]
}
```

- `cost_a` / `cost_b`：`{ "item": "<注册名>", "count": n }`；`count` 也可写 `{ "min": a, "max": b }` 表示随机数量。`cost_b` 省略即单成本交易。
- `result`（单个）或 `results`（**加权数组**，每项可带自己的 `weight`，默认 1）：二选一。`results` 用来做「同一条交易随机给剑或斧」这种小惊喜，是参考模组里最值得抄的一个设计。
- `components`：结果物品上的 Data Components。**1.21.1 的 `ItemStack` 没有 NBT 存取 API**（AGENTS.md §5），附魔只能走 `minecraft:enchantments` 组件；本轮只支持写死附魔，不做随机附魔。
- `rolls`：从本池抽几条（**不放回**）；`weight`：条目权重。
- `max_uses` / `xp` / `price_multiplier` 直接映射到原版 `MerchantOffer`。
- 产出用原版 `MerchantOffer` / `MerchantOffers`，不自己造交易逻辑。
- 1.21.1 的 `MerchantOffer` 签名是 `MerchantOffer(ItemCost, Optional<ItemCost>, ItemStack, int uses, int maxUses, int xp, float priceMultiplier)`——**成本是 `ItemCost`（可带 `components` 谓词），结果才是 `ItemStack`**，与 1.20.1 的旧签名不同，别照抄参考模组。

**补货**：NPC 记 `nextRestockGameTime`（NBT 持久化，用 `level().getGameTime()` 比对，不用 tick 计数）；`tick()` 里到点**整表替换**商品表（`MerchantOffers` 换新实例），因此每次补货都会重置使用次数并重掷池子。

**交易数据版本号**：NBT 里存一个 `TradeDataVersion`。读档时若版本号低于当前值，丢弃旧商品表、强制按数据包重掷——避免改过交易 JSON 格式后老存档里的商品表结构错乱。

**数据包重载立即生效**：`NpcTradeRegistry` 维护一个自增 `revision`；NPC 缓存自己用的 `revision`，发现不一致立即重抽，**不必等补货周期**。

**把 NPC 从「村民」里剥出来**（这几条是让 NPC 像个角色而不是村民的关键，全部来自参考模组的做法）：

| 行为 | 处理 |
|---|---|
| 交易 XP | 不给（`getVillagerXp()` 返回 0，`notifyTrade` 只 `increaseUses()`）。莫拉的收益是**材料本身**，不是经验 |
| 村民音效（`VILLAGER_YES` / `NO` / `TRADE` / `CELEBRATE` / `AMBIENT`） | 全部吞掉，`getAmbientSound()` 返回 null。NPC 有自己的说话方式，不该「啊啊」叫 |
| 进度条 | `showProgressBar()` 返回 false（没有 XP 条） |
| 改名 | 不允许：`setCustomName` 空实现、`getCustomName()` 返回 null、`hasCustomName()` 返回 false。NPC 有固定名字，是设定的一部分 |

> **内容现状的诚实说明**：Athland 目前没有稀有材料（style.md §1 的材料方向尚未落地），莫拉的货架只能是原版物品 + 本模组现有物品（番茄 / 混合种子等）。**本功能的价值在于把「稀有材料投放渠道」这条管子先铺好**，等新材料落地后往 `npc_trades/mola.json` 加几条即可，代码不动。

### 4.4 对话：一张数据驱动的对话图

**数据路径**：`data/athland/dialogues/<name>.json` → 对话 ID `athland:<name>`。

```json
{
  "start_at": "greeting",
  "resume": {
    "texts": [ { "translate": "dialogue.athland.mola.greeting.resume.0" } ],
    "requires_all_flags": [ "met_mola" ]
  },
  "states": {
    "greeting": {
      "type": "default",
      "speaker": { "translate": "entity.athland.mola" },
      "text": { "translate": "dialogue.athland.mola.greeting.text" },
      "choices": [
        {
          "text": { "translate": "dialogue.athland.mola.greeting.choice.0" },
          "next": "trade"
        },
        {
          "text": { "translate": "dialogue.athland.mola.greeting.choice.1" },
          "next": "farewell",
          "impression": "rude",
          "set_flag": "greeted_rude"
        }
      ]
    },
    "trade": {
      "type": "open_trade",
      "speaker": { "translate": "entity.athland.mola" },
      "text": { "translate": "dialogue.athland.mola.trade.text" }
    },
    "farewell": {
      "type": "end_dialogue",
      "speaker": { "translate": "entity.athland.mola" },
      "text": { "translate": "dialogue.athland.mola.farewell.text" }
    }
  }
}
```

**顶层**：`start_at`（起始节点 ID）、`states`（节点表）、`resume`（可选，断点续谈的引导语）。

**节点**：

| 字段 | 类型 | 说明 |
|---|---|---|
| `type` | enum | `default`（默认）/ `end_dialogue`（结束）/ `open_trade`（开交易界面）/ `recruit_mola`（招募莫拉为伙伴） |
| `speaker` | Component | 说话人名字（通常 `{"translate":"entity.athland.mola"}`） |
| `text` | Component | 本节点台词 |
| `texts` | Component[] | 随机台词池；非空时优先于 `text` |
| `choices` | Choice[] | 选项列表；`end_dialogue` 可省略 |

**选项**：

| 字段 | 类型 | 说明 |
|---|---|---|
| `text` | Component | 选项文字 |
| `next` | string | 目标：`<节点ID>` 或 `<命名空间>:<路径>#<节点ID>`（跨对话跳转） |
| `set_flag` | string | 置位一个旗标（同时进会话旗标与记忆旗标） |
| `set_flags` | string[] | 一次置位多个旗标（与 `set_flag` 可并存） |
| `impression` | string | 写入对玩家的印象（如 `rude` / `friendly`），跨会话保留 |
| `requires_flag` | string | 旗标存在才显示 |
| `requires_all_flags` | string[] | 全部存在才显示 |
| `hidden_if_flag` | string | 旗标存在则隐藏 |
| `hidden_if_all_flags` | string[] | 全部存在则隐藏 |

`requires_flag` + `hidden_if_flag` 成对使用，即可表达「有 X 就走 A，没有就走 B」，无需条件分支语法。

**解析与校验**：

- 用 `RecordCodecBuilder` 定义 `DialogueDefinition` / `DialogueNode` / `DialogueChoice` 三个 record；`Component` 字段用 `ComponentSerialization.CODEC`。
- 重载监听器 `NpcDialogueReloadListener extends SimpleJsonResourceReloadListener`（目录 `"dialogues"`），在 `apply()` 里用 `getRegistryLookup().createSerializationContext(JsonOps.INSTANCE)` 解析。
- **逐文件隔离**：单个文件解析失败只记日志并跳过，不影响其余对话（fail-soft）。
- **校验后入库**（fail-closed）：校验不通过的文件**不入表**，日志给出可定位的错误。校验项：
  1. `start_at` 指向的节点存在；
  2. `default` 节点至少有一个选项（`end_dialogue` / `open_trade` / `recruit_mola` 除外）；
  3. 每个 `next` 可解析、且同文件目标节点存在（跨文件目标只校验格式，跨文件存在性在运行时解析，解析不到则结束会话）；
  4. 从 `start_at` 出发可达所有节点（不可达节点报错，防拼写残留）；
  5. 每个节点都能走到某个 `end_dialogue` / `open_trade` / `recruit_mola`（防死循环）。
- 校验日志示例：`对话 athland:mola/greeting：节点 'greet' 的 next 指向了不存在的节点 'greeet'`。

### 4.5 旗标与记忆

**旗标（flag）**是布尔事实，字符串标识。三个来源，在每次需要时合并：

| 来源 | 生命周期 | 例 |
|---|---|---|
| 会话旗标 | 仅本次对话；`set_flag` 写入，对话结束即丢 | 玩家刚问过某个话题 |
| 记忆旗标 | 跨会话；随玩家存档持久化 | `met_mola`、`greeted_rude` |
| 环境旗标 | 每次实时计算，不存储 | `dimension:minecraft:overworld`、`has_minecraft:emerald` |

环境旗标的计算入口统一为 `DialogueSessionRegistry#collectFlags(player)`：遍历玩家背包，把「背包里有某物品」翻译成 `has_<注册名>`；维度翻译成 `dimension:<维度ID>`；再叠加派生旗标——其中 **`met_<npc>`（已认识该 NPC）** 由「该玩家的记忆里已有这个 NPC 的条目」直接推出，不需要数据包显式设置。

**记忆**挂在玩家身上（`Player#getPersistentData()`），键 = NPC 注册名：

```
athland:npc_memory                        (CompoundTag)
└─ athland:mola                        (CompoundTag)
   ├─ Name       = "Steve"                玩家名（暂用游戏名）
   ├─ Impression = "rude"                 对该 NPC 的印象
   ├─ Flags      = ["met_mola", ...]   记忆旗标
   └─ Resume     = { Dialogue: "athland:mola/greeting", Node: "greeting" }  断点
```

- **为什么挂玩家而不是 NPC**：记忆的主体是玩家；玩家换维度回来、NPC 被卸载或被替换，记忆都还在；也不会让每个 NPC 的 NBT 都长出一份玩家名单。
- **为什么不用 Data Component**：记忆是「对某个 NPC 的多字段状态」，不是物品属性；`getPersistentData()` 是 NeoForge 为此提供的标准位置。
- **印象（impression）** 由选项上的 `impression` 字段写入，用于**分流招呼**：`friendly` / `rude` / `trespasser` / `wares` 之类的自由字符串，由对话数据自行定义含义。

**分流逻辑**（在 NPC 侧，按记忆选对话 ID）：

```
已是熟人（有记忆）→ 按 impression 选不同招呼对话
首次见面        → 首次见面对话
已结伴（未来扩展）→ 专属对话
```

具体映射表写在代码里（对话 ID 常量），不在数据里——它是「游戏逻辑」，不是「内容」。

### 4.6 会话：服务端权威

会话表：`DialogueSessionRegistry`，静态 `Map<UUID playerId, DialogueSession>`，**每玩家同时只有一个会话**。

```java
public record DialogueSession(int entityId, ResourceLocation dialogueId, String nodeId, Set<String> flags) {}
```

**一次完整往返**：

```
玩家右键 NPC
  → 服务端：校验（存活 / 距离 ≤ 8 格 / 不在交易中）→ 选对话 ID → start()
  → start()：结束同一 NPC 上的其他会话；合并旗标；写入会话表；发 OpenPayload（含说话人 / 台词 / 已过滤的选项列表）

玩家点击某个选项
  → 客户端只发 choiceIndex（int）
  → 服务端 choose()：
      ① 会话存在且 entityId 匹配
      ② NPC 仍存活、玩家距 NPC ≤ 8 格
      ③ 重新合并旗标 → 重新计算 visibleChoices（与发给客户端时同一套过滤规则）
      ④ index 必须落在 visibleChoices 范围内
      ⑤ 写入 set_flag / impression，推进到 next 节点
      ⑥ 发新的 OpenPayload
```

**为什么客户端只回传下标**：服务端用自己的旗标重新算一遍可见选项，再按下标取。客户端伪造下标最多只能选中一个**当前确实可见**的选项，隐藏分支永远选不到；线路上也只有两个 int。

**会话失效与关闭**：
| 触发 | 处理 |
|---|---|
| 玩家 ESC 关闭界面 | 客户端发关闭包 → 服务端结束会话；**若当前节点可安全续谈**，把断点写进记忆 |
| 玩家走远（> 8 格）或 NPC 死亡 / 被卸载 | NPC 的 `tick()` 调用 `DialogueSessionRegistry#endInvalidSessions(this)`，发现失效即发关闭包并结束会话 |
| 玩家退出游戏 | 服务端在玩家下线时结束其会话 |
| 另一个玩家右键同一 NPC | 结束前一个玩家的会话（同一 NPC 同时只服务一人） |

**对话期间 NPC 站住**：会话存在时 NPC 不挪窝（`Mola#isBusy()` 把「有人在跟我说话」也算作忙）——
停导航 + 清水平速度，`RandomStrollGoal` / `MeleeAttackGoal` 同时被禁用（说话时不该走开，更不该动手）。
交易界面开着时同样站住（`tradingPlayer != null`）。

**断点续谈**：对话文件的 `resume` 块给出「上次没聊完」的引导语；下次右键时若记忆里有断点且 `resume.requires_all_flags` 仍满足，则先播引导语，再回到断点节点。只有**无副作用**的节点（`default` / `end_dialogue`）可作为断点——`open_trade` 这类会开界面的节点不作断点。

### 4.7 对话 ↔ 交易 的衔接

- 对话节点 `type: "open_trade"` → 服务端结束对话会话 → 发关闭包 → `setTradingPlayer(player)` 后调 `openTradingScreen(player, getDisplayName(), 1)`，打开原版交易界面。
- 交易界面关闭时，原版 `MerchantMenu#removed` 会调 `trader.setTradingPlayer(null)`。**覆写 `setTradingPlayer`** 即可在「交易玩家从有变无」的那一刻触发恢复对话——这是**回调**，比在 `tick()` 里轮询 `getTradingPlayer() == null` 更准、也更省（NPC 不用每 tick 检查）。
  ```java
  @Override
  public void setTradingPlayer(@Nullable Player player) {
      super.setTradingPlayer(player);
      if (level().isClientSide || player != null || pendingResumeDialogueId == null) {
          return;
      }
      // 交易界面已关闭 → 回到挂起时的对话节点
      if (pendingResumePlayer instanceof ServerPlayer serverPlayer) {
          DialogueSessionRegistry.resume(serverPlayer, this, pendingResumeDialogueId, pendingResumeNodeId);
      }
      clearPendingResume();
  }
  ```
  挂起信息（玩家 UUID / 对话 ID / 节点 ID）存在 NPC 的临时字段上，不落盘。

### 4.8 闲聊

闲聊是**另一套东西**，和对话完全解耦：无节点、无选项、无会话、无界面。

**数据**：`data/athland/npc_chatter/mola/<pool>.txt`，一行一个翻译 key，`#` 开头为注释、空行忽略。

```
chatter.athland.mola.idle.0
chatter.athland.mola.idle.1
...
```

**池**（v1）：`idle`（闲时）、`greet`（打招呼）、`trade_open`（开交易时）、`trade_refuse`（拒绝交易时）、`bye`（道别）。

**播报规则**：

- 触发时机：`idle` 随机（冷却 600~1400 tick，即 30~70 秒，随机化避免节奏雷同）；其余池由交互事件触发。
- 条件：附近 16 格内有玩家、且当前没有进行中的对话或交易。
- 呈现：**action bar**（服务端给附近玩家发 `displayClientMessage(component, true)`），不占用聊天框。
- 称呼玩家：闲聊文本可用 `%s` 占位，服务端在发送时把玩家名作为变参注入（`Component.translatable(key, playerName)`）。**名字注入只发生在闲聊这一处**，对话文本保持纯 Component，不做占位符后处理。

### 4.9 生成

**用生物群系修改器，不做结构模板**（结构模板需要二进制 .nbt，本项目暂无结构基建，成本不成比例）。

**第一步：把莫拉挂进生物群系的刷新表**（`data/athland/worldgen/biome_modifier/add_mola_spawns.json`）：

```json
{
  "type": "neoforge:add_spawns",
  "biomes": "#athland:mola_spawn_biomes",
  "spawners": [
    { "type": "athland:mola", "weight": 1, "minCount": 1, "maxCount": 1 }
  ]
}
```

> 注意字段名是 **`spawners`**（不是 `spawns`），且**类别由实体类型自动推导**——这就是实体必须选 `AMBIENT` 的原因（分类取舍见 [`npc_mola.md`](npc_mola.md)）。

- `athland:mola_spawn_biomes` 标签由 DataGen 产出，初始指向 `minecraft:is_forest`、`minecraft:is_hills`（待 style.md §4 定稿后调整）。
- 权重 1、群体 1：靠 `minCount/maxCount` 避免一次刷一队。

**第二步：自己控制密度**（这一步不能省）。

原版的密度上限（`AMBIENT` 15 / 区域）对我们太宽松——NPC 可能一窝一窝地冒出来。我们用 `RegisterSpawnPlacementsEvent` 注册的 **`SpawnPlacements.SpawnPredicate`**（自然刷新时每次生成尝试都会调用，`NaturalSpawner#canSpawn` → `SpawnPlacements.checkSpawnRules`）做真正的闸门：

```java
// MolaSpawnRules —— 注册在 RegisterSpawnPlacementsEvent
static boolean canSpawnHere(ServerLevelAccessor level, BlockPos pos, RandomSource random) {
    // ① 光照足够（和原版被动生物同档：原始亮度 > 8）
    if (level.getRawBrightness(pos, 0) <= 8) return false;
    // ② 附近已经有莫拉就不再生（核心密度闸门）
    AABB box = new AABB(pos).inflate(64.0D);
    if (!level.getEntitiesOfClass(Mola.class, box).isEmpty()) return false;
    // ③ 随机闸门：把出现频率压到「偶尔」
    return random.nextFloat() < 0.02F;
}
```

- ② 保证「玩家 64 格内最多一个莫拉」——走一段路才会遇到下一个，符合「探索中偶遇」的体验。
- ③ 是频率闸门：原版每次刷新尝试的概率很低，用一个显式随机数把频率调到可预期，不依赖原版上限的隐式行为。
- ①②③ 都是**可配置项**（`ModConfigSpec`），数值先给保守值，等实机跑一遍再调。

**第三步：生成位置**：`SpawnPlacementTypes.ON_GROUND` + `Heightmap.Types.MOTION_BLOCKING_NO_LEAVES`。`ON_GROUND` 会校验脚下方块 `isValidSpawn`（草 / 土 / 沙 / 石可，树叶不可），与原版被动生物同规则。

**为什么不做成「固定驿站」**：固定位置需要结构模板与寻路，且玩家会把它当传送点；自然生成更契合 Athland 的「探索」主线。

### 4.10 配置

NeoForge `ModConfigSpec`（common），注册名 `athland`：

| 键 | 默认 | 说明 |
|---|---|---|
| `mola.spawningEnabled` | true | 是否自然生成 |
| `mola.spawnMinDistance` | 64 | 该距离内已有莫拉则不再生成（密度闸门） |
| `mola.spawnChance` | 0.02 | 每次生成尝试的通过概率（频率闸门） |
| `mola.restockIntervalTicks` | 2400 | 交易补货间隔 |
| `mola.chatterEnabled` | true | 是否播报闲聊 |
| `mola.chatterCooldownTicks` | 600 | 闲聊最小间隔（实际间隔在此之上随机叠加 0~800） |

### 4.11 网络

三个 payload，`CustomPacketPayload` + `StreamCodec`，在 mod bus 的 `RegisterPayloadHandlersEvent` 注册：

| Payload | 方向 | 内容 |
|---|---|---|
| `DialogueOpenPayload` | S→C | `entityId`、`dialogueId`、`nodeId`、`speaker`、`text`、`choices[]`（每项只有 `text`） |
| `DialogueClosePayload` | S→C | 无 |
| `DialogueChoicePayload` | C→S | `entityId`、`choiceIndex` |

**条件与旗标永不下发客户端**：客户端只拿到「已经过滤好的选项列表」，拿不到 `requires_flag` / `hidden_if_flag`，无从推断隐藏分支。

### 4.12 客户端界面

`NpcDialogueScreen extends Screen`（`isPauseScreen()` = false，NPC 在你背后说话时游戏不暂停）。

- 底部 256×96 对话框，贴图 `assets/athland/textures/gui/dialogue.png`（美术未定稿，先占位）。
- 打字机效果：逐字显示，**保留 Component 样式**（用 `Component#visit` 遍历样式树，而不是把文本拍平成字符串）。
- 选项：手绘矩形 + hover 高亮；选项多于 5 条时用裁剪区滚动。
- ESC 关闭 → 发 `DialogueClosePayload`；点击选项 → 发 `DialogueChoicePayload`。
- 界面打开期间，服务端若判定会话失效，会补发 `DialogueClosePayload` 强制关闭。

> 客户端不写对话逻辑，只渲染 + 回传下标。

### 4.13 文本与 lang key 规则（提案，待 style.md §5 定稿）

| 用途 | key 规则 | 例 |
|---|---|---|
| 实体名 | `entity.athland.<注册名>` | `entity.athland.mola` |
| 对话台词 | `dialogue.athland.<npc>.<对话ID>.<节点ID>.text` | `dialogue.athland.mola.greeting.text` |
| 对话选项 | `dialogue.athland.<npc>.<对话ID>.<节点ID>.choice.<n>` | `dialogue.athland.mola.greeting.choice.0` |
| 闲聊 | `chatter.athland.<npc>.<池>.<n>` | `chatter.athland.mola.idle.0` |
| 界面标题 | `container.athland.<界面>` | `container.athland.npc_dialogue` |

对话 / 闲聊的 lang 条目由 **DataGen 的语言 provider** 产出还是手写，取决于文本量：v1 文本量小，**先手写** `assets/athland/lang/en_us.json` 与 `zh_cn.json`；文本量上去后再迁到 DataGen。

---

## 5. 文件规划（对话 / 交易 / 记忆已施工，闲聊 / 自然生成仍暂缓）

**已建（Java）**

```
src/main/java/com/miles/athland/npc/dialogue/DialogueDefinition.java 对话 record（节点 / 选项 / resume）
src/main/java/com/miles/athland/npc/dialogue/DialogueRegistry.java    对话表（静态，重载时原子替换）
src/main/java/com/miles/athland/npc/dialogue/NpcDialogueReloadListener.java  重载监听器
src/main/java/com/miles/athland/npc/dialogue/DialogueValidator.java  对话校验
src/main/java/com/miles/athland/npc/session/DialogueSession.java      会话 record
src/main/java/com/miles/athland/npc/session/DialogueSessionRegistry.java  会话表 + 旗标合并 + 节点推进
src/main/java/com/miles/athland/npc/memory/NpcMemory.java             玩家侧记忆读写（名字 / 印象 / 旗标 / 断点）
src/main/java/com/miles/athland/npc/trade/NpcTradeData.java           交易池 record（池 / 条目 / 成本 / 结果）
src/main/java/com/miles/athland/npc/trade/NpcTradeRegistry.java        交易池表 + revision
src/main/java/com/miles/athland/npc/trade/NpcTradeReloadListener.java  重载监听器
src/main/java/com/miles/athland/network/AthlandNetwork.java           payload 注册
src/main/java/com/miles/athland/network/DialogueOpenPayload.java
src/main/java/com/miles/athland/network/DialogueClosePayload.java
src/main/java/com/miles/athland/network/DialogueChoicePayload.java
src/main/java/com/miles/athland/client/screen/NpcDialogueScreen.java  对话界面
src/main/java/com/miles/athland/event/AthlandNpcEvents.java           重载监听 / 断线清理等事件订阅
```

**待建（Java）**

```
src/main/java/com/miles/athland/npc/chatter/NpcChatterRegistry.java    闲聊池表
src/main/java/com/miles/athland/npc/chatter/NpcChatterReloadListener.java 重载监听器
src/main/java/com/miles/athland/entity/MolaSpawnRules.java          生成闸门（密度 / 光照 / 频率）
src/main/java/com/miles/athland/datagen/AthlandBiomeTagsProvider.java 产出 mola_spawn_biomes
```

**已建（资源）**

```
src/main/resources/data/athland/dialogues/mola_greeting.json         对话数据
src/main/resources/data/athland/dialogues/mola_first_meeting.json    对话数据
src/main/resources/data/athland/dialogues/mola_recruit.json          对话数据（recruit_mola 入口）
src/main/resources/data/athland/npc_trades/mola.json                 交易数据
```

**待建（资源）**

```
src/main/resources/assets/athland/textures/gui/dialogue.png           对话框贴图（v1 先用半透明纯色面板占位）
src/main/resources/data/athland/npc_chatter/mola/idle.txt            闲聊池
src/main/resources/data/athland/npc_chatter/mola/greet.txt           闲聊池
src/main/resources/data/athland/npc_chatter/mola/trade_open.txt      闲聊池
src/main/resources/data/athland/npc_chatter/mola/trade_refuse.txt    闲聊池
src/main/resources/data/athland/npc_chatter/mola/bye.txt             闲聊池
src/main/resources/data/athland/worldgen/biome_modifier/add_mola_spawns.json  生物群系刷新表
```

**修改**

```
src/main/java/com/miles/athland/Athland.java                          注册创意标签（对话相关物品）
src/main/java/com/miles/athland/entity/Mola.java                    实现 Merchant + 对话入口
src/main/java/com/miles/athland/datagen/AthlandDataProviders.java    注册生物群系标签 provider
src/main/java/com/miles/athland/datagen/AthlandLanguageProvider.java 对话 / 闲聊文本
```

**生成（提交进仓库，`src/generated/resources/`）**

```
data/athland/tags/worldgen/biome/mola_spawn_biomes.json
```

> 生物群系修改器 `add_mola_spawns.json` 是**运行时数据包**，由资源包提供，不进 `src/generated/resources`（DataGen 只产出标签）。

---

## 6. 验收标准（#9–10 交易部分本次执行，其余暂缓）

1. `.\gradlew.bat compileJava` / `build` 通过，无新增依赖（`build.gradle` 不变）。
2. `.\gradlew.bat runData` 通过，产出 `mola_spawn_biomes.json`，且与手写资源**无重名路径**。
3. 世界生成：森林 / 丘陵生物群系能刷出 `athland:mola`；平原不刷；密度低（不会成片出现）。
4. 右键 NPC：弹出底部对话框，显示说话人、台词与选项；打字机逐字显示，样式（斜体 / 颜色）不丢。
5. 点选项：NPC 台词推进；**隐藏分支点不到**（用数据包构造一个 `requires_flag` 选项，确认客户端看不到、服务端也拒绝伪造下标）。
6. 印象生效：选过 `impression: "rude"` 的选项后，再次右键 NPC，招呼对话换成「粗鲁版」。
7. 记忆持久化：退出游戏重进，印象与旗标仍在（读玩家 `getPersistentData()`）。
8. 断点续谈：对话中途 ESC 关掉，再右键 NPC 能从断点继续（`resume` 引导语出现）。
9. 交易：对话里选「交易」→ 弹出**原版**商人界面 → 交易成功扣材料、给物品 → 关界面后对话**自动回到**原节点。
10. 补货：把 `restock_interval_ticks` 改小，`/reload` 后商品表刷新；改交易 JSON 再 `/reload`，商品表**立即**变化（不必等补货周期）。
11. 闲聊：NPC 在玩家附近时每隔约 30~70 秒在 action bar 说一句话；玩家离开 16 格不再说；对话 / 交易进行中不说。
12. 走远 8 格以上后，对话界面**自动关闭**（不发任何客户端包也会被 NPC tick 关掉）。
13. NPC 死亡 / 被杀死时，进行中的对话界面自动关闭，不残留。
14. 数据包校验：故意写错 `next` 指向不存在的节点 → 服务端日志出现可定位的错误，该对话文件**不入表**（右键 NPC 有兜底提示，不崩）。

### 6.1 离线数据校验（不进游戏就能查 JSON）

对话 JSON 写错是**静默失败**：文件不入表 → 右键 NPC 只看到兜底提示，很容易以为「对话没写对」。为此可以脱离游戏跑一遍真正的重载监听器：

1. 拿到运行时 classpath（Gradle 初始化脚本打印 `sourceSets.main.runtimeClasspath`）；
2. 用这个 classpath 编译一个小校验器，放在 `com.miles.athland.npc.dialogue` / `com.miles.athland.npc.trade` 包里（同包才能调 protected 的 `apply()`）；
3. 运行时先 `Bootstrap.bootStrap()` 初始化注册表，再把 `data/athland/dialogues`、`data/athland/npc_trades` 喂给监听器；
4. 检查 `DialogueRegistry` / `NpcTradeRegistry` 里有没有拿到条目，再跑 `DialogueValidator` 和 `NpcTradeRegistry.roll`。

> 离线跑 Minecraft 注册表需要两个补丁：`LoadingModList` 置一个空实例（否则 `FeatureFlagLoader` NPE）、`SharedConstants.tryDetectVersion()`（否则报「Game version not set」）。
>
> 这个校验器已经抓到一个真 bug：`Choice#visible` 里 `hidden_if_all_flags` 为空列表时被 `containsAll` 判成「条件全满足」，导致**所有选项都被藏起来**（界面上一个选项都没有）。空列表必须表示「没有隐藏条件」。

---

## 7. 风险

| 风险 | 应对 |
|---|---|
| 对话 JSON 写错导致内容丢失 | 校验 + fail-closed（坏文件不入表）+ 可定位的错误日志；其余文件不受影响 |
| 客户端伪造选项下标跳到隐藏分支 | 服务端用自己的旗标重算可见选项再按下标取；伪造只能选到当前确实可见的项 |
| 会话残留（客户端崩溃 / 断线） | 玩家下线即结束会话；NPC tick 主动做距离与存活检查并强制关界面 |
| 实体 NBT / 玩家存档膨胀 | 记忆挂玩家侧且只存小字段；NPC 侧只存商品表补货时间与临时挂起信息 |
| NPC 消失导致玩家觉得「NPC 不稳定」 | NPC 遵循原版 ambient 淡出规则（离玩家 > 128 格消失）；记忆在玩家侧，重逢时印象仍在。若实机测试觉得太突兀，可覆写 `removeWhenFarAway()` 返回 false（代价：世界会积累 NPC） |
| NPC 类别选错导致完全不生成 | `MISC` 被 `NaturalSpawner` 排除、`MONSTER` 和平难度不生成、`CREATURE` 与动物共享上限——已逐条核对，见 [`npc_mola.md`](npc_mola.md) |
| 交易表为空（数据包被清空） | `getOffers()` 返回空表时不开界面，右键给提示语，不崩 |
| 忘了 `setTradingPlayer(player)` → 交易界面秒关 | `Merchant#openTradingScreen` 这个 default 方法不负责设玩家（原版 `AbstractVillager` 是额外设的），漏了会让 `MerchantMenu#stillValid` 判负。已在 §4.3 实现表标注 |
| 改过交易 JSON 格式后老存档的商品表结构错乱 | NBT 存 `TradeDataVersion`，版本不符时丢弃旧商品表强制重掷 |
| 1.21.1 `MerchantOffer` 签名与 1.20.1 不同（成本是 `ItemCost`、结果才是 `ItemStack`） | 已在 §4.3 标注；参考模组是 1.20.1，构造代码不可照抄 |
| 对话 ID 缺失 | `DialogueRegistry.get(id)` 返回 null → 提示「没什么好说的」并正常返回，不崩 |
| Athland 暂无稀有材料，莫拉货架贫瘠 | 本功能的价值是铺好「稀有材料投放渠道」；新材料落地后只改 JSON |
| 闲聊刷屏 | 冷却 30~70 秒随机化 + 16 格范围 + 对话 / 交易期间禁播 |
| `Merchant` 接口方法多、容易漏实现 | 接口方法少（11 个），逐条对照 §4.3 实现表；`MerchantMenu` 的服务端校验由原版负责 |

---

## 8. 决策记录

| 日期 | 决策 | 原因 |
|---|---|---|
| 2026-12-14 | NPC 实现 `Merchant` 接口，不继承 `AbstractVillager` | 1.21.1 `Merchant` 已是接口且 `MerchantMenu` 接受任意实现；不背村民的职业 / POI / XP 包袱 |
| 2026-12-14 | 交易界面完全复用原版 `MerchantMenu` / `MerchantScreen` | 交易结果由原版服务端校验，零自研；玩家零学习成本 |
| 2026-12-14 | NPC 实现 `Merchant` 接口并自己 `setTradingPlayer(player)` | `Merchant#openTradingScreen`（default 方法）不负责设交易玩家，原版 `AbstractVillager` 是自己额外设的；漏设会让 `MerchantMenu#stillValid` 判负、界面秒关 |
| 2026-12-14 | 覆写 `setTradingPlayer` 来触发「交易关闭后恢复对话」 | 交易界面关闭时原版 `MerchantMenu#removed` 会调 `setTradingPlayer(null)`，这是一个精确的回调时机；比在 `tick()` 里轮询更省也更准 |
| 2026-12-14 | 交易条目支持 `results` 加权数组 | 同一条交易随机给不同物品，制造「开箱感」；这是参考模组交易表里最值得抄的一个设计 |
| 2026-12-14 | 结果上的附魔走 Data Components（`minecraft:enchantments`），本轮只支持写死 | 1.21.1 `ItemStack` 无 NBT 存取 API（AGENTS.md §5）；随机附魔等「稀有装备」方向落地后再做 |
| 2026-12-14 | 交易表带 `TradeDataVersion`，版本不符时强制重掷 | 改过交易 JSON 格式后，老存档里的商品表结构会错乱 |
| 2026-12-14 | 不给交易 XP、吞掉村民音效、禁止改名 | 把 NPC 从「会说话的村民」里剥出来，变成一个角色。参考模组这几条都做了，效果明显 |
| 2026-12-14 | 游荡 / 看向玩家的目标在对话与交易期间停用 | NPC 说话时不该一边聊一边走开，否则玩家跟丢 |
| 2026-12-14 | 对话数据用 `RecordCodecBuilder` + `JsonOps`，不用手写 Gson | 类型安全、可选字段显式化；与本项目 `OxygenRestore` 的 Codec 风格一致；参考模组的手写 Gson 不采纳 |
| 2026-12-14 | 玩家只回传选项**下标**，不回传目标节点 ID | 服务端重算可见选项再取，隐藏分支不可达；线路只有两个 int |
| 2026-12-14 | 记忆挂玩家侧 `getPersistentData()`，键 = NPC 注册名 | 记忆主体是玩家；NPC 卸载 / 更换不失忆；避免实体 NBT 里堆玩家名单 |
| 2026-12-14 | 对话界面用纯 `Screen`，不用 `AbstractContainerMenu` | 少一层 `MenuType` + `Screen` 注册；失效检测由 NPC tick 主动做并补发关闭包，效果等价 |
| 2026-12-14 | 闲聊走 action bar，不做世界空间气泡 | 气泡要改渲染器（与原版人形模型共存成本高）；action bar 零成本且不刷聊天框 |
| 2026-12-14 | 名字注入只做在闲聊（`%s` 变参），对话文本不做占位符后处理 | 后处理要遍历 Component 样式树，易错；v1 减负，机制留口 |
| 2026-12-14 | 生成用 `neoforge:add_spawns` 生物群系修改器，不做结构模板 | 结构模板需要二进制 .nbt 与结构基建，成本不成比例；标签可被数据包改 |
| 2026-12-14 | 密度闸门写在 `RegisterSpawnPlacementsEvent` 的 `SpawnPredicate` 里，不靠原版上限 | 原版上限对「偶遇型 NPC」太宽松；`SpawnPredicate` 在每次自然生成尝试时都会调用，是唯一能精确控制密度又不自研生成器的钩子 |
| 2026-12-14 | 配置用 NeoForge `ModConfigSpec`，不用 Cloth Config | 少一个跨平台依赖；NeoForge 自带 |
| 2026-12-14 | v1 不做「玩家自取名」机制 | 参考模组最有特色的一环，但需要客户端输入框 + 服务端净化 + 占位符替换；v1 先用游戏名，机制留口 |
| 2026-12-14 | 同一 NPC 同时只服务一名玩家 | 实现最简；多人同屏对话需要额外的会话广播模型 |

| 2026-12-14 | **对话 / 交易 / 记忆系统暂缓**，本文档转为待排期的设计存档 | 当前优先把实体本体 + 模型 + 召唤蛋做出来验证；对话 / 交易需要莫拉的身份设定与货架内容先定稿（见 §9），过早实现会返工。调研结论与机制设计保留，排期时可直接施工 |
| 2026-12-14 | **改**：交易按 §4.3 施工，货架用原版物品兑换（§9 选项 A） | 用户确认「按现设计施工」并选定原版物品兑换；交易机制与内容数据可以脱离对话系统先验证 |
| 2026-12-14 | v1 交易入口先用右键直连，暂不接 §4.7 的对话节点 | 对话系统仍暂缓；入口偏差记入 `npc_mola_recruit.md` §4.4 / §9，待确认后再接回 `open_trade` 节点 |
| 2026-12-14 | 战斗 / 招募 / 伙伴从「非目标」改为独立设计 `npc_mola_recruit.md` | 用户口径「先战斗」，参考 Ivy 的战斗 / 招募 / 伙伴链路，但只取机制骨架，不引 GeckoLib |
| 2026-12-14 | 对话系统纳入本次施工，交易 / 招募改走 `open_trade` / `recruit_mola` 节点 | 用户选择「纳入，按现设计施工」；去掉右键直连偏差，恢复对话↔交易的连续流程 |
| 2026-12-14 | 对话框先不产出 `dialogue.png` 贴图，用半透明纯色面板占位 | 美术未定稿；避免为矩形新增二进制资源，后续可只改 `NpcDialogueScreen` 不加类 |
| 2026-12-14 | 关闭请求复用 `DialogueChoicePayload(index=-1)`，不新增 C→S 关闭包 | 同一个关闭动作注册两条方向的同类型 payload 会冲突；-1 天然表示「无选项，仅关闭」 |

---

## 9. 待确认项（需人拍板）

> 以下全部属于**暂缓范围**，排期时再拍板。渲染方案已定稿并实现，见 [`npc_mola.md`](npc_mola.md)。

**1. 对话界面形态**

| 选项 | 做法 | 风险 |
|---|---|---|
| **A（推荐）** 底部对话框 Screen | 自写 Screen + 打字机 + 手绘选项 | 需要 1 张 GUI 贴图 |
| B 聊天框纯文本 | 对话直接进聊天框，用可点击组件做选项 | 多轮对话刷屏；分支选项排版受限 |
| C 原版书本界面 | 借用 `book.json` 的翻页 | 翻页语义与「选项分支」不匹配，实现别扭 |

**2. 莫拉的身份设定与文本**

身份与美术已定（莫拉·角铃，魔物娘），但 **style.md §3 世界观 / §5 命名规范仍未定稿**，
所以下面这些仍需拍板：

- **莫拉在艾瑟兰是什么身份**：游商 / 采集者 / 驿站看守 / 遗民？决定她卖什么、出现在哪、说什么。
- **性格与口吻**：她对玩家是热络还是冷淡？对话文本的风格（轻快 / 严肃 / 神秘）。
- **称呼玩家的方式**：直呼其名 / 玩家自取名（v1 不做自取名）/ 不用称呼。
- **中英文正式名**：中文「莫拉·角铃」已定；英文名待定（`Mola` / `Mola Hornbell` / 其他），
  注册名 `athland:mola` 随之可改。

**3. 初始货架内容**

> **已定（2026-12-14）：A 原版物品兑换。** 绿宝石 ↔ 食物 / 材料，纯作机制演示。

Athland 暂无稀有材料。请确认 v1 货架用什么：
- **A（推荐）** 原版物品兑换（绿宝石 ↔ 食物 / 材料），纯作机制演示；
- B 本模组现有物品（番茄 / 混合种子 / 咸蛋 / 皮蛋等）；
- C 等新材料落地后再开货架（NPC 先只聊天不交易）。

**4. 数据文件格式归属**

对话 / 交易 / 闲聊是**运行时数据包**（放在 `src/main/resources/data/`），不进 `src/generated/resources`。需确认是否接受手写这些 JSON（不通过 DataGen）——理由：它们是内容型数据，DataGen 只适合「由注册表推导」的结构化产物。

**5. 模型动画的投入程度**

`.bbmodel` 里没有任何动画，v1 的动作全靠 `setupAnim` 现算。需确认 v1 的预期：
- **A（推荐）** 只要「会走、会看人」——照搬原版 humanoid 的摆臂 / 转头公式；
- B 加一点角色感（耳朵随走动轻微摆动、待机时偶尔歪头）；
- C 完整定制动画（需要美术在 Blockbench 里补做，工作量转移到美术侧）。

> **注**：选项 A 已在 `npc_mola.md` 落地（继承 `HumanoidModel` 直接复用原版公式）。
> B / C 属本次暂缓范围，排期时再定。

---

## 10. 参考 API（本地 `build/moddev/artifacts/neoforge-21.1.251-sources.jar`）

`Merchant`（接口，11 个抽象方法 + 2 个 default：`canRestock` / `openTradingScreen`）· `MerchantMenu(int, Inventory, Merchant)` · `MerchantMenu#setOffers/#getOffers/#stillValid/#removed` · `MerchantOffers`（`extends ArrayList<MerchantOffer>`）· `MerchantOffer(ItemCost, Optional<ItemCost>, ItemStack, int uses, int maxUses, int xp, float priceMultiplier)` · `MerchantOffer#getItemCostA/#getCostB/#getResult/#getMaxUses/#getUses/#increaseUses` · `ItemCost(ItemLike, int)` · `ServerPlayer#sendMerchantOffers` · `ClientboundMerchantOffersPacket` · `PathfinderMob` · `Mob#createMobAttributes` · `EntityType.Builder#of(EntityType.EntityFactory, MobCategory)/#sized/#clientTrackingRange/#updateInterval` · `MobCategory`（`MISC` 上限 -1 且被 `NaturalSpawner` 排除；`CREATURE` 10；`AMBIENT` 15）· `NaturalSpawner#spawnForChunk` / `SPAWNING_CATEGORIES` · `LocalMobCapCalculator` · `Mob#checkDespawn` / `#isPersistenceRequired` · `Entity#addAdditionalSaveData(CompoundTag)` / `#readAdditionalSaveData(CompoundTag)` · `IEntityExtension#getPersistentData`（落盘于实体 NBT 的 `NeoForgeData`） · `SynchedEntityData` · `SimpleJsonResourceReloadListener(Gson, String)` · `SimplePreparableReloadListener#prepare/#apply` · `ContextAwareReloadListener#getRegistryLookup` · `AddReloadListenerEvent#addListener`（`NeoForge.EVENT_BUS`） · `ComponentSerialization.CODEC` · `ResourceLocation.CODEC` · `RecordCodecBuilder` · `JsonOps.INSTANCE` · `CustomPacketPayload` + `CustomPacketPayload.Type` · `PayloadRegistrar#playToClient/#playToServer` · `RegisterPayloadHandlersEvent`（mod bus） · `RegisterSpawnPlacementsEvent#register(EntityType, SpawnPlacementType, Heightmap.Types, SpawnPlacements.SpawnPredicate, Operation)` · `SpawnPlacementTypes.ON_GROUND` · `BiomeModifiers.AddSpawnsBiomeModifier`（`neoforge:add_spawns`，字段名 `spawners`） · `HumanoidMobRenderer` · `HumanoidModel<T extends LivingEntity>` · `ModelLayers.PLAYER` · `Screen#isPauseScreen` · `GuiGraphics#drawWordWrap/#blit/#fill` · `Component#visit(StyledContentConsumer)` · `ModConfigSpec` · `BiomeTagsProvider(PackOutput, CompletableFuture<HolderLookup.Provider>, String modId, ExistingFileHelper)` · `MeshDefinition` / `PartDefinition` / `CubeListBuilder` / `CubeDeformation` / `PartPose#offsetAndRotation` · `ModelPart#translateAndRotate`（欧拉角用 `rotationZYX(z,y,x)`）· `ModelPart.Cube`（`texCoordU/V` + 标准 box UV 展开）· `ModelPart#copyFrom` · `ModelLayerLocation(ResourceLocation, String)` · `LayerDefinition#create/#bakeRoot` · `ModelLayers.register` · `HumanoidModel#createMesh`（转换正确性的对照基准）· `HumanoidModel(ModelPart)` · `HumanoidModel#setupAnim` / `#bodyParts` · `EntityModel` / `AgeableListModel` / `ListModel` · `EntityRendererProvider.Context#bakeLayer` · `HumanoidMobRenderer` · `EntityRenderersEvent.RegisterRenderers#registerEntityRenderer` · `DeferredSpawnEggItem(Supplier, int, int, Item.Properties)` · `EntityAttributeCreationEvent#put` · `DeferredRegister.create(Registry, String)` / `DeferredHolder`

---

## 附：参考模组对照索引（saints-dragons，1.20.1）

| 本文章节 | 参考实现 |
|---|---|
| §4.1 取舍 | `common/.../server/entity/npc/IvyTheDragonMerchant.java`（实体，约 2870 行） |
| 实体与渲染（见 [`npc_mola.md`](npc_mola.md)） | `common/.../common/registry/ModEntities.java` L142-147（注册）、`common/.../client/renderer/npc/IvyTheDragonMerchantRenderer.java`、`client/model/npc/IvyTheDragonMerchantModel.java`（GeckoLib geo + 84 个动画） |
| §4.3 交易 | `common/.../npc/trade/IvyTradeRegistry.java`、`IvyTradeReloadListener.java`、`data/saintsdragons/ivy_trades/default.json`（`trades` 固定项 + `pools` 加权池 + `results` 加权结果 + 附魔） |
| §4.4 对话 | `common/.../npc/dialogue/DialogueDefinition.java`、`DialogueRegistry.java`、`DialogueReloadListener.java`、`DialogueValidator.java`、`data/saintsdragons/dialogues/ivy/*.json`（25 个） |
| §4.5 记忆 | `IvyTheDragonMerchant` 的 `rememberedDialogueNames / rememberedDialogueImpressions / rememberedDialogueFlags / rememberedDialogueResumePoints`（NBT 标签 `KnownDialoguePlayers`） |
| §4.6 会话 | `common/.../npc/dialogue/DialogueSessionRegistry.java`（`visibleChoices` / `choose` / `collectFlags` / `tryResumeInterrupted`） |
| §4.7 对话↔交易 | `IvyTheDragonMerchant#openDialogueTrade` / `#setTradingPlayer`（覆写检测交易开关） |
| §4.8 闲聊 | `common/.../npc/chatter/IvyChatterRegistry.java`、`IvyChatterReloadListener.java`、`data/saintsdragons/ivy_chatter/*.txt` |
| §4.9 生成 | 参考模组的 Ivy 用 `MobCategory.MISC` → **不能自然生成**，靠 `structures/ivy_house.nbt` 模板里内嵌的实体投放（`worldgen/structure/ivy_house.json` + `structure_set` spacing 40 / separation 20 + `has_ivy_house` 群系标签），并用 mixin 在关闭生成开关时过滤掉该实体。**本设计改走生物群系刷新**，理由见 §4.9 |
| §4.11 网络 | `common/.../common/network/MessageDialogue*.java` |
| §4.12 界面 | `common/.../client/ui/dialogue/IvyDialogueScreen.java`、`IvyDialogueResumeQueue.java` |
| —（未采纳） | `IvyCombatBrain`（1962 行手写战斗 AI）、`IvyCompanionController`（895 行伙伴 AI）、`IvySwimGoal`（异步寻路游泳）、`IvyLocomotionAnimationController`（骨骼级动画混合）、`IvySoundProfile`（动画关键帧音效映射）——全部依赖 GeckoLib 或超出 v1 范围 |


> 参考模组为 1.20.1 + Forge/Fabric 双加载器，其 API 与本项目（1.21.1 + NeoForge）**不可直接沿用**：实体存档 API、注册器写法、Component 序列化、`Merchant` 的接口化程度均已变化。本文所有 API 以本地 1.21.1 sources jar 为准。
