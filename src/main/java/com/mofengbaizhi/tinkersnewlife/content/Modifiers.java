package com.mofengbaizhi.tinkersnewlife.content;

import com.mofengbaizhi.tinkersnewlife.content.modifier.*;
import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import slimeknights.tconstruct.library.modifiers.util.ModifierDeferredRegister;
import slimeknights.tconstruct.library.modifiers.Modifier;
import slimeknights.tconstruct.library.modifiers.util.StaticModifier;

public class Modifiers {
    public static final ModifierDeferredRegister MODIFIERS =
            ModifierDeferredRegister.create(TinkersNewlife.MOD_ID);

    /**
     * <b>监工</b>（§1068 ✓ 用户口径：「写一个新强化：监工，只能被附加在鞭子上」✓）——
     * 标记类 ✓，逻辑在 {@code content.handler.SupervisorHandler} ✓；
     * 「只能装鞭子」由配方 {@code recipes/modifiers/supervisor.json} 的
     * {@code tools.tag = tinkersnewlife:modifiable/whip} 限定 ✓（该标签里只有本鞭子 ✓）。
     * <p>配方（用户口径 ✓）：<b>龙息 ＋ 金苹果 ＋ 尼古拉斯之赐</b> ✓。
     */
    public static final StaticModifier<SupervisorModifier> SUPERVISOR =
            MODIFIERS.register("supervisor", SupervisorModifier::new);

    public static final StaticModifier<StarRiftModifier> STAR_RIFT = MODIFIERS.register("star_rift", StarRiftModifier::new);
    public static final StaticModifier<DimensionalHuntModifier> DIMENSIONAL_HUNT = MODIFIERS.register("dimensional_hunt", DimensionalHuntModifier::new);
    public static final StaticModifier<StarAegisModifier> STAR_AEGIS = MODIFIERS.register("star_aegis", StarAegisModifier::new);
    public static final StaticModifier<SoulStrikeModifier> SOUL_STRIKE = MODIFIERS.register("soul_strike", SoulStrikeModifier::new);
    public static final StaticModifier<SoulWardModifier> SOUL_WARD = MODIFIERS.register("soul_ward", SoulWardModifier::new);
    public static final StaticModifier<CrystalCatalystModifier> CRYSTAL_CATALYST = MODIFIERS.register("crystal_catalyst", CrystalCatalystModifier::new);
    public static final StaticModifier<PixieTreasureModifier> PIXIE_TREASURE = MODIFIERS.register("pixie_treasure", PixieTreasureModifier::new);
    public static final StaticModifier<PixieFriendModifier> FRIEND_OF_PIXIES = MODIFIERS.register("friend_of_pixies", PixieFriendModifier::new);

    public static final StaticModifier<ArthropodFuryModifier> ARTHROPOD_FURY = MODIFIERS.register("arthropod_fury", ArthropodFuryModifier::new);
    public static final StaticModifier<HivePrideModifier> HIVE_PRIDE = MODIFIERS.register("hive_pride", HivePrideModifier::new);
    public static final StaticModifier<SandwormTongueModifier> SANDWORM_TONGUE = MODIFIERS.register("sandworm_tongue", SandwormTongueModifier::new);
    public static final StaticModifier<WitherGazeModifier> WITHER_GAZE = MODIFIERS.register("wither_gaze", WitherGazeModifier::new);
    public static final StaticModifier<LifeCurseModifier> LIFE_CURSE = MODIFIERS.register("life_curse", LifeCurseModifier::new);
    public static final StaticModifier<CyclopsGazeModifier> CYCLOPS_GAZE = MODIFIERS.register("cyclops_gaze", CyclopsGazeModifier::new);
    public static final StaticModifier<HydraCurseModifier> HYDRA_CURSE = MODIFIERS.register("hydra_curse", HydraCurseModifier::new);
    public static final StaticModifier<SirenSongModifier> SIREN_SONG = MODIFIERS.register("siren_song", SirenSongModifier::new);
    public static final StaticModifier<TailspinModifier> TAILSPIN = MODIFIERS.register("tailspin", TailspinModifier::new);
    public static final StaticModifier<RaptorPounceModifier> RAPTOR_POUNCE = MODIFIERS.register("raptor_pounce", RaptorPounceModifier::new);
    public static final StaticModifier<BiotoxicityModifier> BIOTOXICITY = MODIFIERS.register("biotoxicity", BiotoxicityModifier::new);
    public static final StaticModifier<SeaSerpentModifier> ANNOYING_SEA_SERPENT = MODIFIERS.register("annoying_sea_serpent", SeaSerpentModifier::new);
    public static final StaticModifier<CopperArrowModifier> COPPER_ARROW = MODIFIERS.register("copper_arrow", CopperArrowModifier::new);
    public static final StaticModifier<AmphitherePowerModifier> AMPHITHERE_POWER = MODIFIERS.register("amphithere_power", AmphitherePowerModifier::new);

    public static final StaticModifier<SandSeaHunterModifier> SAND_SEA_HUNTER = MODIFIERS.register("sand_sea_hunter", SandSeaHunterModifier::new);

    public static final StaticModifier<TidalShelterModifier> TIDAL_SHELTER = MODIFIERS.register("tidal_shelter", TidalShelterModifier::new);

    public static final StaticModifier<DarkDenizenModifier> DARK_DENIZEN = MODIFIERS.register("dark_denizen", DarkDenizenModifier::new);

    public static final StaticModifier<DragonSlayerModifier> DRAGON_SLAYER = MODIFIERS.register("dragon_slayer", DragonSlayerModifier::new);

    public static final StaticModifier<SoulProjectionModifier> SOUL_PROJECTION = MODIFIERS.register("soul_projection", SoulProjectionModifier::new);

    public static final StaticModifier<SoulBodyModifier> SOUL_BODY = MODIFIERS.register("soul_body", SoulBodyModifier::new);

    public static final StaticModifier<FrostAffinityModifier> FROST_AFFINITY =
            MODIFIERS.register("frost_affinity", FrostAffinityModifier::new);

    /**
     * TNL1388 百折不断（杜兰达尔材料特性）：**替代匠魂本体的 unbreakable** ✓
     * 本体「不毁」带 {@code ModifierRequirementsModule}（下界合金 1 + 加固 V），
     * 当材料特性白给时会让 {@code tool.tryValidate()} 永远失败 ⇒ 工具无法强化 ✗
     * 本特性只挂 {@code TOOL_DAMAGE} 把耐久损耗归零，没有任何前置 ✓
     */
    public static final StaticModifier<IndestructibleModifier> INDESTRUCTIBLE =
            MODIFIERS.register("indestructible", IndestructibleModifier::new);

