# 材料属性审计与改值表

在对应行的「要改成」列填 `字段=新值`，例如 `melee_attack=12；durability=1300`，然后告诉我按这份表修改。留空表示保留当前值。「默认 0」表示 JSON 省略该字段、匠魂取 0。表格记录的是部件原始属性。

## 审计结果

核对了 **43 个材料属性文件、305 个部件属性块**。所有文件都有同名材料定义。JSON 无重复键，数值类型、耐久范围、采掘等级及属性类型检查通过。

**5 处字段不会生效。** 匠魂 3.12.1.231 的 `tconstruct:repair_kit` 是无数值的部件支持标记，块内的 `durability` 被忽略。可将块写成 `{}` 保留部件支持。如果本意是调整实际修复量，可在最后一列写明目标数值和适用工具。

| 材料 | 材料 ID | 属性块 | 当前内容 | 要改成 |
| --- | --- | --- | --- | --- |
| 诅咒金属 | cursed_metal | repair_kit | `{"durability": 351}` |  |
| 黑暗金属 | dark_metal | repair_kit | `{"durability": 390}` |  |
| 神灵金 | divine_gold | repair_kit | `{"durability": 1900}` |  |
| 恶念星灵 | malicious_star_spirit | repair_kit | `{"durability": 1750}` |  |
| 虚空金属 | void_metal | repair_kit | `{"durability": 1550}` |  |

手柄有 3 处挖掘速度和 1 处近战伤害省略，五类镀层各有 6 处韧性和 6 处击退抗性省略，均使用默认 0。无数值部件的空对象、手柄及弓类允许的负修正均为合法数据。

## 按部件改值

### 工具头（`tconstruct:head`）

| 材料 | 材料 ID | Tier | 耐久 `durability` | 挖掘速度 `mining_speed` | 采掘等级 `mining_tier` | 近战攻击 `melee_attack` | 要改成 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 奥铁 | `arcane_iron` | 2 | 290 | 6.5 | minecraft:iron | 2.25 |  |
| 灰白之墨 | `ashen_ink` | 3 | 1100 | 10.0 | minecraft:netherite | 8.0 |  |
| 晶化龙骨 | `crystallized_dragonbone` | 4 | 750 | 5 | minecraft:diamond | 7.5 |  |
| 诅咒金属 | `cursed_metal` | 2 | 293 | 7.15 | minecraft:iron | 2.99 |  |
| 黑暗金属 | `dark_metal` | 2 | 390 | 9.1 | minecraft:iron | 3.25 |  |
| 神灵金 | `divine_gold` | 4 | 1900 | 10.0 | minecraft:netherite | 14.0 |  |
| 龙骨 | `dragonbone` | 1 | 300 | 10.0 | minecraft:iron | 8.0 |  |
| 龙炎钢 | `dragonsteel_fire` | 3 | 1500 | 8.0 | minecraft:netherite | 16.0 |  |
| 龙霜钢 | `dragonsteel_ice` | 3 | 1500 | 8.0 | minecraft:netherite | 16.0 |  |
| 龙霆钢 | `dragonsteel_lightning` | 3 | 1500 | 8.0 | minecraft:netherite | 16.0 |  |
| 悚域魂钢 | `dread_soulsteel` | 4 | 355 | 3 | minecraft:iron | 4 |  |
| 悚怖钢 | `dreadsteel` | 4 | 1750 | 10.0 | minecraft:netherite | 25.0 |  |
| 杜兰达尔 | `durandal` | 99 | 1750 | 10.0 | minecraft:netherite | 25.0 |  |
| 以太 | `etherium` | 4 | 1000 | 8 | minecraft:netherite | 5 |  |
| 格赫罗斯残骸 | `gheloth_remains` | 4 | 1000 | 10.0 | minecraft:netherite | 20.0 |  |
| 灵锭 | `ghost_ingot` | 3 | 350 | 4.5 | minecraft:iron | 5.0 |  |
| 哈斯塔恶念 | `hastur_malice` | 2 | 500 | 15.0 | minecraft:diamond | 12.0 |  |
| 魔金 | `magic_gold` | 4 | 1150 | 6.0 | minecraft:netherite | 3.25 |  |
| 恶念星灵 | `malicious_star_spirit` | 4 | 1750 | 9.0 | minecraft:netherite | 13.0 |  |
| 秘银 | `mithril` | 3 | 340 | 9.5 | minecraft:netherite | 3.1 |  |
| 恐蚁甲壳 | `myrmex_chitin` | 3 | 400 | 3.5 | minecraft:iron | 3 |  |
| 生命冲动 | `nicholas_blessing` | 3 | 950 | 5.0 | minecraft:netherite | 11.0 |  |
| 源钻合金 | `origin_alloy` | 4 | 1500 | 8.3 | minecraft:netherite | 14.25 |  |
| 仙灵银 | `pixie_silver` | 3 | 350 | 3 | minecraft:iron | 3.5 |  |
| 炽金 | `pyrium` | 3 | 980 | 8.6 | minecraft:diamond | 3.6 |  |
| 星辰钢 | `stellar_steel` | 3 | 750 | 5.6 | minecraft:netherite | 6.5 |  |
| 虚空金属 | `void_metal` | 4 | 1550 | 7.5 | minecraft:netherite | 7.0 |  |

