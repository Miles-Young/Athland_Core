# NPC-莫拉·角铃（npc_mola）

> **当前范围：NPC 本体 + 模型 + 召唤蛋；对话 / 交易 / 记忆 / 战斗 / 招募 / 伙伴已纳入施工。**
> 对话 / 交易 / 记忆设计见 [`npc_mola_dialogue.md`](npc_mola_dialogue.md)；
> 战斗 → 招募 → 伙伴设计见 [`npc_mola_recruit.md`](npc_mola_recruit.md)。
> 闲聊 / 自然生成 / ModConfigSpec 仍暂缓。
>
> 本文原以占位名「艾瑟兰行商 / peddler」起草，美术资产到位后身份确定为
> **莫拉·角铃（魔物娘）**，注册名 `athland:mola`。

## 1. 背景

Athland 目前只有**静态内容**：物品、作物、方块。玩家在艾瑟兰遇到的一切都是「捡起来 / 合成 / 种下去」，没有会说话的角色、没有世界观具象化的载体。

这与 style.md §1 的定位有一处缺口：Athland 把「新奇」压在**材料**与**装备**两个方向上，但材料与装备目前只能靠「打怪掉落 / 挖矿」这类通用渠道获得——**缺少有性格的来源**。一个能记住你、能跟你说话、拿得出稀有东西的角色，是补上这一层的最短路径。

第一步先让这个角色**出现在世界里**：实体、模型、渲染、召唤蛋。这部分不依赖任何玩法设计，做完就能看、能测。

> **美术来源**：`D:\Athland\模型\莫拉·角铃\`
> - `魔物娘-莫拉·角铃-BB模型.bbmodel` —— Blockbench **Modded Entity** 格式
> - `魔物娘-莫拉·角铃-BB建模贴图128x.png` —— 128×128 角色贴图
> - `魔物娘-莫拉·角铃-测试召唤蛋.png` —— 16×16 召唤蛋图标
>
> 基础体型模型 `D:\Athland\模型\通用女性BB模型.bbmodel` 暂不使用。
>
> **命名说明**：style.md §3（世界观）与 §5（命名规范）仍未定稿。「莫拉·角铃」/ `athland:mola`
> 是**工作名**，最终名称待 style.md 定稿后统一替换。

---

## 2. 目标 / 非目标

**目标**

1. 一个能在世界里出现的 NPC 实体：会走、会看向玩家、不主动攻击。
2. 角色模型正确渲染：贴图无错位、角 / 耳 / 胸的位置与美术稿一致、行走时摆臂转头。
3. 召唤蛋：右键方块把 NPC 召唤到该位置，方便测试与玩家获取。
4. **零新增依赖**：不引入 GeckoLib、Cloth Config 等第三方库（AGENTS.md §4）。
5. 美术管线可复用：模型改动后能重新生成网格，并自动校验贴图对位。

**非目标（本次不做）**

- 不做对话 / 记忆 / 闲聊系统——见 [`npc_mola_dialogue.md`](npc_mola_dialogue.md)。交易按该文档 §4.3 单独施工。
- 不做自然生成（等莫拉的身份设定与出场位置定稿后再做，见该文档 §9）。
- 不做跨维度跟随 / 伙伴背包 / 倒地救援；基础招募与 `FOLLOW / STAY / WANDER` 见 [`npc_mola_recruit.md`](npc_mola_recruit.md)。
- 不做主动攻击；受击反击、低血认输的战斗闭环见 [`npc_mola_recruit.md`](npc_mola_recruit.md)。
- 不做任务（quest）系统、不做主线剧情、不做 NPC 之间的社交。
- 不做自定义渲染模型（不引 GeckoLib），沿用原版 humanoid 模型体系。

---

## 3. 需求与约束

| 项 | 值 | 来源 |
|---|---|---|
| MC / 加载器 / Java | 1.21.1 / NeoForge 21.1.251 / 21 | AGENTS.md §2 |
| 包名 / 模组 ID | `com.miles.athland` / `athland` | AGENTS.md §2.5 |
| 实体注册名 | `athland:mola`（工作名） | AGENTS.md §2.5 |
| 召唤蛋注册名 | `athland:mola_spawn_egg` | AGENTS.md §2.5 |
| 模型层 | `athland:mola`（`ModelLayerLocation`） | 本文 |
| 贴图 | `assets/athland/textures/entity/mola.png`（128×128）<br>`assets/athland/textures/item/mola_spawn_egg.png`（16×16） | 美术原图 |
| 事件订阅 | 独立 `@EventBusSubscriber(modid=...)` + `static` 方法 | AGENTS.md §5 |
| 物品模型 / 语言 | 由 DataGen 产出到 `src/generated/resources` | AGENTS.md §5 |
| 命名 / 文本 | style.md §5 未定稿；en_us + zh_cn 双语 | style.md §5 TODO |

**硬约束（踩过就编译不过 / 线上出事）**

- **实体属性必须在 `EntityAttributeCreationEvent`（mod bus）里登记**：
  1.21.1 NeoForge 不再从实体类反射读取属性，漏了会报 `Entity athland:mola has no attributes`。
- **`CubeListBuilder#addBox` 的尺寸参数是 `int`**（原点才是 `float`）。
- **`PartDefinition` 在 `...model.geom.builders` 包**，不在 `...model.geom`。
- **`ModelLayerLocation` 在 1.21.1 只有 `(ResourceLocation, String)` 构造器**，没有 `(ResourceLocation, int)`。
- **`DeferredRegister.create(Registries.ENTITY_TYPE, MODID)`** 注册实体类型（AGENTS.md §5）。
- **召唤蛋贴图会被 `ItemColor` 相乘染色**，彩色图标必须把染色设为纯白。

