# Blockbench 模型工具

把 Blockbench 的 **Modded Entity** 格式 `.bbmodel` 转成 Minecraft 1.21.1 的 `MeshDefinition`，
并校验 UV 是否为标准 vanilla box UV 布局。

美术资产在 `D:\Athland\模型\`，不在本仓库内；工具只读输入、只写输出。

## 用法

```bash
# 1) 检视模型结构（骨骼树 / 立方体 / UV）
node tools/bbmodel-tools/inspect.mjs "D:\Athland\模型\莫拉·角铃\魔物娘-莫拉·角铃-BB模型.bbmodel"

# 2) 转成 Java MeshDefinition
node tools/bbmodel-tools/bbmodel-to-model-definition.mjs <输入.bbmodel> <Java类名> <模型层名> [--rename from=to ...]
# 例:
node tools/bbmodel-tools/bbmodel-to-model-definition.mjs \
  "D:\Athland\模型\莫拉·角铃\魔物娘-莫拉·角铃-BB模型.bbmodel" MolaMesh mola --rename=headwear=hat
```

### `--rename`

bbmodel 里的组名不一定符合 vanilla 的部件命名约定。`--rename=from=to` 可以改名，
本项目用它把 `headwear` 改成 `hat`——因为 `HumanoidModel` 的构造函数硬取
`root.getChild("hat")`，改名后模型类就能直接继承 `HumanoidModel`，
白捡原版的行走 / 摆臂 / 转头 / 游泳 / 攻击动画。

### `overrides.json`（覆盖表）

**不要直接手改生成出来的 `MolaMesh.java`** —— 它是生成物，下次重跑转换器就会被覆盖。

需要在 bbmodel 之外做的微调（例如胸的倾斜角度），写进 `tools/bbmodel-tools/overrides.json`，
按模型文件名索引，重新生成时自动应用：

```json
{
  "魔物娘-莫拉·角铃-BB模型": {
    "groupRotation": {
      "Left_Chest": [10, 0, 0],
      "Right_Chest": [-10, 0, 0]
    }
  }
}
```

| 字段 | 含义 |
|---|---|
| `groupRotation` | `{ 组名: [x,y,z] }` 覆盖组的旋转角度（度）。键是 **bbmodel 里的原组名** |
| `groupOrigin` | `{ 组名: [x,y,z] }` 覆盖组的枢轴位置（Blockbench 绝对坐标：原点在脚底、y 向上） |
| `groupRename` | `{ 原名: 新名 }` 覆盖组的最终名字 |
| `cubeMirror` | `[立方体名 或 "组名/立方体名"]` —— 该方块在 Blockbench 里被**镜像**过（每个面的 U 都反向），生成 `addBox` 时加 `.mirror(true)` |

好处是**生成物永远可复现**，不会和美术源文件悄悄分叉。转换器会打印已应用的覆盖。

转换器默认把 `.java` 写在 `.bbmodel` 旁边。落到仓库里时手动拷到
`tools/bbmodel-tools/generated/` 备查，编码阶段再移进 `src/main/java/.../client/model/`。

## 生成的 Java 长什么样

```java
public final class MolaMesh {
    public static final ModelLayerLocation LAYER =
        new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("athland", "mola"), "main");

    public static LayerDefinition createLayer() {
        return LayerDefinition.create(createMesh(), 128, 128);
    }

    public static MeshDefinition createMesh() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        root.addOrReplaceChild(
            "head",
            CubeListBuilder.create()
            .addBox("head", -4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, 0, 0)
            .addBox("left_bron", 4.0F, -9.0F, -3.0F, 2.0F, 4.0F, 2.0F, 0, 39)
            .addBox("right_born", -6.0F, -9.0F, -3.0F, 2.0F, 4.0F, 2.0F, 9, 39),
            PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0F, 0F, 0F)
        );
        ...
    }
}
```

网格定义（`MolaMesh`）是**生成物**，模型类（`MolaModel extends AgeableListModel<Mola>`，
含 `setupAnim`）是**手写代码**，两者分成两个文件，重新生成不会覆盖手写部分。

> 1.21.1 的 `ModelLayerLocation` 只有一个构造器 `(ResourceLocation model, String layer)`——
> 不是老版本的 `(ResourceLocation, int)`。别照抄旧教程。

## 坐标约定（重要）

### 子组必须嵌在父部件下面（踩过的坑）

Blockbench 的 outliner 是**树**：组可以套组。本项目的模型里，
`left_ear` / `right_ear` 是 `head` 的子组，`left_chest` / `right_chest` 是 `body` 的子组。

vanilla 侧必须**照抄这层嵌套**：

```java
PartDefinition part_head = root.addOrReplaceChild("head", ...);
part_head.addOrReplaceChild("left_ear", ...);     // ← 挂在 head 下，不是 root 下

