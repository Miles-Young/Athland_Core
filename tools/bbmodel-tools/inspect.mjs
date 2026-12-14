// Blockbench .bbmodel (modded_entity) 检视工具
// 用法: node inspect.mjs <file.bbmodel>
import { readFileSync } from "node:fs";
import { basename } from "node:path";

const path = process.argv[2];
const raw = JSON.parse(readFileSync(path, "utf8"));

const byUuid = new Map();
for (const e of raw.elements ?? []) byUuid.set(e.uuid, e);

function findGroup(uuid) {
  return (raw.groups ?? []).find((g) => g.uuid === uuid);
}

function elementLabel(el) {
  return `${el.name} [${el.from.join(",")} -> ${el.to.join(",")}]`;
}

console.log("=".repeat(78));
console.log("FILE      :", basename(path));
console.log("name      :", raw.name);
console.log("format    :", raw.meta?.model_format, "v" + raw.meta?.format_version, "box_uv=" + raw.meta?.box_uv);
console.log("resolution:", (raw.resolution?.width ?? "?") + "x" + (raw.resolution?.height ?? "?"));
console.log("visible_box:", JSON.stringify(raw.visible_box));
console.log("elements  :", raw.elements?.length ?? 0, " groups:", raw.groups?.length ?? 0);
console.log("textures  :", (raw.textures ?? []).map((t) => `${t.name}(${t.width}x${t.height})`).join(", "));
console.log("animations:", (raw.timeline_setups ?? []).length);

console.log("\n--- 骨骼树 (outliner) ---");
function walk(node, depth, parentGroup) {
  const pad = "  ".repeat(depth);
  if (typeof node === "string") {
    const g = findGroup(node);
    if (g) {
      console.log(`${pad}${g.name}  origin=(${g.origin.join(",")}) rot=(${g.rotation.join(",")})`);
    } else {
      const el = byUuid.get(node);
      console.log(`${pad}[cube] ${el ? elementLabel(el) : node}`);
    }
    return;
  }
  const g = findGroup(node.uuid);
  if (g) {
    console.log(`${pad}${g.name}  origin=(${g.origin.join(",")}) rot=(${g.rotation.join(",")})`);
  }
  for (const c of node.children ?? []) walk(c, depth + 1, g);
}
for (const n of raw.outliner ?? []) walk(n, 1, null);

console.log("\n--- 立方体明细 ---");
for (const g of raw.groups ?? []) {
  const cubes = (raw.elements ?? []).filter((e) => e.name === g.name);
  for (const e of cubes) {
    const sz = e.size ?? [e.to[0] - e.from[0], e.to[1] - e.from[1], e.to[2] - e.from[2]];
    const infl = e.inflate ?? 0;
    const uvo = e.uv_offset ? `[${e.uv_offset.join(",")}]` : "[]";
    const rot = e.rotation ? `[${e.rotation.join(",")}]` : "[]";
    console.log(`  ${g.name.padEnd(12)} from=(${e.from.join(",")}) to=(${e.to.join(",")}) size=(${sz.join(",")}) inflate=${infl} uvOffset=${uvo} rot=${rot} mirror=${!!e.mirror}`);
    for (const f of ["north", "east", "south", "west", "up", "down"]) {
      const face = e.faces?.[f];
      if (!face) { console.log(`      ${f.padEnd(5)} (none)`); continue; }
      console.log(`      ${f.padEnd(5)} uv=[${(face.uv ?? []).join(",")}] tex=${face.texture ?? 0}`);
    }
  }
}

// 统计 UV 占用范围
console.log("\n--- UV 使用范围 ---");
let minU = Infinity, minV = Infinity, maxU = -Infinity, maxV = -Infinity;
for (const e of raw.elements ?? []) {
  for (const face of Object.values(e.faces ?? {})) {
    const uv = face?.uv;
    if (!uv) continue;
    minU = Math.min(minU, uv[0], uv[2]); maxU = Math.max(maxU, uv[0], uv[2]);
    minV = Math.min(minV, uv[1], uv[3]); maxV = Math.max(maxV, uv[1], uv[3]);
  }
}
console.log(`  U: ${minU}..${maxU}   V: ${minV}..${maxV}`);
console.log("=".repeat(78));
