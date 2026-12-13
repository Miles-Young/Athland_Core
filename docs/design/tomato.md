# 作物-番茄（tomato）与番茄种子包（tomato_seed_packet）

## 1. 背景

style.md §1 的「补完」方向点名了**新作物**：原版只有小麦与胡萝卜这类基础作物，缺有辨识度的作物链。本功能落地艾瑟兰的第一个自有作物**番茄**，并顺带补上原版没有的**批量播种**工具「番茄种子包」。

美术库 `艾瑟兰美术库/A1-普通作物/a1-番茄` 已有全套资源：
- 番茄植株 8 个生长阶段（`番茄植株阶段1.png` ~ `番茄植株阶段8.png`，16×16 单格植株，阶段 1 幼苗 → 阶段 8 红果成熟）
- 物品图 4 张：`番茄.png`、`番茄种子.png`、`番茄种子包.png`、`金番茄.png`

本功能同时是 `docs/design/mixed_seeds.md` 预留的接入点：混合种子的候选池用标签 `athland:mixed_seed_pool` 表达，本轮把 `athland:tomato_seeds` 加进去，混合种子从此也能种出番茄——**种植逻辑一行未改**，这正是当初选标签方案的目的。

## 2. 目标 / 非目标

**目标**
1. 新方块 `athland:tomato_crop`：番茄植株，8 个生长阶段，种在耕地上，随机刻生长，骨粉可催熟。
2. 新物品 `athland:tomato_seeds`（种子）、`athland:tomato`（果实）、`athland:golden_tomato`（稀有果实）、`athland:tomato_seed_packet`（批量播种包）。
3. 番茄种子包：原版工作台合成，右键耕地一次性铺种一整片，多余的种子退回玩家背包。
4. 番茄种子进入混合种子候选池。

**非目标**
- 不做番茄植株的 2 格高形态、不做藤蔓攀爬、不做果实悬挂方块（美术只有单格植株）。
- 不做番茄种子包的「可重复使用 / 内含数量用 Data Component 记」形态（本轮一次性）。
- 不做番茄种子包的配方分解（1 包 → 9 种子）。
- 不做番茄制品（番茄酱、罐头等料理）。
- 不做金番茄的专属获取途径（战利品表、结构），本轮只做稀有掉落。
- 不引入新的 Data Component 类型。

## 3. 需求与约束

| 项 | 值 | 来源 |
|---|---|---|
| MC / 加载器 / Java | 1.21.1 / NeoForge 21.1.251 / 21 | AGENTS.md §2 |
| 注册名 | `athland:tomato_crop` / `athland:tomato_seeds` / `athland:tomato` / `athland:golden_tomato` / `athland:tomato_seed_packet` | AGENTS.md §2.5 |
| 贴图 | 阶段图 16×16 放 `textures/block/`，物品图 16×16 放 `textures/item/` | 美术库 |
| 资源产出 | 一律 DataGen，不手写 JSON | AGENTS.md §5 |
| 生长阶段 | 8 个 → `BlockStateProperties.AGE_7`（age 0..7 共 8 值） | 1.21.1 原版 |
| 命名 / 中文名 | style.md §5 未定稿；本轮 en_us + zh_cn 双语 | style.md §5 TODO |

## 4. 设计思路

### 4.1 番茄植株（方块）

`TomatoCropBlock extends CropBlock`，不新增状态属性、不新增方块类体系：

| 要素 | 取值 | 理由 |
|---|---|---|
| 生长阶段 | `CropBlock.AGE` = `BlockStateProperties.AGE_7`（0..7） | 原版 `AGE_7` 就是 0~7 共 8 个值，正好对上美术的 8 张阶段图；`CropBlock.MAX_AGE = 7`，成熟态即 age=7 |
| 方块属性 | 照抄原版小麦：`of().mapColor(PLANT).noCollission().randomTicks().instabreak().sound(SoundType.CROP).pushReaction(PushReaction.DESTROY)` | 与原版作物手感一致 |
| 生长 | `CropBlock` 默认随机刻生长 + 骨粉催熟，但**骨粉每次只推进 1 个阶段**（覆写 `getBonemealAgeIncrease`） | 原版作物每次骨粉推进 2~4 个阶段（随机），8 阶段的番茄一两次骨粉就成熟，太快；固定 +1 后从 age 0 到成熟需要 8 次骨粉 |
| 土壤 | `CropBlock.mayPlaceOn` → 只允许 `FarmBlock`（耕地） | 与原版作物一致 |
| 光照 | `CropBlock.canSurvive` → 亮度 ≥ 8 | 原版规则 |