PartDefinition part_body = root.addOrReplaceChild("body", ...);
part_body.addOrReplaceChild("left_chest", ...);   // ← 挂在 body 下，不是 root 下
```

**挂错的后果**：vanilla 的 `ListModel` 只绘制 `headParts()` 和 `bodyParts()` 里列出的部件。
把子组挂到 `root` 上之后，它既不是 `head` 的子部件，也不在 `bodyParts()` 列表里
→ **完全不渲染，模型里就是看不见**（本项目就踩过：耳朵和胸在游戏里消失，角却正常——
角是 `head` 的直接立方体，跟着 head 一起画）。

另外，子部件的 pivot 是**相对父部件 pivot** 的偏移，换算时也要按父子关系算，
不能一律按 root 算。

转换器现在会在输出里打印部件树，方便一眼核对：

```
head
  ├─ left_ear
  └─ right_ear
hat
body
  ├─ left_chest
  └─ right_chest
...
```

### 方块自带旋转 → 自动包成子部件

**1.21.1 的 `CubeListBuilder.addBox` 不支持方块级旋转**——`CubeDefinition` 里根本没有 rotation 字段，
原版 `ModelPart.Cube` 也没有。只有**部件**（`PartPose`）能带旋转。

所以当 bbmodel 里某个方块自带 `rotation` 时，转换器会自动把它包成一个子部件：

```java
PartDefinition part_body_left_chest = part_body.addOrReplaceChild(
    "left_chest",
    CubeListBuilder.create()
    .addBox("left_chest", -1.0F, -2.0F, -4.0F, 4, 4, 5, 44, 24),
    PartPose.offsetAndRotation(1.0F, 2.5F, -0.75F, 1.0471976F, 0F, 0F)
);
```

- 子部件的**枢轴 = 该方块的 `origin`**（Blockbench 里方块旋转的中心）
- 子部件的**旋转 = 该方块的 `rotation`**，但要经过下面的共轭换算

> 美术在 Blockbench 里可以直接旋转方块，不用手动建组。

### 旋转角度：先度转弧度，再 X / Y 取反、Z 不变

这是最容易出错的地方，有两层换算：

**第一层：单位。** Blockbench 的角度单位是**度**，而 `PartPose.offsetAndRotation` 用**弧度**
（`ModelPart.translateAndRotate` 把它交给 `Quaternionf.rotationZYX(...)`，接受弧度）。
转换器用 `deg * Math.PI / 180` 转好，生成的 Java 里永远是弧度。
漏掉这层会把 `20°` 写成 `20F`（20 弧度 ≈ 1146°）、`60°` 写成 `60F`（60 弧度 ≈ 3438°）——
在游戏里耳朵乱翘、胸部乱飞。**这是 2026-12-14 实测的 bug**，之前离线校验脚本用的是度所以没发现。

**第二层：共轭。** bb → vanilla 的坐标映射是 `x→-x, y→-y`，即**绕 z 轴转 180°**（行列式 +1，是真旋转不是镜像）。
渲染器 `LivingEntityRenderer#render` 又会再转一次 180°（`poseStack.scale(-1.0F, -1.0F, 1.0F)`）。
两次 180° 抵消 —— 所以**游戏里看到的形状必须和 Blockbench 预览完全一致**。

要让 vanilla 侧复现 bb 的几何，vanilla 的旋转必须是 bb 旋转的**共轭**：