### 手柄（`tconstruct:handle`）

| 材料 | 材料 ID | Tier | 耐久 `durability` | 挖掘速度 `mining_speed` | 近战伤害 `melee_damage` | 攻速 `melee_speed` | 要改成 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 奥铁 | `arcane_iron` | 2 | 0.12 | 0.0 | 0.01 | 0.0 |  |
| 灰白之墨 | `ashen_ink` | 3 | 0.5 | 0.5 | 0.5 | 0.5 |  |
| 晶化龙骨 | `crystallized_dragonbone` | 4 | 0.2 | 0 | 0.15 | -0.08 |  |
| 诅咒金属 | `cursed_metal` | 2 | 0.0975 | 0.0 | 0.0 | 0.026 |  |
| 黑暗金属 | `dark_metal` | 2 | 0.195 | 默认 0 | 默认 0 | 0.065 |  |
| 神灵金 | `divine_gold` | 4 | 0.3 | 默认 0 | 0.3 | 0.15 |  |
| 龙骨 | `dragonbone` | 1 | -0.05 | 0.2 | 0.5 | 0.1 |  |
| 龙炎钢 | `dragonsteel_fire` | 3 | 0.15 | 0.2 | 0.4 | 0.5 |  |
| 龙霜钢 | `dragonsteel_ice` | 3 | 0.15 | 0.2 | 0.4 | 0.5 |  |
| 龙霆钢 | `dragonsteel_lightning` | 3 | 0.15 | 0.2 | 0.4 | 0.5 |  |
| 悚域魂钢 | `dread_soulsteel` | 4 | 0.05 | 0 | 0.05 | 0.05 |  |
| 悚怖钢 | `dreadsteel` | 4 | 0.2 | 0.35 | 0.5 | 0.6 |  |
| 杜兰达尔 | `durandal` | 99 | 0.3 | 0.0 | 0.2 | 0.05 |  |
| 以太 | `etherium` | 4 | 0.15 | 0 | 0.2 | 0 |  |
| 无相冰 | `formless_ice` | 3 | -0.08 | 0.05 | 0.0 | 0.12 |  |
| 冰封骨头 | `frozen_bone` | 1 | -0.27 | 0.05 | 0.1 | 0.15 |  |
| 格赫罗斯残骸 | `gheloth_remains` | 4 | 0.5 | 0.1 | 0.5 | 1 |  |
| 灵锭 | `ghost_ingot` | 3 | 0.0 | 0.1 | 0.05 | 0.4 |  |
| 哈斯塔恶念 | `hastur_malice` | 2 | 0 | 0.5 | 0.2 | 1.5 |  |
| 圣灵 | `holy_spirit` | 3 | 0.12 | 0.02 | 0.03 | 0.05 |  |
| 魔金 | `magic_gold` | 4 | 0.09 | -0.08 | 0.18 | -0.04 |  |
| 恶念星灵 | `malicious_star_spirit` | 4 | 0.28 | 默认 0 | 0.28 | 0.14 |  |
| 秘银 | `mithril` | 3 | 0.03 | 0.05 | 0.02 | 0.08 |  |
| 恐蚁甲壳 | `myrmex_chitin` | 3 | -0.05 | 0 | 0 | 0.15 |  |
| 生命冲动 | `nicholas_blessing` | 3 | 1 | -0.1 | -0.2 | 0 |  |
| 源钻合金 | `origin_alloy` | 4 | 0.15 | 0.13 | 0.35 | 0.28 |  |
| 仙灵银 | `pixie_silver` | 3 | 0 | 0.15 | 0 | 0.15 |  |
| 炽金 | `pyrium` | 3 | 0.05 | 0.0 | 0.06 | 0.0 |  |
| 星辰钢 | `stellar_steel` | 3 | 0.1 | 0 | 0.2 | 0 |  |
| 虚空金属 | `void_metal` | 4 | 0.2 | 0.0 | 0.25 | 0.05 |  |

