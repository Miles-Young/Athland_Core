# 作物-混合种子（mixed_seeds）

## 1. 背景

原版 1.21.1 的作物获取链条是「固定来源 → 固定作物」：小麦种子来自打草，胡萝卜/马铃薯来自村庄农田或挖到的箱子，玩家对「种什么」没有选择空间，只能被动接受。

本功能给出一条**模糊但有期待感**的获取路线：破坏野草时有一定概率捡到一包「混合种子」，右键即在耕地上种下一株**随机**作物。玩家得到的是「惊喜」而非「确定性」，把采集与种植两段玩法串成一条随机链。

美术库已有成品图 `艾瑟兰美术库/A1-普通作物/a0-混合种子/混合种子.png`（16×16），本功能直接使用，不新增美术。

定位：属于 style.md §1「补完」方向里的**新作物**链路的前置件——混合种子本身不是作物，它是「尚未确定的作物」的容器。真正的作物（番茄等）在美术库 `A1-普通作物/a1-番茄` 下已有图，等作物系统落地后通过种子池标签接入（见 §4.3）。

## 2. 目标 / 非目标

**目标**
1. 新物品 `athland:mixed_seeds`，可由破坏杂草（短草 / 高草 / 蕨 / 大蕨）概率获得。
2. 右键耕地时消耗 1 个混合种子，随机种下一株候选池里的作物。
3. 候选池用**物品标签**表达（`athland:mixed_seed_pool`），新增作物只需往标签里加一条，逻辑不动。

**非目标**
- 不做「种子包」形态（美术库番茄目录有「番茄种子包」但本轮不做）。
- 不做配方向、合成配方、附魔、染色等变体。
- 不做「种下后返还真实种子」的选项。
- 不引入本模组自有作物（番茄作物系统另开设计文档）。
- 不改耕地判定规则、不自动锄地。

## 3. 需求与约束

| 项 | 值 | 来源 |
|---|---|---|
| MC / 加载器 / Java | 1.21.1 / NeoForge 21.1.251 / 21 | AGENTS.md §2 |
| 注册名 | `athland:mixed_seeds` | AGENTS.md §2.5 |
| 贴图 | 16×16 PNG，来源美术库原图 | — |
| 资源产出 | 一律 DataGen，不手写 JSON | AGENTS.md §5 |
| 掉落实现 | GLM（全局战利品修改器）挂原版草/蕨战利品表 | AGENTS.md §5 |
| 命名 / 中文名 | style.md §5 未定稿；本轮 en_us + zh_cn 双语，中文名用直译占位 | style.md §5 TODO |

## 4. 设计思路

### 4.1 物品本体

普通 `Item`，不带 `FOOD` 组件（不能吃，避免右键时走进食分支抢占种植）。

```
athland:mixed_seeds  →  new MixedSeedsItem(new Item.Properties())
```

堆叠上限沿用原版默认 64。

### 4.2 获取途径：破坏杂草

**杂草定义**：短草（`minecraft:short_grass`）、高草（`minecraft:tall_grass`）、蕨（`minecraft:fern`）、大蕨（`minecraft:large_fern`）。这四种是原版最贴切「杂草」语义的植被型方块；枯萎灌木、甘蔗、海带等不计入。

**实现方式：GLM + 自建子表**（复用本项目已有基建，风格与 `add_hydrogel_to_fishing` 一致）。

- 自建子表 `athland:blocks/mixed_seeds_from_weeds`（类型 `minecraft:block`，参数集 `BLOCK`）：
  - 1 次 roll；
  - 条目 `minecraft:item` = `athland:mixed_seeds`；
  - 条件 `minecraft:random_chance` = **0.125**；
  - 函数 `minecraft:explosion_decay` + `minecraft:apply_bonus`（`minecraft:fortune` / `minecraft:uniform_bonus_count` / `bonusMultiplier: 2`）。
- 4 条 GLM（`neoforge:add_table`），条件 `neoforge:loot_table_id` 分别指向原版顶层表
  `minecraft:blocks/short_grass`、`minecraft:blocks/tall_grass`、`minecraft:blocks/fern`、`minecraft:blocks/large_fern`。