    public static final StaticModifier<CosmicOrderVoiceTrait> COSMIC_ORDER_VOICE =
            MODIFIERS.register("cosmic_order_voice", CosmicOrderVoiceTrait::new);

    /** 巫师套装特性·魔力涌动（无等级 ✓ 按件叠加 ✓ 内建在四件巫师套上 ✓） */
    public static final StaticModifier<ManaSurgeTrait> MANA_SURGE =
            MODIFIERS.register("mana_surge", ManaSurgeTrait::new);
    /** 巫师套装特性·魔力护盾（无等级 ✓ 按件叠加 ✓ 内建在四件巫师套上 ✓） */
    public static final StaticModifier<ManaShieldTrait> MANA_SHIELD =
            MODIFIERS.register("mana_shield", ManaShieldTrait::new);
    /** 巫师套装特性·万法有道（无等级 ✓ 任意一件即生效 ✓ 三系资源互垫 ✓） */
    public static final StaticModifier<AllPathsOneTrait> ALL_PATHS_ONE =
            MODIFIERS.register("all_paths_one", AllPathsOneTrait::new);
    public static final StaticModifier<DragonsteelFireTrait> DRAGONSTEEL_FIRE =
            MODIFIERS.register("dragonsteel_fire", DragonsteelFireTrait::new);

    /**
     * ⭐ §1118y <b>七咒所缚</b>（通用特性 ✓ 无等级 ✓）—— 材料「恶念星灵」的默认通用特性 ✓。
     * 标记类 ✓，逻辑在 {@code content.handler.SevenCursesBoundHandler} ✓
     * （⚠ 类名是 {@link CursedBoundTrait} ✓ 因为写文件工具拒绝重建我删过的同名路径 ✓；注册 id 仍是
     * {@code seven_curses_bound} ✓ 与语言键/材料 JSON 一致 ✓）。
     * <p>用户口径 ✓：只允许「**受七咒时间 ≥ 在世界上时间 90%**」者使用 ✓；
     * 不合格者手持/装备/装入饰品时 ⇒ **弹回背包** ✓ 背包满 ⇒ **丢地上** ✓。
     */
    public static final StaticModifier<CursedBoundTrait> SEVEN_CURSES_BOUND =
            MODIFIERS.register("seven_curses_bound", CursedBoundTrait::new);

    /**
     * ⭐ §1118y <b>灵性以太</b>（工具特性 ✓ 有等级 ✓）—— 材料「恶念星灵」工具侧主特性 ✓。
     * ⚠ 类名是 {@link EtherSpiritTrait} ✓（同样因为写文件工具拒绝重建我删过的同名路径 ✓）；
     * 注册 id 仍是 {@code spiritual_ether} ✓。
     * <p>用户口径 ✓：每级 **＋0.5** 方块/实体范围 ✓；每次击杀随机增长一项属性 ✓
     * 单次长幅 **0.1%×等级 ~ 1.5%×等级** ✓ 每项上限 **1000%** ✓；
     * 攻击时每级 **1%** 概率挂 5s 虚空之蚀/霜冻/迟缓或脚下 3×3 冰之火 ✓。
     * <p>实现 ✓：成长值存工具持久化数据 ✓ 由 {@link EtherSpiritTrait#addToolStats} 乘进统计 ✓；
     * 击杀成长与范围在 {@code content.handler.SpiritualEtherHandler} ✓。
     */
    public static final StaticModifier<EtherSpiritTrait> SPIRITUAL_ETHER =
            MODIFIERS.register("spiritual_ether", EtherSpiritTrait::new);

    /**
     * ⭐ §1118y <b>超越维度</b>（盔甲特性 ✓ 有等级 ✓）—— 材料「恶念星灵」护甲侧主特性 ✓。
     * ⚠ 类名是 {@link BeyondDimensionTrait} ✓（同样因写文件工具限制 ✓）注册 id 仍是
     * {@code transcendent_dimension} ✓。
     * <p>用户口径 ✓：盔甲 耐久/护甲值/韧性 随击杀成长 ✓ 每级长幅与灵性以太同 ✓ 每项上限 **1000%** ✓；
     * 另有**护甲减伤之后的**全类型减伤 ✓ 每级每次击杀 **+0.05%** ✓ 上限 **80%** ✓；
     * 全身总等级 **≥4** ⇒ 免除七咒之戒全部诅咒 ＋ 提示划线追加粉色文本 ✓；
     * 该盔甲 **死亡不掉落 / 不被岩浆仙人掌销毁 / 不可被其他生物穿戴** ✓。
     * <p>实现 ✓：成长由 {@link BeyondDimensionTrait#addToolStats} 乘进统计 ✓；
     * 击杀成长/减伤/三防在 {@code content.handler.TranscendentDimensionHandler} ✓；
     * 免七咒与提示改写在 {@code content.handler.SevenCursesWaiverHandler} ✓。
     */
    public static final StaticModifier<BeyondDimensionTrait> TRANSCENDENT_DIMENSION =
            MODIFIERS.register("transcendent_dimension", BeyondDimensionTrait::new);

    public static final StaticModifier<DragonsteelIceTrait> DRAGONSTEEL_ICE =
            MODIFIERS.register("dragonsteel_ice", DragonsteelIceTrait::new);

    public static final StaticModifier<DragonsteelLightningTrait> DRAGONSTEEL_LIGHTNING =
            MODIFIERS.register("dragonsteel_lightning", DragonsteelLightningTrait::new);

    public static final StaticModifier<DragonsteelFireArmorTrait> DRAGONSTEEL_FIRE_ARMOR =
            MODIFIERS.register("dragonsteel_fire_armor", DragonsteelFireArmorTrait::new);

    public static final StaticModifier<DragonsteelIceArmorTrait> DRAGONSTEEL_ICE_ARMOR =
            MODIFIERS.register("dragonsteel_ice_armor", DragonsteelIceArmorTrait::new);

    public static final StaticModifier<DragonsteelLightningArmorTrait> DRAGONSTEEL_LIGHTNING_ARMOR =
            MODIFIERS.register("dragonsteel_lightning_armor", DragonsteelLightningArmorTrait::new);