### 弓臂（`tconstruct:limb`）

| 材料 | 材料 ID | Tier | 耐久 `durability` | 拉弓速度 `draw_speed` | 射速 `velocity` | 精准 `accuracy` | 要改成 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 奥铁 | `arcane_iron` | 2 | 280 | -0.18 | 0.12 | 0.0 |  |
| 灰白之墨 | `ashen_ink` | 3 | 1100 | 0.5 | 0.5 | 0.1 |  |
| 晶化龙骨 | `crystallized_dragonbone` | 4 | 750 | -0.2 | 1.5 | -0.1 |  |
| 诅咒金属 | `cursed_metal` | 2 | 293 | -0.077 | 0.13 | 0.0 |  |
| 黑暗金属 | `dark_metal` | 2 | 390 | -0.115 | 0.195 | 0.065 |  |
| 神灵金 | `divine_gold` | 4 | 1900 | 0.25 | 1.0 | 0.3 |  |
| 龙骨 | `dragonbone` | 1 | 400 | 0.8 | 1.3 | 0.95 |  |
| 龙炎钢 | `dragonsteel_fire` | 3 | 1500 | -0.1 | 0.5 | -0.1 |  |
| 龙霜钢 | `dragonsteel_ice` | 3 | 1500 | -0.1 | 0.5 | -0.1 |  |
| 龙霆钢 | `dragonsteel_lightning` | 3 | 1500 | -0.1 | 0.5 | -0.1 |  |
| 悚域魂钢 | `dread_soulsteel` | 4 | 355 | 0.1 | 0.5 | -0.1 |  |
| 悚怖钢 | `dreadsteel` | 4 | 1750 | 0.2 | 1.0 | 0.15 |  |
| 以太 | `etherium` | 4 | 800 | 0.1 | 0.1 | 0.05 |  |
| 无相冰 | `formless_ice` | 3 | 210 | 0.1 | 0.05 | 0.15 |  |
| 格赫罗斯残骸 | `gheloth_remains` | 4 | 1000 | 1 | 1 | -0.2 |  |
| 灵锭 | `ghost_ingot` | 3 | 350 | 0.1 | 0.5 | 0.1 |  |
| 哈斯塔恶念 | `hastur_malice` | 2 | 500 | 1.5 | 1 | 0.5 |  |
| 魔金 | `magic_gold` | 4 | 1150 | -0.3 | 0.22 | 0.0 |  |
| 恶念星灵 | `malicious_star_spirit` | 4 | 1750 | 0.22 | 0.9 | 0.27 |  |
| 秘银 | `mithril` | 3 | 260 | 0.12 | 0.06 | 0.2 |  |
| 恐蚁甲壳 | `myrmex_chitin` | 3 | 400 | 0.2 | 0 | -0.1 |  |
| 生命冲动 | `nicholas_blessing` | 3 | 950 | 1.0 | 0.5 | 0.1 |  |
| 源钻合金 | `origin_alloy` | 4 | 1500 | -0.08 | 0.63 | 0.08 |  |
| 仙灵银 | `pixie_silver` | 3 | 350 | 0.1 | 1.5 | 0 |  |
| 炽金 | `pyrium` | 3 | 320 | -0.05 | 0.15 | -0.05 |  |
| 星辰钢 | `stellar_steel` | 3 | 750 | 0.15 | 1 | -0.1 |  |
| 虚空金属 | `void_metal` | 4 | 1550 | -0.05 | 0.6 | 0.15 |  |

### 弓把（`tconstruct:grip`）