**贴图处理**：美术给的 8 张阶段图是 8-bit RGBA、**可见像素没有黑色**，直接使用，不做任何后处理。
（曾经尝试过 alpha bleed —— 把全透明像素的 RGB 填成相邻植株色 —— 但那不是本问题的成因，已回退；
透明区 RGB 为 (0,0,0) 是正常的，MC 的 mipmap 生成走 alpha 加权混合，alpha=0 的像素不参与 RGB 平均。）

**模型与方块状态**（DataGen 产出）：

- 8 个模型：`athland:block/tomato_crop_stage1` ~ `_stage8`，parent `minecraft:block/crop`，texture key `crop` → `athland:block/tomato_crop_stageN`
  （用 NeoForge `ModelProvider#crop(name, texture)`，与原版胡萝卜/小麦的模型结构完全同构）
- **每个模型必须声明 `"render_type": "minecraft:cutout"`**（用 `ModelBuilder#renderType(String)`）
  - 原因：模组方块不在客户端的 `ItemBlockRenderTypes` 映射表里，该表只预登记了原版方块
    （`Blocks.WHEAT`、`Blocks.CARROTS` 等都指向 `RenderType.cutout()`）。表里查不到的方块按
    **`solid`** 渲染——不透明渲染会忽略 alpha，把贴图透明区的 RGB（= (0,0,0)）当作颜色画出来，
    **植株的镂空处就变成黑块**。
  - 模型 JSON 里的 `"render_type"` 由 NeoForge 的 `ExtendedBlockModelDeserializer` 解析成
    `RenderTypeHint`，最终经 `NamedRenderTypeManager` 查到 `minecraft:cutout` → `RenderType.cutout()`。
  - 这是 1.21.1 模组方块声明渲染类型的标准做法（`ItemBlockRenderTypes#setRenderLayer` 已废弃，
    其弃用注释明确指向模型 JSON 的 `render_type` 字段）。
- 1 个方块状态：`athland:blockstates/tomato_crop.json`，`variants` 里 `age=0` ~ `age=7` 各指向对应模型
  （与原版 `minecraft:blockstates/carrots.json` 同构：原版胡萝卜 8 个状态只对应 4 张贴图，本功能 8 个状态对应 8 张贴图）

**贴图处理**：美术给的 8 张阶段图是 8-bit RGBA、**可见像素没有黑色**，直接使用，不做任何后处理。
（曾经尝试过 alpha bleed —— 把全透明像素的 RGB 填成相邻植株色 —— 但那不是本问题的成因，已回退；
透明区 RGB 为 (0,0,0) 是正常的，MC 的 mipmap 生成走 alpha 加权混合，alpha=0 的像素不参与 RGB 平均。）

**拾取物**：`CropBlock#getCloneItemStack` 走 `getBaseSeedId()`，默认返回 `minecraft:wheat_seeds`，**必须覆写**为 `athland:tomato_seeds`，否则中键拾取会拿到小麦种子。

### 4.2 番茄种子（物品）

`athland:tomato_seeds` 是**番茄植株方块的 BlockItem**（与原版 `minecraft:wheat_seeds` = `ItemNameBlockItem(Blocks.WHEAT)` 完全同构）：

- 这样「种番茄」不需要自己写放置逻辑，直接复用 `BlockItem#place`：耕地判定、光照判定、消耗、放置音效、`GameEvent.BLOCK_PLACE`、`PLACED_BLOCK` 进度全部是原版行为。
- 物品模型走 `item/generated` + `athland:item/tomato_seeds`（原版小麦种子也是这么做，不指向方块模型）。
- 贴图用美术库 `番茄种子.png`。

**入混合种子池**：`athland:mixed_seed_pool` 标签加一条 `athland:tomato_seeds`。混合种子的种植逻辑是「随机挑一个池内物品 → 委托它的 `useOn`」，番茄种子是 BlockItem，委托路径天然成立，**不需要改一行混合种子的代码**。

