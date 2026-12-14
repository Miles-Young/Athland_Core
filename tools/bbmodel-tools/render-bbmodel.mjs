// 从 .bbmodel 离线渲染（平涂，无贴图），用于验证模型形状
// 用法: node render-bbmodel.mjs <file.bbmodel> <out.png> [--converted] [--side]
//   --converted: 走「bb → vanilla」转换路径再渲染
//   --side      : 侧视图
import { readFileSync, writeFileSync } from "node:fs";
import { deflateSync } from "node:zlib";

// ---------------------------------------------------------------- PNG
function crc32(buf) {
  let c, crc = 0xffffffff;
  for (let n = 0; n < buf.length; n++) {
    c = (crc ^ buf[n]) & 0xff;
    for (let k = 0; k < 8; k++) c = c & 1 ? (c >>> 1) ^ 0xedb88320 : c >>> 1;
    crc = (crc >>> 8) ^ c;
  }
  return (crc ^ 0xffffffff) >>> 0;
}
function chunk(type, data) {
  const len = Buffer.alloc(4); len.writeUInt32BE(data.length);
  const td = Buffer.concat([Buffer.from(type, "ascii"), data]);
  const crc = Buffer.alloc(4); crc.writeUInt32BE(crc32(td));
  return Buffer.concat([len, td, crc]);
}
function encodePNG(w, h, rgba) {
  const raw = Buffer.alloc((w * 4 + 1) * h);
  for (let y = 0; y < h; y++) rgba.copy(raw, y * (w * 4 + 1) + 1, y * w * 4, (y + 1) * w * 4);
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(w, 0); ihdr.writeUInt32BE(h, 4); ihdr[8] = 8; ihdr[9] = 6;
  return Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
    chunk("IHDR", ihdr), chunk("IDAT", deflateSync(raw)), chunk("IEND", Buffer.alloc(0)),
  ]);
}

// ---------------------------------------------------------------- 参数
const raw = JSON.parse(readFileSync(process.argv[2], "utf8"));
const outPath = process.argv[3];
const CONVERTED = process.argv.includes("--converted");
const SIDE = process.argv.includes("--side");
// --no-conjugate 模拟「修正前」的转换（直接用 bb 的旋转角，不做 X/Y 取反）
const NO_CONJUGATE = process.argv.includes("--legacy");
// --legacy：模拟「修正前」的转换——直接用 bb 的旋转角（不做 X/Y 取反）

const SCALE = 7, W = 190, H = 300, OX = W / 2, OY = H - 18;

// ---------------------------------------------------------------- 模型
const groupByUuid = new Map();
for (const g of raw.groups ?? []) groupByUuid.set(g.uuid, g);
const elementByUuid = new Map();
for (const e of raw.elements ?? []) elementByUuid.set(e.uuid, e);

function collect(node) {
  const g = groupByUuid.get(node.uuid);
  const out = [];
  for (const child of node.children ?? []) {
    if (typeof child === "string") {
      const el = elementByUuid.get(child);
      if (el) out.push({ el, group: g });
    } else out.push(...collect(child));
  }
  return out;
}
const cubes = [];
for (const n of raw.outliner ?? []) cubes.push(...collect(n));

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

/** bb → 游戏坐标：x_v = -x_bb, y_v = 24 - y_bb, z_v = z_bb */
const toGame = (p) => [-p[0], 24 - p[1], p[2]];

/**
 * 屏幕投影。
 * 正视图（沿 -z 看）：屏幕 x = 游戏 x，屏幕 y = -游戏 y
 * 侧视图（沿 -x 看）：屏幕 x = 游戏 z，屏幕 y = -游戏 y
 * 渲染器最后会再套一层 scale(-1,-1,1)，两次翻转相消 → 游戏里看到的形状 = 这里渲染出的形状。
 */
const project = (p) =>
  SIDE ? [OX + p[2] * SCALE, OY - p[1] * SCALE] : [OX + p[0] * SCALE, OY - p[1] * SCALE];