**数值依据（逐字段对照原版 `minecraft:blocks/short_grass`）**：

| 原版 short_grass 条目 | 本功能子表条目 | 说明 |
|---|---|---|
| 全表只有 1 个 pool，pool 内只有 1 个 `alternatives` 条目 | 1 个 pool，1 个 `minecraft:item` 条目 | 原版**没有**「额外再 roll 一次掉种子」的 pool，产出节奏就是每挖一株判一次 |
| `random_chance` = 0.125 | `random_chance` = 0.125 | 12.5%，与原版同档 |
| `apply_bonus` + `uniform_bonus_count` + `bonusMultiplier: 2` | 同 | 幸运加成参数与原版**逐字段一致**（原版就是 2，不是 1） |
| `explosion_decay` | 同 | 爆炸时按爆炸半径衰减 |

**幸运加成的触发条件**：`apply_bonus` 读的是战利品上下文里的 `TOOL` 参数；玩家挖掘时该参数取**主手物品**
（`ServerPlayerGameMode#destroyBlock` → `Block#playerDestroy(level, player, pos, state, be, player.getMainHandItem().copy())` → `Block#dropResources(..., tool)` → `LootContextParams.TOOL`）。
所以「手持带幸运附魔的**任意**工具破坏草」都吃得到加成，不限于锄头；空手或普通工具则没有。
本功能沿用同一套机制，幸运加成自动生效，无需额外配置。

**为什么用 GLM 而不是事件**：
- 原版四张草/蕨表都是**顶层表**，GLM 只作用于顶层表，这条前提成立（AGENTS.md §5）；
- 数据驱动、可被数据包覆写/停用，不写死方块 ID 列表；
- 与项目既有基建一致，无新增事件订阅类。

**高草 / 大蕨的双格问题**：原版这两张表内部有两个 pool（`half=lower` / `half=upper`），但两个 pool 的条件互斥，整株只 roll 一次表；GLM 挂在顶层表上，随该次 roll 一起判定，不会重复计数。

### 4.3 种植：随机作物

**候选池 = 物品标签 `athland:mixed_seed_pool`**（`TagKey<Item>`，命名空间 `athland`）。

初始内容（本轮）：

| 物品 | 备注 |
|---|---|
| `minecraft:wheat_seeds` | 小麦 |
| `minecraft:carrot` | 胡萝卜（原版就是拿胡萝卜当种子种） |
| `minecraft:potato` | 马铃薯 |
| `minecraft:beetroot_seeds` | 甜菜 |
| `minecraft:melon_seeds` | 西瓜 |
| `minecraft:pumpkin_seeds` | 南瓜 |

- 六种都是原版**耕地可种**的作物（`CropBlock` / `StemBlock` 的 `mayPlaceOn` 都要求脚下方块是 `FarmBlock`）。
- 排除 `minecraft:nether_wart`（要灵魂土）、`minecraft:torchflower_seeds` 与 `minecraft:pitcher_pod`（是花不是作物）。
- 标签由 DataGen 产出（`AthlandItemTagsProvider`），数据包可增删条目。
- 未来本模组番茄作物落地，把 `athland:tomato_seeds` 加进标签即可自动进池，**种植逻辑一行不改**。

**种植流程（`MixedSeedsItem#useOn`）**：

1. **前置判定（客户端与服务端同一份代码，粗判）**
   用 `new BlockPlaceContext(context)` 算出「作物实际要放的位置」，要求该位置**下方一格是耕地**（`FarmBlock`）。
   - 这一步等价于原版种子的**主**判定（`BushBlock.canSurvive` → `mayPlaceOn` → `FarmBlock`），因此：
     - 右键耕地顶面 → 下方是耕地 → 通过；
     - 右键耕地侧面 → 目标位置在耕地质检之外 → 不通过；
     - 耕地上长着草时右键草 → 目标位置是草那一格，下方仍是耕地 → 通过（与原版小麦种子行为一致，草会被作物替换）。
   - 不通过则返回 `InteractionResult.PASS`（不消耗、不打断方块交互）。
   - **粗判只是预过滤**，只挡掉「明显不是耕地」的绝大多数情况；它比原版判定**更宽松**（未检查光照、上方是否可替换等），
     所以粗判通过不等于一定能种下。**最终以第 3 步委托原版 `useOn` 的结果为准**，失败则不消耗混合种子。