### 4.3 番茄与金番茄（食物）

| 物品 | 营养值 | 饱和度 | 效果 | 定位 |
|---|---|---|---|---|
| `athland:tomato` | 4 点（2 格） | 0.3（→ 实际 2.4） | 无 | 常见作物果实 |
| `athland:golden_tomato` | 8 点（4 格） | 0.8（→ 实际 12.8） | 生命恢复 II 30 秒 | 稀有高级食物 |

> 口径说明：MC 的饱食度以「点」计，1 格 = 2 点。下文一律写「X 点（Y 格）」，避免「4 格」既指营养值又指格数的歧义。

- 番茄营养对标原版苹果（4 / 2.4），金番茄对标本项目熟牛肉 / 煎蛋档（8 / 12.8）。
- 效果用 `FoodProperties.Builder#effect(MobEffectInstance, float)`，`LivingEntity#eat` 会自动结算，无需自写进食逻辑。
- 两者都不加 `alwaysEdible`：饱食度满时不可食用，与项目既有食物基线一致。

### 4.4 收获产出

方块战利品表 `athland:blocks/tomato_crop`（BLOCK 参数集）：

| pool | 条件 | 产出 |
|---|---|---|
| 1 | 无（所有阶段） | 番茄种子 ×1~2（`rolls` = uniform(1,2)） |
| 2 | `block_state_property` age=7 | 番茄 ×1~3（`rolls` = uniform(1,3)） |
| 3 | `block_state_property` age=7 + `random_chance` 0.02 | 金番茄 ×1 |

- 未成熟植株只掉种子（类比原版小麦：未成熟掉种子、成熟额外掉作物），成熟植株额外掉果实。
- 金番茄 2% 概率，独立 pool 表达，数据可调。
- `rolls` 用 uniform 区间而不是 `set_count` 函数：这样**幸运附魔的 `bonus_rolls` 同样生效**（幸运影响的是 pool 的额外 roll 次数），与原版胡萝卜/马铃薯的收获手感一致。
- **金番茄当前唯一来源就是番茄田的 2% 掉落**，没有战利品表 / 结构等其它途径。这是本轮的有意收敛（§2 非目标），后续若加结构或战利品来源再另议。

### 4.5 番茄种子包

**物品**：`athland:tomato_seed_packet`，普通 `Item`，贴图用美术库 `番茄种子包.png`。

**内容**：一次性消耗，右键耕地播完即消失。

#### 4.5.1 合成：原版工作台，9 个番茄种子 → 1 个种子包

配方为标准 shapeless 配方（3×3 九格各放 1 个番茄种子），因此**在配方书「杂项」页可见**，解锁条件 `has_tomato_seeds`。

> **偏离说明（重要）**：原始需求是「25 个种子合成一个种子包、右键播种 5×5」。
> 在**原版工作台**里这做不到，原因是原版硬编码的消费规则（已核对本地 sources jar）：
> 1. 工作台网格是 3×3 = **9 格**，放不下 25 个材料；
> 2. 取出成品时 `ResultSlot#onTake` 固定执行 `craftSlots.removeItem(i1, 1)`，即**每个非空格只扣 1 个物品**，9 格最多正确消耗 9 个；
> 3. `ItemStack#onCraftedBy(Level, Player, int)` 只把「成品堆 / 维度 / 玩家」交给物品，**没有任何能额外扣除合成格内容的钩子**，自定义配方类型也绕不开这条。
>
> 而「包内 25 颗、只扣 9 颗」会直接产生**无限种子漏洞**：合成 9 颗 → 播 1 格 → 退回 24 颗 → 净赚 15 颗，可无限循环。
> 所以在原版工作台前提下，「合成消耗数 = 包内种子数 = N ≤ 9」是唯一无漏洞的解。
> 本轮取 **N = 9**：一包 9 颗种子，正好铺满 **3×3** 一片田。
>
> **若要保住 25 个种子 / 5×5 播种**，二选一（均不与本轮冲突，另开迭代）：
> - (a) 放弃工作台，改成「手持 25 个番茄种子右键非耕地方块 → 打包成包」，25 进 25 出。
>   **注意这不是纯加法**：打包分支要挂在「番茄种子」这个 BlockItem 上（自定义 `useOn`，按目标是否耕地分流「打包」与「种植」），
>   会打破本轮「番茄种子 = 纯 BlockItem、种植零改动」的前提，改动量比看上去大；
> - (b) 自建「番茄播种台」方块 + 5×5 打包界面（新方块 + 容器 + 客户端 GUI + 网络同步），工作量约为本功能其余部分的两三倍。