| 材料 | 材料 ID | Tier | 耐久 `durability` | 精准 `accuracy` | 近战伤害 `melee_damage` | 要改成 |
| --- | --- | --- | --- | --- | --- | --- |
| 奥铁 | `arcane_iron` | 2 | 0.12 | 0.0 | 2.2 |  |
| 灰白之墨 | `ashen_ink` | 3 | 0.5 | 0.1 | 1 |  |
| 晶化龙骨 | `crystallized_dragonbone` | 4 | 0.2 | -0.1 | 5.5 |  |
| 诅咒金属 | `cursed_metal` | 2 | 0.0975 | 0.13 | 3.25 |  |
| 黑暗金属 | `dark_metal` | 2 | 0.195 | 0.13 | 3.25 |  |
| 神灵金 | `divine_gold` | 4 | 0.3 | 0.2 | 1.5 |  |
| 龙骨 | `dragonbone` | 1 | -0.1 | -0.05 | 1.3 |  |
| 龙炎钢 | `dragonsteel_fire` | 3 | 0.4 | 0.2 | 5 |  |
| 龙霜钢 | `dragonsteel_ice` | 3 | 0.4 | 0.2 | 5 |  |
| 龙霆钢 | `dragonsteel_lightning` | 3 | 0.4 | 0.2 | 5 |  |
| 悚域魂钢 | `dread_soulsteel` | 4 | 0.05 | -0.1 | 2.5 |  |
| 悚怖钢 | `dreadsteel` | 4 | -0.1 | 0.15 | 9 |  |
| 以太 | `etherium` | 4 | 0.1 | 0.05 | 0.0 |  |
| 格赫罗斯残骸 | `gheloth_remains` | 4 | 0.5 | -0.2 | 10 |  |
| 灵锭 | `ghost_ingot` | 3 | 0.0 | 0.1 | 2.5 |  |
| 哈斯塔恶念 | `hastur_malice` | 2 | 0.5 | 0.1 | 3.5 |  |
| 魔金 | `magic_gold` | 4 | 0.09 | -0.16 | 3.2 |  |
| 恶念星灵 | `malicious_star_spirit` | 4 | 0.28 | 0.18 | 1.4 |  |
| 秘银 | `mithril` | 3 | 0.03 | 0.15 | 2.6 |  |
| 恐蚁甲壳 | `myrmex_chitin` | 3 | -0.05 | -0.1 | 1.5 |  |
| 生命冲动 | `nicholas_blessing` | 3 | 1 | 0 | 1.0 |  |
| 源钻合金 | `origin_alloy` | 4 | 0.0 | -0.03 | 6.25 |  |
| 仙灵银 | `pixie_silver` | 3 | 0 | 0 | 2 |  |
| 炽金 | `pyrium` | 3 | 0.05 | -0.05 | 3.4 |  |
| 星辰钢 | `stellar_steel` | 3 | 0.1 | -0.1 | 5.5 |  |
| 虚空金属 | `void_metal` | 4 | 0.2 | 0.0 | 2.5 |  |

### 头骨（`tconstruct:skull`）

| 材料 | 材料 ID | Tier | 耐久 `durability` | 护甲 `armor` | 要改成 |
| --- | --- | --- | --- | --- | --- |
| 高头骨 | `tall_skull` | 1 | 220 | 1 |  |

### 头盔镀层（`tconstruct:plating_helmet`）