```
F · R(axis, θ) · F⁻¹ = R(F·axis, θ)
```

而 `F(x̂) = -x̂`、`F(ŷ) = -ŷ`、`F(ẑ) = ẑ`，于是：

| bb 绕 | vanilla 绕 |
|---|---|
| X 轴 θ | X 轴 **-θ**（绕 -x̂ 转 θ ≡ 绕 x̂ 转 -θ） |
| Y 轴 θ | Y 轴 **-θ** |
| Z 轴 θ | Z 轴 **+θ**（不变） |

本项目实例：莫拉的胸在 Blockbench 里是 X 轴 **-60°**，生成的 vanilla 代码是
X 轴 `1.0471976F`（= +60° 的弧度）。耳朵是 Z 轴 ∓20°，生成后是 `∓0.3490659F`。

> 如果发现某个部件在游戏里「歪的方向不对」，先检查生成的 Java 里旋转值是不是弧度、符号有没有反。

### 坐标系

Blockbench 的 **Modded Entity** 格式与 vanilla `ModelDefinition` 的坐标系**不同**：

| | Blockbench（Modded Entity） | Vanilla（`ModelDefinition`） |
|---|---|---|
| 原点 | 脚底 `(0,0,0)` | 颈部 `(0,24,0)`（即 bb 的 y=24） |
| y 轴 | 向上 | 向下 |
| 组 origin / 立方体 from·to | 绝对模型坐标 | 部件 pivot 相对父部件；立方体相对本部件 pivot |
| x 正方向 | 角色左侧 | 角色右侧 |

换算关系：

```
x_v = -x_bb
y_v = 24 - y_bb
z_v = z_bb
```

因此：

- **部件 pivot**（相对父部件）= `(-(cx - px), -(cy - py), cz - pz)`，`p` = 父部件绝对 pivot，`c` = 子部件绝对 pivot
- **立方体原点**（相对本部件 pivot，取 min 角）= `(px - to.x, py - to.y, from.z - pz)`
- **立方体尺寸** = `to - from`
- **texOffs** = bbmodel 的 `uv_offset`（缺省 `(0,0)`）
- **inflate** = bbmodel 的 `inflate` → `new CubeDeformation(inflate)`

### 换算正确性怎么验证的

用**原版 `HumanoidModel.createMesh()` 的数值**逐项对：

| 部件 | 原版 | 转换结果 |
|---|---|---|
| head pivot / cube | `(0,0,0)` / `addBox(-4,-8,-4, 8,8,8)` | `(0,0,0)` / `addBox(-4,-8,-4, 8,8,8)` ✅ |
| left_arm pivot / cube | `(5,2,0)` / `addBox(-1,-2,-2, 4,12,4)` | `(5,2,0)` / `addBox(-1,-2,-2, 3,12,4)` ✅（宽度本模型为 3） |
| left_leg pivot / cube | `(1.9,12,0)` / `addBox(-2,0,-2, 4,12,4)` | `(2,12,0)` / `addBox(-2,0,-2, 4,12,4)` ✅ |

### 面名对应

整体系翻转导致两个体系的面名不是一一同名：

```
bb north <-> vanilla NORTH      bb south <-> vanilla SOUTH
bb east  <-> vanilla WEST       bb west  <-> vanilla EAST
bb up    <-> vanilla DOWN       bb down  <-> vanilla UP
```

## 校验与预览

```bash
# 逐角点比对：转换后的 vanilla 部件树 vs bb 原生几何
node tools/bbmodel-tools/verify-conversion.mjs "<file.bbmodel>"
# 期望输出：比对 N 个角点（当前模型 152），差异 0 处 → 转换无损 ✓

# 平涂正视图 / 侧视图（无贴图，看形状用）
node tools/bbmodel-tools/render-bbmodel.mjs "<file.bbmodel>" out.png
node tools/bbmodel-tools/render-bbmodel.mjs "<file.bbmodel>" out.png --side
# --legacy 模拟「修正前」的转换（不做 X/Y 取反），用来对比回归
```

