// 严格 JSON 校验器（由 tools/check-json.ps1 调用）。
//
// ⚠ 为什么必须用严格解析器（node 的 JSON.parse）：
//   PowerShell 的 ConvertFrom-Json / JavaScriptSerializer 都太宽松 ——
//   它们会放过“键名没加引号”（`arcane_cloth: "#777fad"`）这种非法 JSON ✗，
//   而真正读文件的 Mantle(Gson)/Minecraft 是严格的 → 结果是
//   `Failed to load JSON from resource tinkersnewlife:mantle/colors.json`
//   整个 colors.json 全废（所有自定义材料/特性名都退回默认灰）✗。
//   同类漏网的还有“文件开头带 UTF-8 BOM”（严格解析器会直接报错）✗。
//
// ⭐ 2026-09-25 新增语义校验：有序合成必须能放进 3x3。
//   起因：tinkersnewlife:energy_converter 是 3 宽 x 4 行 —— 它靠机械动力(Create)
//   调大了 ShapedRecipe.setCraftingSize 才“加载成功”（所以没有任何解析报错 ✗），
//   但在普通 3x3 工作台里 canCraftInDimensions(3,3) 为 false ⇒ 被过滤
//   ⇒ 玩家永远合不出来 ✗，只有 JEI 刷一条 “There are not enough slots (9) to
//   hold a recipe of this size” 的 ERROR，极易被忽略。
//   ⇒ 光校验“JSON 语法合法”抓不到这类错，必须再校验“配方放不放得进 3x3”。
//
// ⚠ 为什么这段 JS 独立成文件、而不是内联在 .ps1 里：
//   tools/check-json.ps1 是 UTF-8 **带 BOM** 的中文脚本（PS 5.1 需要 BOM 才不会按
//   GBK 读）。但 PS 5.1 在把内联 here-string 写出去时会把其中的中文损坏成 `?`，
//   导致生成的 JS 语法错（实测踩到）。拆成独立文件后，PS 侧只剩纯 ASCII 的
//   `node <file>` 一行，这个编码死角就彻底不存在了。
const fs = require("fs"), path = require("path");
const root = process.argv[2];

// ---- 我方自定义标签清单（§670 新增校验要用）----
// 判据：凡是配方里写了 "tag": "tinkersnewlife:xxx"，就**必须**有一个对应的标签文件
//   data/tinkersnewlife/tags/<kind>/xxx.json
// 起因（§670）：smeltery/alloys/molten_dreadsteel_still.json 引用了
//   tinkersnewlife:molten_dragonsteel，但那个标签**从来没建过** ⇒
//   流体成分永远匹配不上 ⇒ 悚怖钢合金永远合不出来 ✗，
//   而且日志里**没有任何报错**（标签不存在 ≠ 解析失败）✗ ⇒ 只能靠静态校验挡住。
// ⚠ 只校验我们自己的命名空间：forge: / tconstruct: 等外部标签由别的模组提供，无法也不该在这里判定 ✓。
const TAG_KINDS = ["fluids", "items", "blocks", "entity_types", "damage_type", "mob_effects", "biomes", "game_events"];
const myTags = new Set();
for (const kind of TAG_KINDS) {
  const dir = path.join(root, "data", "tinkersnewlife", "tags", kind);
  if (!fs.existsSync(dir)) continue;
  (function walkTags(d) {
    for (const e of fs.readdirSync(d, { withFileTypes: true })) {
      const p = path.join(d, e.name);
      if (e.isDirectory()) walkTags(p);
      else if (e.name.endsWith(".json")) {
        myTags.add(p.substring(dir.length + 1).replace(/\\/g, "/").replace(/\.json$/, ""));
      }
    }
  })(dir);
}

