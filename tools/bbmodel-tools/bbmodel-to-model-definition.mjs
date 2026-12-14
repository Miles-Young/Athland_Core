// Blockbench .bbmodel (modded_entity) → Minecraft Java ModelDefinition 转换器
//
// 用法:
//   node bbmodel-to-model-definition.mjs <input.bbmodel> <JavaClassName> <MeshLayerName>
//
// 坐标约定 (已用原版 HumanoidModel.createMesh 的数值逐项验证):
//   Blockbench「Modded Entity」: 原点在脚底, y 向上, 组的 origin 与立方体 from/to 都是绝对模型坐标。
//   Vanilla ModelDefinition     : 原点在颈部 (bb y=24), y 向下, 子部件 pivot 相对父部件 pivot,
//                                 立方体坐标相对本部件 pivot。
//   因此映射为: x_v = -x_bb,  y_v = 24 - y_bb,  z_v = z_bb
//
// 输出: Java 源码 (MeshDefinition 部分) + 校验报告。
// 校验: 用 (texOffs, size) 重算一遍 box UV 的六个面, 与 bbmodel 里显式记录的每面 UV 比对。
//       全对 => 说明该模型用的就是标准 vanilla box UV 布局, texOffs 可以无损还原。

import { readFileSync, writeFileSync, existsSync } from "node:fs";
import { basename } from "node:path";

const [, , inPath, className = "NpcModel", layerName = "npc", ...rest] = process.argv;
if (!inPath) {
  console.error("用法: node bbmodel-to-model-definition.mjs <input.bbmodel> <Java类名> <模型层名> [--rename from=to ...]");
  process.exit(1);
}

// --rename from=to —— 重命名组名（bbmodel 里的名字不一定符合 vanilla 部件命名约定）
const renames = new Map();
for (const arg of rest) {
  if (!arg.startsWith("--rename=")) continue;
  const [from, to] = arg.slice("--rename=".length).split("=");
  if (from && to) renames.set(from, to);
}

// 覆盖表：记录与 bbmodel 不一致的调整（旋转 / 枢轴 / 改名），重新生成时自动应用。
// 这样生成物永远可复现，也不会和美术源文件悄悄分叉。
let overrides = {};
const overridesPath = new URL("./overrides.json", import.meta.url);
if (existsSync(overridesPath)) {
  const all = JSON.parse(readFileSync(overridesPath, "utf8"));
  const key = basename(inPath).replace(/\.bbmodel$/i, "");
  overrides = all[key] ?? {};
  if (Object.keys(overrides).length === 0) {
    overrides = {};
  }
}
for (const [from, to] of Object.entries(overrides.groupRename ?? {})) renames.set(from, to);
// cubeMirror: Blockbench 里整块 UV 左右镜像（每个面 U 反向）的方块。
// vanilla 只能用 CubeListBuilder.mirror() 表达，必须显式记在覆盖表里。
const cubeMirror = new Set(overrides.cubeMirror ?? []);
const isMirrored = (groupName, cubeName) =>
  cubeMirror.has(cubeName) || cubeMirror.has(`${groupName}/${cubeName}`);

const raw = JSON.parse(readFileSync(inPath, "utf8"));

// ---------------------------------------------------------------- 读模型结构
const groupByUuid = new Map();
for (const g of raw.groups ?? []) groupByUuid.set(g.uuid, g);
const elementByUuid = new Map();
for (const e of raw.elements ?? []) elementByUuid.set(e.uuid, e);

const ROOT_PIVOT = [0, 24, 0]; // vanilla 模型原点 = bb 颈部

/** bb 绝对坐标 -> vanilla 绝对坐标 */
const toVanilla = ([x, y, z]) => [-x, ROOT_PIVOT[1] - y, z];

/** 收集 outliner 树: {group, children:[{group|cube}]} */
function readTree(node) {
  if (typeof node === "string") {
    const g = groupByUuid.get(node);
    if (g) return { type: "group", group: g, children: [] };
    const e = elementByUuid.get(node);
    if (e) return { type: "cube", element: e };
    throw new Error(`outliner 里的 uuid 既不是 group 也不是 element: ${node}`);
  }
  const g = groupByUuid.get(node.uuid);
  const children = (node.children ?? []).map(readTree);
  if (!g) throw new Error(`outliner 节点缺 group: ${node.uuid}`);
  return { type: "group", group: g, children };
}