#### 4.5.2 右键大面积播种

`TomatoSeedPacketItem#useOn`：

1. **前置判定（客户端与服务端同一份代码）**
   - 用 `new BlockPlaceContext(context)` 算出作物落点 `center`；
   - 要求 `center` 正下方是耕地（`FarmBlock`），否则 `InteractionResult.PASS`（不消耗、不打断方块交互）。
   - 客户端只返回 `InteractionResult.SUCCESS`（挥手），**不做随机也不放置**；实际播种在服务端执行。

2. **服务端播种**
   - 以 `center` 为中心的 **3×3** 区域逐格检查，顺序为由近及远（先行后列）；
   - 每格必须同时满足：下方是耕地、目标位置可替换（`BlockState#canBeReplaced()`）、番茄植株在该位置能存活（`BlockState#canSurvive`，含光照判定）；
   - 满足则 `level.setBlock(target, 番茄植株 age=0, 3)`，并触发 `GameEvent.BLOCK_PLACE`；
   - 最多播 9 格（= 包内种子数），播满即止。

3. **消耗与返还**
   - 至少播成 1 格才消耗 1 个种子包；一格都没播成（耕地不足 / 光照不足）→ 返回 `PASS`，**不消耗**；
   - 没用上的种子（`9 - 已播格数`）**退回玩家背包**；背包放不下则掉落在地上（`player.drop`）；
   - 种子包本身消耗 1 个（一次性）。

4. **音效**
   - 整片只播放**一次**放置音效（播在第一格）。逐格播会出现 9 连音，噪音过大。

### 4.6 DataGen 基建扩展

本项目原先没有方块 DataGen，本轮建立：

| Provider | 产出 |
|---|---|
| `AthlandBlockStateProvider`（新建） | `assets/athland/blockstates/tomato_crop.json`<br>`assets/athland/models/block/tomato_crop_stage1..8.json` |
| `AthlandLootTableProvider`（改） | `data/athland/loot_table/blocks/tomato_crop.json` |
| `AthlandRecipeProvider`（改） | `data/athland/recipe/tomato_seed_packet.json`（+ 自动生成的解锁进度） |
| `AthlandItemModelProvider`（改） | `assets/athland/models/item/tomato{,_golden,_seeds,_seed_packet}.json` |
| `AthlandItemTagsProvider`（改） | `athland:mixed_seed_pool` 增加 `athland:tomato_seeds` |
| `AthlandLanguageProvider`（改） | en_us + zh_cn 增加 4 个物品名 |

- `AthlandBlockStateProvider` 继承 `net.neoforged.neoforge.client.model.generators.BlockStateProvider`：
  - `models().crop(name, texture)` 生成 parent 为 `minecraft:block/crop` 的作物模型；
  - `getVariantBuilder(block).forAllStates(...)` 生成按 `age` 分派的方块状态。
- 物品模型走既有 `AthlandItemModelProvider#basicItem`，方块状态 provider 内部也会产出一份物品模型（BlockStateProvider 自带 itemModels），**两者需避免同路径重复产出**：`AthlandItemModelProvider` 负责 4 个物品模型，`AthlandBlockStateProvider` 不额外产物品模型。
- 方块注册用类型化 `DeferredRegister.Blocks`（`DeferredRegister.createBlocks(MODID)`），挂 mod bus；物品里的 BlockItem 在 supplier 内部取方块 holder（注册期安全）。
- **番茄植株不加入任何原版命名空间的方块标签**（`minecraft:crops` 等）。理由：往原版标签里塞模组内容属于污染原版命名空间，除非确有机制依赖（如村民种植），否则不碰；本项目也没有方块标签基建。需要时用 `athland:` 命名空间的标签表达。
- `AthlandItemTagsProvider` 是 mixed_seeds 轮次**已建**的 provider，本轮只加一条标签，不新建。

