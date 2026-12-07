package com.mofengbaizhi.tinkersnewlife.content;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.item.*;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import slimeknights.tconstruct.library.materials.stats.MaterialStatsId;
import slimeknights.tconstruct.library.tools.part.ToolPartItem;

public class ModItems {

    // ============================================================
    //  注册表
    // ============================================================

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, TinkersNewlife.MOD_ID);

    // ============================================================
    //  ⭐ §1118r 联动物品的**条件注册表**（只在指定模组组合同时在场时才挂上总线 ✓）
    // ============================================================

    /**
     * ⭐ §1118r <b>邪灵辉锭</b>（用户口径 ✓）：「创建一个新的锭类物品，是**同时加载诡厄巫法和神秘遗物时
     * 才会注册**的联动物品，名字叫**邪灵辉锭**」✓
     *
     * <h2>为什么必须另开一张表 ✗（而不是塞进 {@link #ITEMS} ✓）</h2>
     * {@code ModItems.ITEMS} 是**无条件**挂到事件总线的 ✓ ⇒ 它里面的每个 supplier 都**一定**会被执行 ✗
     * ⇒ 做不到"两个模组不同时在场就不注册" ✓（{@code DeferredRegister} **本身不支持条件** ✗）。
     * ⇒ 做法 ✓：另开 {@link #LINKED_ITEMS} ✓，由 {@code TinkersNewlife} 在**判定通过后**才
     * {@code .register(modEventBus)} ✓ ⇒ 判定不通过时它**从未挂上总线** ✓
     * ⇒ 里面的 {@link RegistryObject} 永远是 empty ✓（`get()` 返回 null ✓ 不抛异常 ✓）。
     *
     * <h2>⚠ 使用约定（很重要 ✗）</h2>
     * 任何引用它的地方**必须先判 {@code isPresent()}** ✓ —— 本仓创造栏已有现成安全写法
     * {@code ModCreativeTabs#acceptItemIfPresent(output, "sinister_glow_ingot")} ✓
     * （内部走 {@code IntegrationLoader.item(...)} ✓ 未注册时返回 null 自动跳过 ✓）。
     */
    public static final DeferredRegister<Item> LINKED_ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, TinkersNewlife.MOD_ID);

    /**
     * <b>邪灵辉锭</b> ✓ —— 诡厄巫法（{@code goety}）＋ 神秘遗物（{@code enigmaticlegacy}）**同时在场**
     * 才会存在的联动物品 ✓（纯材料锭 ✓ 暂无配方 ✓）。
     *
     * <p>id ＝ {@code tinkersnewlife:sinister_glow_ingot} ✓
     * （{@code sinister} 对「邪」✓ {@code glow} 对「辉」✓ {@code ingot} 对「锭」✓ ——
     * 与诡厄巫法（goety ＝ 诡厄 ✓）的调性一致 ✓）。
     * <p>贴图是**5 帧竖排动画条** ✓ ＋ {@code .png.mcmeta} 里 {@code frametime: 4} ✓
     * ⇒ 5 × 4 ＝ <b>20 tick ＝ 1 秒**一个循环**</b> ✓（用户口径 ✓）。
     */
    public static final DeferredRegister<Item> ENIGMATIC_ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, TinkersNewlife.MOD_ID);
    public static final DeferredRegister<Item> IRON_SPELLBOOKS_ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, TinkersNewlife.MOD_ID);
    public static final RegistryObject<Item> ARTIFICE_MANUSCRIPT =
            IRON_SPELLBOOKS_ITEMS.register("artifice_manuscript",
                    () -> new com.mofengbaizhi.tinkersnewlife.content.unlock.ArtificeManuscriptItem(new Item.Properties()));

    public static final RegistryObject<Item> ARTIFICE_SLIME =
            ITEMS.register("artifice_slime", () -> new com.mofengbaizhi.tinkersnewlife.content.item.ArtificeSlimeItem(new Item.Properties()));

    public static final RegistryObject<Item> ARTIFICE_SLIME_SPAWN_EGG =
            ITEMS.register("artifice_slime_spawn_egg", () -> new net.minecraftforge.common.ForgeSpawnEggItem(
                    ModEntities.ARTIFICE_SLIME, 0x744536, 0xEF9C57, new Item.Properties()));

    public static final RegistryObject<Item> STELLAR_STEEL = ENIGMATIC_ITEMS.register("stellar_steel", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SINISTER_GLOW_INGOT =
            LINKED_ITEMS.register("sinister_glow_ingot",
                    () -> new Item(new Item.Properties()));

    // ============================================================
    //  基础材料
    // ============================================================

    // ---- 构筑术式：拟造蓝本（代理物品）----
    /**
     * 所有拟造物都用这一个物品 id：目标物品 + 它自己的 NBT 记在栈里，
     * Item API 全部转发给目标物品实例（见 {@link ConstructedBlueprintItem}）。
     * 这样任何配方/机器都认不出它 —— 一劳永逸地堵死"拟造物被加工成真材料"。
     */
    public static final RegistryObject<Item> CONSTRUCT_BLUEPRINT =
            ITEMS.register("construct_blueprint", () -> new ConstructedBlueprintItem(new Item.Properties(), false));

    /** 拟造蓝本·可食用变体（原版 {@code isEdible()} 是无参方法、转发不到，只能用另一个物品 id 区分） */
    public static final RegistryObject<Item> CONSTRUCT_BLUEPRINT_FOOD =
            ITEMS.register("construct_blueprint_food", () -> new ConstructedBlueprintItem(new Item.Properties(), true));

    /** 饰品·心（用户自定「心」槽专用 ✓ 不可卸下 ✓ 见 ConscienceHandler ✓） */
    public static final RegistryObject<com.mofengbaizhi.tinkersnewlife.content.item.ConscienceItem> CONSCIENCE =
            ITEMS.register("conscience", () -> new com.mofengbaizhi.tinkersnewlife.content.item.ConscienceItem(
                    new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC)));

    /**
     * 饰品·<b>星象仪</b>（{@code tinkersnewlife:planetarium}）—— 工具类饰品，装配于通用「饰品」槽（{@code charm}）。
     * <p>物品图标随<b>当日月相</b>变化（8 相 ⇒ 8 张图标 ✓ 走物品属性 + 模型 overrides ✓ 与「心」同款机制 ✓）；
     * 装配时在咒术 HUD 上额外显示一个<b>可独立拖动</b>的小块（今日月相 + 游戏内时间 ✓）。
     * <p>没有任何数值效果（用户口径：纯装饰 + 信息 ✓）。
     */
    public static final RegistryObject<com.mofengbaizhi.tinkersnewlife.content.item.PlanetariumItem> PLANETARIUM =
            ITEMS.register("planetarium", () -> new com.mofengbaizhi.tinkersnewlife.content.item.PlanetariumItem(
                    new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.RARE)));

    public static final RegistryObject<Item> GHELOTH_REMAINS =
            ITEMS.register("gheloth_remains", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> NICHOLAS_BLESSING =
            ITEMS.register("nicholas_blessing", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> YELLOW_KING_REMNANT =
            ITEMS.register("yellow_king_remnant", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> RLYEH_CALL =
            ITEMS.register("rlyeh_call", () -> new Item(new Item.Properties()
                    .food(new FoodProperties.Builder()
                            .nutrition(10)
                            .saturationMod(0.5f)
                            .alwaysEat()
                            .effect(() -> new MobEffectInstance(MobEffects.ABSORPTION, 1200, 9), 1.0f)
                            .build()
                    )
            ) {
                @Override public net.minecraft.world.item.ItemStack finishUsingItem(net.minecraft.world.item.ItemStack stack,
                        net.minecraft.world.level.Level level, net.minecraft.world.entity.LivingEntity eater) {
                    var result = super.finishUsingItem(stack, level, eater);
                    if (eater instanceof net.minecraft.server.level.ServerPlayer player)
                        com.mofengbaizhi.tinkersnewlife.worldgen.StarwellSummoning.afterEating(player);
                    return result;
                }
            });

    // §503 用户口径：**古神部件不可堆叠**（堆叠上限 1 ✓）—— 这类东西本该是"一件一件"的 ✗ 不该一组 64
    public static final RegistryObject<Item> ECHO_OF_THE_VOID =
            ITEMS.register("echo_of_the_void", () -> new Item(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> ASTRAL_ANCHOR =
            ITEMS.register("astral_anchor", () -> new Item(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> NEXUS_OF_SPACETIME =
            ITEMS.register("nexus_of_spacetime", () -> new Item(new Item.Properties().stacksTo(1)));   // §503 时空枢纽核心 = 1

    public static final RegistryObject<Item> YOG_SOTHOTH_GATE_KEY =
            ITEMS.register("yog_sothoth_gate_key", () -> new Item(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> NYARLATHOTEP_DESIRE =
            ITEMS.register("nyarlathotep_desire", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> DURANDAL_SHARD =
        ITEMS.register("durandal_shard", () -> new Item(new Item.Properties().stacksTo(64)));   // 用户没点名 ⇒ 保持原样（凋灵掉 1-2 个，堆叠有意义 ✓）

    // ============================================================
    //  矿石方块物品
    // ============================================================

    public static final RegistryObject<Item> DREAD_SOULSTEEL = ITEMS.register("dread_soulsteel", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> CRYSTALLIZED_DRAGONBONE = ITEMS.register("crystallized_dragonbone", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> PIXIE_SILVER = ITEMS.register("pixie_silver", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> TROLL_MIXTURE = ITEMS.register("troll_mixture", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> GHELOTH_ORE =
            ITEMS.register("gheloth_ore", () -> new BlockItem(ModBlocks.GHELOTH_ORE.get(), new Item.Properties()));

    // ============================================================
    //  匠魂部件
    // ============================================================

    /** 龙魂核心（驯龙杖部件） */
    public static final RegistryObject<DragonCoreItem> DRAGON_CORE =
            ITEMS.register("dragon_core", () -> new DragonCoreItem(new Item.Properties()));

    /** Plate shields normally cast their second material directly onto the core. Provide a real part for table assembly. */
    public static final RegistryObject<ToolPartItem> SHIELD_PLATING = ITEMS.register("shield_plating",
            () -> new ToolPartItem(new Item.Properties(), new MaterialStatsId(new ResourceLocation("tconstruct", "plating_shield"))));

    /** 龙魂核心铸模（金铸模） */
    public static final RegistryObject<Item> DRAGON_CORE_CAST =
            ITEMS.register("dragon_core_cast", () -> new Item(new Item.Properties().stacksTo(1)));

    /** 龙魂核心铸模（沙铸模） */
    public static final RegistryObject<Item> DRAGON_CORE_SAND_CAST =
            ITEMS.register("dragon_core_sand_cast", () -> new Item(new Item.Properties().stacksTo(1)));

    /** 龙魂核心铸模（红沙铸模） */
    public static final RegistryObject<Item> DRAGON_CORE_RED_SAND_CAST =
            ITEMS.register("dragon_core_red_sand_cast", () -> new Item(new Item.Properties().stacksTo(1)));




    /** 噤默手套·核心部件（头部统计） */
    public static final RegistryObject<ToolPartItem> SILENT_GLOVE_CORE =
            ITEMS.register("silent_glove_core",
                    () -> new ToolPartItem(new Item.Properties(),
                            new MaterialStatsId(new ResourceLocation("tconstruct", "head"))
                    )
            );

    /** 噤默手套·皮面部件（手柄统计） */
    public static final RegistryObject<ToolPartItem> SILENT_GLOVE_BINDING =
            ITEMS.register("silent_glove_binding",
                    () -> new ToolPartItem(new Item.Properties(),
                            new MaterialStatsId(new ResourceLocation("tconstruct", "handle"))
                    )
            );

    // 注：杜兰达尔剑已改为「古代工具」（tool_definitions 用 material_stats，不依赖部件），
    //     所以不再注册「杜兰达尔剑刃」这个 ToolPartItem（它只用于转化，不需要单独造出来）。

    /** 悠悠球轮（头部统计，悠悠球的主体部件） */
    public static final RegistryObject<ToolPartItem> YO_YO_WHEEL =
        ITEMS.register("yo_yo_wheel",
                () -> new ToolPartItem(new Item.Properties(),
                        new MaterialStatsId(new ResourceLocation("tconstruct", "head"))
                )
        );

    /** 悠悠球线轴（手柄统计，连接弓弦与轮子） */
    public static final RegistryObject<ToolPartItem> YO_YO_SPOOL =
        ITEMS.register("yo_yo_spool",
                () -> new ToolPartItem(new Item.Properties(),
                        new MaterialStatsId(new ResourceLocation("tconstruct", "handle"))
                )
        );

    // ==================== 巫师套装的两个专属部件 ====================
    /**
     * 巫师套装·法袍系带 与 魔术布料。
     *
     * <p>⭐ 为什么用自定义部件而不是匠魂的「坚韧套环 / 大板」：
     * 那两个部件走的是**工具统计**（`tough_binding`→binding、`large_plate`→head ✗），
     * 套装会因此显示"绑定结/头部"的**武器特性** ✗（用户实测）。
     * 这两个部件把统计挂在**盔甲统计 `tconstruct:maille`** 上 ✓ ⇒
     * 它们带来的只有该材料的 `maille` 统计（无护甲值 ✓）与其**护甲特性**（`perStat` ✓），
     * 于是五槽全都是盔甲口径、不再漏工具特性 ✓，同时"多两个槽位"的设计保留 ✓。
     *
     * <p>图标复用匠魂自带的部件底图（`tconstruct:material` 加载器会按材料自动着色 ✓，不用自绘 ✓）：
     * 法袍系带用 maille 底图、魔术布料用 tough_binding 底图，方便区分 ✓。
     */
    public static final RegistryObject<ToolPartItem> ROBE_LACE =
        ITEMS.register("robe_lace",
                () -> new ToolPartItem(new Item.Properties(),
                        new MaterialStatsId(new ResourceLocation("tconstruct", "maille"))
                )
        );

    /** 魔法布料：**普通物品**（无材质、不作为部件 ✓）—— 由丝绢浇铸哈斯塔恶念得到 ✓，仅用于合成 ✓ */
    public static final RegistryObject<Item> MAGIC_CLOTH =
        ITEMS.register("magic_cloth", () -> new Item(new Item.Properties()));

    /** 法袍系带铸模（金铸模） */
    public static final RegistryObject<Item> ROBE_LACE_CAST =
            ITEMS.register("robe_lace_cast", () -> new Item(new Item.Properties().stacksTo(1)));

    /** 法袍系带铸模（沙铸模） */
    public static final RegistryObject<Item> ROBE_LACE_SAND_CAST =
            ITEMS.register("robe_lace_sand_cast", () -> new Item(new Item.Properties().stacksTo(1)));

    /** 法袍系带铸模（红沙铸模） */
    public static final RegistryObject<Item> ROBE_LACE_RED_SAND_CAST =
            ITEMS.register("robe_lace_red_sand_cast", () -> new Item(new Item.Properties().stacksTo(1)));

    /** 悠悠球轮铸模（金铸模） */
    public static final RegistryObject<Item> YO_YO_WHEEL_CAST =
            ITEMS.register("yo_yo_wheel_cast", () -> new Item(new Item.Properties().stacksTo(1)));

    /** 悠悠球轮铸模（沙铸模） */
    public static final RegistryObject<Item> YO_YO_WHEEL_SAND_CAST =
            ITEMS.register("yo_yo_wheel_sand_cast", () -> new Item(new Item.Properties().stacksTo(1)));

    /** 悠悠球轮铸模（红沙铸模） */
    public static final RegistryObject<Item> YO_YO_WHEEL_RED_SAND_CAST =
            ITEMS.register("yo_yo_wheel_red_sand_cast", () -> new Item(new Item.Properties().stacksTo(1)));

    /** 悠悠球线轴铸模（金铸模） */
    public static final RegistryObject<Item> YO_YO_SPOOL_CAST =
            ITEMS.register("yo_yo_spool_cast", () -> new Item(new Item.Properties().stacksTo(1)));

    /** 悠悠球线轴铸模（沙铸模） */
    public static final RegistryObject<Item> YO_YO_SPOOL_SAND_CAST =
            ITEMS.register("yo_yo_spool_sand_cast", () -> new Item(new Item.Properties().stacksTo(1)));

    /** 悠悠球线轴铸模（红沙铸模） */
    public static final RegistryObject<Item> YO_YO_SPOOL_RED_SAND_CAST =
            ITEMS.register("yo_yo_spool_red_sand_cast", () -> new Item(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<ToolPartItem> SPELL_CORE =
        ITEMS.register("spell_core",
                () -> new ToolPartItem(
                        new Item.Properties(),
                        new MaterialStatsId(new ResourceLocation("tconstruct", "head"))
                )
        );

    public static final RegistryObject<Item> SPELL_CORE_CAST =
            ITEMS.register("spell_core_cast", () -> new Item(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> SPELL_CORE_SAND_CAST =
            ITEMS.register("spell_core_sand_cast", () -> new Item(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> SPELL_CORE_RED_SAND_CAST =
            ITEMS.register("spell_core_red_sand_cast", () -> new Item(new Item.Properties().stacksTo(1)));

    // ============================================================
    //  工具
    // ============================================================

    /** 驯龙杖 */
    public static final RegistryObject<DragonStaffItem> DRAGON_STAFF =
            ITEMS.register("dragon_staff",
                    () -> new DragonStaffItem(new Item.Properties().stacksTo(1))
            );

    /** 噤默手套 */
    public static final RegistryObject<SilentGloveItem> SILENT_GLOVE =
            ITEMS.register("silent_glove",
                    () -> new SilentGloveItem(new Item.Properties().stacksTo(1))
            );

    /** 唐横刀（§808 赞助武器·国风直刀；自带无等级词条「兵士佩刀」） */
    public static final RegistryObject<com.mofengbaizhi.tinkersnewlife.content.item.TangHengDaoItem> TANG_HENG_DAO =
            ITEMS.register("tang_heng_dao",
                    () -> new com.mofengbaizhi.tinkersnewlife.content.item.TangHengDaoItem(
                            new Item.Properties().stacksTo(1))
            );

    /** 长矛（§835 移植 MC 1.21.11《Mounts of Mayhem》原版长矛；右键长按＝冲锋） */
    public static final RegistryObject<com.mofengbaizhi.tinkersnewlife.content.item.SpearItem> SPEAR =
            ITEMS.register("spear",
                    () -> new com.mofengbaizhi.tinkersnewlife.content.item.SpearItem(
                            new Item.Properties().stacksTo(1))
            );





    /** 弹弓（§983）：远程武器，部件 = 两个弓臂 + 一个弓弦；右键拉弓，射背包里的石头/圆石 */
    /** §1047 鞭子（部件：坚韧手柄 + 大板 + 弓弦 ✓ 全是本体标准件 ⇒ 无新配方 ✓） */
    public static final RegistryObject<com.mofengbaizhi.tinkersnewlife.content.item.WhipItem> WHIP =
            ITEMS.register("whip",
                    () -> new com.mofengbaizhi.tinkersnewlife.content.item.WhipItem(
                            new Item.Properties().stacksTo(1))
            );

    public static final RegistryObject<com.mofengbaizhi.tinkersnewlife.content.item.SlingshotItem> SLINGSHOT =
            ITEMS.register("slingshot",
                    () -> new com.mofengbaizhi.tinkersnewlife.content.item.SlingshotItem(
                            new Item.Properties().stacksTo(1))
            );




    /** 西洋剑（§943 移植**匠魂2**的 Rapier：低伤高攻速 ＋ 穿甲 ＋ 右键后跳 ＋ 持有时禁副手盾牌） */
    public static final RegistryObject<com.mofengbaizhi.tinkersnewlife.content.item.RapierItem> RAPIER =
            ITEMS.register("rapier",
                    () -> new com.mofengbaizhi.tinkersnewlife.content.item.RapierItem(
                            new Item.Properties().stacksTo(1))
            );

    public static final RegistryObject<WarScytheItem> WAR_SCYTHE =
        ITEMS.register("war_scythe",
                () -> new WarScytheItem(
                        new Item.Properties().stacksTo(1),
                        2.0f,   // 攻击距离 +2 格
                        0.006f  // 每点 Fever 增加 0.006 攻击速度（100 Fever 时 +0.6）
                ));

    /** 模块化魔杖（联动形态：安装了诡厄巫法时构造为"真法杖"形态 GoetyStaffItem——实现 IWand、
     *  原生施法+冷却 HUD；未安装时构造普通 ModularStaffItem。物品 id/数据/模型完全一致，无硬依赖）。
     *  ⭐ 构造分叉统一走 {@link com.mofengbaizhi.tinkersnewlife.integration.IntegrationLoader#createModularStaff}：
     *  公共代码不引用任何诡厄类型，真法杖类只在诡厄在场时被加载。 */
        public static final RegistryObject<ModularStaffItem> MODULAR_STAFF =
                ITEMS.register("modular_staff", () ->
                        com.mofengbaizhi.tinkersnewlife.integration.IntegrationLoader
                                .createModularStaff(new Item.Properties().stacksTo(1)));

        public static final RegistryObject<Item> ANCIENT_CULTIVATION_PAGE = ITEMS.register("ancient_cultivation_page",
                () -> new com.mofengbaizhi.tinkersnewlife.content.item.AncientCultivationPageItem(new Item.Properties(),
                        com.mofengbaizhi.tinkersnewlife.content.unlock.FlyingSwordUnlock.Manual.FLYING_SWORD));
        public static final RegistryObject<Item> ANCIENT_WEAPON_MANUAL = ITEMS.register("ancient_weapon_manual",
                () -> new com.mofengbaizhi.tinkersnewlife.content.item.AncientCultivationPageItem(new Item.Properties(),
                        com.mofengbaizhi.tinkersnewlife.content.unlock.FlyingSwordUnlock.Manual.TANG_HENG_DAO));
        public static final RegistryObject<Item> ANCIENT_DRAGON_TAMING_MANUAL = ITEMS.register("ancient_dragon_taming_manual",
                () -> new com.mofengbaizhi.tinkersnewlife.content.item.AncientCultivationPageItem(new Item.Properties(),
                        com.mofengbaizhi.tinkersnewlife.content.unlock.FlyingSwordUnlock.Manual.DRAGON_STAFF));

        public static final RegistryObject<Item> ANCIENT_ASSASSINATION_MANUAL = ITEMS.register("ancient_assassination_manual",
                () -> new com.mofengbaizhi.tinkersnewlife.content.item.AncientCultivationPageItem(new Item.Properties(),
                        com.mofengbaizhi.tinkersnewlife.content.unlock.FlyingSwordUnlock.Manual.LONG_SHORT_BLADE));

        public static final RegistryObject<FlyingSwordItem> FLYING_SWORD =
        ITEMS.register("flying_sword",
                () -> new FlyingSwordItem(new Item.Properties().stacksTo(1))); // 耐久可自行调整

        public static final RegistryObject<DurandalSwordItem> DURANDAL_SWORD =
        ITEMS.register("durandal_sword",
                () -> new DurandalSwordItem(new Item.Properties()
                        .stacksTo(1)
                        .fireResistant()
                        .rarity(Rarity.EPIC)
                ));

        /** ⭐ §1124 长短刃（一件工具 ✓ 手持时主副手各一把 ✓ 按原版 F 交换主副手即可切换形态 ✓） */
        public static final RegistryObject<com.mofengbaizhi.tinkersnewlife.content.item.LongShortBladeItem> LONG_SHORT_BLADE =
        ITEMS.register("long_short_blade",
                () -> new com.mofengbaizhi.tinkersnewlife.content.item.LongShortBladeItem(
                        new Item.Properties().stacksTo(1)));

    /** 悠悠球 */
    public static final RegistryObject<YoYoItem> YO_YO =
        ITEMS.register("yo_yo",
                () -> new YoYoItem(new Item.Properties().stacksTo(1)));

    // ==================== 巫师套装（四件套 · 部件式） ====================
    /**
     * 巫师套装：{@code ModifiableArmorMaterial.create(id, 音效)} 会按 id 自动生成 4 个工具定义
     * （{@code wizard_armor_helmet / _chestplate / _leggings / _boots} ✓ 见 data/.../tool_definitions）。
     *
     * <p>每件是<b>部件式</b>：5 个材料槽 = 部位镶板 + 锁链基底 ×2 + 坚韧套环 + 大板 ✓
     * （用户指定的配方组合 ⇒ 可以用任意材料各自打造、混搭 ✓；护甲值来自"部位镶板"的
     * {@code tconstruct:plating_*} 统计 ✓，其余部件提供耐久与各自的材料特性 ✓）。
     *
     * <p>物品注册名用短名（{@code wizard_helmet}），与工具定义 id（{@code wizard_armor_helmet}）**不同名** ✓
     * —— 匠魂允许这样，但语言键两条都要写（见 lang ✓）。
     */
    public static final slimeknights.tconstruct.library.tools.definition.ModifiableArmorMaterial WIZARD_ARMOR =
            slimeknights.tconstruct.library.tools.definition.ModifiableArmorMaterial
                    .create(new ResourceLocation(TinkersNewlife.MOD_ID, "wizard_armor"),
                            net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER);

    public static final RegistryObject<com.mofengbaizhi.tinkersnewlife.content.item.WizardArmorItem> WIZARD_HELMET =
            ITEMS.register("wizard_helmet", () -> new com.mofengbaizhi.tinkersnewlife.content.item.WizardArmorItem(
                    WIZARD_ARMOR, net.minecraft.world.item.ArmorItem.Type.HELMET, new Item.Properties().stacksTo(1)));

    public static final RegistryObject<com.mofengbaizhi.tinkersnewlife.content.item.WizardArmorItem> WIZARD_CHESTPLATE =
            ITEMS.register("wizard_chestplate", () -> new com.mofengbaizhi.tinkersnewlife.content.item.WizardArmorItem(
                    WIZARD_ARMOR, net.minecraft.world.item.ArmorItem.Type.CHESTPLATE, new Item.Properties().stacksTo(1)));

    public static final RegistryObject<com.mofengbaizhi.tinkersnewlife.content.item.WizardArmorItem> WIZARD_LEGGINGS =
            ITEMS.register("wizard_leggings", () -> new com.mofengbaizhi.tinkersnewlife.content.item.WizardArmorItem(
                    WIZARD_ARMOR, net.minecraft.world.item.ArmorItem.Type.LEGGINGS, new Item.Properties().stacksTo(1)));

    public static final RegistryObject<com.mofengbaizhi.tinkersnewlife.content.item.WizardArmorItem> WIZARD_BOOTS =
            ITEMS.register("wizard_boots", () -> new com.mofengbaizhi.tinkersnewlife.content.item.WizardArmorItem(
                    WIZARD_ARMOR, net.minecraft.world.item.ArmorItem.Type.BOOTS, new Item.Properties().stacksTo(1)));

    /** 处刑人之剑（伏诛赐死领域发放的行刑武器：1 耐久 / 120 秒限时 / 命中目标即处决） */
    public static final RegistryObject<ExecutionSwordItem> EXECUTION_SWORD =
        ITEMS.register("execution_sword",
                () -> new ExecutionSwordItem(new Item.Properties()
                        .stacksTo(1)
                        .durability(1)
                        .rarity(net.minecraft.world.item.Rarity.UNCOMMON)));

    /** 咒力核心（模块化饰品，穿戴于咒力核心槽位） */
    public static final RegistryObject<CurseCoreItem> CURSE_CORE =
        ITEMS.register("curse_core",
                () -> new CurseCoreItem(new Item.Properties().stacksTo(1)));

    // ============================================================
    //  咒力核心部件
    // ============================================================

    /** 咒力核心部件（头部统计，咒力核心的唯一组成部件；由仪式直接构建，无需铸模/部件配方） */
    public static final RegistryObject<ToolPartItem> CURSE_CORE_PART =
            ITEMS.register("curse_core_part",
                    () -> new ToolPartItem(new Item.Properties(),
                            new MaterialStatsId(new ResourceLocation("tconstruct", "head"))
                    )
            );

    /**
     * 命灯指轮：戒指槽饰品。
     * 佩戴后佩戴者打出的伤害永远不会致死 —— 目标最终总会留下 1 点生命。
     */
    public static final RegistryObject<Item> LIFE_LAMP_RING =
            ITEMS.register("life_lamp_ring",
                    () -> new com.mofengbaizhi.tinkersnewlife.content.item.LifeLampRingItem());

    /**
     * 同心戒：戒指槽饰品，<b>永远成对</b>产出 —— 一次合成 / 一次购买得到的是<b>同一栈的两枚</b>
     * （共用同一个成对印记 NBT）。两名玩家各戴一枚时，共享彼此的咒力与术式
     * （服务端解析见 {@code content.curse.TwinRingLink}）。
     */
    /**
     * 工业开拓之证（§738）：charm（护符）槽饰品。
     * <p>蹲下右键 ⇒ <b>永久绑定当前维度</b> ✓；此后按<b>该维度</b>的物品 / 流体 / 能量产率
     * 给佩戴者加最大生命 / 移动速度 / 空手攻击 ✓（见 {@code content/curio/IndustrialPioneerHandler}）。
     */
    public static final RegistryObject<Item> INDUSTRIAL_PIONEER_CERTIFICATE =
            ITEMS.register("industrial_pioneer_certificate",
                    () -> new com.mofengbaizhi.tinkersnewlife.content.item.IndustrialPioneerCertificateItem());
    public static final RegistryObject<Item> RING_OF_ONE_MIND =
            ITEMS.register("ring_of_one_mind",
                    () -> new com.mofengbaizhi.tinkersnewlife.content.item.RingOfOneMindItem());

    /**
     * 双向认知阻碍面具：头饰（curios 头部槽）。
     * 向外：别人看不到你的名字、怪物锁定不到你、小地图雷达也显示不出你（靠隐身标记实现）；
     * 向内：你把**除玩家以外**的所有生物视为亡灵（咒具亡灵特攻 / 反转术式 / 咒灵操术回收都按亡灵算）。
     */
    public static final RegistryObject<Item> COGNITIVE_MASK =
            ITEMS.register("cognitive_mask",
                    () -> new com.mofengbaizhi.tinkersnewlife.content.item.CognitiveMaskItem());
    /** 火焰箭（手持蓄力）：灶·开蓄力时临时装备的视觉物品（动态纹理），不可获取/使用 */
    public static final RegistryObject<Item> FLAME_ARROW_ITEM =
            ITEMS.register("flame_arrow_item", FlameArrowItem::new);

    /**
     * 新生神秘学编年史（帕秋莉手册书物品）：材质完全由本模组控制（guide_book.json 模型 + item 纹理）
     *
     * <p>⚠⚠ <b>§1118q 这里以前是【真·硬依赖帕秋莉】</b> ✗ —— 用户口径：「**好像硬依赖帕秋莉了**」✓（说得对 ✓）。
     * 原代码无条件 {@code () -> new vazkii.patchouli.common.item.ItemModBook()} ✗：
     * 没装帕秋莉时这条 supplier 一执行就 {@code NoClassDefFoundError} ✗
     * ⇒ <b>整个模组加载失败</b> ✗（{@code mods.toml} 里写着 {@code mandatory=false} 也救不了 ✗ ——
     * 那是"声明层面"的可选 ✓，而这是"运行层面"的真类引用 ✗，两者都做到才叫真可选 ✓）。
     *
     * <p>⇒ 修法：<b>装了就用手册书 ✓ 没装就退回一个普通物品</b> ✓
     * （NBT 补写 {@code GuideBookFixHandler} ✓ 与成就判定 {@code AchievementHandler} ✓ 照旧可用 ✓）。
     * ⚠ 关键点 ✗：类引用写在<b>三元表达式的分支里</b> ✓ ⇒ JVM <b>按需解析</b> ✓
     * ⇒ 帕秋莉不在场时那条分支永不执行 ⇒ 该类<b>永远不会被加载</b> ✓
     * （这正是本仓 {@code integration/**} 一直强调的"用 isLoaded 闸门 ＋ 分支挡住类加载" ✓）。
     */
    private static final class PatchouliGuideFactory {
        private static Item create() { return new vazkii.patchouli.common.item.ItemModBook(); }
    }

    public static final RegistryObject<Item> GUIDE_BOOK =
            ITEMS.register("guide_book", () -> com.mofengbaizhi.tinkersnewlife.integration.IntegrationLoader
                    .isPatchouli()
                    ? PatchouliGuideFactory.create()
                    : new Item(new Item.Properties().stacksTo(1)));

    /**
     * §910 <b>帕秋莉的百宝书</b>（用户口径 ✓）：吞噬帕秋莉的书（判据 = NBT {@code patchouli:book} ✓
     * 本仓既有口径 ✓ 任何模组的帕秋莉书都认 ✓）⇒ 之后一本里查阅全部 ✓。
     * <ul>
     *   <li>物品栏里**手拖着**它右键一本书 ⇒ 吞噬（客户端识别手势 + 发包，服务端校验后写 NBT ✓）；</li>
     *   <li>手持**右键** ⇒ 打开自己的界面，按书归类列出已吞噬的书 ✓，点一条直接翻那本 ✓。</li>
     * </ul>
     * {@code stacksTo(1)}：它自己带状态（吞噬清单）✓ 不能叠 ✗。
     */
    public static final RegistryObject<Item> PATCHOULI_COMPENDIUM =
            ITEMS.register("patchouli_compendium",
                    () -> new com.mofengbaizhi.tinkersnewlife.content.item.CompendiumItem(
                            new Item.Properties().stacksTo(1)));

    /** 结界碎片：领域被破坏时 1/1000 概率掉落（[domains] fragment_drop_denominator）；消耗咒力时优先消耗（1 碎片 = 25 咒力） */
    public static final RegistryObject<Item> BOUNDARY_FRAGMENT =
            ITEMS.register("boundary_fragment", () -> new Item(new Item.Properties().stacksTo(60)));

    /** 天逆鉾（咒具）：基础伤害 24，亡灵特攻 +6，无限耐久；右键领域结界方块破坏领域，无视无下限 */
    public static final RegistryObject<Item> TIAN_NI_HUO =
            ITEMS.register("tian_ni_huo", () -> new TianNiHuoItem(new Item.Properties()
                    .stacksTo(1)
                    .fireResistant()));

    /** 游云（咒具）：基础伤害 10，攻速 2，每击破甲+固定增伤120%，亡灵+10%，额外击退；不突破无下限 */
    public static final RegistryObject<Item> YOU_YUN =
            ITEMS.register("you_yun", () -> new YouYunItem(new Item.Properties()
                    .stacksTo(1)
                    .fireResistant()));

    /** 狱门疆（空闲形态）：放置后 5×5 范围停留超 5s 的生物被拖入狱门疆维度 */
    public static final RegistryObject<Item> GOURD_JAIL =
            ITEMS.register("gourd_jail", () -> new com.mofengbaizhi.tinkersnewlife.content.gourd.GourdJailItem(
                    new Item.Properties().stacksTo(1), false));

    /** 狱门疆（已封印形态）：携带被封印实体与球笼坐标 */
    public static final RegistryObject<Item> GOURD_JAIL_SEALED =
            ITEMS.register("gourd_jail_sealed", () -> new com.mofengbaizhi.tinkersnewlife.content.gourd.GourdJailItem(
                    new Item.Properties().stacksTo(1), true));

    /** 墨默（武器商人）刷怪蛋 */
    /** TNL877 星陨悲叹（★Boss 武器 ✓） */
    public static final RegistryObject<Item> STARFALL_LAMENT =
            ITEMS.register("starfall_lament",
                    () -> new com.mofengbaizhi.tinkersnewlife.content.item.StarfallLamentItem());
    // TNL1023 ★★ 用户：★恒正秩器 Aeonian Order ✓
    public static final RegistryObject<Item> AEONIAN_ORDER =
            ITEMS.register("aeonian_order", () -> new com.mofengbaizhi.tinkersnewlife.content.item.AeonianOrderItem());

    public static final RegistryObject<Item> MOMO_SPAWN_EGG =
            ITEMS.register("momo_spawn_egg", () -> new net.minecraftforge.common.ForgeSpawnEggItem(
                    ModEntities.MOMO_MERCHANT, 0x2F2A4A, 0xC9A6D9, new Item.Properties()));

    /** TNL854 Boss「克图露·墨默」刷怪蛋（★黑白配色 ✓） */
    public static final RegistryObject<Item> KTULU_MOMO_SPAWN_EGG =
            ITEMS.register("ktulu_momo_spawn_egg", () -> new net.minecraftforge.common.ForgeSpawnEggItem(
                    ModEntities.KTULU_MOMO, 0x141414, 0xE8E8E8, new Item.Properties()));

    /** 古代咒术残卷：战利品箱随机开出，右击学习咒言词条（不消耗） */
    public static final RegistryObject<Item> ANCIENT_CURSED_SCROLL =
            ITEMS.register("ancient_cursed_scroll",
                    () -> new com.mofengbaizhi.tinkersnewlife.content.item.AncientCursedScrollItem());

    /**
     * 封呪瓶：咒力容器饰品（curios 通用「饰品」槽）。
     * 佩戴时咒力优先存入瓶中（上限 5000），死亡不丢；可作为流体容器接取熔炉里的「咒力残秽」
     * （1 mb = 10 咒力，古代咒术残卷熔炼每份得 1 mb）。
     */
    public static final RegistryObject<Item> CURSE_BOTTLE =
            ITEMS.register("curse_bottle",
                    () -> new com.mofengbaizhi.tinkersnewlife.content.item.CurseBottleItem());

    /**
     * 呪蔵（方块物品）：放置后绑定放置者，容量 10 万咒力；回收时把咒力带回物品 NBT。
     */
    public static final RegistryObject<Item> CURSE_VAULT =
            ITEMS.register("curse_vault",
                    () -> new com.mofengbaizhi.tinkersnewlife.content.item.CurseVaultItem(ModBlocks.CURSE_VAULT.get()));

    // ============================================================
    //  铁魔法联动材料的"物品形态"（浇铸回环的另一半）
    // ============================================================

    /**
     * 魔金锭：材料「魔金」的物品形态。
     *
     * <p>魔金精华是<b>纯合金流体</b>（90 熔融炽金 + 90 熔融秘银 + 90 熔融奥术锭 → 180 mB），
     * 本身没有熔炼源 —— 所以这里给它一个锭，让流体和物品能互相转换 ✓：
     * <pre>
     *   浇筑：90 mB 魔金精华 + 锭铸模 → 魔金锭
     *   熔炼：魔金锭 → 90 mB 魔金精华
     * </pre>
     * 两侧都是 90 mB = 1 单位 ✓ 严格 1:1，不会凭空生出材料 ✓。
     */
    public static final RegistryObject<Item> MAGIC_GOLD_INGOT =
            ITEMS.register("magic_gold_ingot", () -> new Item(new Item.Properties()));

    /**
     * 圣灵锭：材料「圣灵」的物品形态（同样是纯合金流体，理由同魔金锭）✓。
     * <pre>
     *   浇筑：90 mB 神圣灵液 + 锭铸模 → 圣灵锭
     *   熔炼：圣灵锭 → 90 mB 神圣灵液
     * </pre>
     */
    public static final RegistryObject<Item> HOLY_SPIRIT_INGOT =
            ITEMS.register("holy_spirit_ingot", () -> new Item(new Item.Properties()));

    /**
     * 源钻合金锭：材料「<b>源钻合金</b>」（T4）的物品形态，同样是纯合金流体，理由同魔金锭 ✓。
     *
     * <p>源流聚合物只有一条来源（合金 120 液态奥术 + 120 流体灰烬 + 90 熔融钻石 + 90 熔融残骸
     * → 180 mB），而「源钻合金」这个材料 {@code craftable: false}（没有锭/宝石这类物品形态），
     * 于是它既<b>没有反浇筑</b>也没有<b>回熔</b> —— 整个材料是条单行道 ✗。
     * 这里给它一个锭，把两侧补齐 ✓：
     * <pre>
     *   浇筑：90 mB 源流聚合物 + 锭铸模 → 源钻合金锭
     *   熔炼：源钻合金锭 → 90 mB 源流聚合物
     * </pre>
     * 两侧都是 90 mB = 1 单位 ✓ 严格 1:1，不会凭空生出材料 ✓
     * （合金本身是 420 mB 进 / 180 mB 出，净亏损，所以这条回环不可能被用来刷材料 ✓）。
     */
    public static final RegistryObject<Item> ORIGIN_ALLOY_INGOT =
            ITEMS.register("origin_alloy_ingot", () -> new Item(new Item.Properties()));

    // ============================================================
    //  纯合金材料的「粒」与「储存块」
    //  与上面三个锭配对：原版"9 粒 ↔ 1 锭 ↔ 9 锭 ↔ 1 块"的常规口径 ✓
    //  方块本体在 ModBlocks、物品（BlockItem）在这里 ✓
    // ============================================================

    /** 魔金粒 */
    public static final RegistryObject<Item> MAGIC_GOLD_NUGGET =
            ITEMS.register("magic_gold_nugget", () -> new Item(new Item.Properties()));

    /** 圣灵粒 */
    public static final RegistryObject<Item> HOLY_SPIRIT_NUGGET =
            ITEMS.register("holy_spirit_nugget", () -> new Item(new Item.Properties()));

    /** 源钻合金粒 */
    public static final RegistryObject<Item> ORIGIN_ALLOY_NUGGET =
            ITEMS.register("origin_alloy_nugget", () -> new Item(new Item.Properties()));

    /** 魔金块（BlockItem；注册名 _storage_block，见 ModBlocks 的说明） */
    public static final RegistryObject<Item> MAGIC_GOLD_BLOCK =
            ITEMS.register("magic_gold_storage_block",
                    () -> new BlockItem(ModBlocks.MAGIC_GOLD_BLOCK.get(), new Item.Properties()));

    /** 圣灵块（BlockItem；注册名 _storage_block，见 ModBlocks 的说明） */
    public static final RegistryObject<Item> HOLY_SPIRIT_BLOCK =
            ITEMS.register("holy_spirit_storage_block",
                    () -> new BlockItem(ModBlocks.HOLY_SPIRIT_BLOCK.get(), new Item.Properties()));

    /** 源钻合金块（BlockItem；注册名 _storage_block，见 ModBlocks 的说明） */
    public static final RegistryObject<Item> ORIGIN_ALLOY_BLOCK =
            ITEMS.register("origin_alloy_storage_block",
                    () -> new BlockItem(ModBlocks.ORIGIN_ALLOY_BLOCK.get(), new Item.Properties()));

    // ============================================================
    //  古老者水晶（§519 P1）
    //  矿石本体在 ModBlocks.ELDER_CRYSTAL_ORE，这里只登记它的 BlockItem；
    //  水晶物品/水晶方块物品都是自定义 Item（NBT 存 EE ✓ 见 content/energy/ElderCrystalStorage）
    // ============================================================

    /**
     * 古老者水晶：以 NBT 存 EE（容量 1000），放副手/饰品可为施法供能，身上带着会受寒冷反噬。
     * <p>矿石采掘产出（1 个 / 时运加成），自带 500 EE（见战利品表的 {@code set_nbt} ✓）。
     */
    public static final RegistryObject<Item> ELDER_CRYSTAL =
            ITEMS.register("elder_crystal",
                    () -> new com.mofengbaizhi.tinkersnewlife.content.item.ElderCrystalItem());

    /** 古老者水晶方块（BlockItem；容量 4000 EE，EE 存在 BlockEntityTag.EE ✓ 挖掉带走 ✓） */
    public static final RegistryObject<Item> ELDER_CRYSTAL_BLOCK =
            ITEMS.register("elder_crystal_block",
                    () -> new com.mofengbaizhi.tinkersnewlife.content.item.ElderCrystalBlockItem(
                            (com.mofengbaizhi.tinkersnewlife.content.block.ElderCrystalBlock)
                                    ModBlocks.ELDER_CRYSTAL_BLOCK.get()));

    /** 古老者水晶矿石（BlockItem） */
    public static final RegistryObject<Item> ELDER_CRYSTAL_ORE =
            ITEMS.register("elder_crystal_ore",
                    () -> new BlockItem(ModBlocks.ELDER_CRYSTAL_ORE.get(), new Item.Properties()));

    // ============================================================
    //  §660 伟大白色空间
    // ============================================================

    /**
     * <b>维度通行证</b>：一次性开门钥匙（只能堆叠 1 个，用后消耗）。
     * <p>在主世界等维度右键方块 ⇒ 直接在方块上方开一扇通往伟大白色空间的永久门；
     * 在伟大白色空间里右键方块 ⇒ 弹 GUI 选维度 + 填 xyz 再开门。
     * <p>配方见 {@code data/tinkersnewlife/recipes/curse_craft/dimension_pass.json}
     * （咒力合成仪式：古老者水晶为核心 + 4 种旧日材料，咒力 30000）。
     */
    public static final RegistryObject<Item> DIMENSION_PASS =
            ITEMS.register("dimension_pass",
                    () -> new DimensionPassItem());

    // ============================================================
    //  魔力台座（§523）：水晶唯一的充电方式
    // ============================================================

    /** 魔力台座（BlockItem；tooltip 里的速率/阈值直接读 ModConfig ✓ 见 ElderManaPedestalItem） */
    public static final RegistryObject<Item> ELDER_MANA_PEDESTAL =
            ITEMS.register("elder_mana_pedestal",
                    () -> new com.mofengbaizhi.tinkersnewlife.content.item.ElderManaPedestalItem(
                            ModBlocks.ELDER_MANA_PEDESTAL.get()));

    // ============================================================
    //  §557 EE 网络（抽取方块 + 万用能量转化器）
    // ============================================================

    /** EE 抽取方块（BlockItem；tooltip 只写"抽谁/推给谁 + 实时速率"✓ 见 EeExtractorItem） */
    public static final RegistryObject<Item> EE_EXTRACTOR =
            ITEMS.register("ee_extractor",
                    () -> new com.mofengbaizhi.tinkersnewlife.content.item.EeExtractorItem(
                            ModBlocks.EE_EXTRACTOR.get()));

    /** 万用能量转化器（BlockItem；tooltip 只写"输入/输出/单向 + 实时速率"✓ 见 EnergyConverterItem） */
    public static final RegistryObject<Item> ENERGY_CONVERTER =
            ITEMS.register("energy_converter",
                    () -> new com.mofengbaizhi.tinkersnewlife.content.item.EnergyConverterItem(
                            // §561：现在**只有一个**转化器方块常量 ✓（选哪一支的判断收在
                            // EnergyConverterModBridges#createBlock 里 ✓）⇒ 直接用它即可 ✓
                            //（§559 那时有"普通/Create 两个常量 + energyConverterBlock() 二选一"✗
                            //  那套写法已经被 §561 的 duplicate-registration 崩溃证明是错的 ✗ 已删 ✓）
                            ModBlocks.ENERGY_CONVERTER.get()));

    // ============================================================
    //  §1096 唱片「墨封白织的唱片」（桌面的 doll_music.ogg ✓）
    // ============================================================

    /**
     * 唱片音轨长度（tick ✓）—— <b>不是瞎估的</b> ✓：
     * ogg 末页 granule position = {@code 2482560}，采样率 {@code 44100 Hz}（单声道 ✓）
     * ⇒ 时长 {@code 2482560 / 44100 = 56.294 秒} ⇒ {@code 56.294 × 20 = 1125.9 ≈ 1126 tick} ✓。
     * <p>原版唱片机就是靠这个值决定什么时候停（{@code tickCount >= recordStartedTick + length + 20} ✓
     * 见 {@code JukeboxBlockEntity#shouldRecordStopPlaying} ✓）—— 给大了会"音乐放完了还在转"✗，
     * 给小了会提前停 ✗ ⇒ 所以用解析出来的真实时长 ✓。
     */
    public static final int MUSIC_DISC_DOLL_MUSIC_LENGTH_TICKS = 1126;

    /**
     * <b>墨封白织的唱片</b>（{@code tinkersnewlife:music_disc_doll_music}）✓
     * —— 音频 {@code assets/tinkersnewlife/sounds/music/doll_music.ogg}（用户提供的桌面文件逐字节复制 ✓），
     * 声音事件 {@code tinkersnewlife:music_doll}（见 {@link ModSounds#MUSIC_DOLL} ✓）。
     *
     * <h2>1.20.1 的构造器签名（以反编译源码 + 编译器为准 ✓）</h2>
     * 原版那个是 {@code RecordItem(int, SoundEvent, Item.Properties, int)} ✗ 已 {@code @Deprecated}，
     * 且它在构造期就把 {@code SoundEvent} 塞进 {@code BY_NAME} 映射 ⇒ 注册顺序/时机一不对就崩 ✗；
     * <b>Forge 版</b>收的是 {@code Supplier<SoundEvent>} ✓
     *   {@code RecordItem(int comparatorValue, Supplier<SoundEvent> soundSupplier, Item.Properties builder, int lengthInTicks)} ✓
     * —— 这里传 {@code RegistryObject<SoundEvent>}（它本身就是 {@code Supplier} ✓）⇒ 延迟取值 ✓ 安全 ✓。
     * <p>⚠ 第 4 个参数在 <b>Forge 版里就是 tick</b> ✓（原版那个废弃构造器自己会 {@code ×20}，两者口径不同 ✗
     * 千万别照原版写法再乘一次 20 ✗）。
     *
     * <h2>比较器强度</h2>
     * 取 <b>9</b> ✓（原版唱片在 1~15 之间按"长短/稀有度"排，9 属于中上 ✓ 纯装饰性数值 ✓）。
     *
     * <h2>⚠ 必须进 {@code minecraft:music_discs} 物品标签</h2>
     * 原版唱片机塞唱片时会查这个标签 ✗ 不在里面就**塞不进去**（而且 {@code RecordItem#useOn}
     * 照样把你手里的唱片 {@code shrink(1)} 吃掉 ✗ ⇒ 唱片直接消失 ✗）
     * ⇒ 已加 {@code data/minecraft/tags/items/music_discs.json}（{@code replace:false} ✓ 不动原版 ✓）。
     */
    public static final RegistryObject<Item> MUSIC_DISC_DOLL_MUSIC =
            ITEMS.register("music_disc_doll_music",
                    () -> new net.minecraft.world.item.RecordItem(
                            9,                                        // 比较器强度（1~15 ✓）
                            ModSounds.MUSIC_DOLL,                     // Forge 版：Supplier<SoundEvent> ✓
                            new Item.Properties().stacksTo(1).rarity(Rarity.RARE),
                            MUSIC_DISC_DOLL_MUSIC_LENGTH_TICKS));
    /** ⭐ §1241 新唱片音轨长度（tick ✓）—— 同款"解析 ogg 算出来" ✓：
     *  末页 granule {@code 2918400} ÷ 采样率 {@code 44100 Hz} ＝ {@code 66.177 秒}
     *  ⇒ {@code 66.177 × 20 ＝ 1323.5 ≈ 1324 tick} ✓（⭐ 立体声 ✓）。 */
    public static final int MUSIC_DISC_TELL_ME_LENGTH_TICKS = 1324;

    /** ⭐ §1241 <b>新唱片「Tell Me Tell Me」</b>（{@code tinkersnewlife:music_disc_tell_me}）✓
     *  —— ⭐ 用户口径 ✓：「**不是替换，是新舞蹈和新唱片**」✓
     *  ⭐ 音频 {@code assets/tinkersnewlife/sounds/music/tell_me_tell_me.ogg} ✓
     *  ⭐ 声音事件 {@code tinkersnewlife:music_tell_me}（见 {@link ModSounds#MUSIC_TELL_ME} ✓）。
     *  ⭐ 听到它 ⇒ ⭐ **玩偶换新舞蹈**（⭐ 左转＋前倾点头 ✗ ⭐ 原路回正 ✗ ⭐ 右转＋前倾点头 ✓）。 */
    public static final RegistryObject<Item> MUSIC_DISC_TELL_ME =
            ITEMS.register("music_disc_tell_me",
                    () -> new net.minecraft.world.item.RecordItem(
                            10,
                            ModSounds.MUSIC_TELL_ME,
                            new Item.Properties().stacksTo(1).rarity(Rarity.RARE),
                            MUSIC_DISC_TELL_ME_LENGTH_TICKS));
    /** §1321 便携铸造箱（★幽灵实体 ＋ ⭐ 内容存玩家存档 ✓） */
    public static final RegistryObject<Item> PORTABLE_CAST_CHEST =
            ITEMS.register("portable_cast_chest",
                    () -> new com.mofengbaizhi.tinkersnewlife.content.item.PortableChestItem(
                            new Item.Properties().stacksTo(1),
                            com.mofengbaizhi.tinkersnewlife.content.item.PortableChestItem.Kind.CAST_CHEST));

    /** §1321 便携部件箱 */
    public static final RegistryObject<Item> PORTABLE_PART_CHEST =
            ITEMS.register("portable_part_chest",
                    () -> new com.mofengbaizhi.tinkersnewlife.content.item.PortableChestItem(
                            new Item.Properties().stacksTo(1),
                            com.mofengbaizhi.tinkersnewlife.content.item.PortableChestItem.Kind.PART_CHEST));
    /** §1322 便携部件制作台（★幽灵实体 ＋ ⭐ 内容存玩家存档 ✓） */
    public static final RegistryObject<Item> PORTABLE_PART_BUILDER =
            ITEMS.register("portable_part_builder",
                    () -> new com.mofengbaizhi.tinkersnewlife.content.item.PortableTableItem(
                            new Item.Properties().stacksTo(1),
                            com.mofengbaizhi.tinkersnewlife.content.item.PortableTableItem.Kind.PART_BUILDER));

    /** §1322 便携强化调配台 */
    public static final RegistryObject<Item> PORTABLE_MODIFIER_WORKTABLE =
            ITEMS.register("portable_modifier_worktable",
                    () -> new com.mofengbaizhi.tinkersnewlife.content.item.PortableTableItem(
                            new Item.Properties().stacksTo(1),
                            com.mofengbaizhi.tinkersnewlife.content.item.PortableTableItem.Kind.MODIFIER_WORKTABLE));
    /** §1332 便携工匠砧（★幽灵方块 ＋ ⭐ 打开的是"砧"的界面 ✓ 内容存玩家存档 ✓） */
    public static final RegistryObject<Item> PORTABLE_TINKERS_ANVIL =
            ITEMS.register("portable_tinkers_anvil",
                    () -> new com.mofengbaizhi.tinkersnewlife.content.item.PortableTableItem(
                            new Item.Properties().stacksTo(1),
                            com.mofengbaizhi.tinkersnewlife.content.item.PortableTableItem.Kind.TINKERS_ANVIL));
    /** §1334 便携工匠台（★含工匠站/砧的工具切换 ✓） */
    public static final RegistryObject<Item> PORTABLE_CRAFTING_STATION =
            ITEMS.register("portable_crafting_station",
                    () -> new com.mofengbaizhi.tinkersnewlife.content.item.PortableCraftingStationItem(
                            new Item.Properties().stacksTo(1),
                            com.mofengbaizhi.tinkersnewlife.content.item.PortableCraftingStationItem.Kind.CRAFTING_STATION));

    /** §1334 便携工匠工具包（★由 6 件便携设备无序合成 ✓ 目前打开的是工匠台界面 ✓） */
    public static final RegistryObject<Item> PORTABLE_TOOLKIT =
            ITEMS.register("portable_toolkit",
                    () -> new com.mofengbaizhi.tinkersnewlife.content.item.PortableCraftingStationItem(
                            new Item.Properties().stacksTo(1),
                            com.mofengbaizhi.tinkersnewlife.content.item.PortableCraftingStationItem.Kind.TOOLKIT));    /**
     */
    /**
     * TNL1070 a hidden marker item. Its cooldown carries the tick count to the client: cooldowns
     * are synced to their owner and never appear in any effect list, unlike the old aeonian_mark
     * and aeonian_hook mob effects which Jade and similar mods printed on the target.
     */
    public static final RegistryObject<Item> AEONIAN_MARKER =
            ITEMS.register("aeonian_marker", () -> new Item(new Item.Properties()));
    /**
     * TNL1113 a second hidden marker. The boss skills must never touch the hook marker, otherwise
     * Momo raising its arms hides the scythe in the player's hand (that was happening).
     */
    public static final RegistryObject<Item> AEONIAN_SKILL_MARKER =
            ITEMS.register("aeonian_skill_marker", () -> new Item(new Item.Properties()));

    // TNL1155 user: "why does the sonic boom wind up look like the chord". The pose was keyed on one
    // shared marker, so any skill that was casting played the chord pose. The chord now has its own.
    public static final RegistryObject<Item> AEONIAN_CHORD_MARKER =
            ITEMS.register("aeonian_chord_marker", () -> new Item(new Item.Properties()));

}