2. **客户端**
   只返回 `InteractionResult.SUCCESS`（挥手），**不执行随机、不放置**。
   随机必须在服务端做：客户端与服务端各自随机会种出不同的作物，造成方块闪烁与短暂不同步。客户端侧不预测，是骨粉的既有做法。
   已知可见现象：粗判通过但服务端委托失败时（例如该位置光照不足），玩家会看到**挥手却没有种下**——这与原版种子完全一致（原版也会挥手后失败），可接受。

3. **服务端**
   - 从 `athland:mixed_seed_pool` 标签取候选物品列表，用 `level.getRandom()` 等概率挑一个；
   - **委托**该物品的 `useOn(context)` 完成种植。
   - 委托而非自己摆方块的理由：复用原版作物的全部放置规则（耕地判定、光照判定、南瓜/西瓜茎块逻辑、消耗 1 个、放置音效、`GameEvent.BLOCK_PLACE`、`PLACED_BLOCK` 进度），且未来本模组作物只要是 `BlockItem` 就能零改动接入。
   - 委托时 `context.getItemInHand()` 仍是手里的混合种子堆，原版 `BlockItem.place` 消耗掉的正是这 1 个混合种子。
   - 池子为空（标签被数据包清空）→ 返回 `PASS`，不消耗。

4. **消耗**：每次成功种下消耗 1 个混合种子（原版 `BlockItem.place` 的 `itemstack.consume(1, player)`）。

### 4.4 DataGen 基建扩展

本项目原先没有标签 DataGen，本轮建立：

| Provider | 产出 |
|---|---|
| `AthlandItemTagsProvider`（新建） | `data/athland/tags/item/mixed_seed_pool.json` |
| `AthlandLootTableProvider`（改） | `data/athland/loot_table/blocks/mixed_seeds_from_weeds.json` |
| `AthlandLootModifiers`（改） | `data/athland/loot_modifiers/add_mixed_seeds_to_*.json`（4 个） |
| `AthlandItemModelProvider`（改） | `assets/athland/models/item/mixed_seeds.json` |
| `AthlandLanguageProvider`（改） | en_us + zh_cn 增加混合种子 |

- `AthlandItemTagsProvider` 继承 `net.minecraft.data.tags.ItemTagsProvider`，构造参数
  `(PackOutput, CompletableFuture<HolderLookup.Provider>, CompletableFuture<TagsProvider.TagLookup<Block>>, String modId, ExistingFileHelper)`。
  本项目没有方块标签需求，方块标签查找器直接给 `TagsProvider.TagLookup.empty()`。
  - 安全性：`ItemTagsProvider#createContentsProvider()` 会 `thenCombine(blockTags, ...)`，但合并体只在 `tagsToCopy` 非空时才调 `apply`；
    本 provider 不调用 `copy()`，映射为空 → 空 lookup 不会被访问，不会 NPE。
  - `TagsProvider#run()` 还会校验标签里引用的物品是否在注册表中；引用不存在的 ID 会直接抛异常，可当拼写错误护栏。
- 标签文件落在 `data/athland/tags/item/`（1.21.1 目录名是单数 `item`）。

### 4.5 创意标签

`athland` 创意标签的 `displayItems` 增加 `athland:mixed_seeds`；标签图标仍沿用水凝胶，不改。

## 5. 文件规划

**新建**
```
src/main/java/com/miles/athland/item/MixedSeedsItem.java      物品类（useOn 种植逻辑）
src/main/java/com/miles/athland/tag/AthlandTags.java           标签键常量
src/main/java/com/miles/athland/datagen/AthlandItemTagsProvider.java  标签 DataGen
src/main/resources/assets/athland/textures/item/mixed_seeds.png  贴图（美术库原图）
```