`verify-conversion.mjs` 把 bb 原生几何与转换后的部件树**统一到「离脚底的高度」坐标系**逐角点比对，
任何偏差都会精确到 0.001 以内。**美术改完模型后必须跑一遍。**

---

## UV 往返校验

转换器会用 `(texOffs, size)` 按 vanilla `ModelPart.Cube` 的展开规则**重算**六个面的 UV，
再和 bbmodel 里显式记录的每面 UV 逐面比对。

全部通过 ⇒ 该模型用的就是标准 vanilla box UV 布局，`texOffs` 能无损还原，**不需要自定义渲染器或 GeckoLib**。

### 为什么要按「东面」对照「西面」

Blockbench 的 **Java entity 模式**里，UV 布局是**镜像**的：bbmodel 的「东面」拿到的 UV 区域
对应 vanilla 的**西面**（反之亦然）。这在 Blockbench 里是刻意的：Blockbench 的 x 轴与 Minecraft 的 x 轴方向相反。

换算关系是：

```
bb east  ↔  vanilla WEST
bb west  ↔  vanilla EAST
bb north ↔  vanilla NORTH
bb south ↔  vanilla SOUTH
bb up    ↔  vanilla DOWN
bb down  ↔  vanilla UP
```

而 bb→vanilla 的坐标映射 `x→-x, y→-y` 同样是镜像，所以 **UV 跟着面走**，两边刚好抵消，
最终渲染结果与 Blockbench 预览一致。

**例外：镜像过的方块。** 如果美术在 Blockbench 里把某个方块用了「镜像」复制，它六个面的 U 都会反向
（例如 `right_chest` 的 `north=[53,29,49,33]`、`east=[58,29,53,33]`）。vanilla 里对应的表达是
`CubeListBuilder.mirror()`——它会把每个面的 U 方向翻回来。这种方块要写进 `overrides.json` 的
`cubeMirror`，不能只靠 `texOffs` 表达。当前配置：`"cubeMirror": ["Right_Chest/right_chest"]`。

### 校验结果分两级

| 级别 | 涉及面 | 含义 |
|---|---|---|
| **错误** | north / south / up / down | 正面大面贴图错位，必须修 |
| **提示** | east / west | 侧边薄片；美术手动换过 UV 时会出现，只影响侧面的窄条 |

本项目的莫拉：右侧的耳与胸的 east/west 被美术换过位置，转换器按标准 box UV 渲染，
侧边窄条的贴图会与美术稿相反——面积极小（耳 3×1 像素，胸 5×4 像素），可接受。

## 已知限制

- **每面 UV**：1.21.1 的 `CubeListBuilder` 只支持整体 `texOffs` + 标准 box UV 展开，
  不支持每面独立 UV。本工具依赖模型本身是标准 box UV 布局——校验不通过就说明该模型需要重排贴图。
- **尺寸必须是整数**：`CubeListBuilder#addBox` 的**尺寸参数是 `int`**（原点才是 `float`）。
  转换器会对非整数尺寸报错并取整——遇到这种模型说明 bbmodel 用了 vanilla 表达不了的精度。
- **多轴旋转**：Blockbench 与 vanilla 的欧拉角应用顺序不同（vanilla 用 `rotationZYX(z,y,x)`）。
  本仓库现有模型的非零旋转都是单轴（耳朵 Z ±20°、胸部 X -60°），顺序无影响。
  后续若有多轴旋转，需人工在游戏里核对。
- **动画**：`.bbmodel` 里的 `timeline_setups` 不参与转换。现有模型 `animations: 0`，
  动画要在 `setupAnim` 里另写。

## 生成代码里踩过的 1.21.1 API 坑

| 坑 | 正解 |
|---|---|
| `PartDefinition` 的包 | `net.minecraft.client.model.geom.builders.PartDefinition`（**不是** `...geom`） |
| `addBox` 的尺寸参数 | `int`（原点是 `float`） |
| `ModelLayerLocation` 构造器 | 1.21.1 只有 `(ResourceLocation model, String layer)`，没有 `(ResourceLocation, int)` |
| 贴图尺寸 | `LayerDefinition.create(mesh, texWidth, texHeight)`，尺寸取自 bbmodel 的 `resolution` |