    public static final StaticModifier<DragonBloodTankTrait> DRAGON_BLOOD_TANK =
            MODIFIERS.register("dragon_blood_tank", DragonBloodTankTrait::new);

    public static final StaticModifier<DragonboneTrait> DRAGONBONE =
            MODIFIERS.register("dragonbone", DragonboneTrait::new);

    public static final StaticModifier<DragonBloodInfusionTrait> DRAGON_BLOOD_INFUSION =
            MODIFIERS.register("dragon_blood_infusion", DragonBloodInfusionTrait::new);

    public static final StaticModifier<DragonKinshipModifier> DRAGON_KINSHIP =
            MODIFIERS.register("dragon_kinship", DragonKinshipModifier::new);

    public static final StaticModifier<DragonHusbandryModifier> DRAGON_HUSBANDRY =
            MODIFIERS.register("dragon_husbandry", DragonHusbandryModifier::new);

    public static final StaticModifier<DragonPitModifier> DRAGON_PIT =
            MODIFIERS.register("dragon_pit", DragonPitModifier::new);

    private static Modifier dragonAbility() {
        return new Modifier() {
            @Override public net.minecraft.network.chat.Component getDisplayName(int level) {
                return slimeknights.tconstruct.library.modifiers.util.ModifierLevelDisplay.NO_LEVELS.nameForLevel(this, level);
            }
        };
    }
    public static final StaticModifier<Modifier> DRAGON_BROTHERHOOD = MODIFIERS.register("dragon_brotherhood", Modifiers::dragonAbility);
    public static final StaticModifier<Modifier> DRAGON_SPIRIT = MODIFIERS.register("dragon_spirit", Modifiers::dragonAbility);
    public static final StaticModifier<Modifier> DRAGON_VILTRUM = MODIFIERS.register("dragon_viltrum", Modifiers::dragonAbility);
    public static final StaticModifier<Modifier> DRAGON_FRENZY = MODIFIERS.register("dragon_frenzy", Modifiers::dragonAbility);
    public static final StaticModifier<Modifier> DRAGON_SPELL_MAGIC = MODIFIERS.register("dragon_spell_magic", Modifiers::dragonAbility);
    public static final StaticModifier<EtherealModifier> ETHEREAL = MODIFIERS.register("ethereal", EtherealModifier::new);
    public static final StaticModifier<BloodSpiritModifier> BLOOD_SPIRIT = MODIFIERS.register("blood_spirit", BloodSpiritModifier::new);
    public static final StaticModifier<VoidShelterModifier> VOID_SHELTER = MODIFIERS.register("void_shelter", VoidShelterModifier::new);
    public static final StaticModifier<Modifier> DRAGON_WAR = MODIFIERS.register("dragon_war", Modifiers::dragonAbility);
    public static final StaticModifier<Modifier> DRAGON_GROWTH = MODIFIERS.register("dragon_growth", Modifiers::dragonAbility);
    public static final StaticModifier<Modifier> DRAGON_NEST = MODIFIERS.register("dragon_nest", Modifiers::dragonAbility);

    public static final StaticModifier<DragonStaffTrait> DRAGON_STAFF =
            MODIFIERS.register("dragon_staff", DragonStaffTrait::new);

    public static final StaticModifier<FusRoDahTrait> FUS_RO_DAH =
            MODIFIERS.register("fus_ro_dah", FusRoDahTrait::new);

    public static final StaticModifier<GhostClearingTrait> GHOST_CLEARING =
            MODIFIERS.register("ghost_clearing", GhostClearingTrait::new);

    public static final StaticModifier<GorgonImmunityTrait> GORGON_IMMUNITY =
            MODIFIERS.register("gorgon_immunity", GorgonImmunityTrait::new);

    public static final StaticModifier<DreadsteelTrait> DREADSTEEL =
            MODIFIERS.register("dreadsteel", DreadsteelTrait::new);

    public static final StaticModifier<DreadsteelArmorTrait> DREADSTEEL_ARMOR =
            MODIFIERS.register("dreadsteel_armor", DreadsteelArmorTrait::new);

    /** §804 都瓦克因（无等级：龙息对异属性龙类真实伤害，同属性半数） */
    public static final StaticModifier<DovahkiinTrait> DOVAHKIIN =
            MODIFIERS.register("dovahkiin", DovahkiinTrait::new);

    /** TNL840 矿工视野（1~5 级，每级范围 +5 格，矿石透墙高亮） */
    public static final StaticModifier<MinersVisionTrait> MINERS_VISION =
            MODIFIERS.register("miners_vision", MinersVisionTrait::new);

    /** 堕落（诅咒金属材料自带词条：消耗灵魂增幅伤害/击退） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.CorruptionTrait> CORRUPTION =
            MODIFIERS.register("corruption",
                    com.mofengbaizhi.tinkersnewlife.content.modifier.CorruptionTrait::new);

    public static final StaticModifier<LuckyDropTrait> LUCKY_DROP =
            MODIFIERS.register("lucky_drop", LuckyDropTrait::new);

    public static final StaticModifier<CharmTrait> CHARM =
            MODIFIERS.register("charm", CharmTrait::new);

    public static final StaticModifier<HasturMaliceTrait> HASTUR_MALICE =
            MODIFIERS.register("hastur_malice", HasturMaliceTrait::new);

    public static final StaticModifier<ChildOfTheStarsTrait> CHILD_OF_THE_STARS =
            MODIFIERS.register("child_of_the_stars", ChildOfTheStarsTrait::new);

    public static final StaticModifier<StarChildArmorTrait> STAR_CHILD_ARMOR =
            MODIFIERS.register("star_child_armor", StarChildArmorTrait::new);

    public static final StaticModifier<YogSothothTrait> YOG_SOTHOTH_GIFT =
            MODIFIERS.register("yog_sothoth_gift", YogSothothTrait::new);

    public static final StaticModifier<NyarlathotepDesireTrait> NYARLATHOTEP_DESIRE =
            MODIFIERS.register("nyarlathotep_desire", NyarlathotepDesireTrait::new);
    
    public static final StaticModifier<QuantumBagModifier> QUANTUM_BAG =
            MODIFIERS.register("quantum_bag", QuantumBagModifier::new);

    public static final StaticModifier<SilentGloveTrait> SILENT_GLOVE =
        MODIFIERS.register("silent_glove", SilentGloveTrait::new);

    public static final StaticModifier<ChaosButterflyModifier> CHAOS_BUTTERFLY =
        MODIFIERS.register("chaos_butterfly", ChaosButterflyModifier::new);

    public static final StaticModifier<ModularStaffModifier> MODULAR_STAFF_MODIFIER =
        MODIFIERS.register("modular_staff", ModularStaffModifier::new);
    public static final StaticModifier<slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier> PHYSICAL_MAGIC =
        MODIFIERS.register("physical_magic", slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier::new);

    public static final StaticModifier<SpellPowerSpecializationModifier> SPELL_POWER_SPECIALIZATION =
            MODIFIERS.register(SpellPowerSpecializationModifier.ID.getPath(), SpellPowerSpecializationModifier::new);

    static {
        for (String school : SpellPowerSpecializationModifier.LEGACY_SCHOOLS) {
            MODIFIERS.register(SpellPowerSpecializationModifier.legacyId(school).getPath(),
                    () -> new SpellPowerSpecializationModifier(school));
        }
    }

    /** Flight and sentience are single-install abilities with no displayed level. */
    private static final class FlyingSwordAbilityModifier extends Modifier {
        @Override
        public net.minecraft.network.chat.Component getDisplayName(int level) {
            return getDisplayName();
        }
    }

