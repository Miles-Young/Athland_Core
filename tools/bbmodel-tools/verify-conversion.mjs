// 端到端校验：把「转换后的 vanilla 部件树」与「bb 原生几何」逐角点对比。
// 若完全一致 → 转换无损，渲染结果与 Blockbench 预览相同。
import { readFileSync } from "node:fs";

const raw = JSON.parse(readFileSync(process.argv[2], "utf8"));
const groupByUuid = new Map();
for (const g of raw.groups ?? []) groupByUuid.set(g.uuid, g);
const elementByUuid = new Map();
for (const e of raw.elements ?? []) elementByUuid.set(e.uuid, e);

function rotXYZ(p, rot) {
  let [x, y, z] = p;
  const [rx, ry, rz] = rot.map((d) => (d * Math.PI) / 180);
  let c = Math.cos(rx), s = Math.sin(rx);
  [y, z] = [y * c - z * s, y * s + z * c];
  c = Math.cos(ry); s = Math.sin(ry);
  [x, z] = [x * c + z * s, -x * s + z * c];
  c = Math.cos(rz); s = Math.sin(rz);
  [x, y] = [x * c - y * s, x * s + y * c];
  return [x, y, z];
}

// ---------------------------------------------------------------- A: bb 原生
// bb 空间 → vanilla 空间（与转换器同一条公式：x_v = -x_bb, y_v = 24 - y_bb）
const toGame = (p) => [-p[0], 24 - p[1], p[2]];

function bbNative() {  const out = new Map();
  function walk(node, group) {
    const ownGroup = groupByUuid.get(node.uuid);
    for (const child of node.children ?? []) {
      if (typeof child === "string") {
        const el = elementByUuid.get(child);
        if (el) out.set(el.name, { el, group: ownGroup });
      } else walk(child, ownGroup);
    }
  }
  for (const n of raw.outliner ?? []) walk(n, null);

  const result = new Map();
  for (const { el, group } of out.values()) {
    const pivot = group ? group.origin : [0, 0, 0];
    const rot = group ? (group.rotation ?? [0, 0, 0]) : [0, 0, 0];
    const [x0, y0, z0] = el.from;
    const [x1, y1, z1] = el.to;
    const corners = [];
    for (const x of [x0, x1]) for (const y of [y0, y1]) for (const z of [z0, z1]) {
      const rel = [x - pivot[0], y - pivot[1], z - pivot[2]];
      const r = rotXYZ(rel, rot);
      corners.push([r[0] + pivot[0], r[1] + pivot[1], r[2] + pivot[2]]);
    }
    result.set(el.name, corners);
  }
  return result;
}

// ---------------------------------------------------------------- B: 转换后的 vanilla 部件树
function convertedVanilla() {
  const parts = new Map();
  function walk(node, parentPivotAbsBb, parentName) {
    const g = groupByUuid.get(node.uuid);
    const name = g ? g.name : "root";
    const pivotAbsBb = g ? g.origin : [0, 0, 0];
    // 父 pivot 先转成 vanilla 空间再作差 —— 与转换器同一条公式
    const parentAbsV = toGame(parentPivotAbsBb);
    const absV = toGame(pivotAbsBb);
    const part = {
      name,
      parent: parentName,
      pivotAbsBb,
      pivotRel: g
        ? [absV[0] - parentAbsV[0], absV[1] - parentAbsV[1], absV[2] - parentAbsV[2]]
        : [0, 0, 0],
      rot: g ? [-g.rotation[0], -g.rotation[1], g.rotation[2]] : [0, 0, 0],
      cubes: [],
    };
    parts.set(name, part);
    for (const child of node.children ?? []) {
      if (typeof child === "string") {
        const el = elementByUuid.get(child);
        if (el) part.cubes.push(el);
      } else walk(child, pivotAbsBb, name);
    }
  }
  for (const n of raw.outliner ?? []) walk(n, [0, 24, 0], "root");

  // vanilla 空间求变换：每层「先绕本部件原点旋转，再把原点平移到父坐标系里的位置」
  // 对应 ModelPart.translateAndRotate：translate(this.x,y,z) 然后 mulPose(rotation)
  const worldOf = (part, local) => {
    const chain = [];
    let cur = part;
    while (cur && cur.name !== "root") { chain.unshift(cur); cur = parts.get(cur.parent); }
    let p = local;
    for (const layer of chain) {
      const r = rotXYZ(p, layer.rot);
      p = [r[0] + layer.pivotRel[0], r[1] + layer.pivotRel[1], r[2] + layer.pivotRel[2]];
    }
    return p;
  };

  const result = new Map();
  for (const part of parts.values()) {
    for (const el of part.cubes) {
      const [x0, y0, z0] = el.from;
      const [x1, y1, z1] = el.to;
      const corners = [];
      for (const x of [x0, x1]) for (const y of [y0, y1]) for (const z of [z0, z1]) {
        // 方块相对本部件 pivot 的局部坐标（bb → vanilla：x,y 取反）。
        // 组旋转**不**烘焙进这里——vanilla 的部件 rotation 会在链路里施加一次。
        const local = [
          x - part.pivotAbsBb[0],
          y - part.pivotAbsBb[1],
          z - part.pivotAbsBb[2],
        ];
        const vLocal = [-local[0], -local[1], local[2]];
        corners.push(worldOf(part, vLocal));
      }
      result.set(el.name, corners);
    }
  }
  return result;
}

// ---------------------------------------------------------------- 比较
// 统一到「离脚底的高度」坐标系：
//   bb 空间：脚底在 y=0，所以高度 = b.y/16
//   vanilla 模型空间：脚底在模型 y=24，渲染器 translate(0,-1.501,0) 后
//     离脚底的高度 = -p.y/16 + 1.5
const bbToWorld = (p) => [p[0] / 16, p[1] / 16, p[2] / 16];
const vanillaToWorld = (p) => [-p[0] / 16, -p[1] / 16 + 1.5, p[2] / 16];

const a = bbNative();
const b = convertedVanilla();
let bad = 0, checked = 0, worst = 0;
for (const [name, ca] of a) {
  const cb = b.get(name);
  if (!cb) { console.log(`缺失: ${name}`); bad++; continue; }
  for (let i = 0; i < ca.length; i++) {
    checked++;
    const wa = bbToWorld(ca[i]);
    const wb = vanillaToWorld(cb[i]);
    let diff = 0;
    for (let k = 0; k < 3; k++) diff = Math.max(diff, Math.abs(wa[k] - wb[k]));
    worst = Math.max(worst, diff);
    if (diff > 1e-6) {
      console.log(`差异 ${name} 角${i}: bb=${JSON.stringify(wa.map((v) => +v.toFixed(4)))} 转换后=${JSON.stringify(wb.map((v) => +v.toFixed(4)))}`);
      bad++;
    }
  }
}
console.log(`\n比对 ${checked} 个角点，差异 ${bad} 处，最大偏差 ${worst.toFixed(6)} → ${bad === 0 ? "转换无损 ✓" : "转换有偏差 ✗"}`);
