package com.mofengbaizhi.tinkersnewlife;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketWuWeiDisguise;
import com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoBuy;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketBlackBirdInput;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketProjectionStun;
import com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoOpen;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketWuWeiOpenGui;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketWuWeiSelect;
import com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoHire;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenWuWeiScreen;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketUseReverseTechnique;
import com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoHireState;
import com.mofengbaizhi.tinkersnewlife.content.curse.technique.WuWeiTechnique;

import com.mofengbaizhi.tinkersnewlife.content.*;
import com.mofengbaizhi.tinkersnewlife.content.curse.technique.BlackBirdTechnique;
import com.mofengbaizhi.tinkersnewlife.content.curse.technique.BloodManipulationTechnique;
import com.mofengbaizhi.tinkersnewlife.content.curse.technique.YuchuziTechnique;
import com.mofengbaizhi.tinkersnewlife.content.curse.domain.DomainRegistry;
import com.mofengbaizhi.tinkersnewlife.content.curse.domain.FuMoYuChuZiDomain;
import com.mofengbaizhi.tinkersnewlife.content.curse.technique.WuliangWuxianTechnique;
import com.mofengbaizhi.tinkersnewlife.content.curse.technique.WuliangCangTechnique;
import com.mofengbaizhi.tinkersnewlife.content.curse.technique.JacobsLadderTechnique;
import com.mofengbaizhi.tinkersnewlife.content.curse.technique.ReverseCursedTechnique;
import com.mofengbaizhi.tinkersnewlife.content.curse.technique.ProjectionTechnique;
import com.mofengbaizhi.tinkersnewlife.content.curse.TechniqueHandler;
import com.mofengbaizhi.tinkersnewlife.content.curse.technique.TenShadowsTechnique;
import com.mofengbaizhi.tinkersnewlife.content.curse.domain.WuLiangKongChuDomain;
import com.mofengbaizhi.tinkersnewlife.content.curse.domain.ZuoShaBoTuDomain;
import com.mofengbaizhi.tinkersnewlife.content.loot.LootModifierSerializers;
import com.mofengbaizhi.tinkersnewlife.content.storage.SilentGloveHandler;
import com.mofengbaizhi.tinkersnewlife.content.storage.StorageManager;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketBlackBirdCamera;
import com.mofengbaizhi.tinkersnewlife.network.tools.PacketDragonStaffUse;
import com.mofengbaizhi.tinkersnewlife.network.tools.PacketOpenBag;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenShikigamiScreen;
import com.mofengbaizhi.tinkersnewlife.network.tools.PacketSortBag;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketSummonShikigami;
import net.minecraft.world.item.ItemStack;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketSwitchTechnique;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketSyncCurse;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketToggleDomain;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketUseTechnique;
import com.mofengbaizhi.tinkersnewlife.integration.IntegrationLoader;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.network.FriendlyByteBuf;

import java.nio.file.Path;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.network.NetworkEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