    public static final StaticModifier<Modifier> QI_CONTROL =
        MODIFIERS.register("qi_control", FlyingSwordAbilityModifier::new);

    public static final StaticModifier<Modifier> SWORD_FOLLOW_HEART =
        MODIFIERS.register("sword_follow_heart", Modifier::new);

    public static final StaticModifier<Modifier> SWORD_SENTIENCE =
        MODIFIERS.register("sword_sentience", FlyingSwordAbilityModifier::new);

    public static final StaticModifier<Modifier> STEADFAST_POINT =
        MODIFIERS.register("steadfast_point", () -> new Modifier() {
            @Override
            public net.minecraft.network.chat.Component getDisplayName(int level) {
                return slimeknights.tconstruct.library.modifiers.util.ModifierLevelDisplay.NO_LEVELS.nameForLevel(this, level);
            }
        });
    public static final StaticModifier<Modifier> SWIFT_JAB =
        MODIFIERS.register("swift_jab", Modifier::new);
    public static final StaticModifier<Modifier> LUNGE =
        MODIFIERS.register("lunge", Modifier::new);
    public static final StaticModifier<Modifier> SWORD_BURST =
        MODIFIERS.register("sword_burst", Modifier::new);
    public static final StaticModifier<DemonSwordModifier> DEMON_SWORD =
        MODIFIERS.register("demon_sword", DemonSwordModifier::new);

    public static final StaticModifier<Modifier> SWORD_METAMORPHOSIS =
        MODIFIERS.register("sword_metamorphosis", FlyingSwordAbilityModifier::new);

    public static final StaticModifier<RighteousSwordModifier> RIGHTEOUS_SWORD =
        MODIFIERS.register("righteous_sword", RighteousSwordModifier::new);

    public static final StaticModifier<FlyingSwordTrait> FLYING_SWORD =
        MODIFIERS.register("flying_sword", FlyingSwordTrait::new);

    public static final StaticModifier<BlackFlashTrait> BLACK_FLASH =
        MODIFIERS.register("black_flash", BlackFlashTrait::new);

    public static final StaticModifier<WestTigerTrait> WEST_TIGER =
        MODIFIERS.register("west_tiger", WestTigerTrait::new);

    /** 咒力输出（咒力核心自带） */
    public static final StaticModifier<CurseOutputTrait> CURSE_OUTPUT =
        MODIFIERS.register("curse_output", CurseOutputTrait::new);

    /** 咒力总量（咒力核心自带） */
    public static final StaticModifier<CurseTotalTrait> CURSE_TOTAL =
        MODIFIERS.register("curse_total", CurseTotalTrait::new);

    /** 坐杀搏徒（领域特性，占用领域槽） */
    public static final StaticModifier<ZuoShaBoTuModifier> ZUOSHA_BOTU =
        MODIFIERS.register("zuosha_botu", ZuoShaBoTuModifier::new);

    /** 无量空处（领域特性，占用领域槽） */
    public static final StaticModifier<WuLiangKongChuTrait> WULIANG_KONGCHU =
        MODIFIERS.register("wuliang_kongchu", WuLiangKongChuTrait::new);

    /** 伏魔御厨子（领域特性，占用领域槽） */
    public static final StaticModifier<FuMoYuChuZiTrait> FUMO_YUCHUZI =
        MODIFIERS.register("fumo_yuchuzi", FuMoYuChuZiTrait::new);

    /** 御厨子（术式特性，占用术式槽；整合解/捌/灶·开三招） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.YuchuziTrait> YUCHUZI =
        MODIFIERS.register("yuchuzi",
                com.mofengbaizhi.tinkersnewlife.content.modifier.YuchuziTrait::new);

    /** 赤血操术（术式特性，占用术式槽；整合穿血/百敛/超新星三招） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.BloodManipulationTrait> BLOOD_MANIPULATION =
        MODIFIERS.register("blood_manipulation",
                com.mofengbaizhi.tinkersnewlife.content.modifier.BloodManipulationTrait::new);

    /** 十影术式（术式特性，占用术式槽） */
    public static final StaticModifier<TenShadowsTrait> TEN_SHADOWS =
        MODIFIERS.register("ten_shadows", TenShadowsTrait::new);

    /** 黑鸟操术（术式特性，占用术式槽） */
    public static final StaticModifier<BlackBirdTrait> BLACK_BIRD =
        MODIFIERS.register("black_bird", BlackBirdTrait::new);

    /** 傀儡操术（术式特性，占用术式槽） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.PuppetTrait> PUPPET =
        MODIFIERS.register("puppet", com.mofengbaizhi.tinkersnewlife.content.modifier.PuppetTrait::new);

    /** 草木操术（术式特性，占用术式槽） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.PlantManipulationTrait> PLANT_MANIPULATION =
        MODIFIERS.register("plant_manipulation", com.mofengbaizhi.tinkersnewlife.content.modifier.PlantManipulationTrait::new);

    /** 炎熔操术（术式特性，占用术式槽） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.FlameManipulationTrait> FLAME_MANIPULATION =
        MODIFIERS.register("flame_manipulation", com.mofengbaizhi.tinkersnewlife.content.modifier.FlameManipulationTrait::new);

    /** 咒灵操术（术式特性，占用术式槽） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.CursedSpiritTrait> CURSED_SPIRIT =
        MODIFIERS.register("cursed_spirit", com.mofengbaizhi.tinkersnewlife.content.modifier.CursedSpiritTrait::new);

    /** 雷电操术（术式特性，占用术式槽） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.LightningManipulationTrait> LIGHTNING_MANIPULATION =
        MODIFIERS.register("lightning_manipulation", com.mofengbaizhi.tinkersnewlife.content.modifier.LightningManipulationTrait::new);

    /** 天空操术（术式特性，占用术式槽） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.SkyManipulationTrait> SKY_MANIPULATION =
        MODIFIERS.register("sky_manipulation", com.mofengbaizhi.tinkersnewlife.content.modifier.SkyManipulationTrait::new);

    /** 投射咒法（术式特性，占用术式槽） */
    public static final StaticModifier<ProjectionTrait> PROJECTION =
        MODIFIERS.register("projection", ProjectionTrait::new);

