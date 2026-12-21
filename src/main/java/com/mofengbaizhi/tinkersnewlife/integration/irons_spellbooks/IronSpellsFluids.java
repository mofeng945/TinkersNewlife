package com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.fluid.FluidRegistrar;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;

/**
 * 铁魔法（irons_spellbooks）联动流体组：<b>只有铁魔法在场时才注册</b>（整组同生共死）。
 *
 * <p>材料「<b>圣灵</b>」（{@code tinkersnewlife:holy_spirit}）的三支流体：
 * <ol>
 *   <li>{@link #PRIMORDIAL_FIRE_SOUL 原初受火遗魂} —— 熔炼铁魔法「神圣灵魂碎片」
 *       （{@code irons_spellbooks:divine_soulshard}），1 碎片 = 250 mb；</li>
 *   <li>{@link #MOLTEN_ARCANE_INGOT 熔融奥术锭} —— 熔炼铁魔法「奥术锭」
 *       （{@code irons_spellbooks:arcane_ingot}），1 锭 = 90 mb；</li>
 *   <li>{@link #HOLY_SPIRIT 神圣灵液} —— 上面两支按 <b>100 + 100 → 360 mb</b> 合金而成，
 *       即材料「圣灵」的原料（1 单位 = 90 mb）。</li>
 * </ol>
 *
 * <p>公共代码一律<b>按注册名</b>取用（{@code tinkersnewlife:holy_spirit_still}），不引用本类字段，
 * 避免未安装铁魔法时把联动类型连带解析出来。
 */
public final class IronSpellsFluids {

    private static final FluidRegistrar REG = new FluidRegistrar(TinkersNewlife.MOD_ID);

    private IronSpellsFluids() {
    }

    /** 原初受火遗魂（熔炼神圣灵魂碎片；250 mb/碎片） */
    public static final FluidRegistrar.FluidEntry PRIMORDIAL_FIRE_SOUL = REG.entry("primordial_fire_soul",
            1500, 3000, 1400, 0xFFFF6A1E,  // 余烬橙红
            FluidRegistrar.lavaProps(MapColor.COLOR_ORANGE));

    /** 熔融奥术锭（熔炼铁魔法奥术锭；90 mb/锭） */
    public static final FluidRegistrar.FluidEntry MOLTEN_ARCANE_INGOT = REG.entry("molten_arcane_ingot",
            2000, 7000, 1000, 0xFF5D65C4,  // 奥术紫蓝（照铁魔法奥术锭实测：均色 #888CCC）
            FluidRegistrar.lavaProps(MapColor.COLOR_BLUE));

    /** 神圣灵液（原初受火遗魂 + 熔融奥术锭 合金；材料「圣灵」的原料流体，1 单位 = 90 mb） */
    public static final FluidRegistrar.FluidEntry HOLY_SPIRIT = REG.entry("holy_spirit",
            1500, 2500, 1250, 0xFFFFF0BE,  // 圣金象牙白
            FluidRegistrar.lavaProps(MapColor.COLOR_YELLOW));

    /** 灼热之冰（材料「无相冰」的原料流体；熔炼永冻碎片 500mB/碎片、冰封手柄 150mB/个） */
    public static final FluidRegistrar.FluidEntry SCORCHING_ICE = REG.entry("scorching_ice",
            1200, 2000, 400, 0xFF7FD8F0,  // 苍冰蓝（冰里透热）
            FluidRegistrar.waterProps(MapColor.ICE));

    /**
     * 液态奥术（<b>独立流体</b>，不是"熔融奥术锭"）。
     *
     * <p>用途：材料「无相冰」的配方里，熔炼冰封手柄的**副产物**（150mb 灼热之冰 + 50mb 液态奥术）。
     * 铁魔法本身只有奥术源质/锭/符文这些**物品**，没有对应流体，所以这一支由本模组提供。
     */
    public static final FluidRegistrar.FluidEntry LIQUID_ARCANE = REG.entry("liquid_arcane",
            1500, 3000, 900, 0xFF8A6BFF,  // 奥术紫
            FluidRegistrar.waterProps(MapColor.COLOR_PURPLE));

    /** 流体灰烬（熔炼铁魔法「灰烬源质」cinder_essence 得到；材料「炽金」合金的原料之一） */
    public static final FluidRegistrar.FluidEntry CINDER_ASH = REG.entry("cinder_ash",
            1200, 2500, 900, 0xFF7A6E63,  // 暖灰
            FluidRegistrar.waterProps(MapColor.COLOR_GRAY));