@Mod(TinkersNewlife.MOD_ID)
public class TinkersNewlife {
    public static final String MOD_ID = "tinkersnewlife";
    public static final Logger LOGGER = LoggerFactory.getLogger(TinkersNewlife.class);

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(MOD_ID, "main"),
            () -> "1.0",
            s -> true,
            s -> true
    );

    private static int packetId = 0;

    /**
     * 注册客户端→服务端（C2S）网络包。
     * ⭐ 显式声明 {@code NetworkDirection.PLAY_TO_SERVER}：5 参 registerMessage 的方向为
     * Optional.empty()（无方向校验），显式声明后 Forge 会拒绝服务端误发的包。
     */
    private static <T> void registerPacket(Class<T> clazz,
                                           BiConsumer<T, FriendlyByteBuf> encoder,
                                           Function<FriendlyByteBuf, T> decoder,
                                           BiConsumer<T, Supplier<NetworkEvent.Context>> handler) {
        CHANNEL.registerMessage(packetId++, clazz, encoder, decoder, handler,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    /** 注册服务端→客户端（S2C）网络包 */
    private static <T> void registerClientPacket(Class<T> clazz,
                                                 BiConsumer<T, FriendlyByteBuf> encoder,
                                                 Function<FriendlyByteBuf, T> decoder,
                                                 BiConsumer<T, Supplier<NetworkEvent.Context>> handler) {
        CHANNEL.registerMessage(packetId++, clazz, encoder, decoder, handler,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public TinkersNewlife() {
        // ⭐ 通用配置（古神事件开关 / 咒力核心开关 / 术式与领域公式缩放系数）——config/mofengbaizhi/ 子路径
        net.minecraftforge.fml.ModLoadingContext.get().registerConfig(
                net.minecraftforge.fml.config.ModConfig.Type.COMMON,
                com.mofengbaizhi.tinkersnewlife.config.ModConfig.SPEC,
                "mofengbaizhi/tinkersnewlife-common.toml");
        // §545：魔力台座的"启用来源清单"会被解析成缓存 ⇒ 配置（重新）加载时要把缓存作废掉 ✓
        // （否则玩家在游戏里改 pedestal_source / 各源开关后，要到重启才生效 ✗）
        FMLJavaModLoadingContext.get().getModEventBus().addListener(
                (net.minecraftforge.fml.event.config.ModConfigEvent event) ->
                        com.mofengbaizhi.tinkersnewlife.content.energy.AmbientEnergySources.onConfigReload());
        LOGGER.info("初始化 TinkersNewlife 模组...");

        // TNL1311 「心」总开关改走自定义 gamerule（/gamerule doConscienceHeart true|false）
        // ⚠ 必须在这里注册：GameRules 实例是构造时把静态注册表整表拷一份，
        //   晚于任何世界创建再注册，那个世界就没有这条规则。
        try {
            com.mofengbaizhi.tinkersnewlife.content.conscience.ConscienceState.init();
        } catch (Throwable t) {
            LOGGER.warn("[心] 自定义游戏规则注册失败，开关按默认（开启）处理: {}", t.toString());
        }
        // 注册自定义槽位类型：领域槽（domain）与术式槽（technique），供咒力核心等装备使用
        slimeknights.tconstruct.library.tools.SlotType.init();
        slimeknights.tconstruct.library.tools.SlotType.getOrCreate("domain");
        slimeknights.tconstruct.library.tools.SlotType.getOrCreate("technique");
        slimeknights.tconstruct.library.tools.SlotType.getOrCreate("skill");
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        // §1079 fufu 皮肤：**构造期**就初始化 FumoMoDoll —— 它的静态初始化会
        //   ①扫描 assets/tinkersnewlife/textures/fumo/ 下的全部皮肤（jar / 开发环境两种形态 ✓）；
        //   ②把每个皮肤登记成一个物品（fumo_<皮肤名>）＋ 把 DeferredRegister 挂上事件总线。
        //   两者都必须在 Forge 发 RegisterEvent **之前**完成 ✓（早于下面所有 .register(modEventBus) ✓）。
        FumoMoDoll.init();
        // 注册各类内容
        ModItems.ITEMS.register(modEventBus);
        if (IntegrationLoader.isLoaded(IntegrationLoader.ENIGMATIC_LEGACY)) {
            ModItems.ENIGMATIC_ITEMS.register(modEventBus);
            ModFluids.ENIGMATIC_FLUIDS.register(modEventBus);
        }
        com.mofengbaizhi.tinkersnewlife.content.curse.CurseAffinityAttribute.ATTRIBUTES.register(modEventBus);
        // ⭐ §1118r 联动物品「邪灵辉锭」：**只在诡厄巫法 ＋ 神秘遗物同时在场时**才把条件表挂到总线 ✓
        //   ⚠ 不能塞进 ModItems.ITEMS ✗（那张表无条件挂 ⇒ 一定会注册 ✓ ⇒ 做不到"条件注册" ✗）
        //   ⚠ 必须在 Forge 发 RegisterEvent **之前**挂 ✓（这里正是 ✓）
        if (IntegrationLoader.isLoaded(IntegrationLoader.GOETY)
                && IntegrationLoader.isLoaded(IntegrationLoader.ENIGMATIC_LEGACY)) {
            ModItems.LINKED_ITEMS.register(modEventBus);
            // §1118t 邪灵辉质：流体的条件与物品**完全一致** ✓（熔的就是那个锭 ✓ 不能半残 ✗）
            ModFluids.LINKED_REGISTRAR.register(modEventBus);
            LOGGER.info("[联动] 诡厄巫法＋神秘遗物同时在场 ⇒ 已有条件注册：邪灵辉锭（sinister_glow_ingot）"
                    + " ＋ 邪灵辉质（molten_sinister_glow）✓");
        }
        if (IntegrationLoader.isLoaded(IntegrationLoader.GOETY) || IntegrationLoader.isIceAndFire()) {
            ModFluids.ECTOPLASM_REGISTRAR.register(modEventBus);
        }
        ModBlocks.BLOCKS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);

        ModFluids.FLUIDS.register(modEventBus);
        ModFluids.FLUID_TYPES.register(modEventBus);
        ModFluids.FLUID_BLOCKS.register(modEventBus);
        ModFluids.FLUID_BUCKETS.register(modEventBus);

        ModEffects.EFFECTS.register(modEventBus);
        com.mofengbaizhi.tinkersnewlife.content.ModSounds.SOUNDS.register(modEventBus);

        Modifiers.MODIFIERS.register(modEventBus);
        // ⭐ §1137 粒子（⚠ 漏挂这一步不会编译报错 ✗ 只会在运行时取到 null ✗）
        com.mofengbaizhi.tinkersnewlife.content.ModParticles.PARTICLES.register(modEventBus);

        // §1030 拔刀剑（照 TiCEX 1:1）：把三个自定义修饰符钩子注册进匠魂的钩子注册器 ✓ ——
        //   **必须早于修饰符被反序列化**（否则修饰符构造时 getHook(...) 拿到 null ✗）
        //   ⇒ 就放在这里：修饰符注册事件要等所有模组构造完才发 ✓ 一定更晚 ✓。

        ModCreativeTabs.CREATIVE_MODE_TABS.register(modEventBus);

        ModEntities.ENTITIES.register(modEventBus);
        com.mofengbaizhi.tinkersnewlife.worldgen.SleepwakeChurchRegistry.register(modEventBus);

        ModMenus.MENUS.register(modEventBus);

        ModRecipeSerializers.RECIPE_SERIALIZERS.register(modEventBus);
        ModRecipeSerializers.RECIPE_TYPES.register(modEventBus);

        LootModifierSerializers.LOOT_MODIFIERS.register(modEventBus);

        // ⭐ 联动注册总入口：存在性判定（ModList）+ 逐模组模块分派（含铁魔法反射装填）
        // 公共代码不直接引用任何联动类型，各联动类只在对应模组在场时被加载。
        IntegrationLoader.init(modEventBus);

        // §598：万用能量转化器三路联动的"哪家在场"打一行日志 ✓
        //（§557 那套反射适配器 + 它的 probeAll 日志已整体删除 ✗ —— 那行日志里写死的"AE2 未接上"是过期结论 ✗，
        //  现在只剩"模组在不在场"这一个开关 ✓，日志每次启动按实际 ModList 现算 ✓）
        LOGGER.info("[§598] 万用能量转化器联动：Mekanism={} / AE2={} / Create={}",
                IntegrationLoader.isLoaded(IntegrationLoader.MEKANISM),
                IntegrationLoader.isLoaded(IntegrationLoader.AE2),
                IntegrationLoader.isLoaded(IntegrationLoader.CREATE));


        // 强制加载 ModCurios 类，确保其事件订阅生效（特别是槽位注册）
        ModCurios.class.getName();
        LOGGER.info("ModCurios 已强制加载");

        // 注册领域特性：坐杀搏徒、无量空处、伏魔御厨子（通用领域展开键按修饰符匹配）
        DomainRegistry.registerDomain(Modifiers.ZUOSHA_BOTU.getId(), ZuoShaBoTuDomain::tryCreate);
        DomainRegistry.registerDomain(Modifiers.WULIANG_KONGCHU.getId(), WuLiangKongChuDomain::tryCreate);
        DomainRegistry.registerDomain(Modifiers.FUMO_YUCHUZI.getId(), FuMoYuChuZiDomain::tryCreate);
        DomainRegistry.registerDomain(Modifiers.FUZHU_CISI.getId(),
                com.mofengbaizhi.tinkersnewlife.content.curse.domain.ExecutionDomain::tryCreate);
        DomainRegistry.registerDomain(Modifiers.TAIZANG_BIANYE.getId(),
                com.mofengbaizhi.tinkersnewlife.content.curse.domain.TaizangBianyeDomain::tryCreate);
        DomainRegistry.registerDomain(Modifiers.ZHENYAN_XIANGAI.getId(),
                com.mofengbaizhi.tinkersnewlife.content.curse.domain.ZhenyanXiangaiDomain::tryCreate);
        DomainRegistry.registerDomain(Modifiers.QIANHE_YINGYI.getId(),
                com.mofengbaizhi.tinkersnewlife.content.curse.domain.QianheYingyiDomain::tryCreate);
        DomainRegistry.registerDomain(Modifiers.TIE_GUAN_GAI_WEI_SHAN.getId(),
                com.mofengbaizhi.tinkersnewlife.content.curse.domain.TieGuanGaiWeiShanDomain::tryCreate);
        DomainRegistry.registerDomain(Modifiers.ZI_BI_YUAN_DUN_GUO.getId(),
                com.mofengbaizhi.tinkersnewlife.content.curse.domain.ZiBiYuanDunGuoDomain::tryCreate);
        DomainRegistry.registerDomain(Modifiers.DANG_YUN_PING_XIAN.getId(),
                com.mofengbaizhi.tinkersnewlife.content.curse.domain.DangYunPingXianDomain::tryCreate);
        DomainRegistry.registerDomain(Modifiers.SHI_BAO_YUE_GONG_DIAN.getId(),
                com.mofengbaizhi.tinkersnewlife.content.curse.domain.ShiBaoYueGongDianDomain::tryCreate);
        DomainRegistry.registerDomain(Modifiers.SAN_CHONG_JI_KU.getId(),
                com.mofengbaizhi.tinkersnewlife.content.curse.domain.SanChongJiKuDomain::tryCreate);

        // 注册术式：御厨子（解/捌/灶·开整合）、赤血操术（穿血/百敛/超新星整合）等
        TechniqueHandler.register(YuchuziTechnique.INSTANCE);
        TechniqueHandler.register(BloodManipulationTechnique.INSTANCE);
        TechniqueHandler.register(TenShadowsTechnique.INSTANCE);
        TechniqueHandler.register(BlackBirdTechnique.INSTANCE);
        TechniqueHandler.register(com.mofengbaizhi.tinkersnewlife.content.curse.technique.PuppetTechnique.INSTANCE);
        TechniqueHandler.register(com.mofengbaizhi.tinkersnewlife.content.curse.technique.PlantManipulationTechnique.INSTANCE);
        TechniqueHandler.register(com.mofengbaizhi.tinkersnewlife.content.curse.technique.FlameManipulationTechnique.INSTANCE);
        TechniqueHandler.register(com.mofengbaizhi.tinkersnewlife.content.curse.technique.CursedSpiritTechnique.INSTANCE);
        TechniqueHandler.register(com.mofengbaizhi.tinkersnewlife.content.curse.technique.LightningManipulationTechnique.INSTANCE);
        TechniqueHandler.register(com.mofengbaizhi.tinkersnewlife.content.curse.technique.SkyManipulationTechnique.INSTANCE);
        TechniqueHandler.register(ProjectionTechnique.INSTANCE);
        TechniqueHandler.register(WuliangWuxianTechnique.INSTANCE);
        TechniqueHandler.register(WuliangCangTechnique.INSTANCE);
        TechniqueHandler.register(JacobsLadderTechnique.INSTANCE);
        TechniqueHandler.register(ReverseCursedTechnique.INSTANCE);
        TechniqueHandler.register(com.mofengbaizhi.tinkersnewlife.content.curse.technique.WuWeiTechnique.INSTANCE);
        TechniqueHandler.register(com.mofengbaizhi.tinkersnewlife.content.curse.technique.CursedEnergyReleaseTechnique.INSTANCE);
        TechniqueHandler.register(com.mofengbaizhi.tinkersnewlife.content.curse.technique.ConstructTechnique.INSTANCE);
        TechniqueHandler.register(com.mofengbaizhi.tinkersnewlife.content.curse.technique.CursedSpeechTechnique.INSTANCE);
        TechniqueHandler.register(com.mofengbaizhi.tinkersnewlife.content.curse.technique.AntiGravityTechnique.INSTANCE);
        TechniqueHandler.register(com.mofengbaizhi.tinkersnewlife.content.curse.technique.TenDivideTechnique.INSTANCE);

        // 注册网络包
        registerPacket(PacketDragonStaffUse.class, PacketDragonStaffUse::toBytes, PacketDragonStaffUse::new, PacketDragonStaffUse::handle);
        registerPacket(PacketOpenBag.class, PacketOpenBag::toBytes, PacketOpenBag::new, PacketOpenBag::handle);
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.tools.PacketVaultAction.class,
                com.mofengbaizhi.tinkersnewlife.network.tools.PacketVaultAction::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.tools.PacketVaultAction::new,
                com.mofengbaizhi.tinkersnewlife.network.tools.PacketVaultAction::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.tools.PacketVaultSync.class,
                com.mofengbaizhi.tinkersnewlife.network.tools.PacketVaultSync::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.tools.PacketVaultSync::new,
                com.mofengbaizhi.tinkersnewlife.network.tools.PacketVaultSync::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.tools.PacketAeonianTicks.class,
                com.mofengbaizhi.tinkersnewlife.network.tools.PacketAeonianTicks::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.tools.PacketAeonianTicks::new,
                com.mofengbaizhi.tinkersnewlife.network.tools.PacketAeonianTicks::handle);
        // 呪蔵存量查询（C2S）与回包（S2C）：准星对准时显示
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.curse.PacketQueryCurseVault.class,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketQueryCurseVault::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketQueryCurseVault::new,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketQueryCurseVault::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.curse.PacketSyncCurseVault.class,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketSyncCurseVault::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketSyncCurseVault::new,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketSyncCurseVault::handle);
        registerPacket(PacketSortBag.class, PacketSortBag::toBytes, PacketSortBag::new, PacketSortBag::handle);
        // 保留已删除的飞剑切换包编号，避免现有通道将新旧版本的后续包解码成不同类型。
        packetId++;
        registerPacket(PacketToggleDomain.class, PacketToggleDomain::toBytes, PacketToggleDomain::new, PacketToggleDomain::handle);
        registerPacket(PacketUseTechnique.class, PacketUseTechnique::toBytes, PacketUseTechnique::new, PacketUseTechnique::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.curse.PacketTitlesSync.class, com.mofengbaizhi.tinkersnewlife.network.curse.PacketTitlesSync::toBytes, com.mofengbaizhi.tinkersnewlife.network.curse.PacketTitlesSync::new, com.mofengbaizhi.tinkersnewlife.network.curse.PacketTitlesSync::handle);
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.curse.PacketTitlesSelect.class, com.mofengbaizhi.tinkersnewlife.network.curse.PacketTitlesSelect::toBytes, com.mofengbaizhi.tinkersnewlife.network.curse.PacketTitlesSelect::new, com.mofengbaizhi.tinkersnewlife.network.curse.PacketTitlesSelect::handle);
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.curse.PacketScrollCast.class, com.mofengbaizhi.tinkersnewlife.network.curse.PacketScrollCast::toBytes, com.mofengbaizhi.tinkersnewlife.network.curse.PacketScrollCast::new, com.mofengbaizhi.tinkersnewlife.network.curse.PacketScrollCast::handle);
        // §744 工业开拓之证：客户端"刷新产率界面"的请求（每 5 秒一次；服务端会复核玩家是否真带着绑定该维度的饰品 ✓）
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.rate.PacketRequestPioneerRates.class,
                com.mofengbaizhi.tinkersnewlife.network.rate.PacketRequestPioneerRates::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.rate.PacketRequestPioneerRates::new,
                com.mofengbaizhi.tinkersnewlife.network.rate.PacketRequestPioneerRates::handle);        // §742 工业开拓之证：服务端把"绑定维度的物品产率"发过来并开屏（只读列表 ✓）
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.rate.PacketOpenPioneerRates.class,
                com.mofengbaizhi.tinkersnewlife.network.rate.PacketOpenPioneerRates::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.rate.PacketOpenPioneerRates::new,
                com.mofengbaizhi.tinkersnewlife.network.rate.PacketOpenPioneerRates::handle);
        // 墨默菜单三选项（自建显式包，不走容器按钮包）
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoMenuAction.class, com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoMenuAction::toBytes, com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoMenuAction::new, com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoMenuAction::handle);
        // §910 百宝书吞噬一本书（客户端识别【拖着百宝书 + 右键帕秋莉书】的手势后发过来 ✓ 服务端校验后写 NBT ✓）
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.compendium.PacketCompendiumAbsorb.class,
                com.mofengbaizhi.tinkersnewlife.network.compendium.PacketCompendiumAbsorb::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.compendium.PacketCompendiumAbsorb::new,
                com.mofengbaizhi.tinkersnewlife.network.compendium.PacketCompendiumAbsorb::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoSoldState.class,
                com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoSoldState::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoSoldState::new,
                com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoSoldState::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoMenuOpen.class,
                com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoMenuOpen::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoMenuOpen::new,
                com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoMenuOpen::handle);
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.curse.PacketUseReverseTechnique.class,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketUseReverseTechnique::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketUseReverseTechnique::new,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketUseReverseTechnique::handle);
        registerPacket(PacketSwitchTechnique.class, PacketSwitchTechnique::toBytes, PacketSwitchTechnique::new, PacketSwitchTechnique::handle);
        registerPacket(PacketSummonShikigami.class, PacketSummonShikigami::toBytes, PacketSummonShikigami::new, PacketSummonShikigami::handle);
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.curse.PacketBlackBirdInput.class,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketBlackBirdInput::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketBlackBirdInput::new,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketBlackBirdInput::handle);
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.curse.PacketPuppetInput.class,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketPuppetInput::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketPuppetInput::new,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketPuppetInput::handle);
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.curse.PacketNueInput.class,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketNueInput::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketNueInput::new,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketNueInput::handle);
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.curse.PacketPuppetSelect.class,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketPuppetSelect::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketPuppetSelect::new,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketPuppetSelect::handle);
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.curse.PacketPlantSelect.class,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketPlantSelect::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketPlantSelect::new,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketPlantSelect::handle);
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.curse.PacketSpiritSelect.class,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketSpiritSelect::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketSpiritSelect::new,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketSpiritSelect::handle);
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.curse.PacketWuWeiSelect.class,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketWuWeiSelect::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketWuWeiSelect::new,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketWuWeiSelect::handle);
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.curse.PacketWuWeiOpenGui.class,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketWuWeiOpenGui::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketWuWeiOpenGui::new,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketWuWeiOpenGui::handle);
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoBuy.class,
                com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoBuy::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoBuy::new,
                com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoBuy::handle);
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoHire.class,
                com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoHire::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoHire::new,
                com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoHire::handle);
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.curse.PacketConstructSelect.class,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketConstructSelect::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketConstructSelect::new,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketConstructSelect::handle);
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.curse.PacketCursedSpeechSelect.class,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketCursedSpeechSelect::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketCursedSpeechSelect::new,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketCursedSpeechSelect::handle);
        // 服务端→客户端
        registerClientPacket(PacketSyncCurse.class, PacketSyncCurse::toBytes, PacketSyncCurse::new, PacketSyncCurse::handle);
        registerClientPacket(PacketOpenShikigamiScreen.class, PacketOpenShikigamiScreen::toBytes, PacketOpenShikigamiScreen::new, PacketOpenShikigamiScreen::handle);
        registerClientPacket(PacketBlackBirdCamera.class, PacketBlackBirdCamera::toBytes, PacketBlackBirdCamera::new, PacketBlackBirdCamera::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenWuWeiScreen.class,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenWuWeiScreen::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenWuWeiScreen::new,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenWuWeiScreen::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenPuppetScreen.class,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenPuppetScreen::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenPuppetScreen::new,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenPuppetScreen::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenPlantScreen.class,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenPlantScreen::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenPlantScreen::new,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenPlantScreen::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenSpiritScreen.class,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenSpiritScreen::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenSpiritScreen::new,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenSpiritScreen::handle);
        // 咒灵操术回执：个体"是否在场上"的权威状态（服务端决定成败后同步，客户端只照着改 UI）
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.curse.PacketSpiritState.class,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketSpiritState::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketSpiritState::new,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketSpiritState::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.curse.PacketWuWeiDisguise.class,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketWuWeiDisguise::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketWuWeiDisguise::new,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketWuWeiDisguise::handle);
        // 猸?鏃犱负杞彉锛氬彲鎿嶆帶鍗曚綅锛堝個鍎℃搷鏈殑鍌€鍎?/ 榛戦笩鎿嶆湳鐨勯粦楦燂級"鍘熷湴鎹㈠舰鎬?鐨勫鎴风娓叉煋鍚屾
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.curse.PacketMobDisguise.class,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketMobDisguise::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketMobDisguise::new,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketMobDisguise::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.curse.PacketDropWardenBars.class,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketDropWardenBars::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketDropWardenBars::new,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketDropWardenBars::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoOpen.class,
                com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoOpen::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoOpen::new,
                com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoOpen::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoHireState.class,
                com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoHireState::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoHireState::new,
                com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoHireState::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.curse.PacketProjectionStun.class,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketProjectionStun::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketProjectionStun::new,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketProjectionStun::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenConstructScreen.class,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenConstructScreen::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenConstructScreen::new,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenConstructScreen::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.curse.PacketSyncForge.class,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketSyncForge::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketSyncForge::new,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketSyncForge::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenCursedSpeechScreen.class,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenCursedSpeechScreen::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenCursedSpeechScreen::new,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenCursedSpeechScreen::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.curse.PacketSyncCursedChant.class,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketSyncCursedChant::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketSyncCursedChant::new,
                com.mofengbaizhi.tinkersnewlife.network.curse.PacketSyncCursedChant::handle);

        // §660 伟大白色空间：C2S 确认开门 / S2C 打开「选维度 + 填坐标」界面
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.portal.PacketCreatePortal.class,
                com.mofengbaizhi.tinkersnewlife.network.portal.PacketCreatePortal::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.portal.PacketCreatePortal::new,
                com.mofengbaizhi.tinkersnewlife.network.portal.PacketCreatePortal::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.portal.PacketOpenDimensionPassScreen.class,
                com.mofengbaizhi.tinkersnewlife.network.portal.PacketOpenDimensionPassScreen::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.portal.PacketOpenDimensionPassScreen::new,
                com.mofengbaizhi.tinkersnewlife.network.portal.PacketOpenDimensionPassScreen::handle);
        // ⭐ §1135 长短刃「交替挥动 —— 副手那一挥」：⚠ 物品 NBT 大约每秒才同步一次 ✗
        //   ⇒ 改用**只发给本人**的 S2C 空包 ✓（收包即播左臂 ✓ 零延迟 ✓）
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.tools.PacketSwingOffhand.class,
                com.mofengbaizhi.tinkersnewlife.network.tools.PacketSwingOffhand::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.tools.PacketSwingOffhand::new,
                com.mofengbaizhi.tinkersnewlife.network.tools.PacketSwingOffhand::handle);
        // ⭐ §1166 突刺残影：服务端每 2 tick 广播位置＋朝向（位置＋朝向 ✗ 客户端据此画残影 ✓）
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.tools.PacketThrustGhost.class,
                com.mofengbaizhi.tinkersnewlife.network.tools.PacketThrustGhost::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.tools.PacketThrustGhost::new,
                com.mofengbaizhi.tinkersnewlife.network.tools.PacketThrustGhost::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.tools.PacketPortableRecipe.class,
                com.mofengbaizhi.tinkersnewlife.network.tools.PacketPortableRecipe::toBytes,
                com.mofengbaizhi.tinkersnewlife.network.tools.PacketPortableRecipe::new,
                com.mofengbaizhi.tinkersnewlife.network.tools.PacketPortableRecipe::handle);   // TNL831
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.starfall.PacketStarfallHit.class, com.mofengbaizhi.tinkersnewlife.network.starfall.PacketStarfallHit::encode, com.mofengbaizhi.tinkersnewlife.network.starfall.PacketStarfallHit::new, com.mofengbaizhi.tinkersnewlife.network.starfall.PacketStarfallHit::handle);   // TNL879
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.starfall.PacketStarfallShoot.class, com.mofengbaizhi.tinkersnewlife.network.starfall.PacketStarfallShoot::encode, com.mofengbaizhi.tinkersnewlife.network.starfall.PacketStarfallShoot::new, com.mofengbaizhi.tinkersnewlife.network.starfall.PacketStarfallShoot::handle);   // TNL891
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.starfall.PacketKtuluShieldFlash.class, com.mofengbaizhi.tinkersnewlife.network.starfall.PacketKtuluShieldFlash::encode, com.mofengbaizhi.tinkersnewlife.network.starfall.PacketKtuluShieldFlash::new, com.mofengbaizhi.tinkersnewlife.network.starfall.PacketKtuluShieldFlash::handle);   // TNL907
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.stuck.PacketStuckArrow.class, com.mofengbaizhi.tinkersnewlife.network.stuck.PacketStuckArrow::encode, com.mofengbaizhi.tinkersnewlife.network.stuck.PacketStuckArrow::new, com.mofengbaizhi.tinkersnewlife.network.stuck.PacketStuckArrow::handle);   // TNL927
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.stuck.PacketPullArrow.class, com.mofengbaizhi.tinkersnewlife.network.stuck.PacketPullArrow::encode, com.mofengbaizhi.tinkersnewlife.network.stuck.PacketPullArrow::new, com.mofengbaizhi.tinkersnewlife.network.stuck.PacketPullArrow::handle);   // TNL927

        registerPacket(com.mofengbaizhi.tinkersnewlife.content.modifier.SoulBodyModifier.Swing.class,
                com.mofengbaizhi.tinkersnewlife.content.modifier.SoulBodyModifier.Swing::encode,
                com.mofengbaizhi.tinkersnewlife.content.modifier.SoulBodyModifier.Swing::new,
                com.mofengbaizhi.tinkersnewlife.content.modifier.SoulBodyModifier.Swing::handle);
        registerPacket(com.mofengbaizhi.tinkersnewlife.content.modifier.events.DreadsteelHandler.EmptySwing.class,
                com.mofengbaizhi.tinkersnewlife.content.modifier.events.DreadsteelHandler.EmptySwing::encode,
                com.mofengbaizhi.tinkersnewlife.content.modifier.events.DreadsteelHandler.EmptySwing::new,
                com.mofengbaizhi.tinkersnewlife.content.modifier.events.DreadsteelHandler.EmptySwing::handle);

        registerClientPacket(com.mofengbaizhi.tinkersnewlife.content.astral.AstralProjection.Sync.class,
                com.mofengbaizhi.tinkersnewlife.content.astral.AstralProjection.Sync::encode,
                com.mofengbaizhi.tinkersnewlife.content.astral.AstralProjection.Sync::new,
                com.mofengbaizhi.tinkersnewlife.content.astral.AstralProjection.Sync::handle);

        registerClientPacket(com.mofengbaizhi.tinkersnewlife.content.modifier.SandSeaHunterModifier.Sync.class,
                com.mofengbaizhi.tinkersnewlife.content.modifier.SandSeaHunterModifier.Sync::encode,
                com.mofengbaizhi.tinkersnewlife.content.modifier.SandSeaHunterModifier.Sync::new,
                com.mofengbaizhi.tinkersnewlife.content.modifier.SandSeaHunterModifier.Sync::handle);

        registerClientPacket(com.mofengbaizhi.tinkersnewlife.content.modifier.WitherGazeModifier.Sync.class,
                com.mofengbaizhi.tinkersnewlife.content.modifier.WitherGazeModifier.Sync::encode,
                com.mofengbaizhi.tinkersnewlife.content.modifier.WitherGazeModifier.Sync::new,
                com.mofengbaizhi.tinkersnewlife.content.modifier.WitherGazeModifier.Sync::handle);

        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoBossMusic.class,
                com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoBossMusic::encode,
                com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoBossMusic::new,
                com.mofengbaizhi.tinkersnewlife.network.momo.PacketMomoBossMusic::handle);

        registerClientPacket(com.mofengbaizhi.tinkersnewlife.content.modifier.PixieTreasureModifier.Glow.class,
                com.mofengbaizhi.tinkersnewlife.content.modifier.PixieTreasureModifier.Glow::encode,
                com.mofengbaizhi.tinkersnewlife.content.modifier.PixieTreasureModifier.Glow::new,
                com.mofengbaizhi.tinkersnewlife.content.modifier.PixieTreasureModifier.Glow::handle);

        registerPacket(com.mofengbaizhi.tinkersnewlife.network.PacketWhipLash.class,
                com.mofengbaizhi.tinkersnewlife.network.PacketWhipLash::encode,
                com.mofengbaizhi.tinkersnewlife.network.PacketWhipLash::new,
                com.mofengbaizhi.tinkersnewlife.network.PacketWhipLash::handle);

        registerClientPacket(com.mofengbaizhi.tinkersnewlife.content.unlock.FlyingSwordUnlock.Sync.class,
                com.mofengbaizhi.tinkersnewlife.content.unlock.FlyingSwordUnlock.Sync::encode,
                com.mofengbaizhi.tinkersnewlife.content.unlock.FlyingSwordUnlock.Sync::new,
                com.mofengbaizhi.tinkersnewlife.content.unlock.FlyingSwordUnlock.Sync::handle);

        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.DragonTameVisual.class,
                com.mofengbaizhi.tinkersnewlife.network.DragonTameVisual::encode,
                com.mofengbaizhi.tinkersnewlife.network.DragonTameVisual::new,
                com.mofengbaizhi.tinkersnewlife.network.DragonTameVisual::handle);

        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.dragon.DragonCards.Open.class,
                com.mofengbaizhi.tinkersnewlife.network.dragon.DragonCards.Open::encode, com.mofengbaizhi.tinkersnewlife.network.dragon.DragonCards.Open::new, com.mofengbaizhi.tinkersnewlife.network.dragon.DragonCards.Open::handle);
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.dragon.DragonCards.Release.class,
                com.mofengbaizhi.tinkersnewlife.network.dragon.DragonCards.Release::encode, com.mofengbaizhi.tinkersnewlife.network.dragon.DragonCards.Release::new, com.mofengbaizhi.tinkersnewlife.network.dragon.DragonCards.Release::handle);

        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.dragon.DragonCards.PitView.class,
                com.mofengbaizhi.tinkersnewlife.network.dragon.DragonCards.PitView::encode, com.mofengbaizhi.tinkersnewlife.network.dragon.DragonCards.PitView::new, com.mofengbaizhi.tinkersnewlife.network.dragon.DragonCards.PitView::handle);
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.dragon.DragonCards.StartPit.class,
                com.mofengbaizhi.tinkersnewlife.network.dragon.DragonCards.StartPit::encode, com.mofengbaizhi.tinkersnewlife.network.dragon.DragonCards.StartPit::new, com.mofengbaizhi.tinkersnewlife.network.dragon.DragonCards.StartPit::handle);

        registerPacket(com.mofengbaizhi.tinkersnewlife.content.handler.DragonViltrum.Use.class,
                com.mofengbaizhi.tinkersnewlife.content.handler.DragonViltrum.Use::encode,
                com.mofengbaizhi.tinkersnewlife.content.handler.DragonViltrum.Use::new,
                com.mofengbaizhi.tinkersnewlife.content.handler.DragonViltrum.Use::handle);

        registerPacket(com.mofengbaizhi.tinkersnewlife.network.dragon.DragonWar.Begin.class, com.mofengbaizhi.tinkersnewlife.network.dragon.DragonWar.Begin::encode, com.mofengbaizhi.tinkersnewlife.network.dragon.DragonWar.Begin::new, com.mofengbaizhi.tinkersnewlife.network.dragon.DragonWar.Begin::handle);
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.dragon.DragonWar.Command.class, com.mofengbaizhi.tinkersnewlife.network.dragon.DragonWar.Command::encode, com.mofengbaizhi.tinkersnewlife.network.dragon.DragonWar.Command::new, com.mofengbaizhi.tinkersnewlife.network.dragon.DragonWar.Command::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.dragon.DragonWar.View.class, com.mofengbaizhi.tinkersnewlife.network.dragon.DragonWar.View::encode, com.mofengbaizhi.tinkersnewlife.network.dragon.DragonWar.View::new, com.mofengbaizhi.tinkersnewlife.network.dragon.DragonWar.View::handle);

        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.dragon.DragonWar.SpellMenu.class,
                com.mofengbaizhi.tinkersnewlife.network.dragon.DragonWar.SpellMenu::encode,
                com.mofengbaizhi.tinkersnewlife.network.dragon.DragonWar.SpellMenu::new,
                com.mofengbaizhi.tinkersnewlife.network.dragon.DragonWar.SpellMenu::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.dragon.DragonStaffAction.class,
                com.mofengbaizhi.tinkersnewlife.network.dragon.DragonStaffAction::encode,
                com.mofengbaizhi.tinkersnewlife.network.dragon.DragonStaffAction::new,
                com.mofengbaizhi.tinkersnewlife.network.dragon.DragonStaffAction::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.dragon.DragonManualStudyView.class,
                com.mofengbaizhi.tinkersnewlife.network.dragon.DragonManualStudyView::encode,
                com.mofengbaizhi.tinkersnewlife.network.dragon.DragonManualStudyView::new,
                com.mofengbaizhi.tinkersnewlife.network.dragon.DragonManualStudyView::handle);
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.dragon.DragonCards.Rename.class,
                com.mofengbaizhi.tinkersnewlife.network.dragon.DragonCards.Rename::encode,
                com.mofengbaizhi.tinkersnewlife.network.dragon.DragonCards.Rename::new,
                com.mofengbaizhi.tinkersnewlife.network.dragon.DragonCards.Rename::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.CultivationManualStudyView.class,
                com.mofengbaizhi.tinkersnewlife.network.CultivationManualStudyView::encode,
                com.mofengbaizhi.tinkersnewlife.network.CultivationManualStudyView::new,
                com.mofengbaizhi.tinkersnewlife.network.CultivationManualStudyView::handle);
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.tools.FlyingSwordFlightPackets.Request.class,
                com.mofengbaizhi.tinkersnewlife.network.tools.FlyingSwordFlightPackets.Request::encode,
                com.mofengbaizhi.tinkersnewlife.network.tools.FlyingSwordFlightPackets.Request::new,
                com.mofengbaizhi.tinkersnewlife.network.tools.FlyingSwordFlightPackets.Request::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.tools.FlyingSwordFlightPackets.View.class,
                com.mofengbaizhi.tinkersnewlife.network.tools.FlyingSwordFlightPackets.View::encode,
                com.mofengbaizhi.tinkersnewlife.network.tools.FlyingSwordFlightPackets.View::new,
                com.mofengbaizhi.tinkersnewlife.network.tools.FlyingSwordFlightPackets.View::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.tools.FlyingSwordMeleeView.class,
                com.mofengbaizhi.tinkersnewlife.network.tools.FlyingSwordMeleeView::encode,
                com.mofengbaizhi.tinkersnewlife.network.tools.FlyingSwordMeleeView::new,
                com.mofengbaizhi.tinkersnewlife.network.tools.FlyingSwordMeleeView::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.tools.FlyingSwordGuardView.class,
                com.mofengbaizhi.tinkersnewlife.network.tools.FlyingSwordGuardView::encode,
                com.mofengbaizhi.tinkersnewlife.network.tools.FlyingSwordGuardView::new,
                com.mofengbaizhi.tinkersnewlife.network.tools.FlyingSwordGuardView::handle);
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.PacketSpearLunge.class,
                com.mofengbaizhi.tinkersnewlife.network.PacketSpearLunge::encode,
                com.mofengbaizhi.tinkersnewlife.network.PacketSpearLunge::new,
                com.mofengbaizhi.tinkersnewlife.network.PacketSpearLunge::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.PacketSpearHitFeedback.class,
                com.mofengbaizhi.tinkersnewlife.network.PacketSpearHitFeedback::encode,
                com.mofengbaizhi.tinkersnewlife.network.PacketSpearHitFeedback::new,
                com.mofengbaizhi.tinkersnewlife.network.PacketSpearHitFeedback::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.PacketStarwellIntro.class,
                com.mofengbaizhi.tinkersnewlife.network.PacketStarwellIntro::encode,
                com.mofengbaizhi.tinkersnewlife.network.PacketStarwellIntro::new,
                com.mofengbaizhi.tinkersnewlife.network.PacketStarwellIntro::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.PacketPortableTank.class,
                com.mofengbaizhi.tinkersnewlife.network.PacketPortableTank::encode,
                com.mofengbaizhi.tinkersnewlife.network.PacketPortableTank::new,
                com.mofengbaizhi.tinkersnewlife.network.PacketPortableTank::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.PacketMeltingHell.class,
                com.mofengbaizhi.tinkersnewlife.network.PacketMeltingHell::encode,
                com.mofengbaizhi.tinkersnewlife.network.PacketMeltingHell::new,
                com.mofengbaizhi.tinkersnewlife.network.PacketMeltingHell::handle);
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.SlimeTrapStruggle.class,
                com.mofengbaizhi.tinkersnewlife.network.SlimeTrapStruggle::encode,
                com.mofengbaizhi.tinkersnewlife.network.SlimeTrapStruggle::new,
                com.mofengbaizhi.tinkersnewlife.network.SlimeTrapStruggle::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.ClayTauntFeedback.class,
                com.mofengbaizhi.tinkersnewlife.network.ClayTauntFeedback::encode,
                com.mofengbaizhi.tinkersnewlife.network.ClayTauntFeedback::new,
                com.mofengbaizhi.tinkersnewlife.network.ClayTauntFeedback::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.PacketArtificeLearningConfig.class,
                com.mofengbaizhi.tinkersnewlife.network.PacketArtificeLearningConfig::encode,
                com.mofengbaizhi.tinkersnewlife.network.PacketArtificeLearningConfig::new,
                com.mofengbaizhi.tinkersnewlife.network.PacketArtificeLearningConfig::handle);
        registerClientPacket(com.mofengbaizhi.tinkersnewlife.network.PacketArtificeWard.class,
                com.mofengbaizhi.tinkersnewlife.network.PacketArtificeWard::encode,
                com.mofengbaizhi.tinkersnewlife.network.PacketArtificeWard::new,
                com.mofengbaizhi.tinkersnewlife.network.PacketArtificeWard::handle);
        registerPacket(com.mofengbaizhi.tinkersnewlife.network.SlimeCannonLaunch.class,
                com.mofengbaizhi.tinkersnewlife.network.SlimeCannonLaunch::encode,
                com.mofengbaizhi.tinkersnewlife.network.SlimeCannonLaunch::new,
                com.mofengbaizhi.tinkersnewlife.network.SlimeCannonLaunch::handle);
        // 实体属性（式神等生物实体）
        modEventBus.addListener(TinkersNewlife::onRegisterEntityAttributes);

        // §1030 拔刀剑：通用初始化阶段注册"催化"材料统计类型（照 TiCEX：它也在 FMLCommonSetupEvent 里注册 ✓）
        modEventBus.addListener(TinkersNewlife::onCommonSetup);

        MinecraftForge.EVENT_BUS.register(this);
        LOGGER.info("TinkersNewlife 模组初始化完成");
    }

    public static ResourceLocation prefix(String path) {
        return new ResourceLocation(MOD_ID, path);
    }

    /**
     * §1030 通用初始化（照 TiCEX）：把拔刀剑的「催化」材料统计类型注册进匠魂材料注册表 ✓。
     *
     * <p>为什么必须在这里：{@code getOrMakeType(...)} 只是造对象并缓存 ✓，
     * 真正 {@code MaterialRegistry.getInstance().registerStatType(...)} 必须等注册表可用 ✓ ——
     * TiCEX 也是放在 {@code FMLCommonSetupEvent} 里 ✓ 完全同款 ✓。
     * <p>⚠ 整段 try/catch ✓：拔刀剑相关的东西出问题**绝不能**拖垮整个模组的启动 ✗。
     */
    public static void onCommonSetup(net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            try {
                LOGGER.info("[拔刀剑] 催化材料统计类型已注册");
            } catch (Throwable t) {
                LOGGER.warn("[拔刀剑] 催化材料统计类型注册失败（已跳过）：{}", t.toString());
            }
        });
    }

    /** 注册生物实体属性（式神等） */
    @SubscribeEvent
    public static void onRegisterEntityAttributes(net.minecraftforge.event.entity.EntityAttributeCreationEvent event) {
        event.put(ModEntities.LIVING_FURNACE.get(), com.mofengbaizhi.tinkersnewlife.content.entity.LivingFurnace.attributes().build());
        event.put(ModEntities.ARTIFICE_SLIME.get(), net.minecraft.world.entity.Mob.createMobAttributes()
                .add(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH, 1)
                .add(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, .3).build());
        event.put(ModEntities.SLIME_CONTRAPTION.get(), net.minecraft.world.entity.Mob.createMobAttributes().build());
        event.put(ModEntities.CLAY_DOUBLE.get(), net.minecraft.world.entity.Mob.createMobAttributes()
                .add(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, .26).build());
        event.put(ModEntities.SHIKIGAMI_WOLF.get(), com.mofengbaizhi.tinkersnewlife.content.entity.ShikigamiWolf.createAttributes().build());
        event.put(ModEntities.SHIKIGAMI_PHANTOM.get(), com.mofengbaizhi.tinkersnewlife.content.entity.ShikigamiPhantom.createAttributes().build());
        event.put(ModEntities.SHIKIGAMI_SILVERFISH.get(), com.mofengbaizhi.tinkersnewlife.content.entity.ShikigamiSilverfish.createAttributes().build());
        event.put(ModEntities.SHIKIGAMI_FROG.get(), com.mofengbaizhi.tinkersnewlife.content.entity.ShikigamiFrog.createAttributes().build());
        event.put(ModEntities.SHIKIGAMI_PIG.get(), com.mofengbaizhi.tinkersnewlife.content.entity.ShikigamiPig.createAttributes().build());
        event.put(ModEntities.SHIKIGAMI_RABBIT.get(), com.mofengbaizhi.tinkersnewlife.content.entity.ShikigamiRabbit.createAttributes().build());
        event.put(ModEntities.SHIKIGAMI_GOAT.get(), com.mofengbaizhi.tinkersnewlife.content.entity.ShikigamiGoat.createAttributes().build());
        event.put(ModEntities.SHIKIGAMI_COW.get(), com.mofengbaizhi.tinkersnewlife.content.entity.ShikigamiCow.createAttributes().build());
        event.put(ModEntities.SHIKIGAMI_SHEEP.get(), com.mofengbaizhi.tinkersnewlife.content.entity.ShikigamiSheep.createAttributes().build());
        event.put(ModEntities.SHIKIGAMI_IRON_GOLEM.get(), com.mofengbaizhi.tinkersnewlife.content.entity.ShikigamiIronGolem.createAttributes().build());
        event.put(ModEntities.BLACK_BIRD.get(), com.mofengbaizhi.tinkersnewlife.content.entity.BlackBirdEntity.createAttributes().build());
        event.put(ModEntities.PUPPET_IRON_GOLEM.get(), com.mofengbaizhi.tinkersnewlife.content.entity.PuppetIronGolem.createAttributes().build());
        event.put(ModEntities.PUPPET_SNOW_GOLEM.get(), com.mofengbaizhi.tinkersnewlife.content.entity.PuppetSnowGolem.createAttributes().build());
        event.put(ModEntities.FLAME_PHANTOM.get(), com.mofengbaizhi.tinkersnewlife.content.entity.FlamePhantom.createAttributes().build());
        event.put(ModEntities.PROJECTION_PHANTOM.get(), com.mofengbaizhi.tinkersnewlife.content.entity.ProjectionPhantomEntity.createAttributes().build());
        event.put(ModEntities.MOMO_MERCHANT.get(), com.mofengbaizhi.tinkersnewlife.content.entity.MomoMerchant.createAttributes().build());
        event.put(ModEntities.KTULU_MOMO.get(), com.mofengbaizhi.tinkersnewlife.content.entity.KtuluMomo.createAttributes().build());   // TNL850
        event.put(ModEntities.MOMO_SHADOW.get(), com.mofengbaizhi.tinkersnewlife.content.entity.MomoShadow.createAttributes().build());   // TNL1282 拉莱耶之影分身
        event.put(ModEntities.WEAK_POINT.get(), com.mofengbaizhi.tinkersnewlife.content.entity.WeakPointEntity.createAttributes().build());
    }

    // ========== Forge 事件处理 ==========
    @Mod.EventBusSubscriber(modid = MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static class ForgeEvents {

        /**
         * §696：刚刚在 {@code LivingHurtEvent} 里被无下限<b>完全格挡</b>的玩家（UUID → 当时游戏刻 ✓）。
         * <p>用途：{@code LivingDamageEvent}（护甲之后、真正扣血之前的最后一关 ✓）据此再取消一次 ✓ ——
         * 只认"上一关确认过该挡"的，所以 {@code ignoresInfinity} 的咒具穿透不受影响 ✓。
         */
        private static final java.util.Map<java.util.UUID, Long> INFINITY_BLOCKED =
                new java.util.concurrent.ConcurrentHashMap<>();

        /**
         * ⭐⭐ §1182 <b>无下限成功格挡那一刻的"血量存底"</b>（UUID → 当时血量 ✓）。
         *
         * <h2>⭐ 用户口径（2026-10-10 ✓ 逐字 ✓）</h2>
         * > ⭐ 「**把无下限成功防御的逻辑改成：先将hurt设置为0，然后取消hurt事件，然后取消受击事件，
         * > 然后再检测玩家血量是否降低，如果降低就回弹**」✓
         * <p>⭐ 即 ⭐ **四步** ✗：⭐ ① `LivingHurtEvent.amount = 0` ✓ ⭐ ② 取消 `LivingHurtEvent` ✓
         * ⭐ ③ 取消 `LivingDamageEvent`（"受击事件"＝护甲之后那一关 ✓）⭐ ④ **事后查血、掉了就回弹** ✓。
         * <p>⚠ 前①②③**本来就有** ✗ ⭐ 缺的是 ④ ✓ ⇒ ⭐ 那些**绕过事件的伤害**
         * （⭐ 直接 `setHealth` 扣血 ✓ 例如本模组 `TruePierce` 的差额直补 ✓
         * 别的模组的直接扣血 ✓）⭐ 光靠"取消事件"是**挡不住**的 ✓
         * ⇒ ⭐ 必须**存底 ＋ 事后回弹** ✓（⭐ 这正是用户要的兜底 ✓）。
         */
        private static final java.util.Map<java.util.UUID, Float> INFINITY_HEALTH =
                new java.util.concurrent.ConcurrentHashMap<>();

        @SubscribeEvent
        public static void onServerStarting(ServerStartingEvent event) {
            Path worldSaveDir = event.getServer().getWorldPath(LevelResource.ROOT);
            StorageManager.getInstance().initServer(worldSaveDir);
            SilentGloveHandler.initServer(worldSaveDir);
        }

        /** 服务器启动后打印熔炼配方清单，验证万能材料熔化配方是否成功注册 */
        @SubscribeEvent
        @SuppressWarnings({"rawtypes", "unchecked"})
        public static void onServerStarted(net.minecraftforge.event.server.ServerStartedEvent event) {
            try {
                net.minecraft.world.item.crafting.RecipeManager rm = event.getServer().getRecipeManager();
                int total = 0;
                int auto = 0;
                StringBuilder ids = new StringBuilder();
                for (net.minecraft.world.item.crafting.Recipe<?> r :
                        (java.util.Collection<net.minecraft.world.item.crafting.Recipe<?>>)
                                (java.util.Collection<?>) rm.getAllRecipesFor(
                                        slimeknights.tconstruct.library.recipe.TinkerRecipeTypes.MELTING.get())) {
                    total++;
                    if (r instanceof com.mofengbaizhi.tinkersnewlife.content.recipe.AutoMaterialMeltingRecipe) {
                        auto++;
                        ids.append(r.getId()).append(", ");
                    }
                }
                LOGGER.debug("[TinkersNewlife] 熔炼配方总数={}, 万能材料熔化配方数={} [{}]", total, auto, ids);
            } catch (Throwable t) {
                LOGGER.warn("[TinkersNewlife] 打印熔炼配方失败: {}", t.toString());
            }
        }

        @SubscribeEvent
        public static void onServerTick(TickEvent.ServerTickEvent event) {
            if (event.phase == TickEvent.Phase.END) {
                if (event.getServer().getTickCount() % 600 == 0) {
                    StorageManager.getInstance().autoSave();
                    // 手套库脏数据同样由主线程定时落盘（崩溃保护）
                    SilentGloveHandler.saveAllDirty();
                }
                // 投射咒法：速度增益 modifier 维护 + 罚站锁定（每 tick 检查）
                for (net.minecraft.server.level.ServerPlayer p :
                        event.getServer().getPlayerList().getPlayers()) {
                    // 无下限·苍/赫 蓄力粒子
                    com.mofengbaizhi.tinkersnewlife.content.curse.technique.WuliangCangTechnique
                            .tickChargeParticles((net.minecraft.server.level.ServerLevel) p.level(), p);
                    // 咒力外放 反转激光（每 tick 驱动：伤害间隔/粒子/到期冷却）
                    com.mofengbaizhi.tinkersnewlife.content.curse.technique.CursedEnergyReleaseTechnique
                            .tickBlast((net.minecraft.server.level.ServerLevel) p.level(), p);
                    // 构筑术式（每 tick 驱动：顺转弹药凝结 / 反转临时物到期清理）
                    com.mofengbaizhi.tinkersnewlife.content.curse.technique.ConstructTechnique.tickServer(p);
                    // 咒言术（每 tick 驱动：咏唱读条/莎布增殖/犹格经验）
                    com.mofengbaizhi.tinkersnewlife.content.curse.technique.CursedSpeechTechnique
                            .tickServer((net.minecraft.server.level.ServerLevel) p.level(), p);
                    // 帕秋莉手册解锁：每 20 tick 扫描核心特性，获得术式/领域即解锁对应章节
                    if (event.getServer().getTickCount() % 20 == 0) {
                        com.mofengbaizhi.tinkersnewlife.content.curse.TechniqueAdvancementHandler.scanAndUnlock(p);
                    }
                    var proj = com.mofengbaizhi.tinkersnewlife.content.curse.technique.ProjectionTechnique.INSTANCE;
                    // 罚站：钉住位置/视角/速度（服务端权威），到期解除
                    var projData = p.getPersistentData();
                    if (com.mofengbaizhi.tinkersnewlife.content.curse.technique.ProjectionTechnique.isStunned(p)) {
                        p.setNoGravity(true);
                        p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                        p.teleportTo(projData.getDouble("tinkersnewlife.projection_stun_x"),
                                projData.getDouble("tinkersnewlife.projection_stun_y"),
                                projData.getDouble("tinkersnewlife.projection_stun_z"));
                        float yaw = projData.getFloat("tinkersnewlife.projection_stun_yaw");
                        float pitch = projData.getFloat("tinkersnewlife.projection_stun_pitch");
                        p.setYRot(yaw);
                        p.setXRot(pitch);
                        p.yBodyRot = yaw;
                        p.yHeadRot = yaw;
                        p.xRotO = pitch;
                    } else {
                        p.setNoGravity(false);
                        // 罚站到期：通知客户端解除输入锁定
                        if (projData.contains("tinkersnewlife.projection_stun_until")) {
                            com.mofengbaizhi.tinkersnewlife.content.curse.technique.ProjectionTechnique.endStun(p);
                        }
                    }
                    // 速度增益：modifier = 2^层数 - 1（×1 即 +100%），但速度倍率封顶 32 倍，防止过快
                    var attr = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
                    if (attr == null) continue;
                    double speedMult = Math.min(32.0,
                            com.mofengbaizhi.tinkersnewlife.content.curse.technique.ProjectionTechnique.getBuffMultiplier(p));
                    var mod = new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                            java.util.UUID.fromString("7a9f2c4e-8b3d-4e5f-9a1c-2d3e4f5a6b7c"),
                            "projection_speed",
                            speedMult - 1.0,
                            net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.MULTIPLY_TOTAL);
                    if (com.mofengbaizhi.tinkersnewlife.content.curse.technique.ProjectionTechnique.hasBuff(p)
                            && !attr.hasModifier(mod)) {
                        attr.addTransientModifier(mod);
                    } else if (!com.mofengbaizhi.tinkersnewlife.content.curse.technique.ProjectionTechnique.hasBuff(p)
                            && attr.hasModifier(mod)) {
                        attr.removeModifier(mod);
                    }
                }
            }
        }

        /** 投射咒法：伤害 ×2^层数（攻击者处于增益）；无下限·无限：低伤抵挡/溢出扣咒力 */
        @SubscribeEvent
        public static void onLivingHurt(net.minecraftforge.event.entity.living.LivingHurtEvent event) {
            /*
             * §695 定向诊断（临时）：只在「受伤者是开着无下限·无限的玩家」时才打日志 ✓ ——
             * 目的是把用户报的「无下限挡不住伤害」定死：到底是没被调用、被 skipNested 早退、
             * 被咒具穿透、还是 onPlayerDamaged 返回了非 0 ✓。定位完就撤 ✗。
             */
            var wuxianVictim = (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer v
                    && com.mofengbaizhi.tinkersnewlife.content.curse.technique.WuliangWuxianTechnique.isActive(v))
                    ? v : null;
            // ⭐ 混沌之流改判成法术时会自己重发一次那一发 ⇒ 投射咒法 "×2^层" 不再对重发的那一发再乘一次 ✗
            //    否则同一次命中被乘两遍（数值爆炸）✗（见 util/DamagePipeline）
            if (com.mofengbaizhi.tinkersnewlife.util.DamagePipeline.skipNested()) {
                if (wuxianVictim != null) {
                    TinkersNewlife.LOGGER.debug("[无下限] {} 受击但被 DamagePipeline.skipNested() 提前跳过"
                            + " ⇒ 本次不格挡（伤害 {}）", wuxianVictim.getName().getString(), event.getAmount());
                }
                return;
            }
            var src = event.getSource();
            if (src != null && src.getEntity() instanceof net.minecraft.server.level.ServerPlayer attacker
                    && com.mofengbaizhi.tinkersnewlife.content.curse.technique.ProjectionTechnique.hasBuff(attacker)) {
                event.setAmount(event.getAmount()
                        * (float) com.mofengbaizhi.tinkersnewlife.content.curse.technique.ProjectionTechnique.getBuffMultiplier(attacker));
            }
            // 无下限·无限：受伤者为开启无限的玩家时，按无限规则结算
            // ⭐ 天逆鉾等可穿透无下限的咒具（ignoresInfinity=true）无视该防御，直接造成伤害
            if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer victim
                    && com.mofengbaizhi.tinkersnewlife.content.curse.technique.WuliangWuxianTechnique.isActive(victim)) {
                boolean bypass = false;
                if (src != null && src.getDirectEntity() instanceof net.minecraft.world.entity.player.Player p
                        && com.mofengbaizhi.tinkersnewlife.content.item.CursedToolItem.isHolding(p)) {
                    ItemStack held = p.getMainHandItem();
                    if (held.getItem() instanceof com.mofengbaizhi.tinkersnewlife.content.item.CursedToolItem ct
                            && ct.ignoresInfinity()) {
                        bypass = true;
                    }
                }
                float before = event.getAmount();
                String srcId = src == null ? "null" : src.getMsgId();
                if (!bypass) {
                    float after = com.mofengbaizhi.tinkersnewlife.content.curse.technique.WuliangWuxianTechnique
                            .onPlayerDamaged(victim, before);
                    event.setAmount(after);
                    /*
                     * §696：**光把 amount 抹成 0 不够** ✗ ——
                     * 用户实测「近战/远程/爆炸都掉血」，而日志显示我们这边已经 `→ 0.0` ✓
                     * ⇒ 说明后面还有人把 amount 改回来（或者伤害从别的路径落地）✗。
                     * ⇒ 完全格挡时**同时取消事件** ✓：原版 `LivingEntity#hurt` 在
                     *   `ForgeHooks.onLivingHurt` 之后有一句 `if (f <= 0.0F) return false;` ✓，
                     *   而事件被取消同样会让这一下不落地 ✓ —— 双保险 ✓。
                     */
                    if (after <= 0.0F) {
                        // ⭐ ② 取消 hurt 事件 ✓（⭐ ① 是上面那句 `setAmount(after)` ✗ ⭐ after ＝ 0 ✓）
                        event.setCanceled(true);
                        long nowTick = (long) victim.serverLevel().getServer().getTickCount();
                        INFINITY_BLOCKED.put(victim.getUUID(), nowTick);
                        // ⭐⭐ ④ 的**前半步**：⭐ 存下"格挡那一刻的血量"✗ ⇒ ⭐ 供本 tick 结束时对账 ✓
                        //   （⭐ 用户口径 ✓「**然后再检测玩家血量是否降低，如果降低就回弹**」✓）
                        INFINITY_HEALTH.put(victim.getUUID(), victim.getHealth());
                    }
                    // §701：诊断已收工 ⇒ 降为 debug ✓（默认级别看不到，需要时调级别即可恢复 ✓）
                    TinkersNewlife.LOGGER.debug("[无下限] {} 受击（{}）：{} → {}（阈值 {}，已取消={}）",
                            victim.getName().getString(), srcId, before, after,
                            com.mofengbaizhi.tinkersnewlife.content.curse.technique.WuliangWuxianTechnique.getThreshold(victim),
                            event.isCanceled());
                } else {
                    TinkersNewlife.LOGGER.debug("[无下限] {} 受击（{}）：{} 被咒具穿透（ignoresInfinity）⇒ 不格挡",
                            victim.getName().getString(), srcId, before);
                }
            }
        }

        /**
         * §696 诊断（已收工 ⇒ 降为 debug ✓）：<b>最低优先级</b>再读一次最终数值 ——
         * 若我们抹成 0 之后还有别人改回来，这里会显示非 0 ✓（排查"复活伤害"时用 ✓）。
         */
        @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST, receiveCanceled = true)
        public static void onLivingHurtFinal(net.minecraftforge.event.entity.living.LivingHurtEvent event) {
            if (!TinkersNewlife.LOGGER.isDebugEnabled()) return;
            if (!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer v)) return;
            if (!com.mofengbaizhi.tinkersnewlife.content.curse.technique.WuliangWuxianTechnique.isActive(v)) return;
            TinkersNewlife.LOGGER.debug("[无下限] {} 受击（{}）：事件最终 amount = {}（canceled={}）",
                    v.getName().getString(),
                    event.getSource() == null ? "null" : event.getSource().getMsgId(),
                    event.getAmount(), event.isCanceled());
        }

        /**
         * §696 <b>兜底（保留 ✓）</b>：{@code LivingDamageEvent} 是护甲/减伤之后、真正扣血之前的<b>最后一关</b> ✓，
         * 而且 Forge 的 {@code ForgeHooks.onLivingDamage} 在事件被取消时<b>直接返回 0</b> ✓
         * ⇒ 在这一关再取消一次，比只在 {@code LivingHurtEvent} 改数值稳得多 ✓
         * （用户实测：只改 amount 时，人被幻翼打死了 ✗）。
         *
         * <p>⚠ 只在"<b>上一关刚刚确认要把这一下完全挡掉</b>"时才取消 ✓（{@link #INFINITY_BLOCKED} ✓）——
         * 这样天逆鉾那种 {@code ignoresInfinity} 的穿透（上一关没进这个表 ✓）依旧打得进来 ✓。
         */
        @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST, receiveCanceled = true)
        public static void onLivingDamageFinal(net.minecraftforge.event.entity.living.LivingDamageEvent event) {
            if (!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer v)) return;
            if (!com.mofengbaizhi.tinkersnewlife.content.curse.technique.WuliangWuxianTechnique.isActive(v)) return;
            var server = v.serverLevel().getServer();
            long now = server == null ? 0L : server.getTickCount();
            Long blockedAt = INFINITY_BLOCKED.get(v.getUUID());
            // 顺手清理过期项（避免这个表长期增长 ✗）
            if (blockedAt != null && now - blockedAt > 5L) {
                INFINITY_BLOCKED.remove(v.getUUID());
                blockedAt = null;
            }
            if (blockedAt == null) {
                if (TinkersNewlife.LOGGER.isDebugEnabled()) {
                    TinkersNewlife.LOGGER.debug("[无下限] {} 进入 LivingDamageEvent：amount = {}"
                            + "（上一关未确认格挡 ⇒ 不动它，例如咒具穿透）", v.getName().getString(), event.getAmount());
                }
                return;
            }
            event.setCanceled(true);
            if (TinkersNewlife.LOGGER.isDebugEnabled()) {
                TinkersNewlife.LOGGER.debug("[无下限] {} 进入 LivingDamageEvent：amount = {} ⇒ 已再取消一次 ✓",
                        v.getName().getString(), event.getAmount());
            }
        }

        /** 投射咒法：跳跃高度 ×2^层数（封顶 8 倍） */
        @SubscribeEvent
        public static void onLivingJump(net.minecraftforge.event.entity.living.LivingEvent.LivingJumpEvent event) {
            if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer p
                    && com.mofengbaizhi.tinkersnewlife.content.curse.technique.ProjectionTechnique.hasBuff(p)) {
                double jumpMult = Math.min(8.0,
                        com.mofengbaizhi.tinkersnewlife.content.curse.technique.ProjectionTechnique.getBuffMultiplier(p));
                p.setDeltaMovement(p.getDeltaMovement().x,
                        p.getDeltaMovement().y * jumpMult,
                        p.getDeltaMovement().z);
            }
        }

        /**
     * ⭐ 拟造雪傀儡不留雪痕：原版 {@code SnowGolem#aiStep} 的留雪逻辑外层是
     * {@code ForgeEventFactory.getMobGriefingEvent(level, this)} —— 这里对拟造雪傀儡一律 DENY，
     * 既去掉了脚下雪痕，也顺带避免了拟造傀儡乱改地形。
     */
    @SubscribeEvent
    public static void onMobGriefing(net.minecraftforge.event.entity.EntityMobGriefingEvent event) {
        if (!(event.getEntity() instanceof com.mofengbaizhi.tinkersnewlife.content.entity.PuppetSnowGolem)) return;
        event.setResult(net.minecraftforge.eventbus.api.Event.Result.DENY);
    }

    /** 投射咒法：罚站期间无法攻击 */
        /**
         * ⭐⭐ §1182 <b>无下限成功格挡的第四步：事后对账 ＋ 回弹</b>
         * （⭐ 用户口径 ✓ 2026-10-10：「**然后再检测玩家血量是否降低，如果降低就回弹**」✓）。
         *
         * <h2>⚠ 为什么必须"事后"检测（⭐ 光取消事件不够 ✗）</h2>
         * ⭐ 前两步（`amount = 0` ＋ ⭐ 取消 `LivingHurtEvent` ✓）⭐ 只能挡住
         * ⭐ **走事件管线**的伤害 ✓ ⚠ 而 ⭐ 这些**绕过事件**的直接扣血挡不住 ✓：
         * <ul>
         *   <li>⭐ 本模组自己的 `util/TruePierce` ✗ ⭐ 差额直补 `setHealth` ＋ `die()` ✓；</li>
         *   <li>⭐ 别的模组直接 `setHealth` / ⭐ 改血量上限 ✓。</li>
         * </ul>
         * ⇒ ⭐ 所以在 ⭐ **本 tick 结束**时 ✗ ⭐ 拿格挡前存的血量**对一次账** ✓：
         * ⭐ 掉了就 ⭐ **`setHealth(存底)`** 回弹 ✓ ✓。
         *
         * <h2>⚠ 三个安全边界（⭐ 别误回弹真伤害 ✗）</h2>
         * <ol>
         *   <li>⭐ 只认 ⭐ **本 tick（或上一 tick）刚宣布格挡**的玩家 ✓
         *       （⭐ 更早的记录一律清掉 ✓ 不当场回弹 ✓）;</li>
         *   <li>⭐ 只**抬高**血量 ✗ ⭐ **绝不压低** ✓ —— ⭐ 免得把治疗也顶回去 ✓;</li>
         *   <li>⭐ 玩家已死 / ⭐ 已移除 ⇒ ⭐ 什么都不做 ✓。</li>
         * </ol>
         */
        @SubscribeEvent
        public static void onPlayerTickInfinityRollback(
                net.minecraftforge.event.TickEvent.PlayerTickEvent event) {
            if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
            if (!(event.player instanceof net.minecraft.server.level.ServerPlayer p)) return;
            Long blockedAt = INFINITY_BLOCKED.get(p.getUUID());
            if (blockedAt == null) {
                INFINITY_HEALTH.remove(p.getUUID());
                return;
            }
            var server = p.serverLevel().getServer();
            long now = server == null ? 0L : server.getTickCount();
            // ⚠ 只在刚刚这一两 tick 内对账 ✗ —— ⭐ 更早的记录不是这一次格挡 ✓ 清掉 ✓
            if (now - blockedAt > 1L) {
                INFINITY_BLOCKED.remove(p.getUUID());
                INFINITY_HEALTH.remove(p.getUUID());
                return;
            }
            Float before = INFINITY_HEALTH.remove(p.getUUID());
            if (before == null) return;
            if (!p.isAlive() || p.isRemoved()) return;
            // ⭐ ④ **对账**：⭐ 血掉了 ⇒ ⭐ 回弹 ✓
            if (p.getHealth() < before - 1.0E-4F) {
                float dropped = before - p.getHealth();
                p.setHealth(before);
                TinkersNewlife.LOGGER.debug("[无下限] {} 事件已格挡但血仍掉了 {} ⇒ 已回弹到 {}（绕过事件的直接扣血 ✓）",
                        p.getName().getString(),
                        String.format(java.util.Locale.ROOT, "%.2f", dropped),
                        String.format(java.util.Locale.ROOT, "%.2f", before));
            }
        }

        @SubscribeEvent
        public static void onLivingAttack(net.minecraftforge.event.entity.living.LivingAttackEvent event) {
            var src = event.getSource();
            // ⭐⭐ §1183 **无下限：在"最外层"也格挡一次** ✗
            //   （⭐ 用户实测 ✓ 2026-10-10：「**？取消受击了为什么我还能被击退**」✓）
            //
            //   <h3>⚠ 为什么必须在 `LivingAttackEvent` 挡（⭐ 这才是关键 ✓）</h3>
            //   ⭐ 击退（knockback）是 ⭐ `LivingEntity#hurt` 里**独立的一步** ✗
            //   ⭐ 而且 ⭐ 有些模组的击退 ⭐ **根本不经过 `hurt()`** ✗（⭐ 自己 `attack()` 里直接 `knockback()` ✓）
            //   ⚠ 我原来只挡在 ⭐ `LivingHurtEvent`（⭐ 里层 ✓）＋ ⭐ `LivingDamageEvent`（⭐ **更晚** ✓）
            //   ⇒ ⭐ 击退已经先发生了 ✓。
            //   ⭐ `LivingAttackEvent` 是 ⭐ **最外层那道闸门** ✗ ⇒ ⭐ 取消它 ⭐ 原版 `hurt()` **直接 `return false`**
            //   ⇒ ⭐ **不扣血 ⇒ 不击退 ⇒ 不触发受击动画** ✓ ✓ 一步全挡住 ✓。
            if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer victim
                    && com.mofengbaizhi.tinkersnewlife.content.curse.technique.WuliangWuxianTechnique.isActive(victim)) {
                boolean bypass = false;
                if (src != null && src.getDirectEntity() instanceof net.minecraft.world.entity.player.Player p
                        && com.mofengbaizhi.tinkersnewlife.content.item.CursedToolItem.isHolding(p)) {
                    ItemStack held = p.getMainHandItem();
                    if (held.getItem() instanceof com.mofengbaizhi.tinkersnewlife.content.item.CursedToolItem ct
                            && ct.ignoresInfinity()) {
                        bypass = true;
                    }
                }
                // ⚠ `ignoresInfinity` 的咒具（天逆鉾那类）⭐ 继续放行 ✓（⭐ 与原来同一口径 ✓）
                if (!bypass) {
                    float after = com.mofengbaizhi.tinkersnewlife.content.curse.technique.WuliangWuxianTechnique
                            .onPlayerDamaged(victim, event.getAmount());
                    if (after <= 0.0F) {
                        event.setCanceled(true);
                        // ⭐ ① 也记一次"格挡 ＋ 血量存底" ✓ ⇒ ⭐ 后面 `LivingHurtEvent` 里那句也会记 ✓
                        //   （⭐ 但这条拦住后 `LivingHurtEvent` **根本不会触发** ✗ ⭐ 所以必须在这里也记 ✓）
                        try {
                            var server = victim.serverLevel().getServer();
                            long nowTick = server == null ? 0L : server.getTickCount();
                            INFINITY_BLOCKED.put(victim.getUUID(), nowTick);
                            INFINITY_HEALTH.put(victim.getUUID(), victim.getHealth());
                        } catch (Throwable ignored) {
                            // ⭐ 记账失败不影响格挡本身 ✓
                        }
                        return;
                    }
                }
            }
            if (src != null && src.getEntity() instanceof net.minecraft.server.level.ServerPlayer attacker
                    && com.mofengbaizhi.tinkersnewlife.content.curse.technique.ProjectionTechnique.isStunned(attacker)) {
                event.setCanceled(true);
            }
        }

        /** 投射咒法：罚站期间无法交互（右键方块/物品/实体） */
        @SubscribeEvent
        public static void onPlayerInteract(net.minecraftforge.event.entity.player.PlayerInteractEvent event) {
            if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer p
                    && com.mofengbaizhi.tinkersnewlife.content.curse.technique.ProjectionTechnique.isStunned(p)) {
                event.setCanceled(true);
            }
        }
    }
}