const faces = [];
for (const { el, group } of cubes) {
  const [x0, y0, z0] = el.from;
  const [x1, y1, z1] = el.to;
  const pivot = group ? group.origin : [0, 0, 0];
  let rot = group ? (group.rotation ?? [0, 0, 0]) : [0, 0, 0];
  // --legacy：把 X / Y 旋转取反，模拟「修正前」把 bb 旋转角原样送进 vanilla 的效果
  if (NO_CONJUGATE) rot = [-rot[0], -rot[1], rot[2]];

  const corner = (p) => {
    const rel = [p[0] - pivot[0], p[1] - pivot[1], p[2] - pivot[2]];
    const r = rotXYZ(rel, rot);
    return [r[0] + pivot[0], r[1] + pivot[1], r[2] + pivot[2]];
  };

  const defs = [
    { name: "north", pts: [[x0, y0, z0], [x1, y0, z0], [x1, y1, z0], [x0, y1, z0]] },
    { name: "south", pts: [[x1, y0, z1], [x0, y0, z1], [x0, y1, z1], [x1, y1, z1]] },
    { name: "west", pts: [[x0, y0, z1], [x0, y0, z0], [x0, y1, z0], [x0, y1, z1]] },
    { name: "east", pts: [[x1, y0, z0], [x1, y0, z1], [x1, y1, z1], [x1, y1, z0]] },
    { name: "up", pts: [[x0, y1, z0], [x1, y1, z0], [x1, y1, z1], [x0, y1, z1]] },
    { name: "down", pts: [[x0, y0, z1], [x1, y0, z1], [x1, y0, z0], [x0, y0, z0]] },
  ];
  for (const d of defs) {
    let corners = d.pts.map(corner);
    if (CONVERTED) corners = corners.map(toGame);
    const depth = corners.reduce((a, c) => a + c[2], 0) / 4;
    faces.push({ corners, depth, name: d.name, el: el.name });
  }
}
// 画家算法：远的先画。bb 的正面在 -z，z 越小越靠前 → 深度大的先画
faces.sort((a, b) => b.depth - a.depth);

// ---------------------------------------------------------------- 光栅化
const rgba = Buffer.alloc(W * H * 4);
for (let i = 0; i < W * H; i++) { rgba[i * 4] = 26; rgba[i * 4 + 1] = 27; rgba[i * 4 + 2] = 33; rgba[i * 4 + 3] = 255; }

function fillPoly(pts, color) {
  let minX = Infinity, maxX = -Infinity, minY = Infinity, maxY = -Infinity;
  for (const [x, y] of pts) {
    minX = Math.min(minX, x); maxX = Math.max(maxX, x);
    minY = Math.min(minY, y); maxY = Math.max(maxY, y);
  }
  minX = Math.max(0, Math.floor(minX)); maxX = Math.min(W - 1, Math.ceil(maxX));
  minY = Math.max(0, Math.floor(minY)); maxY = Math.min(H - 1, Math.ceil(maxY));
  for (let y = minY; y <= maxY; y++) {
    for (let x = minX; x <= maxX; x++) {
      const px = x + 0.5, py = y + 0.5;
      let inside = false;
      for (let i = 0, j = pts.length - 1; i < pts.length; j = i++) {
        const [xi, yi] = pts[i], [xj, yj] = pts[j];
        if ((yi > py) !== (yj > py) && px < ((xj - xi) * (py - yi)) / (yj - yi) + xi) inside = !inside;
      }
      if (!inside) continue;
      const o = (y * W + x) * 4;
      rgba[o] = color[0]; rgba[o + 1] = color[1]; rgba[o + 2] = color[2]; rgba[o + 3] = 255;
    }
  }
}

const COLORS = {
  head: [225, 195, 155], headwear: [250, 250, 250], body: [155, 125, 95],
  jacket: [90, 100, 135], left_arm: [185, 145, 115], right_arm: [125, 100, 80],
  left_sleeve: [70, 80, 115], right_sleeve: [55, 62, 88],
  left_leg: [155, 125, 95], right_leg: [125, 100, 80],
  left_pants: [60, 55, 70], right_pants: [50, 46, 60],
  left_ear: [255, 70, 70], right_ear: [255, 140, 30],
  left_chest: [60, 225, 120], right_chest: [40, 160, 245],
  left_bron: [255, 240, 0], right_born: [190, 150, 0],
};
const SHADE = { north: 1.0, south: 0.6, west: 0.78, east: 0.88, up: 1.12, down: 0.46 };
for (const f of faces) {
  const proj = f.corners.map(project);
  const base = COLORS[f.el] ?? [160, 160, 160];
  const k = SHADE[f.name] ?? 1;
  fillPoly(proj, [
    Math.min(255, Math.round(base[0] * k)),
    Math.min(255, Math.round(base[1] * k)),
    Math.min(255, Math.round(base[2] * k)),
  ]);
}

writeFileSync(outPath, encodePNG(W, H, rgba));
console.log("written:", outPath, CONVERTED ? "(converted)" : "(bb native)", SIDE ? "(side)" : "(front)");