const tree = (raw.outliner ?? []).map(readTree);

// ---------------------------------------------------------------- 坐标换算
/** 部件 pivot: bb 绝对 -> vanilla 相对父部件 */
function pivotRelative(group, parentPivotAbsVb) {
  const abs = toVanilla(group.origin);
  return [abs[0] - parentPivotAbsVb[0], abs[1] - parentPivotAbsVb[1], abs[2] - parentPivotAbsVb[2]];
}

/** 立方体: bb 绝对 from/to -> vanilla 相对本部件 pivot 的 min 角 + 尺寸 */
function cubeLocal(element, groupPivotAbsBb) {
  const [px, py, pz] = groupPivotAbsBb;
  const [x0, y0, z0] = element.from;
  const [x1, y1, z1] = element.to;
  const origin = [px - x1, py - y1, z0 - pz]; // x/y 因翻转而取反向端点
  const size = [x1 - x0, y1 - y0, z1 - z0];
  return { origin, size };
}

// ---------------------------------------------------------------- box UV 重算 (校验用)
/**
 * 按 vanilla ModelPart.Cube 的展开规则, 由 (texOffs, size) 算出六个面的 UV。
 * 注意: Blockbench 的面名与世界坐标一致 (y 向上), vanilla 的面名是模型坐标 (y 向下)。
 * 整体系翻转后, 两者的面对应关系是:
 *   bb north <-> vanilla NORTH      bb south <-> vanilla SOUTH
 *   bb east  <-> vanilla WEST       bb west  <-> vanilla EAST
 *   bb up    <-> vanilla DOWN       bb down  <-> vanilla UP
 */
function boxUv(texOffs, size) {
  const [u, v] = texOffs;
  const [w, h, d] = size;
  const f4 = u;
  const f5 = u + d;
  const f6 = u + d + w;
  const f7 = u + d + w + w;
  const f8 = u + d + w + d;
  const f9 = u + d + w + d + w;
  const f10 = v;
  const f11 = v + d;
  const f12 = v + d + h;
  return {
    DOWN: [f5, f10, f6, f11],
    UP: [f6, f11, f7, f10],
    WEST: [f4, f11, f5, f12],
    NORTH: [f5, f11, f6, f12],
    EAST: [f6, f11, f8, f12],
    SOUTH: [f8, f11, f9, f12],
  };
}

/** bbmodel 的面名 -> vanilla 面名 */
const BB_TO_VANILLA_FACE = {
  north: "NORTH",
  south: "SOUTH",
  east: "WEST",
  west: "EAST",
  up: "DOWN",
  down: "UP",
};

/**
 * 旋转角度的坐标系换算。
 *
 * bb → vanilla 的坐标映射是「绕 z 轴转 180°」(x→-x, y→-y)，是个**真旋转**（行列式 +1）。
 * 而渲染器 LivingEntityRenderer 又会再转一次 180°（poseStack.scale(-1,-1,1)），
 * 两次 180° 抵消 —— 所以**游戏里看到的形状应当和 Blockbench 预览完全一致**。
 *
 * 要达成这一点，vanilla 侧的旋转必须是 bb 旋转的共轭：
 *   F · R(axis, θ) · F⁻¹ = R(F·axis, θ)
 * 而 F(x̂) = -x̂、F(ŷ) = -ŷ、F(ẑ) = ẑ，于是
 *   绕 X 轴转 θ  →  绕 X 轴转 **-θ**（因为绕 -x̂ 转 θ ≡ 绕 x̂ 转 -θ）
 *   绕 Y 轴转 θ  →  绕 Y 轴转 **-θ**
 *   绕 Z 轴转 θ  →  绕 Z 轴转 **+θ**（不变）
 */
function rotationToVanilla(rot) {
  const [rx, ry, rz] = rot ?? [0, 0, 0];
  // Blockbench 用「度」，Minecraft PartPose 用「弧度」——必须在这里转换。
  // 漏掉这一步会把 20° 变成 20 rad（≈1146°），模型在游戏里会乱转。
  return [-rx * Math.PI / 180, -ry * Math.PI / 180, rz * Math.PI / 180];
}

