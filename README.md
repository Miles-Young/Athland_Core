# Athland · 艾瑟兰大陆

> 冒险与探索主线，向原版未覆盖的领域拓展内容。

Athland 是一个**冒险拓展**向的 Minecraft 模组，核心体验是**新奇**——玩家能遇到、尝试、建造原版没有的东西。

新内容优先由**材料**与**装备**两个方向承载。与原版的关系是**补完 + 扩展**：

- **补完** —— 补上原版世界观与玩法链条的缺口。原版只有铁与金，缺铜、锡、银一类的新材料；原版只有小麦与胡萝卜，缺其他作物。补上之后，原版的玩法链条才算完整。
- **扩展** —— 原版已有这一类内容，但做得不够深、不够多，就在此之上加深。原版武器只有单一材质与单一升级线，可以扩展为多材质 + 锻打 / 附魔路线。

核心循环：**探索 → 采集新材料 → 打造新装备 → 变强后探索更深区域**。

---

## 当前内容

| 内容 | 说明 |
|---|---|
| 水凝胶（Hydrogel） | 钓鱼时约 5% 概率额外获得的渔货。食用后补回 300 tick（15 秒）空气槽，一次回满默认上限，正好覆盖一次标准下潜；不叠加、不超过上限。食用动画 32 tick 期间空气照常消耗，实际到手约 268 tick。 |
| 煎蛋（Fried Egg） | 料理。原版鸡蛋经熔炉、烟熏炉或营火烹饪而成。食用回复 4 格饱食度与 12.8 饱和度，数值对标原版熟牛肉。 |
| 咸蛋（Salted Egg） | 料理。工作台用海带 + 蛋合成。需先敲开去壳才能吃，敲开播放投掷鸡蛋的音效。 |
| 皮蛋（Pidan） | 料理。工作台用下界石英 + 岩浆膏 + 蛋合成。需先敲开去壳才能吃。 |
| 混合种子（Mixed Seeds） | 作物。破坏短草 / 高草 / 蕨 / 大蕨时约 12.5% 概率获得（幸运附魔可提升）。右键耕地种下一株随机作物，候选池为小麦、胡萝卜、马铃薯、甜菜、西瓜、南瓜、番茄。 |
| 番茄（Tomato） | 作物。本模组第一个自有作物，植株 8 个生长阶段，只长在耕地上。成熟收获 1~3 个番茄 + 1~2 颗番茄种子，约 2% 额外掉 1 个金番茄。番茄回复 4 点（2 格）饱食度 / 2.4 饱和度。 |
| 金番茄（Golden Tomato） | 料理。成熟番茄收获时的稀有掉落。回复 8 点（4 格）饱食度 / 12.8 饱和度，并给生命恢复 II 30 秒。 |
| 番茄种子包（Tomato Seed Packet） | 工具。工作台用 9 个番茄种子合成。右键耕地一次铺满 3×3；耕地不足时没用上的种子退回背包（背包满则掉在脚下）。 |
| 莫拉·角铃（Mola） | NPC。艾瑟兰的行商，会走会看你，暂只能用召唤蛋召唤。数据驱动的对话 / 交易 / 记忆系统见 [设计文档](docs/design/npc_mola.md)，尚未实现。 |
| 莫拉·角铃召唤蛋（Mola Spawn Egg） | 调试用。右键方块把莫拉召唤到该位置。 |
| 创意标签 | 物品归入 `athland` 创意标签。 |

模组 ID `athland`，包名 `com.miles.athland`。数据生成（DataGen）基建已就位，资源由 `runData` 产出到 `src/generated/resources`。

## 环境要求

| 项 | 版本 |
|---|---|
| Minecraft | 1.21.1 |
| 加载器 | NeoForge 21.1.251 |
| Java | 21 |

## 构建

```bash
git clone https://github.com/Miles-Young/Athland_Core.git
cd Athland_Core
./gradlew build
```

产物输出到 `build/libs/athland-<version>.jar`。

## 开发命令

| 命令 | 用途 |
|---|---|
| `./gradlew compileJava` | 最小验证：只编译 |
| `./gradlew build` | 完整构建 + 测试 |
| `./gradlew runClient` | 启动客户端进游戏内验证 |
| `./gradlew runServer` | 启动服务端 |
| `./gradlew runData` | 跑数据生成，产出到 `src/generated/resources` |
| `./gradlew runGameTestServer` | 跑 GameTest |

源码目录 `src/main/java/com/miles/athland/`。若 IDE 提示依赖缺失，执行 `./gradlew --refresh-dependencies`。

## 文档

| 文件 | 内容 |
|---|---|
| [`docs/design/style.md`](docs/design/style.md) | 风格规范：玩法基调、世界观、美术、命名文本的唯一出处 |
| [`docs/design/hydrogel.md`](docs/design/hydrogel.md) | 水凝胶功能设计文档 |
| [`docs/design/fried_egg.md`](docs/design/fried_egg.md) | 煎蛋功能设计文档 |
| [`docs/design/preserved_eggs.md`](docs/design/preserved_eggs.md) | 咸蛋与皮蛋功能设计文档 |
| [`docs/design/mixed_seeds.md`](docs/design/mixed_seeds.md) | 混合种子功能设计文档 |
| [`docs/design/tomato.md`](docs/design/tomato.md) | 番茄与番茄种子包功能设计文档 |
| [`docs/design/npc_mola.md`](docs/design/npc_mola.md) | NPC-莫拉·角铃功能设计文档（实体 / 模型 / 召唤蛋 + 美术转换管线） |
| [`docs/design/npc_mola_dialogue.md`](docs/design/npc_mola_dialogue.md) | NPC-莫拉·角铃的对话 / 交易 / 记忆系统设计文档（**暂缓**，待排期） |

风格条目未定稿处（如美术、命名规范）在 `style.md` 中标注为 TODO，后续功能设计以该文件为准。

## 许可

- 模组本体：All Rights Reserved（见 `gradle.properties` 的 `mod_license`）。
- 模板文件（`TEMPLATE_LICENSE.txt`）：MIT，版权归 NeoForged project 所有。
- 映射使用 Mojang 官方映射名称，版权归 Mojang 所有，许可全文见 <https://github.com/NeoForged/NeoForm/blob/main/Mojang.md>。

## 社区资源

- NeoForged 文档：<https://docs.neoforged.net/>
- NeoForged Discord：<https://discord.neoforged.net/>