    /** 无下限·无限（术式特性，占用术式槽） */
    public static final StaticModifier<WuliangWuxianTrait> WULIANG_WUXIAN =
        MODIFIERS.register("wuliang_wuxian", WuliangWuxianTrait::new);

    /** 无下限·苍（术式特性，占用术式槽；含术式反转·赫与虚式·茈） */
    public static final StaticModifier<WuliangCangTrait> WULIANG_CANG =
        MODIFIERS.register("wuliang_cang", WuliangCangTrait::new);

    /** 雅各布天梯（术式特性，占用术式槽） */
    public static final StaticModifier<JacobsLadderTrait> JACOBS_LADDER =
        MODIFIERS.register("jacobs_ladder", JacobsLadderTrait::new);

    /** 反转术式（术式特性，占用术式槽；含术式反转·外放） */
    public static final StaticModifier<ReverseCursedTrait> REVERSE_CURSED =
        MODIFIERS.register("reverse_cursed", ReverseCursedTrait::new);

    /** 无为转变（术式特性，占用术式槽；顺转变自己/反转目标，需先击杀记录形态） */
    public static final StaticModifier<WuWeiTrait> WU_WEI =
        MODIFIERS.register("wu_wei", WuWeiTrait::new);

    /** 咒力外放（术式特性，占用术式槽；顺转能量弹/反转冰沙冲击波激光，不受熔断影响） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.CursedEnergyReleaseTrait> CURSED_ENERGY_RELEASE =
        MODIFIERS.register("cursed_energy_release",
                com.mofengbaizhi.tinkersnewlife.content.modifier.CursedEnergyReleaseTrait::new);

    /** 构筑术式（术式特性，占用术式槽；顺转无限弹药/反转拟造临时物品） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.ConstructTrait> CONSTRUCT =
        MODIFIERS.register("construct",
                com.mofengbaizhi.tinkersnewlife.content.modifier.ConstructTrait::new);

    /** 咒言术（术式特性，占用术式槽；顺转咏唱咒言/反转编辑咒言） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.CursedSpeechTrait> CURSED_SPEECH =
        MODIFIERS.register("cursed_speech",
                com.mofengbaizhi.tinkersnewlife.content.modifier.CursedSpeechTrait::new);

    /** 反重力机构（术式特性，占用术式槽；顺转漂浮 AOE/反转压力场） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.AntiGravityTrait> ANTI_GRAVITY =
        MODIFIERS.register("anti_gravity",
                com.mofengbaizhi.tinkersnewlife.content.modifier.AntiGravityTrait::new);

    /** 十划咒法（术式特性，占用术式槽；7:3 弱点标记，命中暴击） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.TenDivideTrait> TEN_DIVIDE =
        MODIFIERS.register("ten_divide",
                com.mofengbaizhi.tinkersnewlife.content.modifier.TenDivideTrait::new);

    /** 技巧·弥虚葛笼（技巧特性，占用技巧槽；被他人领域包裹时被动全防） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.MixuGelongTrait> MIXU_GELONG =
        MODIFIERS.register("mixu_gelong",
                com.mofengbaizhi.tinkersnewlife.content.modifier.MixuGelongTrait::new);

    /** 技巧·落花之情（技巧特性，占用技巧槽；能抗多数领域但防不住无量空处） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.LuohuaTrait> LUOHUA =
        MODIFIERS.register("luohua",
                com.mofengbaizhi.tinkersnewlife.content.modifier.LuohuaTrait::new);

    /** 技巧·新阴流·简易领域（技巧特性，占用技巧槽；抵御领域效果但期间禁用术式） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.JianyiLingyuTrait> JIANYI_LINGYU =
        MODIFIERS.register("jianyi_lingyu",
                com.mofengbaizhi.tinkersnewlife.content.modifier.JianyiLingyuTrait::new);

    /** 伏诛赐死（领域特性，占用领域槽；指定被告审判并处刑） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.FuzhuCisiTrait> FUZHU_CISI =
        MODIFIERS.register("fuzhu_cisi",
                com.mofengbaizhi.tinkersnewlife.content.modifier.FuzhuCisiTrait::new);

    /** 胎藏遍野（领域特性，占用领域槽；全体重压 2×反重力，可被技巧抵挡） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.TaizangBianyeTrait> TAIZANG_BIANYE =
        MODIFIERS.register("taizang_bianye",
                com.mofengbaizhi.tinkersnewlife.content.modifier.TaizangBianyeTrait::new);

    /** 真赝相爱（领域特性，占用领域槽；领域内可切换使用本存档已解锁全部术式） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.ZhenyanXiangaiTrait> ZHENYAN_XIANGAI =
        MODIFIERS.register("zhenyan_xiangai",
                com.mofengbaizhi.tinkersnewlife.content.modifier.ZhenyanXiangaiTrait::new);

    /** 嵌合影翳庭（领域特性，占用领域槽；强控全场 + 全体十影式神×2 群殴） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.QianheYingyiTrait> QIANHE_YINGYI =
        MODIFIERS.register("qianhe_yingyi",
                com.mofengbaizhi.tinkersnewlife.content.modifier.QianheYingyiTrait::new);

    /** 铁棺盖围山（领域特性，占用领域槽；点燃全场 + 每 5t 无视无敌帧咒力灼烧） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.TieGuanGaiWeiShanTrait> TIE_GUAN_GAI_WEI_SHAN =
        MODIFIERS.register("tie_guan_gai_wei_shan",
                com.mofengbaizhi.tinkersnewlife.content.modifier.TieGuanGaiWeiShanTrait::new);

    /** 自闭圆顿裹（领域特性，占用领域槽；域内全体施加一次无为转变，默认僵尸/骷髅） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.ZiBiYuanDunGuoTrait> ZI_BI_YUAN_DUN_GUO =
        MODIFIERS.register("zi_bi_yuan_dun_guo",
                com.mofengbaizhi.tinkersnewlife.content.modifier.ZiBiYuanDunGuoTrait::new);

    /** 荡蕴平线（领域特性，占用领域槽；域内注水 + 溺尸军团，结束复原） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.DangYunPingXianTrait> DANG_YUN_PING_XIAN =
        MODIFIERS.register("dang_yun_ping_xian",
                com.mofengbaizhi.tinkersnewlife.content.modifier.DangYunPingXianTrait::new);

    /** 时胞月宫殿（领域特性，占用领域槽；全员罚站定身，天与暴君豁免） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.ShiBaoYueGongDianTrait> SHI_BAO_YUE_GONG_DIAN =
        MODIFIERS.register("shi_bao_yue_gong_dian",
                com.mofengbaizhi.tinkersnewlife.content.modifier.ShiBaoYueGongDianTrait::new);

    /** 三重疾苦（领域特性，占用领域槽；必中领域：弹射物导引 + 拟造/远程空挥必中） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.SanChongJiKuTrait> SAN_CHONG_JI_KU =
        MODIFIERS.register("san_chong_ji_ku",
                com.mofengbaizhi.tinkersnewlife.content.modifier.SanChongJiKuTrait::new);

    /** 强化·灵魂修复（占用升级槽；每 20t 耗灵魂修耐久，5%×级 概率额外修 1 点；上限 3 级） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.SoulRepairModifier> SOUL_REPAIR =
        MODIFIERS.register("soul_repair",
                com.mofengbaizhi.tinkersnewlife.content.modifier.SoulRepairModifier::new);

    /** 特性·人屠（黏液头颅 tall_skull 自带）：灾厄/村民远离不攻击，灵魂获取×2 */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.ButcherModifier> BUTCHER =
        MODIFIERS.register("butcher",
                com.mofengbaizhi.tinkersnewlife.content.modifier.ButcherModifier::new);