| 材料 | 材料 ID | Tier | 耐久 `durability` | 护甲 `armor` | 韧性 `toughness` | 击退抗性 `knockback_resistance` | 要改成 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 奥铁 | `arcane_iron` | 2 | 180 | 2.25 | 默认 0 | 默认 0 |  |
| 灰白之墨 | `ashen_ink` | 3 | 460 | 4 | 3 | 0.5 |  |
| 诅咒金属 | `cursed_metal` | 2 | 238 | 3.25 | 默认 0 | 默认 0 |  |
| 黑暗金属 | `dark_metal` | 2 | 260 | 3.9 | 默认 0 | 默认 0 |  |
| 死亡蠕虫甲壳 | `death_worm_chitin` | 2 | 165 | 3 | 1.5 | 0.05 |  |
| 神灵金 | `divine_gold` | 4 | 320 | 5.0 | 默认 0 | 默认 0 |  |
| 龙鳞 | `dragon_scales` | 3 | 396 | 5 | 2 | 0.1 |  |
| 龙炎钢 | `dragonsteel_fire` | 3 | 405 | 3 | 2 | 0.05 |  |
| 龙霜钢 | `dragonsteel_ice` | 3 | 405 | 3 | 2 | 0.05 |  |
| 龙霆钢 | `dragonsteel_lightning` | 3 | 405 | 3 | 2 | 0.05 |  |
| 悚域魂钢 | `dread_soulsteel` | 4 | 210 | 3 | 1.5 | 0.05 |  |
| 悚怖钢 | `dreadsteel` | 4 | 425 | 5 | 5 | 0.1 |  |
| 以太 | `etherium` | 4 | 1361 | 4 | 3 | 0.02 |  |
| 魔金 | `magic_gold` | 4 | 360 | 2.0 | 2.5 | 0.04 |  |
| 恶念星灵 | `malicious_star_spirit` | 4 | 300 | 4.5 | 默认 0 | 默认 0 |  |
| 恐蚁甲壳 | `myrmex_chitin` | 3 | 220 | 4 | 0 | 0.05 |  |
| 源钻合金 | `origin_alloy` | 4 | 405 | 3.5 | 4.0 | 0.08 |  |
| 仙灵银 | `pixie_silver` | 3 | 200 | 2 | 2 | 0.05 |  |
| 炽金 | `pyrium` | 3 | 300 | 3.5 | 默认 0 | 默认 0 |  |
| 海兽鳞片 | `sea_beast_scales` | 3 | 330 | 4 | 2.5 | 0.1 |  |
| 星辰钢 | `stellar_steel` | 3 | 560 | 3 | 1.5 | 0.1 |  |
| 食人妖质 | `troll_matter` | 2 | 220 | 3 | 1 | 0.05 |  |
| 虚空金属 | `void_metal` | 4 | 350 | 3.0 | 3.5 | 0.05 |  |

### 胸甲镀层（`tconstruct:plating_chestplate`）

| 材料 | 材料 ID | Tier | 耐久 `durability` | 护甲 `armor` | 韧性 `toughness` | 击退抗性 `knockback_resistance` | 要改成 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 奥铁 | `arcane_iron` | 2 | 265 | 5.5 | 默认 0 | 默认 0 |  |
| 灰白之墨 | `ashen_ink` | 3 | 560 | 7 | 3 | 0.5 |  |
| 诅咒金属 | `cursed_metal` | 2 | 345 | 7.15 | 默认 0 | 默认 0 |  |
| 黑暗金属 | `dark_metal` | 2 | 377 | 7.8 | 默认 0 | 默认 0 |  |
| 死亡蠕虫甲壳 | `death_worm_chitin` | 2 | 240 | 7 | 1.5 | 0.05 |  |
| 神灵金 | `divine_gold` | 4 | 460 | 10.0 | 默认 0 | 默认 0 |  |
| 龙鳞 | `dragon_scales` | 3 | 576 | 9 | 2 | 0.1 |  |
| 龙炎钢 | `dragonsteel_fire` | 3 | 580 | 8 | 2 | 0.05 |  |
| 龙霜钢 | `dragonsteel_ice` | 3 | 580 | 8 | 2 | 0.05 |  |
| 龙霆钢 | `dragonsteel_lightning` | 3 | 580 | 8 | 2 | 0.05 |  |
| 悚域魂钢 | `dread_soulsteel` | 4 | 325 | 8 | 1.5 | 0.05 |  |
| 悚怖钢 | `dreadsteel` | 4 | 600 | 10 | 5 | 0.1 |  |
| 以太 | `etherium` | 4 | 2723 | 9 | 6 | 0.02 |  |
| 魔金 | `magic_gold` | 4 | 530 | 6.5 | 2.5 | 0.04 |  |
| 恶念星灵 | `malicious_star_spirit` | 4 | 430 | 9.0 | 默认 0 | 默认 0 |  |
| 恐蚁甲壳 | `myrmex_chitin` | 3 | 320 | 8 | 0 | 0.05 |  |
| 源钻合金 | `origin_alloy` | 4 | 580 | 8.5 | 4.0 | 0.08 |  |
| 仙灵银 | `pixie_silver` | 3 | 305 | 6 | 2 | 0.05 |  |
| 炽金 | `pyrium` | 3 | 420 | 7.5 | 默认 0 | 默认 0 |  |
| 海兽鳞片 | `sea_beast_scales` | 3 | 480 | 7 | 2.5 | 0.1 |  |
| 星辰钢 | `stellar_steel` | 3 | 625 | 7 | 1.5 | 0.1 |  |
| 食人妖质 | `troll_matter` | 2 | 320 | 7 | 1 | 0.05 |  |
| 虚空金属 | `void_metal` | 4 | 500 | 8.0 | 3.5 | 0.05 |  |

