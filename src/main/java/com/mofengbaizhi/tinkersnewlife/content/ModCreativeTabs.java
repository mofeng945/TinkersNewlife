package com.mofengbaizhi.tinkersnewlife.content;
import com.mofengbaizhi.tinkersnewlife.content.codex.CodexItems;
import com.mofengbaizhi.tinkersnewlife.content.codex.CodexStats;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.item.CurseCoreItem;
import com.mofengbaizhi.tinkersnewlife.content.item.DragonStaffItem;
import com.mofengbaizhi.tinkersnewlife.content.item.FlyingSwordItem;
import com.mofengbaizhi.tinkersnewlife.content.item.ModularStaffItem;
import com.mofengbaizhi.tinkersnewlife.content.item.SilentGloveItem;
import com.mofengbaizhi.tinkersnewlife.content.item.WarScytheItem;
import com.mofengbaizhi.tinkersnewlife.content.item.YoYoItem;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.materials.definition.IMaterial;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.stats.MaterialStatsId;
import slimeknights.tconstruct.library.tools.definition.module.material.ToolMaterialHook;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.definition.ToolDefinition;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.part.ToolPartItem;

import java.util.Collection;
import java.util.List;

public class ModCreativeTabs {

    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, TinkersNewlife.MOD_ID);

    private static final ToolDefinition DRAGON_STAFF_DEFINITION = DragonStaffItem.DRAGON_STAFF_DEFINITION;
    private static final ToolDefinition SILENT_GLOVE_DEFINITION = SilentGloveItem.SILENT_GLOVE_DEFINITION;

    public static final RegistryObject<CreativeModeTab> TINKERS_NEW_LIFE_TAB =
            CREATIVE_MODE_TABS.register("tinkersnewlife",
                    () -> CreativeModeTab.builder()
                            .title(Component.translatable("itemGroup.tinkersnewlife"))
                            .icon(() -> new ItemStack(ModItems.GHELOTH_REMAINS.get()))
                            .withTabsBefore(new ResourceLocation(TinkersNewlife.MOD_ID, "parts"))
                            .displayItems((parameters, output) -> {
                                // ⭐ 已安装帕秋莉时，创造物品栏首位显示本模组手册
                                // （纯注册表操作 + NBT 指定书 id，不引用任何帕秋莉类，未安装则跳过）
                                if (ModList.get().isLoaded("patchouli")) {
                                    Item guideBook = ForgeRegistries.ITEMS.getValue(
                                            new ResourceLocation("patchouli", "guide_book"));
                                    if (guideBook != null) {
                                        ItemStack guide = new ItemStack(guideBook);
                                        guide.getOrCreateTag().putString("patchouli:book", TinkersNewlife.MOD_ID + ":guide");
                                        output.accept(guide);
                                    }
                                }

                                output.accept(ModItems.ANCIENT_CULTIVATION_PAGE.get());
                                output.accept(ModItems.ANCIENT_WEAPON_MANUAL.get());
                                output.accept(ModItems.ANCIENT_ASSASSINATION_MANUAL.get());
                                if (ModList.get().isLoaded("iceandfire")) output.accept(ModItems.ANCIENT_DRAGON_TAMING_MANUAL.get());

                                // ----- 基础材料 -----
                                output.accept(ModItems.GHELOTH_REMAINS.get());
                                output.accept(ModItems.NICHOLAS_BLESSING.get());
                                output.accept(ModItems.YELLOW_KING_REMNANT.get());
                                output.accept(ModItems.RLYEH_CALL.get());
                                output.accept(ModItems.ECHO_OF_THE_VOID.get());
                                output.accept(ModItems.ASTRAL_ANCHOR.get());
                                output.accept(ModItems.NEXUS_OF_SPACETIME.get());
                                output.accept(ModItems.DIMENSION_PASS.get());   // §660 维度通行证（一次性开门钥匙）
                                output.accept(ModItems.YOG_SOTHOTH_GATE_KEY.get());
                                output.accept(ModItems.NYARLATHOTEP_DESIRE.get());
                                output.accept(ModItems.DURANDAL_SHARD.get());

                                if (ModList.get().isLoaded("iceandfire")) { output.accept(ModItems.TROLL_MIXTURE.get()); output.accept(ModItems.PIXIE_SILVER.get()); }

                                if (ModList.get().isLoaded("iceandfire")) output.accept(ModItems.DREAD_SOULSTEEL.get());
                                if (ModList.get().isLoaded("iceandfire")) output.accept(ModItems.CRYSTALLIZED_DRAGONBONE.get());
                                // ----- 矿石 -----
                                output.accept(ModItems.GHELOTH_ORE.get());
                                output.accept(ModItems.ELDER_CRYSTAL_ORE.get());   // §519 古老者水晶矿石（只在深暗之域）

                                // ----- 墨默刷怪蛋（位于所有旧日材料之后、匠魂部件之前） -----
                                output.accept(ModItems.MOMO_SPAWN_EGG.get());
                                output.accept(ModItems.ARTIFICE_SLIME_SPAWN_EGG.get());
        output.accept(ModItems.STARFALL_LAMENT.get());   // TNL877
        output.accept(ModItems.AEONIAN_ORDER.get());       // TNL1023 ★恒正秩器 ✓
        output.accept(ModItems.KTULU_MOMO_SPAWN_EGG.get());   // TNL854

                                // ----- ⭐ §1118v 所有流体桶已**移入独立标签页**「流体桶」✓（见 BUCKETS_TAB ✓）-----
                                // ----- 三个联动合金锭/粒/块（铁魔法不在场时拿不到流体 ⇒ 只在它加载时显示 ✓）-----
                                // ⭐ §1118r 邪灵辉锭（诡厄巫法＋神秘遗物**同时在场**才条件注册 ✓）：
                                //   用 acceptItemIfPresent ⇒ 未注册时返回 null ⇒ **自动跳过** ✓
                                acceptItemIfPresent(output, "sinister_glow_ingot");
                                acceptItemIfPresent(output, "stellar_steel");
                                acceptItemIfPresent(output, "artifice_slime");
        // 纯合金流体的"物品形态"（浇铸回环的另一半）：物品本身常驻注册，但铁魔法不在场时拿不到流体，
        // 所以在创造栏里只在铁魔法加载时显示 ✓
        if (anyLoaded("irons_spellbooks")) {
            acceptItemIfPresent(output, "magic_gold_ingot");
            acceptItemIfPresent(output, "holy_spirit_ingot");
            acceptItemIfPresent(output, "origin_alloy_ingot");
            // 粒与储存块（与三个锭配对的常规形态）
            acceptItemIfPresent(output, "magic_gold_nugget");
            acceptItemIfPresent(output, "holy_spirit_nugget");
            acceptItemIfPresent(output, "origin_alloy_nugget");
            acceptItemIfPresent(output, "magic_gold_storage_block");
            acceptItemIfPresent(output, "holy_spirit_storage_block");
            acceptItemIfPresent(output, "origin_alloy_storage_block");
        }

                                // ----- ⭐ §1118v 铸模与部件已**移入独立标签页**「部件与铸模」✓（见 PARTS_TAB ✓）-----
                                // ----- 巫师套装的两个专属部件（盔甲统计 ⇒ 只带护甲特性 ✓）-----
                                output.accept(ModItems.CONSCIENCE.get());
                                output.accept(ModItems.PLANETARIUM.get());   // 星象仪：工具类饰品（图标随当日月相变 ✓）

                                // ----- ⭐ §1118v 成品工具已**移入独立标签页**「成品工具」✓（见 TOOLS_TAB ✓）-----

                                // ----- 咒具 -----
                                output.accept(ModItems.TIAN_NI_HUO.get());
                                output.accept(ModItems.YOU_YUN.get());
                                output.accept(ModItems.GOURD_JAIL.get());
                                output.accept(ModItems.BOUNDARY_FRAGMENT.get());
                                output.accept(ModItems.LIFE_LAMP_RING.get());   // 命灯指轮（戒指槽饰品）
                                output.accept(ModItems.COGNITIVE_MASK.get());    // 双向认知阻碍面具（头饰）
                                output.accept(ModItems.INDUSTRIAL_PIONEER_CERTIFICATE.get());   // 工业开拓之证（§738 charm 槽饰品）
                                // 同心戒：成对产出 —— 创造栏直接给"一对"（两枚独立栈，共用同一成对印记）
                                for (ItemStack twin :
                                        com.mofengbaizhi.tinkersnewlife.content.item.RingOfOneMindItem
                                                .newPairStacks(ModItems.RING_OF_ONE_MIND.get())) {
                                    output.accept(twin);
                                }

                                // ----- 咒言术残卷（学习咒言词条）-----
                                output.accept(ModItems.ANCIENT_CURSED_SCROLL.get());
                                acceptItemIfPresent(output, "artifice_manuscript");

                                // ----- 封呪瓶（咒力容器饰品）+ 其专属流体「咒力残秽」的桶 -----
                                output.accept(ModItems.CURSE_BOTTLE.get());
                                output.accept(ModItems.CURSE_VAULT.get());

                                // ----- 古老者水晶（§519 P1：EE 容器；放副手/饰品可为施法供能）-----
                                output.accept(ModItems.ELDER_CRYSTAL.get());
                                output.accept(ModItems.ELDER_CRYSTAL_BLOCK.get());
                                // ----- 魔力台座（§523：水晶唯一的充电方式 —— 亮度越低充得越快）-----
                                output.accept(ModItems.ELDER_MANA_PEDESTAL.get());
                                // ----- §557 EE 网络：抽取方块（抽 EE 推给邻居）+ 万用能量转化器（各种能量 ⇒ FE）-----
                                output.accept(ModItems.EE_EXTRACTOR.get());
                                output.accept(ModItems.ENERGY_CONVERTER.get());

                                // ----- §910 帕秋莉的百宝书（吞噬帕秋莉书 ⇒ 一本里查阅全部 ✓）-----
                                if (com.mofengbaizhi.tinkersnewlife.integration.IntegrationLoader.isPatchouli()) output.accept(ModItems.PATCHOULI_COMPENDIUM.get());

                                // ----- §1096 唱片「墨封白织的唱片」（放进原版唱片机 ⇒ 16 格内的 fufu 一起跳舞 ✓）-----
                                output.accept(ModItems.MUSIC_DISC_DOLL_MUSIC.get());
            output.accept(ModItems.MUSIC_DISC_TELL_ME.get());
            output.accept(ModItems.PORTABLE_TINKERS_ANVIL.get());
            output.accept(ModItems.PORTABLE_CRAFTING_STATION.get());
            output.accept(ModItems.PORTABLE_TOOLKIT.get());
            output.accept(ModItems.PORTABLE_CAST_CHEST.get());
            output.accept(ModItems.PORTABLE_PART_BUILDER.get());
            output.accept(ModItems.PORTABLE_MODIFIER_WORKTABLE.get());
            output.accept(ModItems.PORTABLE_PART_CHEST.get());

                                // §1081：全部 fufu 已从这里**移出** ✓ ⇒ 本栏（匠魂新生）不再出现任何 fufu ✓，
                                // 它们单独占一页创造栏（见下面的 FUMO_TAB ✓）。
                                // 本栏其它物品的先后顺序**一格没动** ✓（原 §905/§1079 的"整组排最后"随之作废 ✓）。
                            })
                            .build()
            );

    /**
     * ⭐ §1118v <b>「部件与铸模」独立创造栏</b>（用户口径 ✓）：
     * 「整理一下我的创造标签页：**部件和铸模一个标签栏** ✓ 成品工具一个标签栏 ✓ 流体桶一个标签栏 ✓
     * 其他物品一个标签栏 ✓ 并且尽量让他们**挨在一起**（包括 fumo）」✓
     *
     * <p>⚠ 排序靠**注册顺序** ✓（Forge 1.20.1 如此 ✓ 见 {@link #FUMO_TAB} 的注释 ✓）
     * ⇒ 本栏注册在「匠魂新生」之后 ✓ ⇒ 四栏 ＋ fumo 自然是**连着的** ✓。
     */
    public static final RegistryObject<CreativeModeTab> PARTS_TAB =
            CREATIVE_MODE_TABS.register("parts",
                    () -> CreativeModeTab.builder()
                            .title(Component.translatable("itemGroup.tinkersnewlife.parts"))
                            .icon(() -> new ItemStack(ModItems.ROBE_LACE.get()))
                            .withTabsBefore(new ResourceLocation(TinkersNewlife.MOD_ID, "tools"))
                            .displayItems((parameters, output) -> {
                                // ----- 铸模（联动工具的铸模仅在对应 mod 加载时显示）-----
                                if (anyLoaded("iceandfire")) {
                                    output.accept(ModItems.DRAGON_CORE_CAST.get());
                                    output.accept(ModItems.DRAGON_CORE_SAND_CAST.get());
                                    output.accept(ModItems.DRAGON_CORE_RED_SAND_CAST.get());
                                }
                                if (anyLoaded("irons_spellbooks", "goety")) {
                                    output.accept(ModItems.SPELL_CORE_CAST.get());
                                    output.accept(ModItems.SPELL_CORE_SAND_CAST.get());
                                    output.accept(ModItems.SPELL_CORE_RED_SAND_CAST.get());
                                }
                                if (anyLoaded("irons_spellbooks")) {
                                    CodexItems.CASTS.forEach(cast -> output.accept(cast.get()));
                                    CodexItems.PARTS.forEach(part -> addAllPartVariants(output, part.get()));
                                }
                                output.accept(ModItems.YO_YO_WHEEL_CAST.get());
                                output.accept(ModItems.YO_YO_WHEEL_SAND_CAST.get());
                                output.accept(ModItems.YO_YO_WHEEL_RED_SAND_CAST.get());
                                output.accept(ModItems.YO_YO_SPOOL_CAST.get());
                                output.accept(ModItems.YO_YO_SPOOL_SAND_CAST.get());
                                output.accept(ModItems.YO_YO_SPOOL_RED_SAND_CAST.get());
                                output.accept(ModItems.ROBE_LACE_CAST.get());
                                output.accept(ModItems.ROBE_LACE_SAND_CAST.get());
                                output.accept(ModItems.ROBE_LACE_RED_SAND_CAST.get());
                                // ----- 部件（材质变体；联动工具的部件同样受来源 mod 门控）-----
                                if (anyLoaded("iceandfire")) {
                                    addAllPartVariants(output, ModItems.DRAGON_CORE.get());
                                }
                                if (anyLoaded("irons_spellbooks", "goety")) {
                                    addAllPartVariants(output, ModItems.SPELL_CORE.get());
                                }
                                addAllPartVariants(output, ModItems.YO_YO_WHEEL.get());
                                addAllPartVariants(output, ModItems.YO_YO_SPOOL.get());
                                addAllPartVariants(output, ModItems.ROBE_LACE.get());
                                output.accept(ModItems.MAGIC_CLOTH.get());   // 魔法布料是普通物品 ✓（不再是部件）
                                // ⚠ 咒力核心部件仍**不列出**（易与成品混淆 ✓ 与主栏口径一致 ✓）
                            })
                            .build()
            );

    /**
     * ⭐ §1118v <b>「成品工具」独立创造栏</b>（用户口径 ✓）—— 全部匠魂成品工具/护甲/咒具武器 ✓
     * （原样照搬主栏那批 {@code addAllToolVariants} ✓ 一件不多一件不少 ✓）。
     */
    public static final RegistryObject<CreativeModeTab> TOOLS_TAB =
            CREATIVE_MODE_TABS.register("tools",
                    () -> CreativeModeTab.builder()
                            .title(Component.translatable("itemGroup.tinkersnewlife.tools"))
                            .icon(() -> new ItemStack(ModItems.DURANDAL_SWORD.get()))
                            .withTabsBefore(new ResourceLocation(TinkersNewlife.MOD_ID, "buckets"))
                            .displayItems((parameters, output) -> {
                                if (anyLoaded("iceandfire")) {
                                    addAllToolVariants(output, DRAGON_STAFF_DEFINITION, ModItems.DRAGON_STAFF.get());
                                }
                                addAllToolVariants(output, SILENT_GLOVE_DEFINITION, ModItems.SILENT_GLOVE.get());
                                addAllToolVariants(output, WarScytheItem.WAR_SCYTHE_DEFINITION, ModItems.WAR_SCYTHE.get());
                                // ⭐ §1124 长短刃（一件工具两形态 ✓ 手持时主副手各一把 ✓ 原版 F 交换 ✓）
                                addAllToolVariants(output,
                                        com.mofengbaizhi.tinkersnewlife.content.item.LongShortBladeItem.LONG_SHORT_BLADE_DEFINITION,
                                        ModItems.LONG_SHORT_BLADE.get());
                                addAllToolVariants(output, com.mofengbaizhi.tinkersnewlife.content.item.TangHengDaoItem.TANG_HENG_DAO_DEFINITION, com.mofengbaizhi.tinkersnewlife.content.ModItems.TANG_HENG_DAO.get());   // §808 唐横刀
                                addAllToolVariants(output, com.mofengbaizhi.tinkersnewlife.content.item.SpearItem.SPEAR_DEFINITION, com.mofengbaizhi.tinkersnewlife.content.ModItems.SPEAR.get());   // §835 长矛
                                addAllToolVariants(output, com.mofengbaizhi.tinkersnewlife.content.item.RapierItem.RAPIER_DEFINITION, com.mofengbaizhi.tinkersnewlife.content.ModItems.RAPIER.get());   // §943 西洋剑
                                addAllToolVariants(output, com.mofengbaizhi.tinkersnewlife.content.item.SlingshotItem.SLINGSHOT_DEFINITION, ModItems.SLINGSHOT.get());
                                addAllToolVariants(output, com.mofengbaizhi.tinkersnewlife.content.item.WhipItem.WHIP_DEFINITION, ModItems.WHIP.get());   // §1047 鞭子
                                if (anyLoaded("irons_spellbooks", "goety")) {
                                    addAllToolVariants(output, ModularStaffItem.MODULAR_STAFF_DEFINITION, ModItems.MODULAR_STAFF.get());
                                }
                                if (anyLoaded("irons_spellbooks")) {
                                    addSpellbooks(output);
                                }
                                addAllToolVariants(output, FlyingSwordItem.FLYING_SWORD_DEFINITION, ModItems.FLYING_SWORD.get());
                                addAllToolVariants(output, YoYoItem.YO_YO_DEFINITION, ModItems.YO_YO.get());
                                // ----- 巫师套装（四件套 · 部件式）-----
                                addAllToolVariants(output,
                                        ModItems.WIZARD_ARMOR.getArmorDefinition(net.minecraft.world.item.ArmorItem.Type.HELMET),
                                        ModItems.WIZARD_HELMET.get());
                                addAllToolVariants(output,
                                        ModItems.WIZARD_ARMOR.getArmorDefinition(net.minecraft.world.item.ArmorItem.Type.CHESTPLATE),
                                        ModItems.WIZARD_CHESTPLATE.get());
                                addAllToolVariants(output,
                                        ModItems.WIZARD_ARMOR.getArmorDefinition(net.minecraft.world.item.ArmorItem.Type.LEGGINGS),
                                        ModItems.WIZARD_LEGGINGS.get());
                                addAllToolVariants(output,
                                        ModItems.WIZARD_ARMOR.getArmorDefinition(net.minecraft.world.item.ArmorItem.Type.BOOTS),
                                        ModItems.WIZARD_BOOTS.get());
                                addAllToolVariants(output, CurseCoreItem.CURSE_CORE_DEFINITION, ModItems.CURSE_CORE.get());
                                output.accept(ModItems.DURANDAL_SWORD.get());
                            })
                            .build()
            );

    /**
     * ⭐ §1118v <b>「流体桶」独立创造栏</b>（用户口径 ✓）—— 本模组与各联动模组的**全部流体桶** ✓
     * （原生流体直接取字段 ✓ 联动流体按注册名取、缺模组自动跳过 ✓ 与主栏原口径一致 ✓）。
     */
    public static final RegistryObject<CreativeModeTab> BUCKETS_TAB =
            CREATIVE_MODE_TABS.register("buckets",
                    () -> CreativeModeTab.builder()
                            .title(Component.translatable("itemGroup.tinkersnewlife.buckets"))
                            .icon(() -> new ItemStack(ModFluids.GHELOTH_BLOOD.bucket.get()))
                            .withTabsBefore(new ResourceLocation(TinkersNewlife.MOD_ID, "fumo"))
                            .displayItems((parameters, output) -> {
                                // ----- 本模组原生流体 -----
                                output.accept(ModFluids.GHELOTH_BLOOD.bucket.get());
                                output.accept(ModFluids.MOLTEN_NICHOLAS_BLESSING.bucket.get());
                                output.accept(ModFluids.HASTUR_MALICE.bucket.get());
                                output.accept(ModFluids.ASHEN_INK.bucket.get());
                                output.accept(ModFluids.IMPURE_INK.bucket.get());
                                output.accept(ModFluids.MOLTEN_DURANDAL.bucket.get());
                                output.accept(ModFluids.CURSE_RESIDUE.bucket.get());
                                // ----- ⭐ §1118t/u 邪灵辉质与它的合金链四种原料（同条件注册 ✓ 取不到即跳过 ✓）-----
                                acceptItemIfPresent(output, "molten_sinister_glow_bucket");
                                acceptItemIfPresent(output, "liquid_ectoplasm_bucket");
                                acceptItemIfPresent(output, "liquid_evil_bucket");
                                acceptItemIfPresent(output, "watcher_ectoplasm_bucket");
                                acceptItemIfPresent(output, "flowing_stardust_bucket");
                                acceptItemIfPresent(output, "molten_stellar_steel_bucket");
                                // ⭐ §1118w 熔融以太（合金的第六种原料 ✓ 同条件注册 ✓ 取不到即跳过 ✓）
                                acceptItemIfPresent(output, "molten_etherium_bucket");
                                // ----- 冰火传说组：熔融龙钢×3 + 龙血×3 + 悚怖×2 -----
                                acceptItemIfPresent(output, "molten_dragonsteel_fire_bucket");
                                acceptItemIfPresent(output, "molten_dragonsteel_ice_bucket");
                                acceptItemIfPresent(output, "molten_ghost_ingot_bucket");
                                acceptItemIfPresent(output, "molten_sapphire_bucket");
                                acceptItemIfPresent(output, "crystal_essence_bucket");
                                acceptItemIfPresent(output, "molten_pixie_silver_bucket");
                                acceptItemIfPresent(output, "molten_dragonsteel_lightning_bucket");
                                acceptItemIfPresent(output, "fire_blood_bucket");
                                acceptItemIfPresent(output, "ice_blood_bucket");
                                acceptItemIfPresent(output, "lightning_blood_bucket");
                                acceptItemIfPresent(output, "molten_dread_bucket");
                                acceptItemIfPresent(output, "molten_dread_soulsteel_bucket");
                                acceptItemIfPresent(output, "molten_dreadsteel_bucket");
                                // ----- 诡厄巫法组 / 启示录组 / 阶梯组 -----
                                acceptItemIfPresent(output, "molten_cursed_metal_bucket");
                                acceptItemIfPresent(output, "molten_dark_metal_bucket");
                                acceptItemIfPresent(output, "unholy_blood_bucket");
                                acceptItemIfPresent(output, "everburning_holy_fire_bucket");
                                acceptItemIfPresent(output, "molten_broken_ring_bucket");
                                acceptItemIfPresent(output, "molten_void_metal_bucket");
                                // ----- 铁魔法联动 -----
                                acceptItemIfPresent(output, "primordial_fire_soul_bucket");
                                acceptItemIfPresent(output, "molten_arcane_ingot_bucket");
                                acceptItemIfPresent(output, "holy_spirit_bucket");
                                acceptItemIfPresent(output, "scorching_ice_bucket");
                                acceptItemIfPresent(output, "liquid_arcane_bucket");
                                acceptItemIfPresent(output, "cinder_ash_bucket");
                                acceptItemIfPresent(output, "molten_pyrium_bucket");
                                acceptItemIfPresent(output, "molten_mithril_bucket");
                                acceptItemIfPresent(output, "magic_gold_essence_bucket");
                                acceptItemIfPresent(output, "origin_polymer_bucket");
                                acceptItemIfPresent(output, "liquid_lightning_bucket");
                                acceptItemIfPresent(output, "liquid_holy_light_bucket");
                            })
                            .build()
            );

    /**
     * §1081 <b>fufu 独立创造栏</b>（用户口径：「把所有的fumo单开一个创造标签页叫匠魂新生·fumo」✓）——
     * 注册 id {@code tinkersnewlife:fumo} ⇒ 标题键 {@code itemGroup.tinkersnewlife.fumo} ✓
     * （zh「匠魂新生·fumo」/ en "Tinkers' New Life · fumo" ✓）。
     *
     * <p>图标＝**第一只 fufu**（{@link FumoMoDoll#FUMO_ITEMS} 的头部＝内置默认皮肤 ✓）；
     * 列表为空 / 取不到物品时退回 {@link ItemStack#EMPTY} ✓ —— 图标供给器是在界面打开时跑的，
     * 抛异常会连累整个创造界面 ✗，所以这里兜到死 ✓。
     *
     * <p>内容＝ {@link FumoMoDoll#FUMO_ITEMS} **全部**（默认皮肤在前 + 扫描到的皮肤按名字排序 ✓），
     * 沿用原来那段"取不到 / AIR 就跳过 + 单个失败不影响整栏"的防御写法 ✓。
     *
     * <p>⚠ <b>排序位置</b>：Forge 1.20.1 的创造栏顺序＝注册顺序 ⇒ 本栏排在「匠魂新生」**之后** ✓
     * （这一项没法在本模组侧定制 ✗，只能靠注册先后决定 ✓）。
     */
    public static final RegistryObject<CreativeModeTab> FUMO_TAB =
            CREATIVE_MODE_TABS.register("fumo",
                    () -> CreativeModeTab.builder()
                            .title(Component.translatable("itemGroup.tinkersnewlife.fumo"))
                            .icon(() -> {
                                try {
                                    for (RegistryObject<Item> fumo : FumoMoDoll.FUMO_ITEMS) {
                                        Item fumoItem = fumo.get();
                                        if (fumoItem != null && fumoItem != net.minecraft.world.item.Items.AIR) {
                                            return new ItemStack(fumoItem);
                                        }
                                    }
                                } catch (Throwable t) {
                                    TinkersNewlife.LOGGER.warn("[创造栏] fufu 栏图标取用失败，改用空图标：{}", t.toString());
                                }
                                return ItemStack.EMPTY;   // 一只 fufu 都没有 ⇒ 空图标 ✓（绝不返回 null ✗）
                            })
                            .displayItems((parameters, output) -> {
                                for (RegistryObject<Item> fumo : FumoMoDoll.FUMO_ITEMS) {
                                    try {
                                        Item fumoItem = fumo.get();
                                        if (fumoItem != null && fumoItem != net.minecraft.world.item.Items.AIR) {
                                            output.accept(fumoItem);
                                        }
                                    } catch (Throwable t) {
                                        // 单个皮肤出问题只跳过它 ⇒ 绝不让整个创造栏构建失败 ✗
                                        TinkersNewlife.LOGGER.warn("[创造栏] fufu 皮肤物品加入失败，已跳过：{}", t.toString());
                                    }
                                }
                            })
                            .build()
            );

    // ============================================================
    //  辅助方法：添加所有部件材质变体
    // ============================================================

    private static void addSpellbooks(CreativeModeTab.Output output) {
        Item book = CodexItems.BOOK.get();
        if (book instanceof IModifiable modifiable && CodexItems.DEFINITION.isDataLoaded() && MaterialRegistry.isFullyLoaded()) {
            List<String> names = List.of("leather", "paper", "wood", "flint");
            var parts = new java.util.ArrayList<MaterialVariant>();
            for (int i = 0; i < names.size(); i++) {
                var material = new MaterialId("tconstruct", names.get(i));
                if (!CodexItems.PARTS.get(i).get().canUseMaterial(material)) break;
                parts.add(MaterialVariant.of(material, ""));
            }
            if (parts.size() == names.size()) {
                output.accept(ToolBuildHandler.buildItemFromMaterials(modifiable, new MaterialNBT(parts)));
            }
        }
        addAllToolVariants(output, CodexItems.DEFINITION, book);
    }

    private static void addAllPartVariants(CreativeModeTab.Output output, ToolPartItem partItem) {
        boolean codexPart = CodexStats.isBookPart(partItem.getStatType());
        Collection<IMaterial> materials = MaterialRegistry.getInstance().getAllMaterials();
        for (IMaterial material : materials) {
            MaterialId materialId = material.getIdentifier();
            if (!materialId.getNamespace().equals(TinkersNewlife.MOD_ID)
                    && !(codexPart && materialId.getNamespace().equals("tconstruct") && !material.isHidden())) continue;
            if (!isMaterialDependencyLoaded(materialId)) continue;   // 联动来源 mod 未装 → 创造栏不显示
            // ⭐ 与匠魂本体同款：材料用不了这个部件就跳过（IMaterialItem#setMaterial 遇到不可用材料会
            //    原样返回，结果就是塞进一个"没有材料"的空部件 —— 之前创造栏出问题正是这里）
            if (!partItem.canUseMaterial(materialId)) continue;

            try {
                ItemStack stack = new ItemStack(partItem);
                partItem.setMaterial(stack, materialId);

                if (!stack.isEmpty()) {
                    output.accept(stack);
                }
            } catch (Throwable t) {
                // 单个材料出问题（缺统计等）只跳过它，绝不让整个创造栏构建失败
                TinkersNewlife.LOGGER.warn("[创造栏] 部件 {} 的材料变体 {} 生成失败，已跳过：{}",
                        partItem, materialId, t.toString());
            }
        }
    }

    // ============================================================
    //  联动内容过滤：工具/部件/铸模/流体桶等依赖其它 mod 的条目，对应 mod 未加载则不显示
    // ============================================================

    /** 任一列出的 mod 已加载（联动工具需任一施法/龙 mod 在场才显示） */
    private static boolean anyLoaded(String... mods) {
        for (String m : mods) {
            if (com.mofengbaizhi.tinkersnewlife.integration.IntegrationLoader.isLoaded(m)) return true;
        }
        return false;
    }

    /**
     * 按注册名把物品加入创造栏；物品不存在则跳过。
     * <p>联动内容的注册点都在 {@code integration/<modid>/} 里（模组不在场 → 整组不注册），
     * 所以公共代码只能按注册名取用，绝不引用联动类的静态字段。
     * <p>⚠ {@link com.mofengbaizhi.tinkersnewlife.integration.IntegrationLoader#item(String)} 已处理
     * "Forge 对不存在的 id 返回默认值 AIR"的陷阱（AIR 的 ItemStack 计数是 0，塞进创造栏会抛
     * {@code The stack count must be 1}）；这里再兜一道，AIR 一律不加。
     */
    private static void acceptItemIfPresent(CreativeModeTab.Output output, String itemPath) {
        net.minecraft.world.item.Item item =
                com.mofengbaizhi.tinkersnewlife.integration.IntegrationLoader.item(itemPath);
        if (item != null && item != net.minecraft.world.item.Items.AIR) output.accept(item);
    }

    // ============================================================
    //  联动材料过滤：材料原料来自其它 mod（诡厄/冰火）时，该 mod 未加载则不显示在创造栏
    // ============================================================

    /** 材料 id（不含命名空间）→ 原料来源 mod；无映射 = 本 mod 原生材料 */
    private static final java.util.Map<String, String> MATERIAL_SOURCE_MOD = new java.util.HashMap<>();
    static {
        MATERIAL_SOURCE_MOD.put("cursed_metal", "goety");        // 诡厄诅咒金属锭
        MATERIAL_SOURCE_MOD.put("dark_metal", "goety");          // 诡厄黑暗金属锭
        MATERIAL_SOURCE_MOD.put("divine_gold", "goety_revelation");   // 神灵金（诡厄启示录联动材料：broken_halo/ascension_halo）
        MATERIAL_SOURCE_MOD.put("dragonsteel_fire", "iceandfire");
        MATERIAL_SOURCE_MOD.put("dragonsteel_ice", "iceandfire");
        MATERIAL_SOURCE_MOD.put("amphithere_feather", "iceandfire");
        MATERIAL_SOURCE_MOD.put("sea_serpent_fang", "iceandfire");
        MATERIAL_SOURCE_MOD.put("stymphalian_feather", "iceandfire");
        MATERIAL_SOURCE_MOD.put("ghost_ingot", "iceandfire");
        MATERIAL_SOURCE_MOD.put("stellar_steel", "enigmaticlegacy");
        MATERIAL_SOURCE_MOD.put("dread_soulsteel", "iceandfire");
        MATERIAL_SOURCE_MOD.put("crystallized_dragonbone", "iceandfire");
        MATERIAL_SOURCE_MOD.put("pixie_silver", "iceandfire");
        MATERIAL_SOURCE_MOD.put("sea_beast_scales", "iceandfire");
        MATERIAL_SOURCE_MOD.put("death_worm_chitin", "iceandfire");
        MATERIAL_SOURCE_MOD.put("deathworm_tongue", "iceandfire");
        MATERIAL_SOURCE_MOD.put("hydra_fang", "iceandfire");
        MATERIAL_SOURCE_MOD.put("myrmex_chitin", "iceandfire");
        MATERIAL_SOURCE_MOD.put("troll_matter", "iceandfire");
        MATERIAL_SOURCE_MOD.put("dragon_scales", "iceandfire");
        MATERIAL_SOURCE_MOD.put("dragonsteel_lightning", "iceandfire");
        MATERIAL_SOURCE_MOD.put("dreadsteel", "iceandfire");     // 悚怖碎片来自冰火
        MATERIAL_SOURCE_MOD.put("dragonbone", "iceandfire");     // 龙骨
        MATERIAL_SOURCE_MOD.put("void_metal", "goety_ladder");   // §730 虚空金属（虚空金属锭来自阶梯 ✓）
    }

    /** 材料是否可用：原生材料恒可用；联动材料仅其来源 mod 已加载时可用 */
    private static boolean isMaterialDependencyLoaded(MaterialId materialId) {
        String sourceMod = MATERIAL_SOURCE_MOD.get(materialId.getPath());
        if (sourceMod == null) return true;
        return com.mofengbaizhi.tinkersnewlife.integration.IntegrationLoader.isLoaded(sourceMod);
    }

    // ============================================================
    //  辅助方法：添加所有工具材质变体（部件清单取自 ToolDefinition，与匠魂本体一致）
    // ============================================================

    private static void addAllToolVariants(CreativeModeTab.Output output, ToolDefinition definition, Item toolItem) {
        if (definition == null || toolItem == null) return;

        // ⭐ 与匠魂本体同款逻辑（ToolBuildHandler#createSingleMaterial）：
        //    · 首选材料能用的部件 → 用该材料；
        //    · 用不了的部件 → **自动换成"该部件统计类型的第一个可用材料"**（不因此丢掉整个变体）；
        //    · 该材料在所有部件上都用不了 → 整个变体跳过（绝不生成"没有材料"的工具）。
        //    于是 tall_skull（只有 tconstruct:skull 统计）这类材料会被自动跳过，无需硬编码名单。
        if (!(toolItem instanceof IModifiable modifiable)) return;
        if (!definition.isDataLoaded() || ToolMaterialHook.stats(definition).isEmpty()) {
            output.accept(new ItemStack(toolItem));   // 定义/部件没读到：与匠魂一致，只放本体
            return;
        }

        Collection<IMaterial> materials = MaterialRegistry.getInstance().getAllMaterials();

        for (IMaterial material : materials) {
            MaterialId materialId = material.getIdentifier();
            if (!materialId.getNamespace().equals(TinkersNewlife.MOD_ID)) continue;
            if (!isMaterialDependencyLoaded(materialId)) continue;   // 联动来源 mod 未装 → 创造栏不显示

            try {
                // 匠魂本体语义：可用的部件用该材料，不可用的部件自动用该类型的第一个可用材料
                ItemStack result = ToolBuildHandler.createSingleMaterial(modifiable, MaterialVariant.of(material));
                if (result.isEmpty()) continue;   // 该材料在所有部件上都用不了 → 跳过这个变体

                // ⭐ 噤默手套：生成时即确定额外戒指槽数量（1~6，服务端固定写入持久数据，之后不再变化）
                if (result.getItem() instanceof SilentGloveItem) {
                    SilentGloveItem.getOrCreateExtraRings(result);
                }
                output.accept(result);
            } catch (Throwable t) {
                // 单个材料出问题（缺部件统计等）只跳过它，绝不让整个创造栏构建失败
                TinkersNewlife.LOGGER.warn("[创造栏] 工具 {} 的材料变体 {} 生成失败，已跳过：{}",
                        toolItem, materialId, t.toString());
            }
        }
    }
}