    /** 词条·破法（黑暗金属材料工具部件自带：攻击给衰弱 I，击杀魔法抗性生物 45% 掉绿宝石） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.DarkMetalBreakerModifier> DARK_METAL_BREAKER =
        MODIFIERS.register("dark_metal_breaker",
                com.mofengbaizhi.tinkersnewlife.content.modifier.DarkMetalBreakerModifier::new);

    /** 词条·抗魔（黑暗金属材料护甲部件自带：魔法伤害 5%×级+1.5 点转物理减免） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.DarkMetalMagicResistModifier> DARK_METAL_MAGIC_RESIST =
        MODIFIERS.register("dark_metal_magic_resist",
                com.mofengbaizhi.tinkersnewlife.content.modifier.DarkMetalMagicResistModifier::new);

    /** 词条·兵士佩刀（无等级·唐横刀自带：实体范围 +1 格，4 格内按距离加成挥出灰色斩击） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.SoldiersSaberModifier> SOLDIERS_SABER =
        MODIFIERS.register("soldiers_saber",
                com.mofengbaizhi.tinkersnewlife.content.modifier.SoldiersSaberModifier::new);

    /** 词条·穿甲（无等级·西洋剑自带：攻击无视护甲 + 右键后跳 + 手持时副手盾牌无法使用，见 §948-§950） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.RapierArmorPiercingModifier> RAPIER_ARMOR_PIERCING =
        MODIFIERS.register("rapier_armor_piercing",
                com.mofengbaizhi.tinkersnewlife.content.modifier.RapierArmorPiercingModifier::new);

    /** 强化·噬魂（1 级占 1 升级槽，2/3 级无槽；§1070 起按<b>诡厄本体噬魂附魔</b>口径：<b>击杀时灵魂获取 ×(等级+1)</b>，最高 3 级 ⇒ ×4） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.SoulEaterModifier> SOUL_EATER =
        MODIFIERS.register("soul_eater",
                com.mofengbaizhi.tinkersnewlife.content.modifier.SoulEaterModifier::new);

    /** 无槽位强化·苍白镀层（安装不占槽，直接给工具 +1 升级槽；单级，不可洗/不可剥） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.PalePlatingModifier> PALE_PLATING =
        MODIFIERS.register("pale_plating",
                com.mofengbaizhi.tinkersnewlife.content.modifier.PalePlatingModifier::new);

    /** 强化·统御者（占用能力槽；半径8格刌民30%概率优先锁定你攻击的非刌民目标；单级可洗可剥） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.CommanderModifier> COMMANDER =
        MODIFIERS.register("commander",
                com.mofengbaizhi.tinkersnewlife.content.modifier.CommanderModifier::new);

    /** 无槽位强化·终末烙印（安装不占槽：+1 能力槽，-10% 移动速度；单级，不可洗/不可剥） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.FinalBrandModifier> FINAL_BRAND =
        MODIFIERS.register("final_brand",
                com.mofengbaizhi.tinkersnewlife.content.modifier.FinalBrandModifier::new);

    /** 无槽位强化·回响（安装不占槽：缄默手套不再拦截声音；单级，不可洗/不可剥） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.ResonanceModifier> RESONANCE =
        MODIFIERS.register("resonance",
                com.mofengbaizhi.tinkersnewlife.content.modifier.ResonanceModifier::new);

    /** 升级槽强化·咒速输出（仅咒力核心：吟唱读条 × max(0.1, 1/(等级+1))；1级占1槽，2~5级免费） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.CurseSpeedModifier> CURSE_SPEED =
        MODIFIERS.register("curse_speed",
                com.mofengbaizhi.tinkersnewlife.content.modifier.CurseSpeedModifier::new);

    /** 防御槽强化·闭耳塞听（仅头盔：头盔交互键开关耳塞；开启时听不见声音并无视咒言术；单级、占1防御槽） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.EarplugModifier> EARPLUGS =
        MODIFIERS.register("earplugs",
                com.mofengbaizhi.tinkersnewlife.content.modifier.EarplugModifier::new);

    /** 无槽位强化·渎神（安装不占槽：护甲 +2 防御槽，受到的伤害 +10%；单级，不可洗/不可剥） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.BlasphemyModifier> BLASPHEMY =
        MODIFIERS.register("blasphemy",
                com.mofengbaizhi.tinkersnewlife.content.modifier.BlasphemyModifier::new);

    /** 升级槽强化·穿透EX（占1升级槽，近战/远程：命中改写为穿透伤害源，可穿透无敌/限伤/无敌帧） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.ExPierceModifier> EX_PIERCE =
        MODIFIERS.register("ex_pierce",
                com.mofengbaizhi.tinkersnewlife.content.modifier.ExPierceModifier::new);

    /** 近战特性·莱万汀（神灵金材料近战头自带：真伤/禁疗/砍上限/拆柱/突刺/仆从光环/防复活锁血） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.LaevatainModifier> LAEVATAIN =
        MODIFIERS.register("laevatain",
                com.mofengbaizhi.tinkersnewlife.content.modifier.LaevatainModifier::new);

    /** 铁魔法联动特性·魔导（材料「圣灵」自带，有等级）：强化物品内刻印法术的强度 + 施法增伤 */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.ArcaneConductionModifier> ARCANE_CONDUCTION =
            MODIFIERS.register("arcane_conduction",
                    com.mofengbaizhi.tinkersnewlife.content.modifier.ArcaneConductionModifier::new);