// ---- 原版伤害类型白名单（§672 新增校验要用）----
// 判据：我们自己写的 damage_type 标签里，凡是 "minecraft:xxx" 条目，xxx 必须是真实存在的原版伤害类型。
// 起因（§672）：data/tinkersnewlife/tags/damage_type/is_physical.json 里写了
//   "minecraft:spit"（**没有**这个伤害类型）与 "minecraft:falling_stone"（也没有，原版只有
//   falling_block / falling_anvil / falling_stalactite）⇒ **整个标签加载失败** ✗
//   ⇒ ManaShieldTrait.isPhysicalDamage 恒为假 ⇒ 魔力护盾的物理判定整个失效 ✗。
//   ⚠ 标签里只要有一个引用不存在，原版 TagLoader 就会**丢掉整个标签**（不是只忽略那一条）✗。
// 白名单来源：反编译 1.20.1 的 net/minecraft/world/damagesource/DamageTypes.java ——
//   里面 44 条 `ResourceKey<DamageType> X = ResourceKey.create(..., new ResourceLocation("id"))`
//   逐个抄下来（本仓库锁 1.20.1 ⇒ 这张表不会随版本漂移 ✓）。
const VANILLA_DAMAGE_TYPES = new Set([
  "arrow", "bad_respawn_point", "cactus", "cramming", "dragon_breath", "drown", "dry_out",
  "explosion", "fall", "falling_anvil", "falling_block", "falling_stalactite", "fireball",
  "fireworks", "fly_into_wall", "freeze", "generic", "generic_kill", "hot_floor", "in_fire",
  "in_wall", "indirect_magic", "lava", "lightning_bolt", "magic", "mob_attack",
  "mob_attack_no_aggro", "mob_projectile", "on_fire", "out_of_world", "outside_border",
  "player_attack", "player_explosion", "sonic_boom", "stalagmite", "starve", "sting",
  "sweet_berry_bush", "thorns", "thrown", "trident", "unattributed_fireball", "wither",
  "wither_skull"
]);

let files = [];
(function walk(d) {
  for (const e of fs.readdirSync(d, { withFileTypes: true })) {
    const p = path.join(d, e.name);
    if (e.isDirectory()) walk(p);
    else if (e.name.endsWith(".json")) files.push(p);
  }
})(root);

let bad = 0, skipped = 0;
let shaped = 0, oversized = 0, fluidBad = 0, tagMissing = 0, dtBad = 0, modifierAmountBad = 0;