### 4.7 创意标签

`athland` 创意标签的 `displayItems` 增加 `athland:tomato`、`athland:golden_tomato`、`athland:tomato_seeds`、`athland:tomato_seed_packet`。
番茄植株方块的 BlockItem 就是 `tomato_seeds`，不单独再放一个「番茄植株」物品（与原版小麦一致）。

## 5. 文件规划

**新建**
```
src/main/java/com/miles/athland/block/AthlandBlocks.java              方块注册
src/main/java/com/miles/athland/block/TomatoCropBlock.java              番茄植株
src/main/java/com/miles/athland/item/TomatoSeedPacketItem.java          种子包
src/main/java/com/miles/athland/datagen/AthlandBlockStateProvider.java  方块状态 + 模型
src/main/resources/assets/athland/textures/block/tomato_crop_stage1..8.png   8 张阶段图
src/main/resources/assets/athland/textures/item/tomato.png
src/main/resources/assets/athland/textures/item/golden_tomato.png
src/main/resources/assets/athland/textures/item/tomato_seeds.png
src/main/resources/assets/athland/textures/item/tomato_seed_packet.png
```

**修改**
```
src/main/java/com/miles/athland/Athland.java                      注册 BLOCKS + 创意标签
src/main/java/com/miles/athland/item/AthlandItems.java            4 个新物品
src/main/java/com/miles/athland/datagen/AthlandDataProviders.java 挂 BlockStateProvider
src/main/java/com/miles/athland/datagen/AthlandLootTableProvider.java 番茄植株战利品表
src/main/java/com/miles/athland/datagen/AthlandRecipeProvider.java    种子包配方
src/main/java/com/miles/athland/datagen/AthlandItemModelProvider.java 物品模型
src/main/java/com/miles/athland/datagen/AthlandItemTagsProvider.java  混合种子池加番茄种子
src/main/java/com/miles/athland/datagen/AthlandLanguageProvider.java   双语名
README.md
```

**生成（提交进仓库，`src/generated/resources/`）**
```
assets/athland/blockstates/tomato_crop.json
assets/athland/models/block/tomato_crop_stage1..8.json
assets/athland/models/item/tomato.json
assets/athland/models/item/golden_tomato.json
assets/athland/models/item/tomato_seeds.json
assets/athland/models/item/tomato_seed_packet.json
data/athland/loot_table/blocks/tomato_crop.json
data/athland/recipe/tomato_seed_packet.json
data/athland/advancement/recipes/misc/tomato_seed_packet.json
data/athland/tags/item/mixed_seed_pool.json（更新）
assets/athland/lang/en_us.json（更新）
assets/athland/lang/zh_cn.json（更新）
```

## 6. 验收标准

1. `.\gradlew.bat compileJava` / `build` 通过。
2. `.\gradlew.bat runData` 产出上述文件；`blockstates/tomato_crop.json` 里 age=0..7 八个变体齐全；8 张阶段模型与 8 张阶段贴图对应，且**每个模型都带 `"render_type": "minecraft:cutout"`**。
3. 游戏内：耕地上右键番茄种子 → 种下 age=0 的番茄植株；草方块上右键 → 不消耗、不种植。
4. 番茄植株随机刻生长，age 依次 0→7，模型随阶段切换；骨粉每次只推进 1 个阶段（连用 8 次才成熟）。
5. 破坏未成熟植株 → 掉 1~2 个番茄种子；破坏成熟植株 → 掉 1~3 个番茄 + 1~2 个种子，约 2% 额外掉 1 个金番茄。
6. 番茄可食用，回复 4 点（2 格）饱食度 / 2.4 饱和度；金番茄回复 8 点（4 格）饱食度 / 12.8 饱和度并给生命恢复 II 30 秒（吃到一半掉血时能看到效果）。
7. 原版工作台用 9 个番茄种子可合成 1 个番茄种子包，配方在配方书「杂项」页可见。
8. 手持种子包右键一片 3×3 耕地 → 一次铺满 9 株番茄，消耗 1 个包；若只有 5 格可用 → 只种 5 株，4 个番茄种子退回背包；背包满则掉在脚下。
9. 极端边界：3×3 区域里**只有 1 格**可用 → 只种 1 株，退回 8 颗番茄种子，种子包仍然消耗（消耗阈值为 1）；**一格都不可用** → 不消耗、不退回。
10. 在非耕地（草方块 / 石头 / 箱子）右键种子包 → 不消耗、不种植（箱子仍能打开）。
11. 混合种子现在也可能种出番茄植株（`athland:mixed_seed_pool` 含 `athland:tomato_seeds`）。
12. `runData` 后 `assets/athland/models/item/tomato_seeds.json` **只存在一份**且内容为 `parent: minecraft:item/generated`（防止两个 provider 产同一路径互相覆盖）。