    /** 铁魔法联动特性·提洛斯炼狱（材料「圣灵」自带，无等级）：半血召唤两只远古骑士 + 无吟唱地狱浮现Lv5 */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.TilosPurgatoryModifier> TILOS_PURGATORY =
            MODIFIERS.register("tilos_purgatory",
                    com.mofengbaizhi.tinkersnewlife.content.modifier.TilosPurgatoryModifier::new);

    /** 铁魔法联动特性·冷酷（材料「无相冰」自带，有等级）：伤害结算后追加冰霜学派法术伤害 */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.ColdBloodedModifier> COLD_BLOODED =
            MODIFIERS.register("cold_blooded",
                    com.mofengbaizhi.tinkersnewlife.content.modifier.ColdBloodedModifier::new);

    /** 铁魔法联动特性·无止寒风（材料「无相冰」自带，无等级）：手持时冰霜法术强度 +50% */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.EndlessColdWindModifier> ENDLESS_COLD_WIND =
            MODIFIERS.register("endless_cold_wind",
                    com.mofengbaizhi.tinkersnewlife.content.modifier.EndlessColdWindModifier::new);

    /** 铁魔法联动特性·炽热（材料「炽金」工具自带，有等级）：概率点燃 + 追加炽焰法术伤害 */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.BlazingModifier> BLAZING =
            MODIFIERS.register("blazing",
                    com.mofengbaizhi.tinkersnewlife.content.modifier.BlazingModifier::new);

    /** 铁魔法联动特性·圣战之遗（材料「炽金」自带，无等级）：升级/防御槽各 +1，能力槽 +2 */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.HolyWarRelicModifier> HOLY_WAR_RELIC =
            MODIFIERS.register("holy_war_relic",
                    com.mofengbaizhi.tinkersnewlife.content.modifier.HolyWarRelicModifier::new);

    /** 铁魔法联动特性·远古庇护（材料「炽金」盔甲自带，无等级）：5% 减伤（按件叠加）+ 炽焰法强 +50% */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.AncientSanctuaryModifier> ANCIENT_SANCTUARY =
            MODIFIERS.register("ancient_sanctuary",
                    com.mofengbaizhi.tinkersnewlife.content.modifier.AncientSanctuaryModifier::new);

    /** 铁魔法联动特性·导魔（材料「奥铁」盔甲自带，有等级）：全类型魔法伤害减伤 5%×(等级+1)，按件叠加 */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.MagicConductionModifier> MAGIC_CONDUCTION =
            MODIFIERS.register("magic_conduction",
                    com.mofengbaizhi.tinkersnewlife.content.modifier.MagicConductionModifier::new);

    /** 铁魔法联动特性·专注（材料「秘银」工具自带，有等级）：吟唱不被打断 + 每级 +5% 吟唱速度 */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.FocusModifier> FOCUS =
            MODIFIERS.register("focus",
                    com.mofengbaizhi.tinkersnewlife.content.modifier.FocusModifier::new);

    /** 铁魔法联动特性·破法（材料「秘银」自带，无等级）：工具自带 1 级法术反制 */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.SpellBreakModifier> SPELL_BREAK =
            MODIFIERS.register("spell_break",
                    com.mofengbaizhi.tinkersnewlife.content.modifier.SpellBreakModifier::new);

    /** 铁魔法联动特性·超位魔法（材料「魔金」工具自带，无等级）：可注入法术 + 强度抬到 50 级 + 范围×5/持续×3 */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.SuperTierMagicModifier> SUPER_TIER_MAGIC =
            MODIFIERS.register("super_tier_magic",
                    com.mofengbaizhi.tinkersnewlife.content.modifier.SuperTierMagicModifier::new);

    /** 铁魔法联动特性·万法归一（材料「魔金」通用，有等级）：法力上限+100/级（最高单件）+ 攻击赠回响打击 + 残血赠深渊庇佑 */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.AllSpellsUnityModifier> ALL_SPELLS_UNITY =
            MODIFIERS.register("all_spells_unity",
                    com.mofengbaizhi.tinkersnewlife.content.modifier.AllSpellsUnityModifier::new);

    /** 铁魔法联动特性·奥法支配（材料「魔金」通用，无等级）：全学派法术强度 +200% */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.ArcaneDominationModifier> ARCANE_DOMINATION =
            MODIFIERS.register("arcane_domination",
                    com.mofengbaizhi.tinkersnewlife.content.modifier.ArcaneDominationModifier::new);

    /** 铁魔法联动特性·魔力铠甲（材料「魔金」盔甲，有等级、可叠加）：每 100 法力上限给 5 点伤害减免 */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.ManaArmorModifier> MANA_ARMOR =
            MODIFIERS.register("mana_armor",
                    com.mofengbaizhi.tinkersnewlife.content.modifier.ManaArmorModifier::new);

    /** 铁魔法联动特性·刻印（材料「疣猪皮」自带，无等级）：手持/穿戴时法术强度 +10%（按件叠加） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.InscriptionModifier> INSCRIPTION =
            MODIFIERS.register("inscription",
                    com.mofengbaizhi.tinkersnewlife.content.modifier.InscriptionModifier::new);

    /** 特性·寒霜刺骨（材料「冰封骨头」自带，有等级）：命中后给敌人挂霜冻，3×等级 秒，冷却 6 秒 */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.BitingFrostModifier> BITING_FROST =
            MODIFIERS.register("biting_frost",
                    com.mofengbaizhi.tinkersnewlife.content.modifier.BitingFrostModifier::new);