for (const p of files) {
  const raw = fs.readFileSync(p, "utf8");
  const rel = p.replace(/\\/g, "/").replace(/^.*\/src\/main\/resources\//, "");

  let obj = null;
  try {
    obj = JSON.parse(raw);
  } catch (e) {
    if (/"variants"\s*:\s*\{\s*"/.test(raw)) { skipped++; continue; }   // 空键方块状态：合法
    bad++;
    console.log("  BAD  " + rel + "  ->  " + e.message);
    continue;
  }

  // Mantle SizedIngredient defaults amount_needed to 1. A count field is silently ignored.
  if (obj && obj.type === "tconstruct:modifier" && Array.isArray(obj.inputs)) {
    for (const input of obj.inputs) {
      if (!input || typeof input !== "object" || Array.isArray(input)) continue;
      const hasCount = Object.prototype.hasOwnProperty.call(input, "count");
      const amount = input.amount_needed;
      if (hasCount || (amount !== undefined && (!Number.isInteger(amount) || amount < 1))) {
        modifierAmountBad++;
        console.log("  BAD  " + rel + "  ->  强化配方材料数量应使用正整数 amount_needed，count 会被忽略");
      }
    }
  }

  // ---- 语义校验：有序合成必须能放进 3x3 ----
  // 判据取自原版 ShapedRecipe.patternFromJson 的 MAX_WIDTH / MAX_HEIGHT（默认 3）
  // 以及 canCraftInDimensions(3,3)。这里按“玩家能不能在 3x3 里合成”校验，
  // 而不是按“能不能加载” —— 两者在装了机械动力的整合包里会分叉。
  if (obj && obj.type === "minecraft:crafting_shaped" && Array.isArray(obj.pattern)) {
    shaped++;
    const rows = obj.pattern.length;
    const maxW = obj.pattern.reduce((m, s) => Math.max(m, String(s).length), 0);
    if (rows > 3 || maxW > 3) {
      oversized++;
      console.log("  BAD  " + rel + "  ->  有序合成 " + maxW + " 宽 x " + rows +
        " 行，放不进 3x3 工作台（原版会按 canCraftInDimensions(3,3) 过滤掉 ⇒ 永远合不出来）");
    }
  }
  // ---- 语义校验：流体成分必须写 fluid / tag，不能写 name ----
  // 2026-09-26 新增（§669）。起因：用户报「液态闪电的配方还是没加载成功」。
  // TConstruct/Mantle 的流体成分对象只认 "fluid"（流体 id）或 "tag"（流体标签），
  // 根本没有 "name" 这个字段 —— 写成 "name" ⇒ 配方解析失败、直接不加载 ✗。
  // ⚠ 这种错的隐蔽性极高：**原版/TConstruct 的日志里不会报"解析失败"**，
  //    只有装了 KubeJS 的整合包才会刷一条 "Falling back to vanilla" 的 WARN，
  //    而那条 WARN 里也看不出是字段名写错了 ✗ ⇒ 必须靠这条静态校验挡住。
  //
  // 判据来源（不是猜）：TConstruct 自带 2950 个配方里
  //    "fluid": { "name":  ... } 出现 0 次 ✗
  //    "fluid": { "fluid": ... } 出现 24 次 ✓
  //    "fluid": { "tag":   ... } 出现 642 次 ✓
  // 识别方式：任何**同时带 amount 与 name、且不带 fluid / tag** 的对象
  //   ⇒ 就是把 fluid 写成了 name（amount 是流体成分特有的字段，所以这个判据很稳）。
  //   我们仓库里 modifiers/extract/*.json 的 "name": "domains" 是**另一个字段**
  //   （词条名，没有冒号）⇒ 不会被这条规则误伤 ✓。
  (function scanFluid(node) {
    if (Array.isArray(node)) { for (const x of node) scanFluid(x); return; }
    if (!node || typeof node !== "object") return;
    if (node.amount !== undefined && node.name !== undefined
      && node.fluid === undefined && node.tag === undefined) {
      fluidBad++;
      console.log("  BAD  " + rel + "  ->  流体成分写成了 \"name\": " + JSON.stringify(node.name) +
        "（应写 \"fluid\" —— TConstruct 的流体成分只认 fluid/tag，写 name 的配方根本不会加载）");
    }
    for (const k of Object.keys(node)) scanFluid(node[k]);
  })(obj);

  // ---- 语义校验：引用自家标签时，标签必须真的存在 ----
  // 见文件开头 myTags 的说明（§670）。只认我们自己命名空间的 tag。
  if (rel.includes("/recipes/")) {
    (function scanTag(node) {
      if (Array.isArray(node)) { for (const x of node) scanTag(x); return; }
      if (!node || typeof node !== "object") return;
      const t = node.tag;
      if (typeof t === "string" && t.startsWith("tinkersnewlife:")
        && !myTags.has(t.substring("tinkersnewlife:".length))) {
        tagMissing++;
        console.log("  BAD  " + rel + "  ->  引用了不存在的自家标签 #" + t +
          "（找不到 data/tinkersnewlife/tags/<类型>/" + t.substring("tinkersnewlife:".length) +
          ".json ⇒ 这个成分永远匹配不上，配方等于废的，而且日志里不会报错）");
      }
      for (const k of Object.keys(node)) scanTag(node[k]);
    })(obj);
  }

  // ---- 语义校验：我们自己的 damage_type 标签里，minecraft:xxx 必须是真实存在的原版伤害类型 ----
  // 见文件开头 VANILLA_DAMAGE_TYPES 的说明（§672）。
  // ⚠ 标签里只要有一条引用不存在，原版 TagLoader 会**丢掉整个标签** ⇒ 影响面远大于那一条 ✗。
  if (rel.includes("/tags/damage_type/") && Array.isArray(obj.values)) {
    for (const v of obj.values) {
      const id = (typeof v === "string") ? v : (v && typeof v === "object" ? v.id : null);
      if (typeof id !== "string" || !id.startsWith("minecraft:")) continue;
      const name = id.substring("minecraft:".length);
      if (!VANILLA_DAMAGE_TYPES.has(name)) {
        dtBad++;
        console.log("  BAD  " + rel + "  ->  \"minecraft:" + name +
          "\" 不是 1.20.1 原版伤害类型（整个标签会因此加载失败 ⇒ 引用它的逻辑全部失效）");
      }
    }
  }
}

console.log("checked " + files.length + ", bad " + bad + ", skipped(empty-key blockstates) " + skipped +
  "; crafting_shaped " + shaped + " (超过 3x3 的 " + oversized + " 个)" +
  "; 流体成分写成 name 的 " + fluidBad + " 个" +
  "; 引用不存在的自家标签 " + tagMissing + " 个" + 
  "; 无效的原版伤害类型 " + dtBad + " 个" +
  "; 强化材料数量错误 " + modifierAmountBad + " 个");
// ⚠ 退出码必须把 oversized / fluidBad / tagMissing 也算进去：它们虽然没让 JSON 解析失败，
//   但确实都是"游戏里用不了"的真缺陷，必须挡住提交。
//   （2026-09-25 自查发现：最初只判 bad > 0 ⇒ 反向测试时它报了 BAD 却仍然 exit 0 ✗）
process.exit((bad > 0 || oversized > 0 || fluidBad > 0 || tagMissing > 0 || dtBad > 0 || modifierAmountBad > 0) ? 1 : 0);