## 7. 风险

| 风险 | 应对 |
|---|---|
| 种子包从 25 颗 / 5×5 降为 9 颗 / 3×3 | 原版工作台的硬约束（见 §4.5.1），且 25/9 的比例会造成无限种子漏洞。替代路径已记录在案，随时可按 (a) 或 (b) 另开迭代 |
| 番茄植株的 8 张阶段贴图由美术提供，模型层需手工对齐 | 沿用原版 `minecraft:block/crop` 模型（十字交叉），与单格植株美术一致；阶段与 age 一一对应，不做贴图复用 |
| `CropBlock#getBaseSeedId` 默认返回小麦种子 | `TomatoCropBlock` 覆写为 `athland:tomato_seeds`；中键拾取验收项覆盖 |
| 收获用 `rolls` 区间而非 `set_count`，幸运附魔会让产量变多 | 与原版胡萝卜/马铃薯一致（幸运对收获 pool 同样生效），属有意 |
| 金番茄 2% 掉落靠随机，样本量小时玩家可能觉得没出现 | 概率写在战利品表里，随时可调；稀有度本身是设计目标 |
| 忘记声明 `render_type: cutout` 会让植株镂空处变成黑块 | 已写进模型生成流程并列为验收项 2；原版靠客户端表预登记，模组方块必须自己声明 |
| 种子包右键 9 次方块放置事件 | `GameEvent.BLOCK_PLACE` 每格一次，与原版逐格种植一致；音效整片只播一次，避免 9 连音 |
| 番茄种子作为 BlockItem，物品模型不能指向方块模型 | 照抄原版小麦种子的做法：`item/generated` + 独立物品贴图 |

## 8. 决策记录