    /** 熔融炽金（材料「炽金」的原料流体；熔炼炽金锭 或 流体灰烬+熔融金 合金） */
    public static final FluidRegistrar.FluidEntry MOLTEN_PYRIUM = REG.entry("molten_pyrium",
            2000, 8000, 1100, 0xFFFFAE3C,  // 炽金橙
            FluidRegistrar.lavaProps(MapColor.COLOR_ORANGE));

    /** 熔融秘银（材料「秘银」的原料流体；熔炼矿石 240mB / 粗秘银 120mB / 碎片 90mB / 锭 360mB） */
    public static final FluidRegistrar.FluidEntry MOLTEN_MITHRIL = REG.entry("molten_mithril",
            2000, 7000, 1500, 0xFFC9D6E8,  // 秘银银蓝
            FluidRegistrar.lavaProps(MapColor.COLOR_LIGHT_BLUE));

    /**
     * 魔金精华（材料「<b>魔金</b>」的原料流体）。
     *
     * <p>获取方式只有一条合金：<b>90 mB 熔融炽金 + 90 mB 熔融秘银 + 90 mB 熔融奥术锭 → 180 mB 魔金精华</b>
     * （也就是"三种联动材料的熔体合一"）✓，1 单位材料 = 90 mB ✓。
     */
    public static final FluidRegistrar.FluidEntry MAGIC_GOLD_ESSENCE = REG.entry("magic_gold_essence",
            2500, 9000, 1200, 0xFFDFA845,  // 紫影魔金
            FluidRegistrar.lavaProps(MapColor.COLOR_ORANGE));

    /**
     * 源流聚合物（材料「<b>源钻合金</b>」的原料流体，4 级材料的唯一来源）。
     *
     * <p>合金：<b>120 mB 液态奥术 + 120 mB 流体灰烬 + 90 mB 熔融钻石 + 90 mB 熔融残骸 → 180 mB 源流聚合物</b>
     * （四种熔体合一；钻石与残骸用匠魂自带的熔融流体 ✓）。1 单位材料 = 90 mB ✓。
     */
    public static final FluidRegistrar.FluidEntry ORIGIN_POLYMER = REG.entry("origin_polymer",
            3000, 9000, 1500, 0xFF7C74CF,  // 源光紫（紫 → 白）
            FluidRegistrar.lavaProps(MapColor.COLOR_PURPLE));

    /**
     * <b>液态闪电</b>（{@code liquid_lightning}）：「<b>雷电瓶</b>」的流体形态。
     *
     * <p>与雷电瓶（{@code irons_spellbooks:lightning_bottle}，"对闪电苦力怕使用玻璃瓶"得到）
     * 双向互转，<b>250 mB = 1 瓶</b>（与匠魂默认的"一瓶龙血 250 mB"同一规格）✓：
     * <pre>
     *   接取：玻璃瓶 + 250 mB 液态闪电 → 雷电瓶（mantle:fill_item / 浇筑台皆可）
     *   倒出：雷电瓶 → 250 mB 液态闪电 + 玻璃瓶（排液口 / 浇口）
     * </pre>
     * 两个方向严格 1:1 ✓ —— 既不会凭空多出瓶子，也不会把瓶子倒没 ✓，
     * 所以"玻璃瓶 ⇄ 液态闪电"本身就是一个自洽的闭环，不需要额外的产出源 ✓。
     *
     * <p>放在<b>铁魔法联动组</b>（与雷电瓶同生共死：没装铁魔法 → 这一支连同它的桶、
     * 液体方块、三条配方一起不注册/不加载 ✓）。
     */
    public static final FluidRegistrar.FluidEntry LIQUID_LIGHTNING = REG.entry("liquid_lightning",
            1400, 1800, 900, 0xFFF6D75A,  // 电光黄（靠近白色）
            FluidRegistrar.waterProps(MapColor.COLOR_YELLOW));

    /**
     * <b>液态圣光</b>（{@code liquid_holy_light}）：熔炼铁魔法「<b>神圣珍珠</b>」
     * （{@code irons_spellbooks:divine_pearl}）所得。
     *
     * <p>乳白色金属质感（贴图按项目口径取自匠魂本体 {@code molten/alloy/queens_slime} 改色，
     * 色带做成乳白 → 纯白）✓。用途：与「空白符文」浇筑成<b>神圣符文</b>
     * （1000 mB + 空白符文当消耗铸模 → `irons_spellbooks:holy_rune`）✓。
     */
    public static final FluidRegistrar.FluidEntry LIQUID_HOLY_LIGHT = REG.entry("liquid_holy_light",
            1800, 4000, 1200, 0xFFF2EDD6,  // 乳白（微暖）
            FluidRegistrar.lavaProps(MapColor.COLOR_YELLOW));

    /** 把本组四张注册表挂到模组总线（仅铁魔法在场时被调用） */
    public static void register(IEventBus bus) {
        REG.register(bus);
    }
}