**修改**
```
src/main/java/com/miles/athland/item/AthlandItems.java                 MIXED_SEEDS 注册
src/main/java/com/miles/athland/Athland.java                           创意标签增加混合种子
src/main/java/com/miles/athland/datagen/AthlandLootTableProvider.java  杂草子表
src/main/java/com/miles/athland/datagen/AthlandLootModifiers.java      4 条 GLM
src/main/java/com/miles/athland/datagen/AthlandItemModelProvider.java  模型
src/main/java/com/miles/athland/datagen/AthlandLanguageProvider.java   双语名
src/main/java/com/miles/athland/datagen/AthlandDataProviders.java      挂 ItemTagsProvider
README.md                                                             当前内容表增加混合种子
```

**生成（提交进仓库，`src/generated/resources/`）**
```
data/athland/tags/item/mixed_seed_pool.json
data/athland/loot_table/blocks/mixed_seeds_from_weeds.json
data/athland/loot_modifiers/add_mixed_seeds_to_short_grass.json
data/athland/loot_modifiers/add_mixed_seeds_to_tall_grass.json
data/athland/loot_modifiers/add_mixed_seeds_to_fern.json
data/athland/loot_modifiers/add_mixed_seeds_to_large_fern.json
assets/athland/models/item/mixed_seeds.json
assets/athland/lang/en_us.json（更新）
assets/athland/lang/zh_cn.json（更新）
```

## 6. 验收标准

1. `.\gradlew.bat compileJava` / `build` 通过。
2. `.\gradlew.bat runData` 产出上述文件且**不因空的方块标签查找器报错**；`data/athland/tags/item/mixed_seed_pool.json` 含 6 个原版种子；4 条 GLM 的 `loot_table_id` 指向 4 张原版顶层表。
3. 游戏内：打短草 / 高草 / 蕨 / 大蕨，约 12.5% 概率掉落 `athland:mixed_seeds`；打草方块、砍树不出现该掉落。
4. 手持混合种子右键耕地 → 消耗 1 个，种下 6 种候选作物之一（多次测试应能观察到不同作物）；方块为 age 0 的幼苗。
5. 手持混合种子右键草方块 / 石头 / 箱子 → 不消耗、不种植（箱子仍可正常打开）。
6. 耕地上已长出作物时，右键作物 → 不消耗。
7. `/give @s athland:mixed_seeds` 可直接获取；物品在创意标签内。
8. 客户端与服务端**无作物闪烁、无错位**（服务端权威种植，两端不会出现不同作物）；允许约 1 tick 的出现延迟（原版种子是即时预测，本功能不预测）。

## 7. 风险

| 风险 | 应对 |
|---|---|
| 客户端不预测，作物比原版种子晚约 1 tick 出现 | 与骨粉同级表现，可接受；换来的是不会出现「客户端与服务端种出不同作物」的闪烁与错位 |
| 粗判比原版判定宽松，可能出现「挥手但没种下」 | 与原版种子表现一致（客户端预测不了服务端结果）；粗判只过滤明显非耕地的情况，失败一律不消耗 |
| 池子里混入种不了的物品（数据包乱改） | 委托原版 `useOn` 会返回 FAIL，不消耗混合种子，玩家无损失 |
| 标签被数据包清空 | 运行时取到空列表 → 返回 `PASS`，不消耗；日志不刷屏 |
| 12.5% × 4 种杂草 = 采集效率偏高 | 有意对齐原版草丛产出档；若需下调，只改 DataGen 里的 `randomChance` 参数 |
| 南瓜/西瓜种子在池中，成熟慢（比普通作物多一轮） | 原版即如此，作为「惊喜」的一部分保留；若要剔除，从标签里删两行即可 |
| 未来番茄作物接入时若种子不是 `BlockItem` | 委托路径失效；届时按作物的实际形态补一条分支（见 §8 决策记录） |

## 8. 决策记录