### 护腿镀层（`tconstruct:plating_leggings`）

| 材料 | 材料 ID | Tier | 耐久 `durability` | 护甲 `armor` | 韧性 `toughness` | 击退抗性 `knockback_resistance` | 要改成 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 奥铁 | `arcane_iron` | 2 | 250 | 4.5 | 默认 0 | 默认 0 |  |
| 灰白之墨 | `ashen_ink` | 3 | 540 | 6 | 3 | 0.5 |  |
| 诅咒金属 | `cursed_metal` | 2 | 322 | 5.85 | 默认 0 | 默认 0 |  |
| 黑暗金属 | `dark_metal` | 2 | 351 | 6.5 | 默认 0 | 默认 0 |  |
| 死亡蠕虫甲壳 | `death_worm_chitin` | 2 | 225 | 5 | 1.5 | 0.05 |  |
| 神灵金 | `divine_gold` | 4 | 420 | 8.5 | 默认 0 | 默认 0 |  |
| 龙鳞 | `dragon_scales` | 3 | 540 | 7 | 2 | 0.1 |  |
| 龙炎钢 | `dragonsteel_fire` | 3 | 545 | 6 | 2 | 0.05 |  |
| 龙霜钢 | `dragonsteel_ice` | 3 | 545 | 6 | 2 | 0.05 |  |
| 龙霆钢 | `dragonsteel_lightning` | 3 | 545 | 6 | 2 | 0.05 |  |
| 悚域魂钢 | `dread_soulsteel` | 4 | 295 | 6 | 1.5 | 0.05 |  |
| 悚怖钢 | `dreadsteel` | 4 | 565 | 8 | 5 | 0.1 |  |
| 以太 | `etherium` | 4 | 2269 | 8 | 5 | 0.02 |  |
| 魔金 | `magic_gold` | 4 | 500 | 5.0 | 2.5 | 0.04 |  |
| 恶念星灵 | `malicious_star_spirit` | 4 | 390 | 7.5 | 默认 0 | 默认 0 |  |
| 恐蚁甲壳 | `myrmex_chitin` | 3 | 300 | 5 | 0 | 0.05 |  |
| 源钻合金 | `origin_alloy` | 4 | 545 | 6.5 | 4.0 | 0.08 |  |
| 仙灵银 | `pixie_silver` | 3 | 285 | 3 | 2 | 0.05 |  |
| 炽金 | `pyrium` | 3 | 380 | 6.0 | 默认 0 | 默认 0 |  |
| 海兽鳞片 | `sea_beast_scales` | 3 | 450 | 8 | 2.5 | 0.1 |  |
| 星辰钢 | `stellar_steel` | 3 | 620 | 6 | 1.5 | 0.1 |  |
| 食人妖质 | `troll_matter` | 2 | 300 | 5 | 1 | 0.05 |  |
| 虚空金属 | `void_metal` | 4 | 450 | 6.5 | 3.5 | 0.05 |  |

### 靴子镀层（`tconstruct:plating_boots`）