| 日期 | 决策 | 原因 |
|---|---|---|
| 2026-12-13 | 番茄植株继承 `CropBlock`，用 `AGE_7`（0..7）当 8 阶段 | `AGE_7` 恰好是 8 个取值，与美术的 8 张阶段图一一对应；不新增状态属性，不重写生长逻辑 |
| 2026-12-13 | 方块属性照抄原版小麦 | 手感、破坏速度、音效与原版作物一致 |
| 2026-12-13 | 番茄种子做成番茄植株的 BlockItem | 与原版 `minecraft:wheat_seeds` 同构，种植规则全部复用原版 `BlockItem#place` |
| 2026-12-13 | 番茄种子加入 `athland:mixed_seed_pool` | 兑现 mixed_seeds.md 预留的接入点；混合种子逻辑零改动 |
| 2026-12-13 | 番茄 nutrition 4 / saturation 0.3 | 对标原版苹果（4 / 2.4） |
| 2026-12-13 | 金番茄 nutrition 8 / saturation 0.8 + 生命恢复 II 30 秒 | 对标项目熟牛肉 / 煎蛋档；效果是「高级」的来源。效果用 `FoodProperties#effect`，`LivingEntity#eat` 自动结算 |
| 2026-12-13 | 成熟植株掉 1~3 番茄 + 1~2 种子；未成熟只掉 1~2 种子 | 类比原版小麦（未成熟掉种子） |
| 2026-12-13 | 金番茄 2% 概率，独立战利品 pool | 数据可调；稀有度即设计目标 |
| 2026-12-13 | 金番茄本轮唯一来源是番茄田 2% 掉落 | 收敛范围：结构 / 战利品表等专属获取途径列为非目标，后续另议 |
| 2026-12-13 | 番茄植株不加入原版命名空间的方块标签 | 避免污染原版标签（无机制依赖）；本项目无方块标签基建 |
| 2026-12-13 | 收获用 `rolls` 区间而非 `set_count` 函数 | 让幸运附魔的 `bonus_rolls` 生效，与原版作物收获一致 |
| 2026-12-13 | **偏离**：种子包改为 9 个种子合成、播种 3×3 | 原版工作台 3×3 只放得下 9 个材料，且 `ResultSlot#onTake` 每格只扣 1 个物品；「包内 25 颗只扣 9 颗」会产生无限种子漏洞。替代路径见 §4.5.1 |
| 2026-12-13 | 种子包一次性消耗 | 用户确认；无需 Data Component 存内部数量 |
| 2026-12-13 | 播种时一格都没种成则不消耗种子包 | 避免「点了没反应还扣包」 |
| 2026-12-13 | 多余种子退回背包，背包满则掉落地面 | 用户要求「回到玩家背包」；背包满是必须有的降级路径 |
| 2026-12-13 | 播种音效整片只播一次 | 逐格播会有 9 连音 |
| 2026-12-13 | 播种区域 3×3、由近及远 | 与包内 9 颗种子对应；由近及远让中心格优先 |
| 2026-12-13 | 骨粉每次只推进 1 个阶段（覆写 `getBonemealAgeIncrease`） | 原版作物每次骨粉推进 2~4 个阶段，8 阶段的番茄一两次就成熟，太快；固定 +1 后需 8 次骨粉。数值想再调只改这一行 |
| 2026-12-13 | 阶段贴图直接用美术原图，不做 alpha bleed | 排查确认黑像素不是贴图内容问题（可见像素无黑色、alpha 二值、mipmap 走 alpha 加权混合），alpha bleed 已回退 |
| 2026-12-13 | **模型 JSON 显式声明 `"render_type": "minecraft:cutout"`** | **黑像素的真正成因**：模组方块不在客户端 `ItemBlockRenderTypes` 表里（该表只预登记原版方块），未声明时按 `solid` 渲染 → 忽略 alpha，把透明区的 RGB(0,0,0) 画成黑块。原版小麦/胡萝卜由客户端预登记为 cutout，模组方块必须自己在模型里声明 |
| 2026-12-13 | 英文名占位 `Tomato` / `Golden Tomato` / `Tomato Seeds` / `Tomato Seed Packet` | style.md §5 命名规范未定稿，与既有轮次保持一致 |
| 2026-12-13 | 中文名「番茄 / 金番茄 / 番茄种子 / 番茄种子包」 | 与美术库原图文件名一致 |

## 9. 参考 API（本地 `build/moddev/artifacts/neoforge-21.1.251-sources.jar`）

**本轮新建**：`DeferredRegister.Blocks` / `DeferredRegister#createBlocks` · `CropBlock`（`MAX_AGE = 7`、`AGE = AGE_7`、`mayPlaceOn`、`canSurvive`、`randomTick`、`performBonemeal`、`getBaseSeedId`、`getCloneItemStack`）· `BlockStateProperties.AGE_7` · `BlockBehaviour.Properties`（`noCollission` / `randomTicks` / `instabreak` / `sound` / `pushReaction` / `mapColor`）· `SoundType.CROP` · `ModelProvider#crop` · `BlockStateProvider#getVariantBuilder` / `#models` · `VariantBlockStateBuilder#forAllStates` · `UniformGenerator` · `LootItemBlockStatePropertyCondition` · `ShapelessRecipeBuilder`

**本轮复用（已在本项目其它轮次落地）**：`Block#asItem` · `BlockItem#place` · `Item#useOn(UseOnContext)` · `UseOnContext` · `BlockPlaceContext#getClickedPos` · `BlockState#canSurvive` / `#canBeReplaced` · `Level#setBlock` / `#gameEvent` / `#playSound` / `#getRandom` · `GameEvent.BLOCK_PLACE` · `Player#getInventory` / `#drop` · `ItemStack#consume` / `#shrink` · `FoodProperties.Builder#nutrition` / `#saturationModifier` / `#effect` · `MobEffectInstance` · `MobEffects.REGENERATION` · `LivingEntity#eat` · `LootTableProvider` · `LootPool#setRolls` · `LootItemCondition` / `LootItemRandomChanceCondition` · `NumberProviders` · `ItemTagsProvider` · `HolderSet#stream`