| 日期 | 决策 | 原因 |
|---|---|---|
| 2026-12-13 | 候选池用本模组自有标签 `athland:mixed_seed_pool` | 数据驱动、可被数据包改；番茄作物落地后加一行即接入，逻辑不动 |
| 2026-12-13 | 池子初始只放 6 种原版耕地作物 | 本模组尚无自有作物；排除下界疣（灵魂土）与火把花/瓶子荚（花不是作物） |
| 2026-12-13 | 杂草 = 短草 + 高草 + 蕨 + 大蕨 | 原版最贴切「杂草」语义的四种植被；枯萎灌木/甘蔗/海带不计入 |
| 2026-12-13 | 掉落走 GLM + 自建子表 | 原版四张表都是顶层表，GLM 前提成立；复用项目既有基建，数据驱动 |
| 2026-12-13 | 掉落概率 12.5%、幸运加成 `uniform_bonus_count` + `bonusMultiplier: 2` + `explosion_decay` | 与原版 `minecraft:blocks/short_grass` 的小麦种子条目**逐字段对照一致**（原版 bonusMultiplier 就是 2；全表只有 1 个 pool，无额外种子 pool） |
| 2026-12-13 | 幸运加成沿用原版机制，不另做判定 | `apply_bonus` 读的 `TOOL` 参数在玩家挖掘时取主手物品，手持任意带幸运的工具都生效，天然与原版一致 |
| 2026-12-13 | 只能种在耕地（脚下方块必须是 FarmBlock） | 与原版全部种子一致；草方块需先用锄头开垦 |
| 2026-12-13 | 前置判定为「粗判」，最终以委托结果为准 | 粗判只过滤明显非耕地的目标，比原版判定宽松；委托原版 `useOn` 才是权威判定，失败不消耗 |
| 2026-12-13 | 服务端随机 + 委托原版物品 `useOn` 种植 | 复用原版作物的放置规则、消耗、音效与进度；避免自己重写一套放置逻辑 |
| 2026-12-13 | 客户端只挥手不预测 | 客户端与服务端各自随机会种出不同作物；服务端权威是唯一正确解 |
| 2026-12-13 | 英文名占位 `Mixed Seeds` | style.md §5 命名规范未定稿，与水凝胶轮次保持一致 |
| 2026-12-13 | 中文名「混合种子」 | 美术库原图文件名即「混合种子」，直译一致 |
| 2026-12-13 | 新建 `AthlandItemTagsProvider`，方块标签查找器给空 | 本项目无方块标签需求，不建 `BlockTagsProvider`，避免无用基建 |

## 9. 参考 API（本地 `build/moddev/artifacts/neoforge-21.1.251-sources.jar`）

`Item#useOn(UseOnContext)` · `UseOnContext#getClickedPos/getClickedFace/getItemInHand` · `BlockPlaceContext(UseOnContext)` · `BlockPlaceContext#getClickedPos` · `BlockItem#useOn/#place` · `Block#canBeReplaced(BlockPlaceContext)` · `BlockBehaviour.BlockStateBase#canBeReplaced` · `FarmBlock`（1.21.1 的耕地方块类） · `CropBlock#mayPlaceOn` · `StemBlock#mayPlaceOn` · `BushBlock#canSurvive` · `HolderLookup.Provider#lookupOrThrow` · `HolderGetter#get(TagKey)/#getOrThrow(TagKey)` · `HolderSet#stream` · `TagKey#create` · `ItemTagsProvider` · `IntrinsicHolderTagsProvider.IntrinsicTagAppender#add` · `TagsProvider.TagLookup#empty` · `LootTableProvider` · `LootTable#lootTable` · `LootPool#lootPool` · `LootItem#lootTableItem` · `LootPoolSingletonContainer.Builder#setCondition/#apply` · `LootItemRandomChanceCondition#randomChance` · `ExplosionCondition#survivesExplosion` · `ApplyExplosionDecay#explosionDecay` · `ApplyBonusCount#addUniformBonusCount` · `Enchantments.FORTUNE` · `AddTableLootModifier` · `LootTableIdCondition#builder` · `GlobalLootModifierProvider#add`