| 材料 | 材料 ID | Tier | 耐久 `durability` | 护甲 `armor` | 韧性 `toughness` | 击退抗性 `knockback_resistance` | 要改成 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 奥铁 | `arcane_iron` | 2 | 215 | 2.25 | 默认 0 | 默认 0 |  |
| 灰白之墨 | `ashen_ink` | 3 | 510 | 5 | 3 | 0.5 |  |
| 诅咒金属 | `cursed_metal` | 2 | 280 | 3.25 | 默认 0 | 默认 0 |  |
| 黑暗金属 | `dark_metal` | 2 | 306 | 3.9 | 默认 0 | 默认 0 |  |
| 死亡蠕虫甲壳 | `death_worm_chitin` | 2 | 195 | 2 | 1.5 | 0.05 |  |
| 神灵金 | `divine_gold` | 4 | 360 | 5.0 | 默认 0 | 默认 0 |  |
| 龙鳞 | `dragon_scales` | 3 | 468 | 5 | 2 | 0.1 |  |
| 龙炎钢 | `dragonsteel_fire` | 3 | 475 | 3 | 2 | 0.05 |  |
| 龙霜钢 | `dragonsteel_ice` | 3 | 475 | 3 | 2 | 0.05 |  |
| 龙霆钢 | `dragonsteel_lightning` | 3 | 475 | 3 | 2 | 0.05 |  |
| 悚域魂钢 | `dread_soulsteel` | 4 | 215 | 2 | 1.5 | 0.05 |  |
| 悚怖钢 | `dreadsteel` | 4 | 495 | 5 | 5 | 0.1 |  |
| 以太 | `etherium` | 4 | 907 | 3 | 2 | 0.02 |  |
| 魔金 | `magic_gold` | 4 | 430 | 2.0 | 2.5 | 0.04 |  |
| 恶念星灵 | `malicious_star_spirit` | 4 | 330 | 4.5 | 默认 0 | 默认 0 |  |
| 恐蚁甲壳 | `myrmex_chitin` | 3 | 260 | 3 | 0 | 0.05 |  |
| 源钻合金 | `origin_alloy` | 4 | 475 | 3.5 | 4.0 | 0.08 |  |
| 仙灵银 | `pixie_silver` | 3 | 210 | 2 | 2 | 0.05 |  |
| 炽金 | `pyrium` | 3 | 330 | 3.5 | 默认 0 | 默认 0 |  |
| 海兽鳞片 | `sea_beast_scales` | 3 | 390 | 4 | 2.5 | 0.1 |  |
| 星辰钢 | `stellar_steel` | 3 | 580 | 2 | 1.5 | 0.1 |  |
| 食人妖质 | `troll_matter` | 2 | 260 | 2 | 1 | 0.05 |  |
| 虚空金属 | `void_metal` | 4 | 400 | 3.0 | 3.5 | 0.05 |  |

### 盾牌镀层（`tconstruct:plating_shield`）

| 材料 | 材料 ID | Tier | 耐久 `durability` | 韧性 `toughness` | 击退抗性 `knockback_resistance` | 要改成 |
| --- | --- | --- | --- | --- | --- | --- |
| 奥铁 | `arcane_iron` | 2 | 300 | 默认 0 | 默认 0 |  |
| 灰白之墨 | `ashen_ink` | 3 | 600 | 3 | 0.5 |  |
| 诅咒金属 | `cursed_metal` | 2 | 384 | 默认 0 | 默认 0 |  |
| 黑暗金属 | `dark_metal` | 2 | 416 | 默认 0 | 默认 0 |  |
| 死亡蠕虫甲壳 | `death_worm_chitin` | 2 | 290 | 1.5 | 0.05 |  |
| 神灵金 | `divine_gold` | 4 | 520 | 默认 0 | 默认 0 |  |
| 龙鳞 | `dragon_scales` | 3 | 580 | 2 | 0.2 |  |
| 龙炎钢 | `dragonsteel_fire` | 3 | 800 | 2.0 | 0.05 |  |
| 龙霜钢 | `dragonsteel_ice` | 3 | 800 | 2.0 | 0.05 |  |
| 龙霆钢 | `dragonsteel_lightning` | 3 | 800 | 2.0 | 0.05 |  |
| 悚域魂钢 | `dread_soulsteel` | 4 | 300 | 1.5 | 0.1 |  |
| 悚怖钢 | `dreadsteel` | 4 | 820 | 5 | 0.1 |  |
| 以太 | `etherium` | 4 | 1200 | 3 | 0.02 |  |
| 魔金 | `magic_gold` | 4 | 600 | 2.5 | 0.04 |  |
| 恶念星灵 | `malicious_star_spirit` | 4 | 490 | 默认 0 | 默认 0 |  |
| 恐蚁甲壳 | `myrmex_chitin` | 3 | 350 | 0 | 0.1 |  |
| 源钻合金 | `origin_alloy` | 4 | 725 | 4.0 | 0.08 |  |
| 仙灵银 | `pixie_silver` | 3 | 300 | 2 | 0.1 |  |
| 炽金 | `pyrium` | 3 | 400 | 默认 0 | 默认 0 |  |
| 海兽鳞片 | `sea_beast_scales` | 3 | 500 | 5 | 0.1 |  |
| 星辰钢 | `stellar_steel` | 3 | 650 | 2 | 0.2 |  |
| 食人妖质 | `troll_matter` | 2 | 320 | 2 | 0.1 |  |
| 虚空金属 | `void_metal` | 4 | 560 | 3.5 | 0.05 |  |