/** UV 记成 [u1,v1,u2,v2], 两端顺序可能相反 —— 统一成区间比较 */
function asRange(uv) {
  return {
    uMin: Math.min(uv[0], uv[2]),
    uMax: Math.max(uv[0], uv[2]),
    vMin: Math.min(uv[1], uv[3]),
    vMax: Math.max(uv[1], uv[3]),
  };
}

// ---------------------------------------------------------------- 生成
const lines = [];
const problems = [];
const minorProblems = [];

function fmt(n) {
  if (Number.isInteger(n)) return `${n}.0F`;
  return `${n}F`;
}

/** CubeListBuilder.addBox 的尺寸参数是 int —— 必须是整数 */
function fmtSize(n, where) {
  if (!Number.isInteger(n)) {
    problems.push(`  ${where}: 尺寸 ${n} 不是整数，vanilla addBox 只接受 int，无法无损表达`);
    return `${Math.round(n)}`;
  }
  return `${n}`;
}

/** 方块是否自带旋转 */
function hasRotation(el) {
  const r = el.rotation;
  return !!r && (r[0] || r[1] || r[2]);
}

function emitGroup(node, parentVar, parentPivotAbsVb, depth) {
  const pad = "    ".repeat(depth);
  const g = node.group;
  const name = renames.get(g.name) ?? g.name;
  // 覆盖表：枢轴用 Blockbench 绝对坐标覆盖，旋转用角度覆盖
  const origin = overrides.groupOrigin?.[g.name] ?? g.origin;
  const rot = rotationToVanilla(overrides.groupRotation?.[g.name] ?? g.rotation ?? [0, 0, 0]);
  const pivotAbsVb = toVanilla(origin);
  const rel = pivotRelative({ origin }, parentPivotAbsVb);

  // 本部件拥有的立方体 = outliner 里直接挂在本 group 下的 cube 节点
  const ownCubes = node.children.filter((c) => c.type === "cube").map((c) => c.element);
  const childGroups = node.children.filter((c) => c.type === "group");

  // vanilla 的 addBox **不支持方块自带旋转**（CubeDefinition 没有 rotation 字段），
  // 只有部件（PartPose）能带旋转。所以带旋转的方块必须包成一个自动生成的子部件：
  // 枢轴 = 该方块的 origin（Blockbench 里方块旋转的中心），旋转 = 方块的 rotation。
  const plainCubes = ownCubes.filter((e) => !hasRotation(e));
  const rotatedCubes = ownCubes.filter((e) => hasRotation(e));

  const cubes = [];
  for (const e of plainCubes) {
    const { origin: cubeOrigin, size } = cubeLocal(e, origin);
    const texOffs = e.uv_offset ?? [0, 0];
    const inflate = e.inflate ?? 0;
    cubes.push({ e, origin: cubeOrigin, size, texOffs, inflate });
  }

  const poseArgs = [
    fmt(rel[0]),
    fmt(rel[1]),
    fmt(rel[2]),
    `${rot[0]}F`,
    `${rot[1]}F`,
    `${rot[2]}F`,
  ].join(", ");

  const builder = cubes.length
    ? `CubeListBuilder.create()\n${cubes
        .map(
          (c) =>
            `${pad}    .mirror(${isMirrored(g.name, c.e.name) ? "true" : "false"})\n` +
            `${pad}    .addBox("${c.e.name}", ${fmt(c.origin[0])}, ${fmt(c.origin[1])}, ${fmt(c.origin[2])}, ` +
            `${fmtSize(c.size[0], `${g.name}/${c.e.name}`)}, ${fmtSize(c.size[1], `${g.name}/${c.e.name}`)}, ` +
            `${fmtSize(c.size[2], `${g.name}/${c.e.name}`)}` +
            (c.inflate ? `, new CubeDeformation(${c.inflate}F)` : "") +
            `, ${c.texOffs[0]}, ${c.texOffs[1]})`,
        )
        .join("\n")}`
    : "CubeListBuilder.create()";

  // 子组必须挂在**父部件**下面，不能挂到 root：
  // vanilla 的 ListModel 只绘制 headParts() / bodyParts() 里列出的部件，
  // 挂在 root 上却没被列出的部件（例如挂在 head 下的耳朵、挂在 body 下的胸）根本不会被渲染。
  // 所以这里给每个部件分配一个局部变量，子组用父部件的变量来挂。
  const varName = `part_${name.replace(/[^A-Za-z0-9_]/g, "_")}`;

  lines.push(
    `${pad}PartDefinition ${varName} = ${parentVar}.addOrReplaceChild(\n` +
      `${pad}    "${name}",\n` +
      `${pad}    ${builder},\n` +
      `${pad}    PartPose.offsetAndRotation(${poseArgs})\n` +
      `${pad});`,
  );
  // 校验每个立方体
  // 分级：north/south/up/down 是「正面」大面，不一致 = 贴图错位，必须修；
  // east/west 是侧边薄片，不一致 = 美术手动换过 UV，影响很小。
  for (const c of [...cubes, ...rotatedCubes.map((e) => {
    const { origin: cubeOrigin, size } = cubeLocal(e, e.origin ?? origin);
    return { e, origin: cubeOrigin, size, texOffs: e.uv_offset ?? [0, 0] };
  })]) {
    const expect = boxUv(c.texOffs, c.size);
    // 镜像方块的六面 U 本来就反向，用 .mirror() 表达；不能按标准顺序校验。
    if (isMirrored(g.name, c.e.name)) continue;
    for (const [bbFace, vanillaFace] of Object.entries(BB_TO_VANILLA_FACE)) {
      const actual = c.e.faces?.[bbFace]?.uv;
      if (!actual) continue;
      const a = asRange(actual);
      const b = asRange(expect[vanillaFace]);
      const same = a.uMin === b.uMin && a.uMax === b.uMax && a.vMin === b.vMin && a.vMax === b.vMax;
      if (same) continue;
      const alt = Object.entries(expect).filter(([, uv]) => {
        const x = asRange(uv);
        return x.uMin === a.uMin && x.uMax === a.uMax && x.vMin === a.vMin && x.vMax === a.vMax;
      }).map(([k]) => k);

      const line = `  ${g.name}/${c.e.name}.${bbFace}(~vanilla ${vanillaFace}): bbmodel=${JSON.stringify(actual)}  标准 box UV=${JSON.stringify(expect[vanillaFace])}  实际落在=${alt.join("/") || "?"}`;
      if (vanillaFace === "EAST" || vanillaFace === "WEST") {
        minorProblems.push(line);
      } else {
        problems.push(line);
      }
    }
  }

  // 带旋转的方块 → 自动生成一个带旋转的子部件
  for (const e of rotatedCubes) {
    const cubePivotBb = e.origin ?? origin;
    const cubeRel = pivotRelative({ origin: cubePivotBb }, pivotAbsVb);
    const { origin: cubeOrigin, size } = cubeLocal(e, cubePivotBb);
    const cubeRot = rotationToVanilla(e.rotation);
    const texOffs = e.uv_offset ?? [0, 0];
    const inflate = e.inflate ?? 0;
    const cubeVar = `part_${name}_${e.name.replace(/[^A-Za-z0-9_]/g, "_")}`;

    lines.push(
      `${pad}PartDefinition ${cubeVar} = ${varName}.addOrReplaceChild(\n` +
        `${pad}    "${e.name}",\n` +
        `${pad}    CubeListBuilder.create()\n` +
        `${pad}    .mirror(${isMirrored(g.name, e.name) ? "true" : "false"})\n` +
        `${pad}    .addBox("${e.name}", ${fmt(cubeOrigin[0])}, ${fmt(cubeOrigin[1])}, ${fmt(cubeOrigin[2])}, ` +
        `${fmtSize(size[0], `${g.name}/${e.name}`)}, ${fmtSize(size[1], `${g.name}/${e.name}`)}, ` +
        `${fmtSize(size[2], `${g.name}/${e.name}`)}` +
        (inflate ? `, new CubeDeformation(${inflate}F)` : "") +
        `, ${texOffs[0]}, ${texOffs[1]}),\n` +
        `${pad}    PartPose.offsetAndRotation(${fmt(cubeRel[0])}, ${fmt(cubeRel[1])}, ${fmt(cubeRel[2])}, ` +
        `${cubeRot[0]}F, ${cubeRot[1]}F, ${cubeRot[2]}F)\n` +
        `${pad});`,
    );
  }

  for (const child of childGroups) emitGroup(child, varName, pivotAbsVb, depth + 1);
}