---

## 4. 设计思路

### 4.1 实体

```java
public class Mola extends PathfinderMob {
    public Mola(EntityType<? extends PathfinderMob> type, Level level) { super(type, level); }
}
```

**注册**（`AthlandEntities`）：

```java
EntityType.Builder.of(Mola::new, MobCategory.AMBIENT)
    .sized(0.6F, 1.95F)
    .clientTrackingRange(32)
    .updateInterval(2)
    .build("mola")
```

**为什么是 `AMBIENT` 而不是 `MISC`**（踩坑成本很高，先查清再定）：

| 类别 | 上限 | 能否自然生成 | 结论 |
|---|---|---|---|
| `MISC` | -1 | **不能** | `NaturalSpawner.SPAWNING_CATEGORIES` 显式排除 MISC；`getMaxInstancesPerChunk()` 为 -1，`LocalMobCapCalculator.canSpawn` 恒为 false |
| `MONSTER` | 70 | 和平难度**不生成** | `spawnForChunk` 的 `spawnMonsters` 在和平难度为 false，NPC 直接消失 |
| `CREATURE` | 10 | 能 | 与全部原版动物**共享**上限 10，生存世界里几乎总是饱和，NPC 刷不出来 |
| `AMBIENT` | 15 | 能（和平难度也刷） | 与蝙蝠共享；地表蝙蝠极少，上限基本闲置。`isFriendly()` 为 true → 不算敌对生物 |

> 自然生成**本次不做**（等身份设定定稿），但类别现在就定成 `AMBIENT`，避免以后要改注册名与数据。

**属性**：`MAX_HEALTH 20`、`MOVEMENT_SPEED 0.25`、`FOLLOW_RANGE 16`、`ATTACK_DAMAGE 0`（不主动攻击，也没有 `MeleeAttackGoal`）。

**AI 目标**：优先级 1 `LookAtPlayerGoal`（8 格内看向玩家）、优先级 2 `RandomStrollGoal`（速度 0.8）。

**淡出规则**：**不**调用 `setPersistenceRequired()`、**不**覆写 `removeWhenFarAway()` → 遵循原版 ambient 生物的淡出规则（离最近玩家 > 128 格、或 30 秒无动作且离玩家 > 32 格时消失），世界不会堆积 NPC。

**属性注册**：

```java
@EventBusSubscriber(modid = Athland.MODID)
public final class AthlandEntityEvents {
    @SubscribeEvent
    public static void onAttributeCreation(EntityAttributeCreationEvent event) {
        event.put(AthlandEntities.MOLA.get(), Mola.createAttributes().build());
    }
}
```

### 4.2 模型与渲染

