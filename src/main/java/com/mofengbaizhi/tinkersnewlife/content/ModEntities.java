package com.mofengbaizhi.tinkersnewlife.content;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.entity.ArtificeSlime;
import com.mofengbaizhi.tinkersnewlife.content.entity.SlimeContraption;
import com.mofengbaizhi.tinkersnewlife.content.entity.ContraptionShot;
import com.mofengbaizhi.tinkersnewlife.content.entity.SlimePuddle;
import com.mofengbaizhi.tinkersnewlife.content.entity.BloodNovaEntity;
import com.mofengbaizhi.tinkersnewlife.content.entity.DomainVisualEntity;
import com.mofengbaizhi.tinkersnewlife.content.entity.RitualBeamEntity;
import com.mofengbaizhi.tinkersnewlife.content.entity.DreadsteelSlashEntity;
import com.mofengbaizhi.tinkersnewlife.content.entity.FlameArrowEntity;
import com.mofengbaizhi.tinkersnewlife.content.entity.FlyingSwordEntity;
import com.mofengbaizhi.tinkersnewlife.content.entity.FlyingSwordFootEntity;
import com.mofengbaizhi.tinkersnewlife.content.entity.ShikigamiCow;
import com.mofengbaizhi.tinkersnewlife.content.entity.ShikigamiFrog;
import com.mofengbaizhi.tinkersnewlife.content.entity.ShikigamiGoat;
import com.mofengbaizhi.tinkersnewlife.content.entity.ShikigamiIronGolem;
import com.mofengbaizhi.tinkersnewlife.content.entity.ShikigamiPhantom;
import com.mofengbaizhi.tinkersnewlife.content.entity.ShikigamiPig;
import com.mofengbaizhi.tinkersnewlife.content.entity.ShikigamiRabbit;
import com.mofengbaizhi.tinkersnewlife.content.entity.ShikigamiSheep;
import com.mofengbaizhi.tinkersnewlife.content.entity.ShikigamiSilverfish;
import com.mofengbaizhi.tinkersnewlife.content.entity.ShikigamiWolf;
import com.mofengbaizhi.tinkersnewlife.content.entity.StoneShotEntity;
import com.mofengbaizhi.tinkersnewlife.content.entity.YoYoEntity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, TinkersNewlife.MOD_ID);

    public static final RegistryObject<EntityType<com.mofengbaizhi.tinkersnewlife.content.entity.ClayDouble>> CLAY_DOUBLE =
            ENTITIES.register("clay_double", () -> EntityType.Builder.<com.mofengbaizhi.tinkersnewlife.content.entity.ClayDouble>of(
                    com.mofengbaizhi.tinkersnewlife.content.entity.ClayDouble::new, MobCategory.MISC)
                    .sized(.65F, 1.8F).noSave().clientTrackingRange(10).build("tinkersnewlife:clay_double"));

    public static final RegistryObject<EntityType<com.mofengbaizhi.tinkersnewlife.content.entity.SlimeTrap>> SLIME_TRAP =
            ENTITIES.register("slime_trap", () -> EntityType.Builder.<com.mofengbaizhi.tinkersnewlife.content.entity.SlimeTrap>of(
                    com.mofengbaizhi.tinkersnewlife.content.entity.SlimeTrap::new, MobCategory.MISC)
                    .sized(2F, .16F).clientTrackingRange(8).build("tinkersnewlife:slime_trap"));

    public static final RegistryObject<EntityType<com.mofengbaizhi.tinkersnewlife.content.entity.MagmaClusterBomb>> MAGMA_CLUSTER_BOMB =
            ENTITIES.register("magma_cluster_bomb", () -> EntityType.Builder.of(
                    com.mofengbaizhi.tinkersnewlife.content.entity.MagmaClusterBomb::new, MobCategory.MISC)
                    .sized(.65F, .65F).fireImmune().noSave().clientTrackingRange(12)
                    .updateInterval(1).build("tinkersnewlife:magma_cluster_bomb"));

    public static final RegistryObject<EntityType<com.mofengbaizhi.tinkersnewlife.content.entity.SlimeCannon>> SLIME_CANNON =
            ENTITIES.register("slime_cannon", () -> EntityType.Builder.of(
                    com.mofengbaizhi.tinkersnewlife.content.entity.SlimeCannon::new, MobCategory.MISC)
                    .sized(1.05F, .92F).noSave().clientTrackingRange(10).updateInterval(1).build("tinkersnewlife:slime_cannon"));

    public static final RegistryObject<EntityType<ArtificeSlime>> ARTIFICE_SLIME =
            ENTITIES.register("artifice_slime", () -> EntityType.Builder.of(ArtificeSlime::new, MobCategory.CREATURE)
                    .sized(.52F, .52F).clientTrackingRange(8).build("tinkersnewlife:artifice_slime"));

    public static final RegistryObject<EntityType<SlimeContraption>> SLIME_CONTRAPTION =
            ENTITIES.register("slime_contraption", () -> EntityType.Builder.<SlimeContraption>of(SlimeContraption::new, MobCategory.MISC)
                    .sized(.9F, 1F).clientTrackingRange(8).build("tinkersnewlife:slime_contraption"));
    public static final RegistryObject<EntityType<ContraptionShot>> CONTRAPTION_SHOT =
            ENTITIES.register("contraption_shot", () -> EntityType.Builder.<ContraptionShot>of(ContraptionShot::new, MobCategory.MISC)
                    .sized(.2F, .2F).clientTrackingRange(8).updateInterval(1).noSave().build("tinkersnewlife:contraption_shot"));
    public static final RegistryObject<EntityType<SlimePuddle>> SLIME_PUDDLE =
            ENTITIES.register("slime_puddle", () -> EntityType.Builder.<SlimePuddle>of(SlimePuddle::new, MobCategory.MISC)
                    .sized(1F, .05F).clientTrackingRange(8).updateInterval(1).noSave().build("tinkersnewlife:slime_puddle"));

    public static final RegistryObject<EntityType<com.mofengbaizhi.tinkersnewlife.content.entity.LivingFurnace>> LIVING_FURNACE =
            ENTITIES.register("living_furnace", () -> EntityType.Builder.<com.mofengbaizhi.tinkersnewlife.content.entity.LivingFurnace>of(
                    com.mofengbaizhi.tinkersnewlife.content.entity.LivingFurnace::new, MobCategory.CREATURE)
                    .sized(1F, 2.2F).clientTrackingRange(10).fireImmune().build("tinkersnewlife:living_furnace"));

    /** 弹弓的石弹（§983）：投掷物实体，渲染复用原版 ThrownItemRenderer（画成飞出去的石头） */
    /** §1047 鞭击（纯逻辑/视觉实体 ✓ noSave ⇒ 不留悬挂特效 ✓） */
    public static final RegistryObject<EntityType<com.mofengbaizhi.tinkersnewlife.content.entity.WhipLashEntity>> WHIP_LASH =
            ENTITIES.register("whip_lash",
                    () -> EntityType.Builder
                            .<com.mofengbaizhi.tinkersnewlife.content.entity.WhipLashEntity>of(
                                    com.mofengbaizhi.tinkersnewlife.content.entity.WhipLashEntity::new,
                                    MobCategory.MISC)
                            .sized(0.5f, 0.5f)
                            .clientTrackingRange(12)
                            .updateInterval(1)
                            .noSave()
                            .build(TinkersNewlife.MOD_ID + ":whip_lash")
            );

    public static final RegistryObject<EntityType<com.mofengbaizhi.tinkersnewlife.content.astral.AstralBodyEntity>> ASTRAL_BODY =
            ENTITIES.register("astral_body", () -> EntityType.Builder.<com.mofengbaizhi.tinkersnewlife.content.astral.AstralBodyEntity>of(
                    com.mofengbaizhi.tinkersnewlife.content.astral.AstralBodyEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F).clientTrackingRange(10).noSave().noSummon().build("tinkersnewlife:astral_body"));

    public static final RegistryObject<EntityType<com.mofengbaizhi.tinkersnewlife.content.entity.SoulToolEcho>> SOUL_TOOL_ECHO =
            ENTITIES.register("soul_tool_echo", () -> EntityType.Builder.<com.mofengbaizhi.tinkersnewlife.content.entity.SoulToolEcho>of(
                    com.mofengbaizhi.tinkersnewlife.content.entity.SoulToolEcho::new,MobCategory.MISC).sized(.25f,.25f).clientTrackingRange(6).updateInterval(1).noSave().build("tinkersnewlife:soul_tool_echo"));

    public static final RegistryObject<EntityType<StoneShotEntity>> STONE_SHOT =
            ENTITIES.register("stone_shot",
                    () -> EntityType.Builder.<StoneShotEntity>of(StoneShotEntity::new, MobCategory.MISC)
                            .sized(0.25f, 0.25f)
                            .clientTrackingRange(4)
                            .updateInterval(10)
                            .build(TinkersNewlife.MOD_ID + ":stone_shot")
            );

    /**
     * ⭐ §1124 <b>长短刃 · 短刀投掷的投射物</b>（用户口径 ✓）——
     * 由 {@code LongShortBladeHandler#throwShortBlade} 在"短刀形态长按右键松手"时创建 ✓。
     * <p>⚠ 投出去的是**投射物实体**（只拿物品栈的**副本** ✓）⇒ 玩家手里那把刀**不离开玩家** ✓（用户口径 ✓）。
     * <p>⭐ 渲染复用原版 {@code ThrownItemRenderer}（把手里那把武器画出来 ✓ 见 {@code ClientEventHandler} ✓），
     * 与弹弓石弹 {@code StoneShotEntity} 同一套做法 ✓。
     */
    public static final RegistryObject<EntityType<com.mofengbaizhi.tinkersnewlife.content.entity.ShortBladeThrowEntity>> SHORT_BLADE_THROW =
            ENTITIES.register("short_blade_throw",
                    () -> EntityType.Builder
                            .<com.mofengbaizhi.tinkersnewlife.content.entity.ShortBladeThrowEntity>of(
                                    com.mofengbaizhi.tinkersnewlife.content.entity.ShortBladeThrowEntity::new,
                                    MobCategory.MISC)
                            .sized(0.4f, 0.4f)
                            .clientTrackingRange(64)
                            .updateInterval(1)
                            .build(TinkersNewlife.MOD_ID + ":short_blade_throw")
            );




    public static final RegistryObject<EntityType<DreadsteelSlashEntity>> DREADSTEEL_SLASH =
            ENTITIES.register("dreadsteel_slash",
                    () -> EntityType.Builder.<DreadsteelSlashEntity>of(
                                    DreadsteelSlashEntity::new, MobCategory.MISC)
                            .sized(1.5f, 0.8f)
                            .clientTrackingRange(64)
                            .updateInterval(1)
                            .build(TinkersNewlife.MOD_ID + ":dreadsteel_slash")
            );

    /** 「兵士佩刀」的刀光（§810）：弧形面片 ＋ 弧光贴图 ⇒ 仿拔刀剑的斩击观感 ✓ 纯视觉 ✓ 不存档 ✓ */
    public static final RegistryObject<EntityType<com.mofengbaizhi.tinkersnewlife.content.entity.SoldierSlashEntity>> SOLDIER_SLASH =
            ENTITIES.register("soldier_slash",
                    () -> EntityType.Builder
                            .<com.mofengbaizhi.tinkersnewlife.content.entity.SoldierSlashEntity>of(
                                    com.mofengbaizhi.tinkersnewlife.content.entity.SoldierSlashEntity::new,
                                    MobCategory.MISC)
                            .sized(0.6f, 0.6f)
                            .clientTrackingRange(10)
                            .updateInterval(1)
                            .noSave()
                            .build(TinkersNewlife.MOD_ID + ":soldier_slash")
            );

    public static final RegistryObject<EntityType<FlyingSwordEntity>> FLYING_SWORD =
        ENTITIES.register("flying_sword",
                () -> EntityType.Builder.<FlyingSwordEntity>of(FlyingSwordEntity::new, MobCategory.MISC)
                        .sized(0.5f, 0.5f)
                        .clientTrackingRange(64)
                        .updateInterval(1)
                        .build(TinkersNewlife.MOD_ID + ":flying_sword")
        );

    public static final RegistryObject<EntityType<FlyingSwordFootEntity>> FLYING_SWORD_FOOT =
        ENTITIES.register("flying_sword_foot",
                () -> EntityType.Builder.<FlyingSwordFootEntity>of(FlyingSwordFootEntity::new, MobCategory.MISC)
                        .sized(0.5f, 0.1f)  // 扁平的碰撞盒，几乎无碰撞
                        .clientTrackingRange(64)
                        .updateInterval(1)
                        .build(TinkersNewlife.MOD_ID + ":flying_sword_foot")
        );

    /** 悠悠球实体 */
    public static final RegistryObject<EntityType<YoYoEntity>> YO_YO =
        ENTITIES.register("yo_yo",
                () -> EntityType.Builder.<YoYoEntity>of(YoYoEntity::new, MobCategory.MISC)
                        .sized(0.5f, 0.5f)
                        .clientTrackingRange(64)
                        .updateInterval(1)
                        .build(TinkersNewlife.MOD_ID + ":yo_yo")
        );

    /** 领域视觉实体（黑色空心圆球线框，纯绘制形状） */
    public static final RegistryObject<EntityType<DomainVisualEntity>> DOMAIN_VISUAL =
        ENTITIES.register("domain_visual",
                () -> EntityType.Builder.<DomainVisualEntity>of(DomainVisualEntity::new, MobCategory.MISC)
                        .sized(0.1f, 0.1f)   // 几乎无碰撞盒，纯视觉
                        .clientTrackingRange(64)
                        .updateInterval(1)
                        .build(TinkersNewlife.MOD_ID + ":domain_visual")
        );

    /** 咒力核心仪式·信标光柱（纯视觉，无碰撞；渲染走原版 BeaconRenderer） */
    public static final RegistryObject<EntityType<RitualBeamEntity>> RITUAL_BEAM =
        ENTITIES.register("ritual_beam",
                () -> EntityType.Builder.<RitualBeamEntity>of(RitualBeamEntity::new, MobCategory.MISC)
                        .sized(0.1f, 0.1f)   // 纯视觉
                        .clientTrackingRange(64)
                        .updateInterval(20)
                        .build(TinkersNewlife.MOD_ID + ":ritual_beam")
        );
    /** 灶·开 火焰箭（笔直慢速，命中爆炸） */
    public static final RegistryObject<EntityType<FlameArrowEntity>> FLAME_ARROW =
        ENTITIES.register("flame_arrow",
                () -> EntityType.Builder.<FlameArrowEntity>of(FlameArrowEntity::new, MobCategory.MISC)
                        .sized(0.5f, 0.5f)
                        .clientTrackingRange(64)
                        .updateInterval(1)
                        .build(TinkersNewlife.MOD_ID + ":flame_arrow")
        );

    /** 赤血操术·超新星 血球（微小血球，0.8s 后爆炸，纯视觉/伤害载体） */
    public static final RegistryObject<EntityType<BloodNovaEntity>> BLOOD_NOVA =
        ENTITIES.register("blood_nova",
                () -> EntityType.Builder.<BloodNovaEntity>of(BloodNovaEntity::new, MobCategory.MISC)
                        .sized(0.2f, 0.2f)   // 直径约 0.2 格
                        .clientTrackingRange(64)
                        .updateInterval(1)
                        .build(TinkersNewlife.MOD_ID + ":blood_nova")
        );

    // ============================================================
    //  十种影法术 式神（每个继承原版生物，渲染/动画/纹理/碰撞箱全复用原版）
    // ============================================================

    public static final RegistryObject<EntityType<ShikigamiWolf>> SHIKIGAMI_WOLF =
        ENTITIES.register("shikigami_wolf",
                () -> EntityType.Builder.<ShikigamiWolf>of(ShikigamiWolf::new, MobCategory.CREATURE)
                        .sized(0.6f, 0.85f).clientTrackingRange(64).updateInterval(2)
                        .build(TinkersNewlife.MOD_ID + ":shikigami_wolf"));

    public static final RegistryObject<EntityType<ShikigamiPhantom>> SHIKIGAMI_PHANTOM =
        ENTITIES.register("shikigami_phantom",
                () -> EntityType.Builder.<ShikigamiPhantom>of(ShikigamiPhantom::new, MobCategory.CREATURE)
                        .sized(0.9f, 0.5f).clientTrackingRange(64).updateInterval(2)
                        .build(TinkersNewlife.MOD_ID + ":shikigami_phantom"));

    public static final RegistryObject<EntityType<ShikigamiSilverfish>> SHIKIGAMI_SILVERFISH =
        ENTITIES.register("shikigami_silverfish",
                () -> EntityType.Builder.<ShikigamiSilverfish>of(ShikigamiSilverfish::new, MobCategory.CREATURE)
                        .sized(0.4f, 0.3f).clientTrackingRange(64).updateInterval(2)
                        .build(TinkersNewlife.MOD_ID + ":shikigami_silverfish"));

    public static final RegistryObject<EntityType<ShikigamiFrog>> SHIKIGAMI_FROG =
        ENTITIES.register("shikigami_frog",
                () -> EntityType.Builder.<ShikigamiFrog>of(ShikigamiFrog::new, MobCategory.CREATURE)
                        .sized(0.5f, 0.5f).clientTrackingRange(64).updateInterval(2)
                        .build(TinkersNewlife.MOD_ID + ":shikigami_frog"));

    public static final RegistryObject<EntityType<ShikigamiPig>> SHIKIGAMI_PIG =
        ENTITIES.register("shikigami_pig",
                () -> EntityType.Builder.<ShikigamiPig>of(ShikigamiPig::new, MobCategory.CREATURE)
                        .sized(0.9f, 0.9f).clientTrackingRange(64).updateInterval(2)
                        .build(TinkersNewlife.MOD_ID + ":shikigami_pig"));

    public static final RegistryObject<EntityType<ShikigamiRabbit>> SHIKIGAMI_RABBIT =
        ENTITIES.register("shikigami_rabbit",
                () -> EntityType.Builder.<ShikigamiRabbit>of(ShikigamiRabbit::new, MobCategory.CREATURE)
                        .sized(0.4f, 0.5f).clientTrackingRange(64).updateInterval(2)
                        .build(TinkersNewlife.MOD_ID + ":shikigami_rabbit"));

    public static final RegistryObject<EntityType<ShikigamiGoat>> SHIKIGAMI_GOAT =
        ENTITIES.register("shikigami_goat",
                () -> EntityType.Builder.<ShikigamiGoat>of(ShikigamiGoat::new, MobCategory.CREATURE)
                        .sized(0.9f, 1.3f).clientTrackingRange(64).updateInterval(2)
                        .build(TinkersNewlife.MOD_ID + ":shikigami_goat"));

    public static final RegistryObject<EntityType<ShikigamiCow>> SHIKIGAMI_COW =
        ENTITIES.register("shikigami_cow",
                () -> EntityType.Builder.<ShikigamiCow>of(ShikigamiCow::new, MobCategory.CREATURE)
                        .sized(0.9f, 1.4f).clientTrackingRange(64).updateInterval(2)
                        .build(TinkersNewlife.MOD_ID + ":shikigami_cow"));

    public static final RegistryObject<EntityType<ShikigamiSheep>> SHIKIGAMI_SHEEP =
        ENTITIES.register("shikigami_sheep",
                () -> EntityType.Builder.<ShikigamiSheep>of(ShikigamiSheep::new, MobCategory.CREATURE)
                        .sized(0.9f, 1.3f).clientTrackingRange(64).updateInterval(2)
                        .build(TinkersNewlife.MOD_ID + ":shikigami_sheep"));

    public static final RegistryObject<EntityType<ShikigamiIronGolem>> SHIKIGAMI_IRON_GOLEM =
        ENTITIES.register("shikigami_iron_golem",
                () -> EntityType.Builder.<ShikigamiIronGolem>of(ShikigamiIronGolem::new, MobCategory.CREATURE)
                        .sized(1.4f, 2.7f).clientTrackingRange(64).updateInterval(2)
                        .build(TinkersNewlife.MOD_ID + ":shikigami_iron_golem"));

    /** 黑鸟操术 黑鸟（蝙蝠，玩家视角转移载体） */
    public static final RegistryObject<EntityType<com.mofengbaizhi.tinkersnewlife.content.entity.BlackBirdEntity>> BLACK_BIRD =
        ENTITIES.register("black_bird",
                () -> EntityType.Builder.<com.mofengbaizhi.tinkersnewlife.content.entity.BlackBirdEntity>of(
                                com.mofengbaizhi.tinkersnewlife.content.entity.BlackBirdEntity::new, MobCategory.MISC)
                        .sized(0.5f, 0.9f).clientTrackingRange(64).updateInterval(1)
                        .build(TinkersNewlife.MOD_ID + ":black_bird"));

    /** 傀儡操术 铁傀儡 / 雪傀儡（玩家视角转移操控）/ 雪傀儡雪球弹道 */
    public static final RegistryObject<EntityType<com.mofengbaizhi.tinkersnewlife.content.entity.PuppetIronGolem>> PUPPET_IRON_GOLEM =
        ENTITIES.register("puppet_iron_golem",
                () -> EntityType.Builder.<com.mofengbaizhi.tinkersnewlife.content.entity.PuppetIronGolem>of(
                                com.mofengbaizhi.tinkersnewlife.content.entity.PuppetIronGolem::new, MobCategory.CREATURE)
                        .sized(1.4f, 2.7f).clientTrackingRange(64).updateInterval(2)
                        .build(TinkersNewlife.MOD_ID + ":puppet_iron_golem"));

    public static final RegistryObject<EntityType<com.mofengbaizhi.tinkersnewlife.content.entity.PuppetSnowGolem>> PUPPET_SNOW_GOLEM =
        ENTITIES.register("puppet_snow_golem",
                () -> EntityType.Builder.<com.mofengbaizhi.tinkersnewlife.content.entity.PuppetSnowGolem>of(
                                com.mofengbaizhi.tinkersnewlife.content.entity.PuppetSnowGolem::new, MobCategory.CREATURE)
                        .sized(0.7f, 1.9f).clientTrackingRange(64).updateInterval(2)
                        .build(TinkersNewlife.MOD_ID + ":puppet_snow_golem"));

    public static final RegistryObject<EntityType<com.mofengbaizhi.tinkersnewlife.content.entity.PuppetSnowball>> PUPPET_SNOWBALL =
        ENTITIES.register("puppet_snowball",
                () -> EntityType.Builder.<com.mofengbaizhi.tinkersnewlife.content.entity.PuppetSnowball>of(
                                com.mofengbaizhi.tinkersnewlife.content.entity.PuppetSnowball::new, MobCategory.MISC)
                        .sized(0.25f, 0.25f).clientTrackingRange(4).updateInterval(10)
                        .build(TinkersNewlife.MOD_ID + ":puppet_snowball"));

    /** 炎熔操术 自爆幻翼（焰羽）：1/8 体型、1 点生命，撞敌自爆 */
    public static final RegistryObject<EntityType<com.mofengbaizhi.tinkersnewlife.content.entity.FlamePhantom>> FLAME_PHANTOM =
        ENTITIES.register("flame_phantom",
                () -> EntityType.Builder.<com.mofengbaizhi.tinkersnewlife.content.entity.FlamePhantom>of(
                                com.mofengbaizhi.tinkersnewlife.content.entity.FlamePhantom::new, MobCategory.CREATURE)
                        .sized(0.2f, 0.15f).clientTrackingRange(64).updateInterval(1)
                        .build(TinkersNewlife.MOD_ID + ":flame_phantom"));

    /** 咒灵操术 黑色漩涡弹（反转·虚式直射） */
    public static final RegistryObject<EntityType<com.mofengbaizhi.tinkersnewlife.content.entity.SpiritVortexEntity>> SPIRIT_VORTEX =
        ENTITIES.register("spirit_vortex",
                () -> EntityType.Builder.<com.mofengbaizhi.tinkersnewlife.content.entity.SpiritVortexEntity>of(
                                com.mofengbaizhi.tinkersnewlife.content.entity.SpiritVortexEntity::new, MobCategory.MISC)
                        .sized(0.4f, 0.4f).clientTrackingRange(64).updateInterval(1)
                        .build(TinkersNewlife.MOD_ID + ":spirit_vortex"));

    /** 天空操术 宇守罗弹（反转·追踪弹，命中碎冰击飞） */
    public static final RegistryObject<EntityType<com.mofengbaizhi.tinkersnewlife.content.entity.SkyUsoraBoltEntity>> SKY_USORA_BOLT =
        ENTITIES.register("sky_usora_bolt",
                () -> EntityType.Builder.<com.mofengbaizhi.tinkersnewlife.content.entity.SkyUsoraBoltEntity>of(
                                com.mofengbaizhi.tinkersnewlife.content.entity.SkyUsoraBoltEntity::new, MobCategory.MISC)
                        .sized(0.5f, 0.5f).clientTrackingRange(64).updateInterval(1)
                        .build(TinkersNewlife.MOD_ID + ":sky_usora_bolt"));

    /** 投射咒法 玩家虚影（触碰触发增益） */
    public static final RegistryObject<EntityType<com.mofengbaizhi.tinkersnewlife.content.entity.ProjectionPhantomEntity>> PROJECTION_PHANTOM =
        ENTITIES.register("projection_phantom",
                () -> EntityType.Builder.<com.mofengbaizhi.tinkersnewlife.content.entity.ProjectionPhantomEntity>of(
                                com.mofengbaizhi.tinkersnewlife.content.entity.ProjectionPhantomEntity::new, MobCategory.MISC)
                        .sized(0.6f, 1.8f).clientTrackingRange(64).updateInterval(1)
                        .build(TinkersNewlife.MOD_ID + ":projection_phantom"));

    /** 无下限·苍/赫/茈 咒力球体（类型由实体数据区分：0=苍 1=赫 2=茈） */
    public static final RegistryObject<EntityType<com.mofengbaizhi.tinkersnewlife.content.entity.CursedOrbEntity>> CURSED_ORB =
        ENTITIES.register("cursed_orb",
                () -> EntityType.Builder.<com.mofengbaizhi.tinkersnewlife.content.entity.CursedOrbEntity>of(
                                com.mofengbaizhi.tinkersnewlife.content.entity.CursedOrbEntity::new, MobCategory.MISC)
                        .sized(0.4f, 0.4f).clientTrackingRange(64).updateInterval(1)
                        .build(TinkersNewlife.MOD_ID + ":cursed_orb"));

    /** 咒力外放 顺转能量弹（纯粹咒力光弹，命中单体高伤） */
    public static final RegistryObject<EntityType<com.mofengbaizhi.tinkersnewlife.content.entity.CurseBoltEntity>> CURSE_BOLT =
        ENTITIES.register("curse_bolt",
                () -> EntityType.Builder.<com.mofengbaizhi.tinkersnewlife.content.entity.CurseBoltEntity>of(
                                com.mofengbaizhi.tinkersnewlife.content.entity.CurseBoltEntity::new, MobCategory.MISC)
                        .sized(0.3f, 0.3f).clientTrackingRange(64).updateInterval(1)
                        .build(TinkersNewlife.MOD_ID + ":curse_bolt"));

    /** 雅各布天梯 法阵（视觉 + 光柱帧伤载体） */
    public static final RegistryObject<EntityType<com.mofengbaizhi.tinkersnewlife.content.entity.JacobLadderEntity>> JACOB_LADDER =
        ENTITIES.register("jacob_ladder",
                () -> EntityType.Builder.<com.mofengbaizhi.tinkersnewlife.content.entity.JacobLadderEntity>of(
                                com.mofengbaizhi.tinkersnewlife.content.entity.JacobLadderEntity::new, MobCategory.MISC)
                        .sized(0.1f, 0.1f).clientTrackingRange(64).updateInterval(1)
                        .build(TinkersNewlife.MOD_ID + ":jacob_ladder"));

    /** 狱门疆（放置在地面的立方体咒具实体，边长 0.25） */
    public static final RegistryObject<EntityType<com.mofengbaizhi.tinkersnewlife.content.gourd.GourdJailEntity>> GOURD_JAIL =
        ENTITIES.register("gourd_jail",
                () -> EntityType.Builder.<com.mofengbaizhi.tinkersnewlife.content.gourd.GourdJailEntity>of(
                                com.mofengbaizhi.tinkersnewlife.content.gourd.GourdJailEntity::new, MobCategory.MISC)
                        .sized(0.25f, 0.25f).clientTrackingRange(64).updateInterval(1)
                        .build(TinkersNewlife.MOD_ID + ":gourd_jail"));

    /** 中立商人「墨默」（玩家模型渲染，教堂/村钟前满月刷新，售卖咒具/咒术水晶/旧日遗物） */
    public static final RegistryObject<EntityType<com.mofengbaizhi.tinkersnewlife.content.entity.MomoMerchant>> MOMO_MERCHANT =
        ENTITIES.register("momo_merchant",
                () -> EntityType.Builder.<com.mofengbaizhi.tinkersnewlife.content.entity.MomoMerchant>of(
                                com.mofengbaizhi.tinkersnewlife.content.entity.MomoMerchant::new, MobCategory.CREATURE)
                        // 模型 ×0.85（用户口径「0.7 太小了」§491）⇒ 判定箱同步缩：0.6*0.85=0.51 / 1.8*0.85=1.53 ✓
                        .sized(0.51f, 1.53f).clientTrackingRange(16).updateInterval(3)
                        .build(TinkersNewlife.MOD_ID + ":momo_merchant"));

    /** TNL850 Boss「克图露·墨默」（★复用商人墨默模型 ✓ 自带血条 ✓） */
    public static final RegistryObject<EntityType<com.mofengbaizhi.tinkersnewlife.content.entity.KtuluMomo>> KTULU_MOMO =
            ENTITIES.register("ktulu_momo",
                    () -> EntityType.Builder.<com.mofengbaizhi.tinkersnewlife.content.entity.KtuluMomo>of(
                                    com.mofengbaizhi.tinkersnewlife.content.entity.KtuluMomo::new, MobCategory.MONSTER)
                            .sized(0.51f, 1.53f).clientTrackingRange(16).updateInterval(3)
                            .fireImmune()
                            .build(TinkersNewlife.MOD_ID + ":ktulu_momo"));

    /** TNL1282 拉莱耶之影：墨默的分身仆从（★不走 Boss 逻辑 ⇒ 见 MomoShadow） */
    public static final RegistryObject<EntityType<com.mofengbaizhi.tinkersnewlife.content.entity.MomoShadow>> MOMO_SHADOW =
            ENTITIES.register("ktulu_momo_shadow",
                    () -> EntityType.Builder.<com.mofengbaizhi.tinkersnewlife.content.entity.MomoShadow>of(
                                    com.mofengbaizhi.tinkersnewlife.content.entity.MomoShadow::new, MobCategory.MONSTER)
                            .sized(0.51f, 1.53f).clientTrackingRange(16).updateInterval(3)
                            .fireImmune()
                            .build(TinkersNewlife.MOD_ID + ":ktulu_momo_shadow"));

    /** 十划咒法·弱点实体（金色小球，跟随目标，可被施术者击打触发暴击） */    public static final RegistryObject<EntityType<com.mofengbaizhi.tinkersnewlife.content.entity.WeakPointEntity>> WEAK_POINT =
        ENTITIES.register("weak_point",
                () -> EntityType.Builder.<com.mofengbaizhi.tinkersnewlife.content.entity.WeakPointEntity>of(
                                com.mofengbaizhi.tinkersnewlife.content.entity.WeakPointEntity::new, MobCategory.MISC)
                        .sized(0.4f, 0.4f).clientTrackingRange(64).updateInterval(1)
                        .noSummon()
                        .build(TinkersNewlife.MOD_ID + ":weak_point"));

    /** TNL877 星陨悲叹的箭（★弱追踪／真实伤害／强化箭 ✓） */
    public static final RegistryObject<EntityType<com.mofengbaizhi.tinkersnewlife.content.entity.StarfallArrow>> STARFALL_ARROW =
            ENTITIES.register("starfall_arrow",
                    () -> EntityType.Builder.<com.mofengbaizhi.tinkersnewlife.content.entity.StarfallArrow>of(
                                    com.mofengbaizhi.tinkersnewlife.content.entity.StarfallArrow::new, MobCategory.MISC)
                            .sized(0.5f, 0.5f).clientTrackingRange(8).updateInterval(2)
                            .build(TinkersNewlife.MOD_ID + ":starfall_arrow"));

}