    /** 铁魔法联动特性·奥术始源（材料「源钻合金」通用，有等级，最高单件生效）：所有法术 +2×等级 级；邪术无需学习 */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.OriginMagicModifier> ORIGIN_MAGIC =
            MODIFIERS.register("origin_magic",
                    com.mofengbaizhi.tinkersnewlife.content.modifier.OriginMagicModifier::new);

    /** 铁魔法联动特性·混沌之流（材料「源钻合金」工具，无等级）：近战/弹射伤害按"1 段物理 + 每学派 1 段"均分 */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.ChaosFlowModifier> CHAOS_FLOW =
            MODIFIERS.register("chaos_flow",
                    com.mofengbaizhi.tinkersnewlife.content.modifier.ChaosFlowModifier::new);

    /** 铁魔法联动特性·秩序之初（材料「源钻合金」盔甲，无等级）：受到的伤害重算为物理伤害再施加 */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.OrderOriginModifier> ORDER_ORIGIN =
            MODIFIERS.register("order_origin",
                    com.mofengbaizhi.tinkersnewlife.content.modifier.OrderOriginModifier::new);

    /** 近战特性·神圣之力（神灵金近战头自带，联动铁魔法/启示录：+180法力、注入火墙术Lv5/天使之翼Lv5/治愈之环Lv10、火墙无视无敌帧） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.DivinePowerModifier> DIVINE_POWER =
        MODIFIERS.register("divine_power",
                com.mofengbaizhi.tinkersnewlife.content.modifier.DivinePowerModifier::new);

    /** 远程特性·冈格尼尔（神灵金远程武器自带，模仿原版 Gungnir：虚影投掷/80%伤害/震撼/狱火） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.GungnirModifier> GUNGNIR =
        MODIFIERS.register("gungnir",
                com.mofengbaizhi.tinkersnewlife.content.modifier.GungnirModifier::new);

    /** 盔甲特性·越过神域（神灵金盔甲自带：免疫爆炸/火焰/魔法） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.GodrealmOverstepModifier> GODREALM_OVERSTEP =
        MODIFIERS.register("godrealm_overstep",
                com.mofengbaizhi.tinkersnewlife.content.modifier.GodrealmOverstepModifier::new);

    /** 盔甲特性·天地所铸（神灵金盔甲自带：每次耐久损伤≤20） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.HeavenEarthForgedModifier> HEAVEN_EARTH_FORGED =
        MODIFIERS.register("heaven_earth_forged",
                com.mofengbaizhi.tinkersnewlife.content.modifier.HeavenEarthForgedModifier::new);

    /** 盔甲特性·灵魂折扣（神灵金盔甲自带：每级 5% 灵魂能量消耗减免） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.SoulDiscountModifier> SOUL_DISCOUNT =
        MODIFIERS.register("soul_discount",
                com.mofengbaizhi.tinkersnewlife.content.modifier.SoulDiscountModifier::new);

    /** 词条·咒上·腺速（诅咒金属材料护甲部件自带：受敌对/摔落伤害耗10灵魂给5秒迅捷II，冷却1分钟） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.CursedAdrenalineModifier> CURSED_ADRENALINE =
        MODIFIERS.register("cursed_adrenaline",
                com.mofengbaizhi.tinkersnewlife.content.modifier.CursedAdrenalineModifier::new);

    /** 血族联动·能力槽强化「贵族餐饮」（护甲 · 无等级 · 占 1 能力槽；5 级以上血族进食正常食物 → 按营养值加血液值） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.AristocraticDiningModifier> ARISTOCRATIC_DINING =
        MODIFIERS.register("aristocratic_dining",
                com.mofengbaizhi.tinkersnewlife.content.modifier.AristocraticDiningModifier::new);

    /** 血族联动·防御槽强化「硬化皮肤」（护甲 · 无等级 · 占 1 防御槽；5 级以上血族免疫阳光灼烧与阳光着火） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.HardenedSkinModifier> HARDENED_SKIN =
        MODIFIERS.register("hardened_skin",
                com.mofengbaizhi.tinkersnewlife.content.modifier.HardenedSkinModifier::new);

    // ============================================================
    //  §723 虚空金属（诡厄巫法·阶梯 goety_ladder 联动）
    // ============================================================

    /** 工具特性·虚空抚摸（虚空金属工具自带 · 无等级：近战/远程命中叠「虚蚀」，已有则 +1 级，最高 5 级） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.VoidTouchModifier> VOID_TOUCH =
        MODIFIERS.register("void_touch",
                com.mofengbaizhi.tinkersnewlife.content.modifier.VoidTouchModifier::new);

    /** 工具特性·末影之力（虚空金属工具自带 · 无等级 · 铁魔法联动：注入 3 级传送术 + 3 级法术镣铐） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.EnderPowerModifier> ENDER_POWER =
        MODIFIERS.register("ender_power",
                com.mofengbaizhi.tinkersnewlife.content.modifier.EnderPowerModifier::new);

    /** 盔甲特性·虚无恩宠（虚空金属盔甲自带 · 无等级：免疫虚空块/液态虚空伤害与负面、免疫虚空之蚀与缓慢、虚空法术灵魂半耗、+20% 虚空抗性） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.VoidGraceModifier> VOID_GRACE =
        MODIFIERS.register("void_grace",
                com.mofengbaizhi.tinkersnewlife.content.modifier.VoidGraceModifier::new);

    /** 盔甲特性·守望意志（虚空金属盔甲自带 · **有等级** · 多件叠加：每级 10% 闪避 + 诡厄/铁魔法吟唱速度各 +15%） */
    public static final StaticModifier<com.mofengbaizhi.tinkersnewlife.content.modifier.WatcherWillModifier> WATCHER_WILL =
        MODIFIERS.register("watcher_will",
                com.mofengbaizhi.tinkersnewlife.content.modifier.WatcherWillModifier::new);







    static {
        // ⚠ 注册时机：本静态块在类的静态初始化里执行 ✓ 而静态初始化由 {@code Modifiers.MODIFIERS} 的首次访问触发 ✓
        //   （主类构造器里那句 `Modifiers.MODIFIERS.register(modEventBus)` ✓）—— 早于修饰符注册表事件 ✓ 安全 ✓。
    }
}