美术资产是 Blockbench 的 **Modded Entity** 格式（`modded_entity`，`format_version 5.0`，`box_uv=true`），
18 个立方体 / 16 个组，**没有任何动画**（`timeline_setups` 为空），贴图 128×128。

**关键发现：该模型的 UV 就是标准 vanilla box UV 布局**，因此可以用原版的
`MeshDefinition` / `PartDefinition` / `CubeListBuilder` 直接表达，**不需要 GeckoLib，也不需要自定义渲染管线**。

已用**原版 `HumanoidModel.createMesh()` 的数值逐项验证**转换正确：

| 部件 | 原版 | 转换结果 |
|---|---|---|
| head pivot / cube | `(0,0,0)` / `addBox(-4,-8,-4, 8,8,8)` | `(0,0,0)` / `addBox(-4,-8,-4, 8,8,8)` ✅ 完全一致 |
| left_arm pivot / cube | `(5,2,0)` / `addBox(-1,-2,-2, 4,12,4)` | `(5,2,0)` / `addBox(-1,-2,-2, 3,12,4)` ✅（本模型手臂 3 宽） |
| left_leg pivot / cube | `(1.9,12,0)` / `addBox(-2,0,-2, 4,12,4)` | `(2,12,0)` / `addBox(-2,0,-2, 4,12,4)` ✅ |

**骨骼结构**（16 组 / 19 立方体，与原版玩家模型同构 + 3 组角色特征）：

| 组 | 作用 | 说明 |
|---|---|---|
| `head` | 头 | 8×8×8，含两个子立方体 `left_bron` / `right_born`（角） |
| `hat` | 头饰层 | 与头同形，`inflate 0.5`，uvOffset (32,0) —— 对应原版 `hat` 层 |
| `body` | 躯干 | 8×12×4 |
| `jacket` | 外套层 | 与躯干同形，`inflate 0.25` —— 对应原版 `jacket` 层 |
| `left_arm` / `right_arm` | 手臂 | 3×12×4，pivot `(±5, 22, 0)` |
| `left_sleeve` / `right_sleeve` | 袖层 | `inflate 0.25` —— 对应原版 sleeve 层 |
| `left_leg` / `right_leg` | 腿 | 4×12×4，pivot `(±2, 12, 0)` |
| `left_pants` / `right_pants` | 裤层 | `inflate 0.25` —— 对应原版 pants 层 |
| `Left_Ear` / `Right_Ear` | 耳 | 左耳 4×1×3 + 附属小方块 `cube` 1×2×2；右耳 4×1×3。绕 Z 轴 ±20° |
| `Left_Chest` / `Right_Chest` | 胸 | 4×4×5，绕 X 轴 -60°，pivot `(±2, 21, 1.5)` |

> **耳朵的旋转方向**：2026-12-14 20:53 更新后的模型是 `Left_Ear` +20° / `Right_Ear` -20°，
> 即耳尖**朝下**。此前我对旧模型做过一次 ∓20° 的翻转（耳尖朝上），但美术重新导出的
> `.bbmodel` 覆盖了那个改动；现在完全以最新源文件为准，不再翻转。
> 若想重新翻成朝上，把这两个组的 rotation 改成 `-20°` / `+20°` 后重新生成即可。
>
> 注意：耳的**枢轴在耳朵底边**（bb `(-3,26,0)`），所以 ±20° 会让耳尖下落 / 抬升
> `4·sin20° ≈ 1.37` 格——看上去比 20° 更夸张是枢轴位置导致的，不是旋转量写大了。

**总高 32 px = 2 格**，与原版 humanoid 完全一致 → 碰撞箱 `sized(0.6F, 1.95F)`。

**实现路径**：

1. **网格定义**（`MolaMesh`，**生成物**）：把 `.bbmodel` 转成 `MeshDefinition` 的 Java 代码。
   仓库里带了一个转换器 `tools/bbmodel-tools/bbmodel-to-model-definition.mjs`，
   坐标换算与 UV 往返校验的细节见 `tools/bbmodel-tools/README.md`。

   转换器会**逐面重算 UV 并与 bbmodel 记录的比对**——108 个面全部一致，
   证明 `texOffs` 可无损还原贴图。**换模型时必须重跑校验**，不通过就要重排贴图或改用 GeckoLib。

   > 1.21.1 的 `CubeListBuilder` 只支持整体 `texOffs` + 标准 box UV 展开，**不支持每面独立 UV**。
   > 本模型正好是标准布局，所以能用原版 API。