## 无数值部件支持

| 材料 | 材料 ID | Tier | 当前支持 | 要增删的部件 |
| --- | --- | --- | --- | --- |
| 翼蚺翎羽 | `amphithere_feather` | 2 | `fletching` |  |
| 奥术布匹 | `arcane_cloth` | 1 | `binding`、`maille` |  |
| 奥铁 | `arcane_iron` | 2 | `maille` |  |
| 灰白之墨 | `ashen_ink` | 3 | `binding`、`maille` |  |
| 晶化龙骨 | `crystallized_dragonbone` | 4 | `binding` |  |
| 诅咒金属 | `cursed_metal` | 2 | `binding`、`maille`、`repair_kit` |  |
| 黑暗金属 | `dark_metal` | 2 | `binding`、`maille`、`repair_kit` |  |
| 死亡蠕虫甲壳 | `death_worm_chitin` | 2 | `maille`、`shield_core` |  |
| 死亡蠕虫长舌 | `deathworm_tongue` | 3 | `bowstring` |  |
| 神灵金 | `divine_gold` | 4 | `binding`、`maille`、`repair_kit` |  |
| 龙鳞 | `dragon_scales` | 3 | `maille`、`shield_core` |  |
| 龙骨 | `dragonbone` | 1 | `binding` |  |
| 龙炎钢 | `dragonsteel_fire` | 3 | `binding`、`maille` |  |
| 龙霜钢 | `dragonsteel_ice` | 3 | `binding`、`maille` |  |
| 龙霆钢 | `dragonsteel_lightning` | 3 | `binding`、`maille` |  |
| 悚域魂钢 | `dread_soulsteel` | 4 | `binding`、`maille`、`shield_core` |  |
| 悚怖钢 | `dreadsteel` | 4 | `binding`、`maille` |  |
| 杜兰达尔 | `durandal` | 99 | `binding` |  |
| 以太 | `etherium` | 4 | `binding`、`maille`、`shield_core` |  |
| 无相冰 | `formless_ice` | 3 | `binding` |  |
| 冰封骨头 | `frozen_bone` | 1 | `binding` |  |
| 格赫罗斯残骸 | `gheloth_remains` | 4 | `binding` |  |
| 灵锭 | `ghost_ingot` | 3 | `binding` |  |
| 哈斯塔恶念 | `hastur_malice` | 2 | `binding` |  |
| 疣猪皮 | `hogskin` | 1 | `binding`、`maille` |  |
| 圣灵 | `holy_spirit` | 3 | `arrow_shaft`、`binding`、`maille` |  |
| 九头蛇毒牙 | `hydra_fang` | 3 | `arrow_head` |  |
| 魔金 | `magic_gold` | 4 | `binding`、`maille` |  |
| 恶念星灵 | `malicious_star_spirit` | 4 | `binding`、`maille`、`repair_kit` |  |
| 秘银 | `mithril` | 3 | `binding` |  |
| 秘银织物 | `mithril_weave` | 2 | `binding`、`maille` |  |
| 恐蚁甲壳 | `myrmex_chitin` | 3 | `binding`、`maille`、`shield_core` |  |
| 生命冲动 | `nicholas_blessing` | 3 | `binding` |  |
| 源钻合金 | `origin_alloy` | 4 | `arrow_shaft`、`binding`、`maille` |  |
| 仙灵银 | `pixie_silver` | 3 | `binding`、`maille`、`shield_core` |  |
| 炽金 | `pyrium` | 3 | `maille` |  |
| 海兽鳞片 | `sea_beast_scales` | 3 | `maille`、`shield_core` |  |
| 海蟒长牙 | `sea_serpent_fang` | 2 | `arrow_head` |  |
| 星辰钢 | `stellar_steel` | 3 | `binding`、`maille`、`shield_core` |  |
| 青铜鹗羽 | `stymphalian_feather` | 2 | `fletching` |  |
| 食人妖质 | `troll_matter` | 2 | `maille`、`shield_core` |  |
| 虚空金属 | `void_metal` | 4 | `binding`、`maille`、`repair_kit` |  |

来源为仓库中的 `src/main/resources/data/tinkersnewlife/tinkering/materials/stats/` 及同目录下的 `definition/`。范围为仓库源码，未核对外部数据包覆盖或实机面板。