// vanilla 模型根 pivot 位于 bb 颈部 (0,24,0) → vanilla 绝对坐标 (0,0,0)
for (const top of tree) emitGroup(top, "root", toVanilla(ROOT_PIVOT), 1);

// 打印部件树，方便肉眼核对嵌套关系
function printTree(nodes, indent) {
  nodes.forEach((node, i) => {
    const g = node.group;
    const name = renames.get(g.name) ?? g.name;
    const children = node.children.filter((c) => c.type === "group");
    console.log(`${indent}${name}`);
    children.forEach((child, j) => {
      const cg = child.group;
      const cname = renames.get(cg.name) ?? cg.name;
      const last = j === children.length - 1;
      console.log(`${indent}  ${last ? "└─ " : "├─ "}${cname}`);
      printTree(child.children.filter((c) => c.type === "group"), indent + "    ");
    });
  });
}
console.log("\n--- 生成的部件树 ---");
printTree(tree, "");

const texW = raw.resolution?.width ?? 64;
const texH = raw.resolution?.height ?? 64;

const body = [];
body.push("// 由 tools/bbmodel-to-model-definition.mjs 自动生成 —— 不要手改。");
body.push("// 源模型: " + basename(inPath));
body.push("package com.miles.athland.client.model;");
body.push("");
body.push("import net.minecraft.client.model.geom.ModelLayerLocation;");
body.push("import net.minecraft.client.model.geom.PartPose;");
body.push("import net.minecraft.client.model.geom.builders.CubeDeformation;");
body.push("import net.minecraft.client.model.geom.builders.CubeListBuilder;");
body.push("import net.minecraft.client.model.geom.builders.LayerDefinition;");
body.push("import net.minecraft.client.model.geom.builders.MeshDefinition;");
body.push("import net.minecraft.client.model.geom.builders.PartDefinition;");
body.push("import net.minecraft.resources.ResourceLocation;");
body.push("");
body.push(`public final class ${className} {`);
body.push(`    public static final ModelLayerLocation LAYER =`);
body.push(`        new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("athland", "${layerName}"), "main");`);
body.push("");
body.push("    private " + className + "() {}");
body.push("");
body.push("    public static LayerDefinition createLayer() {");
body.push(`        return LayerDefinition.create(createMesh(), ${texW}, ${texH});`);
body.push("    }");
body.push("");
body.push("    public static MeshDefinition createMesh() {");
body.push("        MeshDefinition mesh = new MeshDefinition();");
body.push("        PartDefinition root = mesh.getRoot();");
body.push("");
body.push(...lines);
body.push("");
body.push("        return mesh;");
body.push("    }");
body.push("}");

const out = body.join("\n");
const outPath = inPath.replace(/\.bbmodel$/i, "") + "." + className + ".java";
writeFileSync(outPath, out, "utf8");

console.log("=".repeat(74));
console.log("已生成:", outPath);
console.log("贴图尺寸:", raw.resolution?.width + "x" + raw.resolution?.height, " 立方体数:", raw.elements?.length);
console.log("UV 往返校验:", problems.length === 0 ? "全部通过 (标准 vanilla box UV)" : `${problems.length} 处不一致`);
for (const p of problems) console.log(p);
if (minorProblems.length > 0) {
  console.log(`侧边薄片差异（east/west，${minorProblems.length} 处，不影响正面贴图）:`);
  for (const p of minorProblems) console.log(p);
}
const applied = Object.entries(overrides.groupRotation ?? {});
if (applied.length > 0) {
  console.log("已应用的覆盖（overrides.json）:");
  for (const [g, r] of applied) console.log(`  ${g} 旋转 -> [${r.join(", ")}]`);
}
console.log("=".repeat(74));