2. **模型类**（`MolaModel`，**手写**）：`extends HumanoidModel<Mola>`。
   部件名与原版一致（`head` / `body` / `right_arm` / `left_arm` / `right_leg` / `left_leg` / `hat`），
   所以直接继承 `HumanoidModel`，**白捡原版的行走 / 摆臂 / 转头 / 游泳 / 攻击动画**。

   > 转换时用 `--rename=headwear=hat` 把 bbmodel 的组名改成 `hat`——
   > `HumanoidModel` 的构造函数硬取 `root.getChild("hat")`。

   本模型比原版 humanoid 多四层（外套 / 袖 / 裤 / 头饰），它们的 pivot 与依附的主部件**完全相同**，
   所以每帧直接 `copyFrom` 主部件的变换即可贴合，不会穿模：

   ```java
   @Override
   public void setupAnim(Mola entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                         float netHeadYaw, float headPitch) {
       super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
       this.jacket.copyFrom(this.body);
       this.rightSleeve.copyFrom(this.rightArm);
       this.leftSleeve.copyFrom(this.leftArm);
       this.rightPants.copyFrom(this.rightLeg);
       this.leftPants.copyFrom(this.leftLeg);
   }
   ```

   耳朵与胸部特征在 Blockbench 里是 `head` / `body` 的**子部件**，
   由 `ModelPart` 的父子变换天然跟随，不需要额外处理。

3. **渲染器**（`MolaRenderer`）：直接用原版 `HumanoidMobRenderer`，
   手持物渲染（`ItemInHandLayer`）与头颅渲染（`CustomHeadLayer`）都能复用。

**贴图**：`assets/athland/textures/entity/mola.png`（128×128，美术原图，不做二次加工）。

**动画**：`.bbmodel` 里没有动画，v1 的动作全部由 `setupAnim` 现算（继承 `HumanoidModel` 后即自动获得）。
不做自定义表情 / 待机小动作 / 说话动画——v1 只要「会走会看人」。

### 4.3 召唤蛋

- **物品类用 NeoForge 的 `DeferredSpawnEggItem`**，不用原版 `SpawnEggItem`：
  后者的构造器接受 `EntityType` 实例，在注册期取 `DeferredHolder.get()` 会拿到未绑定的值；
  前者接受 `Supplier`，能安全地延迟解析。NeoForge 版还顺带处理了发射器行为与物品颜色注册。
- **染色设为纯白**（`backgroundColor` / `highlightColor` 都是 `0xFFFFFF`）：
  召唤蛋贴图会被这两个颜色**相乘**，而本作的图标是美术手绘的彩色图形（兜帽 + 铃铛），
  一旦被染色就失真。
- **物品模型用普通的 `minecraft:item/generated`，不套 `minecraft:item/template_spawn_egg`**：
  原版模板会强制使用白色蛋形贴图 `minecraft:item/spawn_egg` + 斑点覆盖层
  `minecraft:item/spawn_egg_overlay`——**所有原版召唤蛋共用同一张贴图**，只靠染色区分，
  那样自定义图形根本显示不出来。`generated` 模型用我们自己的贴图，形状由 alpha 决定。
- 召唤蛋放在创意标签里，方便玩家与开发调试。

---

## 5. 文件规划（已实现）

**新建（Java）**

```
src/main/java/com/miles/athland/entity/AthlandEntities.java          实体注册
src/main/java/com/miles/athland/entity/Mola.java                    莫拉实体
src/main/java/com/miles/athland/event/AthlandEntityEvents.java       实体属性注册
src/main/java/com/miles/athland/client/model/MolaMesh.java           网格定义（转换器生成）
src/main/java/com/miles/athland/client/model/MolaModel.java          模型类（继承 HumanoidModel）
src/main/java/com/miles/athland/client/renderer/MolaRenderer.java    莫拉渲染器
src/main/java/com/miles/athland/client/AthlandClient.java            客户端初始化（注册渲染器）
```

**新建（资源）**

```
src/main/resources/assets/athland/textures/entity/mola.png            莫拉贴图 128×128（美术原图）
src/main/resources/assets/athland/textures/item/mola_spawn_egg.png    召唤蛋贴图（美术原图）
```

**新建（工具，提交进仓库）**

```
tools/bbmodel-tools/inspect.mjs                        Blockbench 模型检视
tools/bbmodel-tools/bbmodel-to-model-definition.mjs    .bbmodel → MeshDefinition 转换器（带 UV 往返校验）
tools/bbmodel-tools/verify-conversion.mjs              逐角点校验：转换后 vs bb 原生
tools/bbmodel-tools/render-bbmodel.mjs                平涂正视图 / 侧视图预览
tools/bbmodel-tools/README.md                          坐标约定 / 用法 / 已知限制
tools/bbmodel-tools/generated/MolaMesh.java            转换产物（与 src 下的那份同源）
```

> 美术源文件（`.bbmodel` / 贴图）留在 `D:\Athland\模型\`，不进仓库；仓库只放工具与转换产物。
> 贴图是**二进制资源**，按项目惯例直接拷进 `src/main/resources/assets/`（不走 DataGen）。

**修改**

```
src/main/java/com/miles/athland/Athland.java                          注册实体表 + 创意标签加召唤蛋
src/main/java/com/miles/athland/item/AthlandItems.java                注册召唤蛋
src/main/java/com/miles/athland/datagen/AthlandItemModelProvider.java 召唤蛋模型
src/main/java/com/miles/athland/datagen/AthlandLanguageProvider.java  语言条目
README.md                                                          当前内容表增加 NPC
```

**生成（提交进仓库，`src/generated/resources/`）**

```
assets/athland/models/item/mola_spawn_egg.json
assets/athland/lang/en_us.json / zh_cn.json（更新）
```

---

## 6. 验收标准

1. `.\gradlew.bat compileJava` / `build` 通过，无新增依赖（`build.gradle` 不变）。
2. `.\gradlew.bat runData` 通过，产出召唤蛋模型与语言条目，且与手写资源**无重名路径**。
3. **模型**：莫拉在游戏内渲染正确——头 / 躯干 / 四肢贴图**无错位**、角与耳与胸的位置和 Blockbench 预览一致；行走时手臂摆动、头能跟随视线转；头饰 / 外套 / 袖 / 裤四层**不穿模、不脱节**。
4. **模型**：实体碰撞箱 0.6 × 1.95，与模型高度（2 格）匹配，站位不悬空。
5. **召唤蛋**：右键方块能刷出 `athland:mola`；召唤蛋图标**原样显示美术稿**（不被染色、不显示成原版蛋形）。
6. **召唤蛋**：在创意标签里能拿到；`/give @s athland:mola_spawn_egg` 也能拿到。
7. **实体**：莫拉会缓慢游荡、靠近玩家时看向玩家；不主动攻击；`ATTACK_DAMAGE` 为 0。
8. **实体**：玩家走远后莫拉按原版 ambient 规则淡出（不永久堆积）。
9. **模型**：用 `tools/bbmodel-tools/bbmodel-to-model-definition.mjs` 重新生成 `MolaMesh` 后，`UV 往返校验`输出「全部通过」；若美术换了模型导致校验失败，视为阻塞项。
10. **模型**：用 `tools/bbmodel-tools/verify-conversion.mjs` 校验，输出「比对 152 个角点，差异 0 处」；这是坐标换算无损的硬指标（角点数随立方体数变化）。
11. **模型**：耳朵尖朝上外侧、胸口在躯干**前方**（从正面能看到胸的凸起，从侧面能看到它是向前下方倾斜的楔形，不是跑到背后）。

---

## 7. 风险

| 风险 | 应对 |
|---|---|
| 1.21.1 `CubeListBuilder` 不支持每面独立 UV | 本模型正好是标准 box UV 布局（转换器逐面校验 108 个面全通过）；换模型必须重跑校验，不通过就要重排贴图或改用 GeckoLib |
| `addBox` 的尺寸参数是 `int` | 转换器会对非整数尺寸报错并取整——遇到这种模型说明 bbmodel 用了 vanilla 表达不了的精度 |
| Blockbench 与 vanilla 的欧拉角应用顺序不同 | 本模型非零旋转都是单轴（耳 Z ±20°、胸 X -60°），顺序无影响；将来有多轴旋转要在游戏里人工核对 |
| `.bbmodel` 里没有动画 | v1 的动作全部由 `setupAnim` 现算（继承 `HumanoidModel` 后即自动获得）；想要更多角色感需美术补做 |
| 附加层（头饰 / 外套 / 袖 / 裤 / 耳 / 胸）不跟随主部件会「脱节」 | `setupAnim` 里必须逐层同步主部件的位移与旋转；漏一层就会明显穿模 |
| 部件挂错父级 → 部件在游戏里**完全不可见**（不报错，只是画不出来） | bbmodel 的 outliner 是树，vanilla 侧必须照抄嵌套。转换器现在会打印部件树，生成后先核对一遍 |
| 旋转角度取反取错 → 部件歪向和 Blockbench 预览相反 | 先把 Blockbench 的**度**转成 vanilla `PartPose` 的**弧度**，bb→vanilla 的绕 z 轴 180° 与渲染器的 180° 又互相抵消 ⇒ 旋转须取共轭：**X / Y 取反，Z 不变**（见决策记录） |
| 方块级旋转在 vanilla 无处安放 | `addBox` 不支持方块旋转，转换器自动把它包成子部件（枢轴 = 方块的 `origin`） |
| 美术在 Blockbench 里「镜像」过某个方块 → 六面 U 反向 | vanilla 用 `CubeListBuilder.mirror()` 表达，写进 `overrides.json` 的 `cubeMirror`；当前已修 `Right_Chest/right_chest`。`Right_Ear/right_ear` 也有同样的镜像 UV，尚未应用（用户只反馈了胸） |
| 直接改生成的 `MolaMesh.java` → 下次重新生成被覆盖 | 微调一律写进 `tools/bbmodel-tools/overrides.json`，转换器会自动应用；生成物保持可复现 |
| 忘了 `EntityAttributeCreationEvent` 登记 | 漏了会报 `Entity athland:mola has no attributes`；已在 §4.1 与硬约束里标注 |
| 召唤蛋图标被染色毁掉 | `backgroundColor` / `highlightColor` 设为 `0xFFFFFF`；物品模型用 `item/generated` 绕开原版蛋形模板 |
| NPC 类别选错导致完全不生成 | `MISC` 被 `NaturalSpawner` 排除、`MONSTER` 和平难度不生成、`CREATURE` 与动物共享上限——已在 §4.1 逐条核对 |
| 召唤蛋只能召唤、玩家在世界遇不到 | 属已知限制：自然生成等身份设定定稿后再做（见 `npc_mola_dialogue.md` §9） |
| 美术未定稿 | 贴图先占位；模型走原版 humanoid，不阻塞机制开发 |

---

## 8. 决策记录

| 日期 | 决策 | 原因 |
|---|---|---|
| 2026-12-14 | NPC 渲染用「`MeshDefinition` + `HumanoidModel`」，不引 GeckoLib | 实际模型是 Blockbench `modded_entity` 格式，且 **UV 就是标准 vanilla box UV 布局**（转换器逐面校验 108 个面全通过），骨骼结构与原版 humanoid 同构。GeckoLib 在这里只会带来依赖成本、模型重导出与动画重做，没有收益 |
| 2026-12-14 | 模型类**继承 `HumanoidModel`**（而不是自写 `EntityModel`） | 部件名改成 `head` / `body` / `right_arm` / … / `hat` 后与原版一致，直接继承就能白捡行走 / 摆臂 / 转头 / 游泳 / 攻击动画 |
| 2026-12-14 | 转换器支持 `--rename from=to`，本项目用 `headwear=hat` | `HumanoidModel` 构造函数硬取 `root.getChild("hat")`；改名比在模型类里做兼容层干净 |
| 2026-12-14 | 模型转换写成仓库内的工具脚本（`tools/bbmodel-tools/`），不做一次性手工誊抄 | 后续换模型 / 改模型可重新生成；工具自带 UV 往返校验，能挡住「贴图错位」这类最难查的问题 |
| 2026-12-14 | 网格定义（`MolaMesh`）与模型类（`MolaModel`）分成两个文件 | 网格是**生成物**（每次美术改模型都要重跑转换器），模型类是**手写逻辑**（`setupAnim`）。分开才能让「重新生成」不覆盖手写代码 |
| 2026-12-14 | 召唤蛋用 `DeferredSpawnEggItem` + 纯白染色 + `item/generated` 模型 | 原版 `SpawnEggItem` 的构造器要 `EntityType` 实例（注册期取 `DeferredHolder.get()` 会 NPE）；染色是**相乘**，彩色图标必须用白色；原版 `template_spawn_egg` 强制用白色蛋形贴图 + 斑点覆盖层，**所有原版召唤蛋共用同一张贴图**，自定义图形必须绕开它 |
| 2026-12-14 | 实体属性在 `EntityAttributeCreationEvent` 里登记 | 1.21.1 NeoForge 不再从实体类反射读属性，漏了会报 `Entity athland:mola has no attributes` |
| 2026-12-14 | 实体类别用 `MobCategory.AMBIENT`，**不用** `MISC` | `NaturalSpawner.SPAWNING_CATEGORIES` 排除 MISC 且其上限为 -1，MISC **永远不会被自然刷出**；`MONSTER` 在和平难度不生成；`CREATURE` 与原版动物共享上限 10，生存世界里必然饱和。AMBIENT 上限 15、地表基本闲置、和平难度照常生成 |
| 2026-12-14 | NPC **不** `setPersistenceRequired()`、**不**覆写 `removeWhenFarAway()` | 遵循原版 ambient 淡出规则，世界不会堆积 NPC |
| 2026-12-14 | v1 动画只做「会走会看人」，继承 `HumanoidModel` 复用原版公式 | `.bbmodel` 里没有任何动画；先拿到可用的基础表现，角色感留到以后 |
| 2026-12-14 | **改**：网格里的**子组必须嵌在父部件下**（`Left_Ear` 挂 `head`，`Left_Chest` 挂 `body`），不能全挂 root | vanilla 的 `ListModel` 只绘制 `headParts()` / `bodyParts()` 里列出的部件；子组挂到 root 上就既不是父部件的子部件、也不在列表里 → **完全不渲染**。症状：耳朵与胸在游戏里消失，角却正常（角是 head 的直接立方体，跟着 head 画） |
| 2026-12-14 | 转换器输出部件树，供肉眼核对嵌套 | 这类「挂错父级」的错误在生成的 Java 里不报错、只在游戏里表现为「东西不见了」，必须能一眼看出来 |
| 2026-12-14 | 转换**必须做旋转共轭**（X / Y 取反、Z 不变）并把**度转弧度** | bb→vanilla 的坐标映射是绕 z 轴 180°（真旋转），渲染器 `LivingEntityRenderer` 又再转一次 180°，两次抵消 ⇒ 游戏里看到的形状必须等于 Blockbench 预览。故 vanilla 的旋转须是 bb 旋转的共轭 `F·R·F⁻¹ = R(F·axis, θ)`：**绕 X / Y 取反，绕 Z 不变**，且 Blockbench 的角度（度）必须乘 `π/180`。漏掉共轭会让**胸部跑到身体背后**；漏掉度转弧度会让胸 / 耳转成几十弧度乱飞（20 rad ≈ 1146°）——两者都是 2026-12-14 实测发现的渲染 bug |
| 2026-12-14 | 增加 `verify-conversion.mjs`：逐角点比对「转换后部件树」与「bb 原生几何」 | 坐标换算的 bug 在编译期完全看不出来，只能靠逐角点比对发现。脚本把两者统一到「离脚底的高度」坐标系，输出偏差（当前模型 152 个角点 0 偏差） |
| 2026-12-14 | 曾把耳朵 ±20° 翻转为 ∓20°（耳尖朝上） | 当时旧模型耳尖朝下，按“兽耳应朝上”做了翻转；随后美术重新导出模型，已**回退**此改动，以最新 `.bbmodel` 为准 |
| 2026-12-14 | 转换器**自动把带旋转的方块包成子部件**（枢轴 = 方块的 `origin`） | 1.21.1 的 `CubeListBuilder.addBox` 不支持方块级旋转（`CubeDefinition` 没有 rotation 字段），只有部件能带旋转。美术可以在 Blockbench 里直接旋转方块，不用手动建组 |
| 2026-12-14 | 旋转角度换算：**度→弧度 + X/Y 取反、Z 不变** | Blockbench 用度、`PartPose` 用弧度，必须先乘 `π/180`。bb→vanilla 的坐标映射是绕 z 轴 180°（真旋转），渲染器 `LivingEntityRenderer` 又再转一次 180°，两次抵消 ⇒ 游戏里看到的形状必须等于 Blockbench 预览。因此 vanilla 的旋转须是 bb 旋转的共轭 `F·R·F⁻¹ = R(F·axis, θ)`。本项目实例：胸 bb 是 X −60°，生成 vanilla 是 X `1.0471976F`（+60° 弧度）；耳是 Z ±20°，生成后是 `∓0.3490659F`（左 `-` / 右 `+`） |
| 2026-12-14 | 微调写进 `tools/bbmodel-tools/overrides.json`，**不直接改生成的 `MolaMesh.java`** | 生成物是「从 bbmodel 算出来的」，直接改会被下次重新生成覆盖，且会让代码与美术源文件悄悄分叉。覆盖表让生成物**永远可复现** |
| 2026-12-14 | 镜像方块用 `overrides.json` 的 `cubeMirror` 生成 `.mirror(true)` | `right_chest` 六个面的 U 都反向（美术镜像复制），这是 `.mirror()` 才能表达的状态；只改 `texOffs` 修不了。已加入 `cubeMirror: ["Right_Chest/right_chest"]` |
| 2026-12-14 | **对话 / 交易 / 记忆 / 闲聊 / 自然生成系统暂缓** | 莫拉的身份设定、初始货架、对话文本都还没定（`npc_mola_dialogue.md` §9），过早实现会返工。先把实体本体 + 模型 + 召唤蛋做出来验证；那部分系统的完整设计保留在 `npc_mola_dialogue.md`，排期时可直接施工 |
| 2026-12-14 | **改**：交易按 `npc_mola_dialogue.md` §4.3 施工；战斗 / 招募 / 伙伴另立 `npc_mola_recruit.md` | 用户确认「按现设计施工」且货架用原版物品兑换；「先战斗」口径需要把战斗作为招募前置门槛。对话 / 记忆 / 闲聊 / 自然生成仍暂缓 |

---

## 9. 参考 API（本地 `build/moddev/artifacts/neoforge-21.1.251-sources.jar`）

`PathfinderMob` · `Mob#createMobAttributes` · `EntityType.Builder#of(EntityType.EntityFactory, MobCategory)/#sized/#clientTrackingRange/#updateInterval/#build` · `MobCategory`（`MISC` 上限 -1 且被 `NaturalSpawner` 排除；`CREATURE` 10；`AMBIENT` 15）· `NaturalSpawner#spawnForChunk` / `SPAWNING_CATEGORIES` · `LocalMobCapCalculator` · `Mob#checkDespawn` / `#isPersistenceRequired` · `DeferredRegister.create(Registry, String)` / `DeferredHolder` · `EntityAttributeCreationEvent#put` · `MeshDefinition` / `PartDefinition` / `CubeListBuilder` / `CubeDeformation` / `PartPose#offsetAndRotation` · `ModelPart#translateAndRotate`（欧拉角用 `rotationZYX(z,y,x)`）· `ModelPart.Cube`（`texCoordU/V` + 标准 box UV 展开）· `ModelPart#copyFrom` · `ModelLayerLocation(ResourceLocation, String)` · `LayerDefinition#create/#bakeRoot` · `HumanoidModel#createMesh`（转换正确性的对照基准）· `HumanoidModel(ModelPart)` · `HumanoidModel#setupAnim` / `#bodyParts` · `HumanoidMobRenderer` · `EntityRendererProvider.Context#bakeLayer` · `EntityRenderersEvent.RegisterRenderers#registerEntityRenderer` · `DeferredSpawnEggItem(Supplier, int, int, Item.Properties)` · `SpawnEggItem`（原版，构造器已废弃）· `ItemModelProvider#basicItem` / `#spawnEggItem`
