package com.mofengbaizhi.tinkersnewlife.content.curse.technique;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.Modifiers;
import com.mofengbaizhi.tinkersnewlife.content.curse.CursePowerHelper;
import com.mofengbaizhi.tinkersnewlife.content.curse.technique.ConstructFluidValues.FluidAmount;
import com.mofengbaizhi.tinkersnewlife.network.curse.PacketOpenConstructScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 术式「构筑术式」：
 * <p>
 * 顺转（术式键 C）：开关「无限弹药模式」。开启后，手持会从背包请求弹药的武器
 * （原版弓 / 弩、匠魂弓弩等 {@link ProjectileWeaponItem}，以及 TACZ 枪械——反射识别）时，
 * 每当背包中对应弹药不足就消耗咒力凝结出箭矢 / 子弹，让玩家无需囤积弹药。
 * <p>
 * 反转（反转键 F）：打开「拟造物品栏」——从所有有合成配方的物品中挑选一件，
 * 服务端按其珍贵程度与威力换算咒力消耗并立即扣除，然后开始「拟造」：
 * 1 咒力 = 1 tick 的构筑时间（期间移动速度减半）；完成即获得一个 60 秒后
 * 自动消散的临时物品；构筑期间再次按 F 无效、受到攻击会被打断（咒力不返还）。
 */
public final class ConstructTechnique extends BaseTechnique {

    public static final ConstructTechnique INSTANCE = new ConstructTechnique();

    /** 无限弹药模式持久数据键 */
    private static final String KEY_AMMO_MODE = "tinkersnewlife.construct_ammo_mode";
    /** 弹药保持量：背包中该类弹药低于此值时凝结补足 */
    private static final int AMMO_TARGET = 8;
    /** 弹药补给检查间隔（tick） */
    private static final int AMMO_CHECK_INTERVAL = 2;
    /** 临时拟造物到期 NBT 键（值为到期 gameTime） */
    public static final String KEY_TEMP_UNTIL = "tinkersnewlife.construct_temp_until";
    /**
     * 拟造实体持久数据：<b>把它弄出来的那件拟造物</b>（目标物品注册名）。
     * 用于"实体被收起/拆掉 → 掉出来的正是这件物品"的精确认领
     * （试验假人就是可以被捡起来换个地方放的典型）。
     */
    public static final String KEY_TEMP_SOURCE = "tinkersnewlife.construct_temp_source";
    /**
     * 拟造物持久标签：<b>原始显示名</b>（加"拟造·"前缀之前的名字，JSON 文本）。
     * 前缀永远按它重建，所以无论转换多少次都只会有一个"拟造·"（不会 拟造·拟造·拟造·）。
     */
    public static final String KEY_ORIGINAL_NAME = "tinkersnewlife.construct_original_name";
    /** 临时拟造物存在时长（60 秒） */
    /** 拟造物存在时长（tick）：12 分钟 */
    public static final int TEMP_TICKS = 12 * 60 * 20;
    /** 临时物到期检查间隔（tick） */
    private static final int TEMP_CHECK_INTERVAL = 10;

    /** 该物品栈是否为"拟造物"（带到期标记）。供 Slot mixin / 仪式拦截 / 外部逻辑判断 */
    public static boolean isConstructed(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.hasTag()
                && stack.getTag().getLong(KEY_TEMP_UNTIL) > 0;
    }

    /**
     * ③ 手动放入容器拦截（由 {@code SlotMixin} 在 {@code Slot#mayPlace} 头部调用）：
     * <b>非玩家背包</b>的槽位一律拒绝拟造物（箱子/机器/熔炉/工作台/各式工作方块……）。
     * <p>
     * 目的是把"拟造物只能存在于主人身上"这条不变量守住：手动塞进机器也不行，
     * 而不是"塞进去 1 秒后被扫描清掉"。
     */
    public static boolean denyContainerSlot(net.minecraft.world.Container slotContainer, ItemStack stack) {
        if (!isConstructed(stack)) return false;
        try {
            if (!com.mofengbaizhi.tinkersnewlife.config.ModConfig.CONSTRUCT_DENY_CONTAINER_SLOTS.get()) return false;
        } catch (Throwable ignored) {
            return false;
        }
        // 玩家自己的背包（含快捷栏/副手）照旧可以放
        return !(slotContainer instanceof net.minecraft.world.entity.player.Inventory);
    }

    /**
     * 该目标物品是否该用蓝本。
     * <p>
     * 例外：<b>匠魂工具</b>（{@code IModifiable}，含本模组自己的匠魂工具类物品）——它们的"能用"
     * 完全建立在"物品实现了 IModifiable + 注册了 ToolDefinition"上，蓝本做不到（转发不了 instanceof），
     * 所以按配置退回"真副本 + 离手即散/容器清除/槽位拒绝"的旧行为，保证拟造工具照常可用。
     */
    private static boolean useBlueprintFor(ItemStack target) {
        if (target == null || target.isEmpty()) return true;
        try {
            // 匠魂工具另有细粒度开关（蓝本转发不了 IModifiable，默认保持真副本）
            if (target.getItem() instanceof slimeknights.tconstruct.library.tools.item.IModifiable
                    && com.mofengbaizhi.tinkersnewlife.config.ModConfig.CONSTRUCT_BLUEPRINT_TCON_TOOLS_LEGACY.get()) {
                return false;
            }
        } catch (Throwable ignored) {
            // TCon 缺失等异常：继续走下面的通用判定
        }
        // 统一兼容判定：配置豁免 / 已知依赖自身类型的接口 / 风险模组（详见 BlueprintCompat）
        return !BlueprintCompat.useLegacyFor(target);
    }

    /** 配置：拟造物是否使用「拟造蓝本」代理物品（默认开） */
    private static boolean blueprintEnabled() {
        try {
            return com.mofengbaizhi.tinkersnewlife.config.ModConfig.CONSTRUCT_BLUEPRINT_ENABLED.get();
        } catch (Throwable t) {
            return true;
        }
    }

    /** 配置：容器里的拟造物是否立即清除（不等到期） */
    private static boolean containerInstantPurge() {
        try {
            return com.mofengbaizhi.tinkersnewlife.config.ModConfig.CONSTRUCT_CONTAINER_INSTANT_PURGE.get();
        } catch (Throwable t) {
            return true;
        }
    }

    /** 配置：拟造物掉地是否立即消散 */
    private static boolean vanishOnDrop() {
        try {
            return com.mofengbaizhi.tinkersnewlife.config.ModConfig.CONSTRUCT_VANISH_ON_DROP.get();
        } catch (Throwable t) {
            return true;
        }
    }

    /** 配置：是否禁止诡厄仪式祭坛/基座接收拟造物 */
    private static boolean blockGoetyRitual() {
        try {
            return com.mofengbaizhi.tinkersnewlife.config.ModConfig.CONSTRUCT_BLOCK_GOETY_RITUAL.get();
        } catch (Throwable t) {
            return true;
        }
    }

    /** 配置：每 tick 全局扫描多少已加载区块（0 = 关闭全局扫描） */
    private static int globalSweepChunks() {
        try {
            return Math.max(0, com.mofengbaizhi.tinkersnewlife.config.ModConfig.CONSTRUCT_GLOBAL_SWEEP_CHUNKS.get());
        } catch (Throwable t) {
            return 8;
        }
    }

    /** 反转拟造中：目标物品注册名（持久数据键） */
    private static final String KEY_FORGE_ITEM = "tinkersnewlife.construct_forge_item";
    /** 反转拟造中：完成时刻 gameTime（持久数据键） */
    private static final String KEY_FORGE_END = "tinkersnewlife.construct_forge_end";
    /** 反转拟造中：总耗时 tick（进度条用） */
    private static final String KEY_FORGE_TOTAL = "tinkersnewlife.construct_forge_total";
    /** 拟造减速属性修饰符 UUID（固定） */
    private static final UUID FORGE_SLOW_UUID = UUID.fromString("7f3a9c1e-2b4d-4f6a-8c9e-0a1b2c3d4e5f");

    /** 已放置在地上的拟造方块（到期自动消失）；服务端主线程访问 */
    private static final List<PlacedTempBlock> PLACED_TEMPS = new ArrayList<>();

    /** 被右键"安装"的拟造部件（AE2 ME 输入接口等非方块形态，到期摘除）；服务端主线程访问 */
    private static final List<PlacedTempPart> PLACED_TEMP_PARTS = new ArrayList<>();

    /** 右键瞬间的待确认部件放置（2 tick 后对比"新增面"）；服务端主线程访问 */
    private static final List<PendingPartPlace> PENDING_PARTS = new ArrayList<>();

    /** 拟造物"召唤实体"（假人 / 盔甲架 / 刷怪蛋这类用物品生成实体）的待确认快照；服务端主线程访问 */
    private static final List<PendingEntitySpawn> PENDING_MOB_SPAWNS = new ArrayList<>();

    /** 已被拟造物召唤出来的实体（到期自动消散）；服务端主线程访问 */
    private static final List<net.minecraft.world.entity.Entity> TRACKED_TEMP_MOBS = new ArrayList<>();

    /** 扫描容器时用的随机数（挑玩家用） */
    private static final java.util.Random RANDOM = new java.util.Random();

    /** 掉落地上的拟造物实体（到期自动消散）；服务端 tick 线程访问 */
    private static final Set<net.minecraft.world.entity.item.ItemEntity> TRACKED_TEMP_ITEMS =
            java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<>());

    private ConstructTechnique() {
        super(Modifiers.CONSTRUCT.getId());
    }

    // ============================================================
    //  顺转（C）：无限弹药模式开关
    // ============================================================

    @Override
    public void onKeyPress(ServerPlayer player) {
        boolean on = player.getPersistentData().getBoolean(KEY_AMMO_MODE);
        if (on) {
            player.getPersistentData().putBoolean(KEY_AMMO_MODE, false);
            player.displayClientMessage(Component.translatable("message.tinkersnewlife.construct.ammo_off"), true);
        } else {
            player.getPersistentData().putBoolean(KEY_AMMO_MODE, true);
            player.displayClientMessage(Component.translatable("message.tinkersnewlife.construct.ammo_on"), true);
        }
    }

    /** 顺转模式是否开启 */
    public static boolean isAmmoModeOn(ServerPlayer player) {
        return player.getPersistentData().getBoolean(KEY_AMMO_MODE);
    }

    /** 登出/死亡：关闭顺转模式并清除拟造状态（咒力已扣不返还，未完成物品作废） */
    public static void cleanup(ServerPlayer player) {
        player.getPersistentData().putBoolean(KEY_AMMO_MODE, false);
        var data = player.getPersistentData();
        if (data.contains(KEY_FORGE_END)) {
            data.remove(KEY_FORGE_END);
            data.remove(KEY_FORGE_ITEM);
            data.remove(KEY_FORGE_TOTAL);
            applySlow(player, false);
            // 登出后客户端进度条由下次登录自然清除；此处仍尝试推送（若尚未断开）
            try {
                TinkersNewlife.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                        new com.mofengbaizhi.tinkersnewlife.network.curse.PacketSyncForge(0, 0, ""));
            } catch (Throwable ignored) {
            }
        }
    }

    // ============================================================
    //  反转（F）：打开拟造物品栏（熔断期间禁止）
    // ============================================================

    @Override
    public void onReverseKeyPress(ServerPlayer player) {
        // ⭐ 术式熔断期间不允许打开拟造物品 GUI
        if (CursePowerHelper.isBurnout(player)) {
            player.displayClientMessage(Component.translatable("message.tinkersnewlife.burnout.active",
                    CursePowerHelper.getBurnoutRemainingSeconds(player)), true);
            return;
        }
        // ⭐ 拟造进行中不允许再次使用反转
        if (isForging(player)) {
            player.displayClientMessage(Component.translatable("message.tinkersnewlife.construct.forging"), true);
            return;
        }
        TinkersNewlife.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new PacketOpenConstructScreen());
    }

    // ============================================================
    //  服务端 tick 驱动（由主类对所有在线玩家调用）
    // ============================================================

    /**
     * 每 tick：顺转模式弹药补给（间隔检查）+ 反转拟造进度驱动 + 拟造物禁止合成 + 临时物到期清理。
     */
    public static void tickServer(ServerPlayer player) {
        long now = player.serverLevel().getGameTime();
        // 顺转：无限弹药补给
        if (isAmmoModeOn(player) && player.isAlive() && !player.isRemoved()
                && now % AMMO_CHECK_INTERVAL == 0) {
            INSTANCE.tickAmmo(player);
        }
        // 反转：拟造进度驱动（每 tick，逐玩家判断很轻量）
        if (player.isAlive() && !player.isRemoved()) {
            INSTANCE.tickForge(player, now);
        }
        // ⭐ 拟造物不能参与任何配方/不能放入其他容器：把非玩家槽里的临时物踢回背包
        if (player.isAlive() && !player.isRemoved() && now % 2 == 0) {
            ejectTempFromContainers(player);
        }
        // 反转：临时物到期清理
        if (player.isAlive() && !player.isRemoved() && now % TEMP_CHECK_INTERVAL == 0) {
            sweepTemps(player, now);
        }
        // ⭐ 旧存档遗留：把"拟造·拟造·…"这种叠了多层前缀的拟造物名字洗干净（每 40 tick，代价极小）
        if (player.isAlive() && !player.isRemoved() && now % 40 == 0) {
            normalizeTempNames(player);
        }
        // ⭐ 拟造"实体"到期清理（假人/盔甲架/刷怪蛋召唤物…）：
        //    放到这条"每玩家每 tick 必跑"的路径上，而不是只挂在 ServerTickEvent 上——
        //    这样即使那条事件处理器因为别的原因没跑/提前抛异常，拟造实体也不会永久留在世界里。
        ConstructEvents.tickTempMobs(player.serverLevel());
        // 拟造方块是否还在原位（水流/活塞/机器等非玩家破坏途径的兜底，见 validatePlacedTemps）
        ConstructEvents.validatePlacedTemps(player.serverLevel());
    }

    /**
     * 拟造物禁止进入任何"非玩家自身物品栏"的容器槽（合成台/熔炉/锻造台/切石机/酿造台/模组机器/箱子等）。
     * 把其中发现的拟造物移回背包：输入槽清空会触发菜单结果重算，配方产物不会生成，
     * 从而拟造物无法参与任何配方。
     */
    private static void ejectTempFromContainers(ServerPlayer player) {
        if (player.containerMenu == null) return;
        net.minecraft.world.entity.player.Inventory inv = player.getInventory();
        for (int i = 0; i < player.containerMenu.slots.size(); i++) {
            Slot slot = player.containerMenu.slots.get(i);
            // 跳过玩家自身物品栏/盔甲/副手槽（这些不属于"其他容器"）
            if (slot.container == inv) continue;
            ItemStack stack = slot.getItem();
            if (stack.isEmpty() || !isTemp(stack)) continue;
            // 踢回背包（背包满则掉落），并清空该槽
            ItemStack leftover = stack.copy();
            if (!inv.add(leftover) && !leftover.isEmpty()) {
                net.minecraft.world.entity.item.ItemEntity drop = new net.minecraft.world.entity.item.ItemEntity(
                        player.serverLevel(), player.getX(), player.getY() + 0.5, player.getZ(), leftover);
                drop.setPickUpDelay(0);
                player.serverLevel().addFreshEntity(drop);
            }
            slot.set(ItemStack.EMPTY);
            player.displayClientMessage(Component.translatable(
                    "message.tinkersnewlife.construct.no_craft"), true);
        }
    }

    /** 是否带拟造物标记 */
    private static boolean isTemp(ItemStack stack) {
        return stack.hasTag() && stack.getTag().contains(KEY_TEMP_UNTIL);
    }

    /**
     * 该位置是否为"已登记的拟造方块"，且方块类型与登记一致。
     * <p>
     * 供 {@code BlockDropsMixin} 使用：在掉落表生成的源头把拟造方块的掉落清空，
     * 这样"AE2 破坏面板 / 矿机 / 钻头"这类<b>直接算掉落塞进自己库存</b>、既没有 BreakEvent
     * 也不一定产生掉落物实体的机器，也不可能把拟造方块洗成真材料。
     */
    public static boolean isConstructedBlockAt(net.minecraft.world.level.Level level,
                                               net.minecraft.core.BlockPos pos,
                                               net.minecraft.world.level.block.state.BlockState state) {
        if (level == null || pos == null || state == null) return false;
        if (level.isClientSide) return false;
        if (PLACED_TEMPS.isEmpty()) return false;
        for (PlacedTempBlock rec : PLACED_TEMPS) {
            if (rec.level != level || !rec.pos.equals(pos)) continue;
            return rec.state.getBlock() == state.getBlock();
        }
        return false;
    }

    /**
     * 拟造方块被<b>它自己的收放逻辑</b>收回时用（例：呪蔵的空手潜行右键回收、外力移除后的掉落兜底）：
     * 把要还给玩家的物品重新包装成"保留原到期时间的拟造物"，并注销该位置的拟造方块记录。
     *
     * <p>为什么必须有这个入口：方块的"收回"是方块自己的代码，它 {@code new ItemStack(方块物品)} 重建一个栈，
     * 从栈上<b>看不出这个方块是拟造物</b>——于是拟造前缀与到期时间双双丢失
     * （实测：拟造咒藏放下再收起 → 变成一件真咒藏，等于白嫖）。
     * 走这里等于把 {@link ConstructEvents} 里"挖掉拟造方块要把本体还给玩家"的那套逻辑复用一遍。
     *
     * @param requireSameBlock 调用时该位置是否仍是当初那个方块。
     *                         {@code Block#onRemove} 里方块已经被换掉了，那种情况传 {@code false}。
     * @return 重新包装后的栈；该位置不是拟造方块时原样返回
     */
    public static ItemStack reclaimPlacedTemp(ServerLevel level, BlockPos pos, ItemStack stack, boolean requireSameBlock) {
        if (level == null || pos == null || stack == null || stack.isEmpty()) return stack;
        if (PLACED_TEMPS.isEmpty()) return stack;
        PlacedTempBlock rec = ConstructEvents.findPlacedTemp(level, pos);
        if (rec == null) return stack;
        if (rec.previousState != null && !rec.previousState.isAir()) return stack;   // 只处理"凭空放下"的
        if (requireSameBlock && level.getBlockState(pos).getBlock() != rec.state.getBlock()) return stack;
        PLACED_TEMPS.remove(rec);
        return makeTempStack(stack, rec.expireUntil);
    }

    /**
     * 用模板造一个"拟造临时物"栈（蓝本模式走代理物，否则真物品 + 到期标记）。
     * <p>
     * 抽出成方法是因为"挖掉拟造方块要把本体还给玩家"（见 {@code ConstructEvents#onBlockBreak}），
     * 那条路径同样要生成"原样但保留到期时间"的拟造物。
     */
    static ItemStack makeTempStack(ItemStack template, long until) {
        // ⭐ 幂等保护之一：**已经是拟造物**（蓝本 / 带到期标记的真物品）→ 只刷新到期时间，绝不重新包装。
        //    否则"拆一次假人 → 放下 → 再拆"会把"拟造·"前缀一层层叠上去（实测：拟造·拟造·拟造·假人）。
        if (isTemp(template)) {
            ItemStack again = template.copy();
            again.getOrCreateTag().putLong(KEY_TEMP_UNTIL, until);
            return again;
        }
        ItemStack stack;
        if (blueprintEnabled() && useBlueprintFor(template)) {
            // ⭐ 拟造蓝本：所有拟造物共用同一个物品 id（目标物品与它自己的 NBT 记在栈里），
            //    因此任何配方/机器/仪式都<b>认不出它</b>——不用再追着每个模组堵自动化。
            //    物品行为由 ConstructedBlueprintItem 全 API 转发给目标物品实例。
            stack = com.mofengbaizhi.tinkersnewlife.content.item.ConstructedBlueprintItem.create(template, until);
            if (stack.isEmpty()) {
                // 目标解析不出来（空气 / 未注册物品 / 空栈）→ 绝不发放"拟造·空气"这种空壳，
                // 退回"真副本 + 到期标记"，玩家至少拿到一件能用的东西
                TinkersNewlife.LOGGER.warn("[构筑] 蓝本创建失败（目标无法解析）：{}，已改回真副本",
                        template.isEmpty() ? "<空栈>" : String.valueOf(template.getItem()));
                stack = legacyTemp(template, until);
            }
        } else {
            stack = legacyTemp(template, until);
        }
        return stack;
    }

    /** 旧路径：真副本 + 到期标记 + 只加一次"拟造·"前缀（幂等靠 {@link #KEY_ORIGINAL_NAME}） */
    private static ItemStack legacyTemp(ItemStack template, long until) {
        ItemStack stack = template.copy();
        net.minecraft.nbt.CompoundTag tag = stack.getOrCreateTag();
        tag.putLong(KEY_TEMP_UNTIL, until);
        // ⭐ 幂等保护之二：前缀**只加一次**——"原始名字"记进标签，之后一律按它重建显示名。
        //    ⭐ 幂等保护之三：重建前先把"原始名字"里已有的前缀**全部剥掉**
        //    （旧存档/异常路径留下的 拟造·拟造·… 一次性洗干净），保证任何情况下只有一个"拟造·"。
        Component original;
        if (tag.contains(KEY_ORIGINAL_NAME, net.minecraft.nbt.Tag.TAG_STRING)) {
            original = Component.Serializer.fromJson(tag.getString(KEY_ORIGINAL_NAME));
            if (original == null) original = stack.getHoverName();
        } else {
            original = stack.getHoverName();
        }
        // 诊断：剥掉多余前缀时打一条日志（带调用者），便于定位是哪条路径在反复包装
        String rawName = stack.getHoverName().getString();
        String preStr = Component.translatable("item.tinkersnewlife.construct.prefix").getString();
        if (!preStr.isEmpty() && rawName.startsWith(preStr + preStr)) {
            StackTraceElement[] trace = new Throwable().getStackTrace();
            StackTraceElement caller = trace.length > 2 ? trace[2] : null;
            TinkersNewlife.LOGGER.info("[构筑] 拟造物名带了多层前缀，已洗成一层（调用者={}）",
                    caller == null ? "?" : caller.getClassName() + "#" + caller.getMethodName());
        }
        original = stripConstructPrefix(original);
        tag.putString(KEY_ORIGINAL_NAME, Component.Serializer.toJson(original));
        stack.setHoverName(Component.translatable("item.tinkersnewlife.construct.prefix").append(original));
        return stack;
    }

    /**
     * 把名字里**已有的"拟造·"前缀全部剥掉**，返回干净的原始名。
     * <p>
     * 显示名可能被反复拼前缀（旧存档、蓝本套蓝本、以及"名字留着但到期标记丢了"的异常路径），
     * 所以统一在"要加前缀"的地方先剥干净再加一次 —— 这样无论调用多少次，名字里最多一个"拟造·"。
     * 用循环剥离是为了一次洗净多层旧前缀（实测见过 8 层）。
     */
    public static Component stripConstructPrefix(Component name) {
        if (name == null) return Component.empty();
        String prefixStr = Component.translatable("item.tinkersnewlife.construct.prefix").getString();
        String s = name.getString();
        if (!prefixStr.isEmpty()) {
            int guard = 0;
            while (s.startsWith(prefixStr) && guard++ < 64) {
                s = s.substring(prefixStr.length());
            }
        }
        if (s.isEmpty()) s = name.getString();
        return Component.literal(s).withStyle(name.getStyle());
    }

    /**
     * 修正"已经带了一串前缀"的拟造物（旧存档遗留）：把显示名洗成单个前缀。
     * 每 40 tick 扫一遍玩家背包/护甲/副手，只处理带拟造标记的栈（代价极小）。
     */
    public static void normalizeTempNames(ServerPlayer player) {
        java.util.List<ItemStack> stacks = new java.util.ArrayList<>(42);
        for (ItemStack s : player.getInventory().items) stacks.add(s);
        for (ItemStack s : player.getInventory().armor) stacks.add(s);
        for (ItemStack s : player.getInventory().offhand) stacks.add(s);
        for (ItemStack s : stacks) {
            if (s.isEmpty() || !isTemp(s)) continue;
            if (com.mofengbaizhi.tinkersnewlife.content.item.ConstructedBlueprintItem.isBlueprint(s)) continue;
            if (!s.hasCustomHoverName()) continue;
            Component cleaned = stripConstructPrefix(s.getHoverName());
            s.setHoverName(Component.translatable("item.tinkersnewlife.construct.prefix").append(cleaned));
            s.getOrCreateTag().putString(KEY_ORIGINAL_NAME, Component.Serializer.toJson(cleaned));
        }
    }

    /** 是否构筑术式拟造物（临时物标记；供领域·三重疾苦判定"手中拟造物"） */
    public static boolean isConstructTemp(ItemStack stack) {
        return isTemp(stack);
    }

    /** 是否远程武器（弹药请求型：原版弓/弩、匠魂弓弩、TACZ/樱花枪；供领域·三重疾苦判定） */
    public static boolean isRangedWeapon(ItemStack stack) {
        return isAmmoRequesting(stack);
    }

    // ============================================================
    //  反转拟造（耗时机制）
    // ============================================================

    /** 是否正在拟造 */
    public static boolean isForging(ServerPlayer player) {
        return player.getPersistentData().contains(KEY_FORGE_END);
    }

    /**
     * 每 tick 驱动：拟造中 → 施加半速并同步进度；到期 → 发放临时物并解除状态。
     */
    private void tickForge(ServerPlayer player, long now) {
        var data = player.getPersistentData();
        if (!data.contains(KEY_FORGE_END)) return;
        long end = data.getLong(KEY_FORGE_END);
        if (end <= now) {
            finishForge(player);
            return;
        }
        // 拟造中：移动速度减半
        applySlow(player, true);
        // 每 tick 推送剩余 tick（进度条毫秒插值本地推进，低频推送会跳变）
        if (now % 2 == 0) {
            syncForge(player, now);
        }
        // 每 20 tick 播一点构筑粒子
        if (now % 20 == 0) {
            player.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                    player.getX(), player.getY() + 0.5, player.getZ(), 2, 0.3, 0.4, 0.3, 0);
        }
    }

    /** 推送拟造进度到客户端（remaining<=0 且 total<=0 表示清除进度条） */
    private static void syncForge(ServerPlayer player, long now) {
        var data = player.getPersistentData();
        long end = data.getLong(KEY_FORGE_END);
        String itemId = data.getString(KEY_FORGE_ITEM);
        long total = data.getLong(KEY_FORGE_TOTAL);
        long remaining = Math.max(0, end - now);
        TinkersNewlife.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new com.mofengbaizhi.tinkersnewlife.network.curse.PacketSyncForge(remaining, total, itemId));
    }

    /** 拟造完成：按记录发放临时物，清除状态并恢复速度 */
    private static void finishForge(ServerPlayer player) {
        var data = player.getPersistentData();
        String itemId = data.getString(KEY_FORGE_ITEM);
        data.remove(KEY_FORGE_END);
        data.remove(KEY_FORGE_ITEM);
        data.remove(KEY_FORGE_TOTAL);
        applySlow(player, false);
        // 清除客户端进度条
        TinkersNewlife.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new com.mofengbaizhi.tinkersnewlife.network.curse.PacketSyncForge(0, 0, ""));
        ResourceLocation id = ResourceLocation.tryParse(itemId);
        Item item = id == null ? null : ForgeRegistries.ITEMS.getValue(id);
        if (item == null || item == Items.AIR) return;
        // ⭐ 优先用"配方真实产物"作模板：法术卷轴这类产物本身带 NBT，裸 new ItemStack 会变成空壳
        //    （匠魂装备的产物是裸物品、没有材料数据，sampleResult 里会替它把材料补上）
        ItemStack template = sampleResult(player, item);
        long until = player.serverLevel().getGameTime() + TEMP_TICKS;
        ItemStack stack = makeTempStack(template, until);
        if (stack.isEmpty()) {
            // 兜底：绝不发放"拟造·空气"这类空壳
            TinkersNewlife.LOGGER.warn("[构筑] 拟造产物为空，已放弃发放（来源 {}）", itemId);
            return;
        }
        TinkersNewlife.LOGGER.info("[构筑] 拟造完成：{}（来源 {}，模板 {}）",
                stack.getHoverName().getString(), itemId, template.getItem());
        boolean added = player.getInventory().add(stack);
        if (!added) {
            net.minecraft.world.entity.item.ItemEntity drop = new net.minecraft.world.entity.item.ItemEntity(
                    player.serverLevel(), player.getX(), player.getY() + 0.5, player.getZ(), stack);
            drop.setPickUpDelay(0);
            player.serverLevel().addFreshEntity(drop);
        }
        player.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                player.getX(), player.getY() + 1.0, player.getZ(), 24, 0.5, 0.6, 0.5, 0.05);
        player.displayClientMessage(Component.translatable(
                "message.tinkersnewlife.construct.forged", stack.getHoverName(), TEMP_TICKS / 20), false);
    }

    /** 拟造被打断（受击）：清除状态与减速，咒力不返还 */
    public static void interruptForge(ServerPlayer player) {
        var data = player.getPersistentData();
        if (!data.contains(KEY_FORGE_END)) return;
        data.remove(KEY_FORGE_END);
        data.remove(KEY_FORGE_ITEM);
        data.remove(KEY_FORGE_TOTAL);
        applySlow(player, false);
        // 清除客户端进度条
        TinkersNewlife.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new com.mofengbaizhi.tinkersnewlife.network.curse.PacketSyncForge(0, 0, ""));
        player.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE,
                player.getX(), player.getY() + 1.0, player.getZ(), 12, 0.4, 0.5, 0.4, 0);
        player.displayClientMessage(Component.translatable(
                "message.tinkersnewlife.construct.interrupted"), true);
    }

    /** 拟造期间移动速度减半（enable=true 施加，false 移除） */
    private static void applySlow(ServerPlayer player, boolean enable) {
        AttributeInstance attr = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (attr == null) return;
        AttributeModifier mod = new AttributeModifier(FORGE_SLOW_UUID,
                "construct_forge_slow", -0.5, AttributeModifier.Operation.MULTIPLY_TOTAL);
        if (enable) {
            if (!attr.hasModifier(mod)) {
                attr.addTransientModifier(mod);
            }
        } else if (attr.hasModifier(mod)) {
            attr.removeModifier(mod);
        }
    }

    // ============================================================
    //  弹药凝结
    // ============================================================

    /**
     * 检查手持武器需要的弹药，不足则凝结补足（费用按凝结数量 × 单价）。
     */
    private void tickAmmo(ServerPlayer player) {
        ItemStack weapon = findAmmoWeapon(player);
        if (weapon.isEmpty()) return;
        // TACZ 枪械：弹药为带 AmmoId 的 AmmoItem，走专用补给
        if (isTaczGun(weapon.getItem())) {
            tickTaczAmmo(player, weapon);
            return;
        }
        // sakuratinker（樱之匠魂）枪械：补给「工匠子弹」到背包
        if (isSakuraGun(weapon.getItem())) {
            tickSakuraAmmo(player);
            return;
        }
        Item ammoItem = resolveAmmoItem(player, weapon);
        if (ammoItem == null) return;
        // 统计背包中现有同类弹药（主背包 36 格 + 副手）
        int have = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (!stack.isEmpty() && stack.is(ammoItem)) {
                have += stack.getCount();
            }
        }
        ItemStack off = player.getOffhandItem();
        if (!off.isEmpty() && off.is(ammoItem)) {
            have += off.getCount();
        }
        if (have >= AMMO_TARGET) return;
        int need = AMMO_TARGET - have;
        // 单价：箭矢按 (1-亲和/100)×(1+输出×0.5)，最低 1
        int unitCost = ammoUnitCost(player);
        long totalCost = (long) need * unitCost;
        if (totalCost > Integer.MAX_VALUE) return;
        // 支付（创造/无限免费；不足自动关闭模式避免每 tick 刷屏）
        if (!CursePowerHelper.isCurseInfinite(player)
                && CursePowerHelper.payCurseWithSoulFallback(player, totalCost) < 0) {
            turnOffNoCurse(player);
            return;
        }
        ItemStack add = new ItemStack(ammoItem, need);
        giveToPlayer(player, add, need);
    }

    /**
     * sakuratinker（樱之匠魂）枪械补给：识别 {@code RevolverItem / LaserGun / ModifiableGunItem}，
     * 向背包凝结「工匠子弹」（sakuratinker:tinker_bullet，匠魂多部件子弹）。
     * 纯类名匹配（不引用该模组类），模组未安装时自动不生效。
     */
    private static final String SAKURA_AMMO_ID = "sakuratinker:tinker_bullet";

    private static boolean isSakuraGun(Item item) {
        String n = item.getClass().getName();
        if (!n.startsWith("com.ssakura49.sakuratinker_tools")) return false;
        return n.contains("Revolver") || n.contains("LaserGun") || n.contains("ModifiableGun");
    }

    private void tickSakuraAmmo(ServerPlayer player) {
        Item ammo = net.minecraftforge.registries.ForgeRegistries.ITEMS
                .getValue(new ResourceLocation(SAKURA_AMMO_ID));
        if (ammo == null) return;
        int have = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (!stack.isEmpty() && stack.is(ammo)) have += stack.getCount();
        }
        ItemStack off = player.getOffhandItem();
        if (!off.isEmpty() && off.is(ammo)) have += off.getCount();
        if (have >= AMMO_TARGET) return;
        int need = Math.min(AMMO_TARGET - have, 8); // 单次少量凝结，避免一次建造过多工具
        int unitCost = ammoUnitCost(player);
        long totalCost = (long) need * unitCost * 2L; // 多部件子弹造价更高
        if (totalCost > Integer.MAX_VALUE) return;
        if (!CursePowerHelper.isCurseInfinite(player)
                && CursePowerHelper.payCurseWithSoulFallback(player, totalCost) < 0) {
            turnOffNoCurse(player);
            return;
        }
        for (int i = 0; i < need; i++) {
            ItemStack bullet = buildTinkerBullet(ammo);
            if (bullet.isEmpty()) return;
            giveToPlayer(player, bullet, 1);
        }
    }

    /** 构建一枚有效「工匠子弹」：随机 tier1 材料 ×2（small_blade ×2 部件）并重建数据 */
    private static ItemStack buildTinkerBullet(Item ammo) {
        ItemStack stack = new ItemStack(ammo);
        try {
            // TNL1305 新建的空栈没有 NBT ✗ `ToolStack.from()` 会触发 TConstruct 的
            // "Tool stack constructed using non-modifiable tool" 警告（玩家反馈刷屏）✓
            // ⇒ 匠魂物品改用 `createTool` 正规初始化 ✓ 非匠魂物品才走 from() ✓
            slimeknights.tconstruct.library.tools.nbt.ToolStack tool;
            if (ammo instanceof slimeknights.tconstruct.library.tools.item.IModifiable mod
                    && !slimeknights.tconstruct.library.tools.nbt.ToolStack.isInitialized(stack)) {
                tool = slimeknights.tconstruct.library.tools.nbt.ToolStack.createTool(
                        ammo, mod.getToolDefinition(),
                        slimeknights.tconstruct.library.tools.nbt.MaterialNBT.EMPTY);
            } else {
                tool = slimeknights.tconstruct.library.tools.nbt.ToolStack.from(stack);
            }
            if (tool != null) {
                java.util.List<slimeknights.tconstruct.library.materials.definition.IMaterial> mats =
                        new java.util.ArrayList<>();
                for (slimeknights.tconstruct.library.materials.definition.IMaterial m :
                        slimeknights.tconstruct.library.materials.MaterialRegistry.getInstance().getAllMaterials()) {
                    if (m.isHidden() || m == slimeknights.tconstruct.library.materials.definition.IMaterial.UNKNOWN) {
                        continue;
                    }
                    if (m.getTier() <= 1) {
                        mats.add(m);
                        if (mats.size() >= 2) break;
                    }
                }
                if (mats.size() >= 2) {
                    tool.setMaterials(slimeknights.tconstruct.library.tools.nbt.MaterialNBT.of(
                            mats.get(0), mats.get(1)));
                    tool.rebuildStats();
                    tool.updateStack(stack);
                }
            }
        } catch (Throwable ignored) {
            // 构建失败回退裸子弹（由游戏/玩家自行判定）
        }
        return stack;
    }

    /** 单发/单支弹药单价（TACZ 子弹略贵） */
    private static int ammoUnitCost(ServerPlayer player) {
        int affinity = CursePowerHelper.getCurseAffinity(player);
        int output = CursePowerHelper.getCurseOutputLevel(player);
        return Math.max(1, (int) Math.ceil((1.0 - affinity / 100.0) * (1 + output * 0.5)));
    }

    private static void turnOffNoCurse(ServerPlayer player) {
        player.getPersistentData().putBoolean(KEY_AMMO_MODE, false);
        player.displayClientMessage(Component.translatable("message.tinkersnewlife.construct.ammo_no_curse"), true);
    }

    /** 加入背包；背包满则剩余部分掉落脚下 */
    private static void giveToPlayer(ServerPlayer player, ItemStack add, int particleCount) {
        boolean added = player.getInventory().add(add);
        if (!added && !add.isEmpty()) {
            net.minecraft.world.entity.item.ItemEntity drop = new net.minecraft.world.entity.item.ItemEntity(
                    player.serverLevel(), player.getX(), player.getY() + 0.5, player.getZ(), add);
            drop.setPickUpDelay(0);
            player.serverLevel().addFreshEntity(drop);
        }
        if (player.level().isClientSide) return;
        player.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                player.getX(), player.getY() + 1.2, player.getZ(),
                Math.max(1, particleCount / 2), 0.3, 0.3, 0.3, 0);
    }

    /**
     * TACZ 枪械弹药补给：解析该枪需求的弹药类型（gunId → GunData.ammoId），
     * 背包中匹配弹药（AmmoItem + NBT AmmoId）不足弹匣容量时，凝结对应弹药。
     */
    private void tickTaczAmmo(ServerPlayer player, ItemStack gun) {
        // 解析枪需求
        ResourceLocation gunId = taczGetGunId(gun);
        if (gunId == null) return;
        Object gunData = taczGetGunData(gunId);
        if (gunData == null) return;
        ResourceLocation ammoId = taczGunDataAmmoId(gunData);
        if (ammoId == null) return;
        int magSize = taczGunDataMagSize(gunData);
        if (magSize <= 0) magSize = 30;
        // 统计背包中匹配弹药数量（同 item + 同 AmmoId）
        int have = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (isTaczMatchingAmmo(stack, ammoId)) {
                have += stack.getCount();
            }
        }
        ItemStack off = player.getOffhandItem();
        if (isTaczMatchingAmmo(off, ammoId)) {
            have += off.getCount();
        }
        // 弹匣容量作为补给目标；已满则不动作
        int target = Math.max(1, magSize);
        if (have >= target) return;
        int need = Math.min(target - have, 64); // 单次凝结不超过弹药堆叠上限，余量下个 tick 再补
        long totalCost = (long) need * ammoUnitCost(player);
        if (totalCost > Integer.MAX_VALUE) return;
        if (!CursePowerHelper.isCurseInfinite(player)
                && CursePowerHelper.payCurseWithSoulFallback(player, totalCost) < 0) {
            turnOffNoCurse(player);
            return;
        }
        ItemStack ammo = taczBuildAmmo(ammoId, need);
        if (ammo.isEmpty()) return;
        giveToPlayer(player, ammo, need);
    }

    /** 找到手持/副手中"会从背包请求弹药"的武器；没有则返回空栈 */
    private static ItemStack findAmmoWeapon(ServerPlayer player) {
        ItemStack main = player.getMainHandItem();
        if (isAmmoRequesting(main)) return main;
        ItemStack off = player.getOffhandItem();
        if (isAmmoRequesting(off)) return off;
        return ItemStack.EMPTY;
    }

    /** 是否为弹药请求型武器：原版弓/弩、匠魂弓弩（ProjectileWeaponItem 子类）或 TACZ 枪械 */
    private static boolean isAmmoRequesting(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Item item = stack.getItem();
        if (item instanceof ProjectileWeaponItem) return true;
        if (isTaczGun(item)) return true;
        return isSakuraGun(item);
    }

    /**
     * 解析弓弩武器请求的箭矢类型（TACZ 枪械走 {@link #tickTaczAmmo} 专用补给）。
     * 原版弓只认普通箭；弩/匠魂弓弩优先保持玩家背包已有的箭头类型。
     */
    private static Item resolveAmmoItem(ServerPlayer player, ItemStack weapon) {
        Item item = weapon.getItem();
        // 原版弓：仅普通箭
        if (item instanceof net.minecraft.world.item.BowItem) {
            return Items.ARROW;
        }
        // 弩 / 匠魂弓弩：优先与背包已有箭头保持一致
        Item pref = preferredArrow(player);
        return pref != null ? pref : Items.ARROW;
    }

    /** 背包中玩家已持有的第一种箭头（minecraft:arrows tag），无则 null */
    private static Item preferredArrow(ServerPlayer player) {
        for (ItemStack stack : player.getInventory().items) {
            if (!stack.isEmpty() && stack.is(ItemTags.ARROWS)) {
                return stack.getItem();
            }
        }
        ItemStack off = player.getOffhandItem();
        if (!off.isEmpty() && off.is(ItemTags.ARROWS)) {
            return off.getItem();
        }
        return null;
    }

    // ============================================================
    //  TACZ 反射（无编译依赖，缺失/失败静默跳过）
    //  TACZ 1.1.x：枪械(IGun)从背包请求弹药——弹药物品为统一的 AmmoItem，
    //  其 NBT "AmmoId" 与枪的 gunId→GunData.ammoId 匹配才可装填。
    // ============================================================

    private static Class<?> taczIGunClass;
    private static Method taczGetGunId;
    private static Class<?> taczTimelessApiClass;
    private static Method taczGetCommonGunIndex;
    private static Method taczIndexGetGunData;
    private static Method taczGunDataGetAmmoId;
    private static Method taczGunDataGetAmmoAmount;
    private static Class<?> taczAmmoBuilderClass;
    private static Method taczAmmoBuilderCreate;
    private static Method taczAmmoBuilderSetId;
    private static Method taczAmmoBuilderSetCount;
    private static Method taczAmmoBuilderBuild;
    private static Method taczAmmoGetAmmoId; // IAmmo.getAmmoId(ItemStack) 读 AmmoItem 的弹药 id

    private static boolean isTaczGun(Item item) {
        // ⭐ 存在性判定走 ModList（不再靠 Class.forName 试探）；tacz 无编译依赖，取用一律反射
        if (!com.mofengbaizhi.tinkersnewlife.integration.IntegrationLoader.isTacz()) return false;
        try {
            if (taczIGunClass == null) {
                taczIGunClass = Class.forName("com.tacz.guns.api.item.IGun");
            }
            return taczIGunClass.isInstance(item);
        } catch (Throwable t) {
            return false;
        }
    }

    /** IGun.getGunId(ItemStack) → gunId RL（this=枪 Item，参数=枪栈） */
    private static ResourceLocation taczGetGunId(ItemStack gun) {
        if (!com.mofengbaizhi.tinkersnewlife.integration.IntegrationLoader.isTacz()) return null;
        try {
            if (taczIGunClass == null) taczIGunClass = Class.forName("com.tacz.guns.api.item.IGun");
            if (taczGetGunId == null) taczGetGunId = taczIGunClass.getMethod("getGunId", ItemStack.class);
            Object rl = taczGetGunId.invoke(gun.getItem(), gun);
            return rl instanceof ResourceLocation loc ? loc : null;
        } catch (Throwable t) {
            return null;
        }
    }

    /** TimelessAPI.getCommonGunIndex(gunId) → CommonGunIndex（Optional.get） */
    private static Object taczGetGunIndex(ResourceLocation gunId) {
        if (!com.mofengbaizhi.tinkersnewlife.integration.IntegrationLoader.isTacz()) return null;
        try {
            if (taczTimelessApiClass == null) taczTimelessApiClass = Class.forName("com.tacz.guns.api.TimelessAPI");
            if (taczGetCommonGunIndex == null) {
                taczGetCommonGunIndex = taczTimelessApiClass.getMethod("getCommonGunIndex", ResourceLocation.class);
            }
            Object optional = taczGetCommonGunIndex.invoke(null, gunId);
            if (optional instanceof java.util.Optional<?> opt && opt.isPresent()) {
                return opt.get();
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** CommonGunIndex.getGunData() → GunData */
    private static Object taczGetGunData(ResourceLocation gunId) {
        try {
            Object index = taczGetGunIndex(gunId);
            if (index == null) return null;
            if (taczIndexGetGunData == null) {
                taczIndexGetGunData = index.getClass().getMethod("getGunData");
            }
            return taczIndexGetGunData.invoke(index);
        } catch (Throwable t) {
            return null;
        }
    }

    /** GunData.getAmmoId() → 该枪需求的弹药类型 RL */
    private static ResourceLocation taczGunDataAmmoId(Object gunData) {
        try {
            if (taczGunDataGetAmmoId == null) {
                taczGunDataGetAmmoId = gunData.getClass().getMethod("getAmmoId");
            }
            Object rl = taczGunDataGetAmmoId.invoke(gunData);
            return rl instanceof ResourceLocation loc ? loc : null;
        } catch (Throwable t) {
            return null;
        }
    }

    /** GunData.getAmmoAmount() → 弹匣容量 */
    private static int taczGunDataMagSize(Object gunData) {
        try {
            if (taczGunDataGetAmmoAmount == null) {
                taczGunDataGetAmmoAmount = gunData.getClass().getMethod("getAmmoAmount");
            }
            Object v = taczGunDataGetAmmoAmount.invoke(gunData);
            return v instanceof Number n ? n.intValue() : 0;
        } catch (Throwable t) {
            return 0;
        }
    }

    /** 判断某物品是否为该弹药类型的 TACZ 弹药（AmmoItem，NBT AmmoId 匹配；this=弹药 Item，参数=栈） */
    private static boolean isTaczMatchingAmmo(ItemStack stack, ResourceLocation ammoId) {
        if (stack.isEmpty()) return false;
        try {
            Class<?> iAmmo = Class.forName("com.tacz.guns.api.item.IAmmo");
            if (!iAmmo.isInstance(stack.getItem())) return false;
            if (taczAmmoGetAmmoId == null) taczAmmoGetAmmoId = iAmmo.getMethod("getAmmoId", ItemStack.class);
            Object rl = taczAmmoGetAmmoId.invoke(stack.getItem(), stack);
            return ammoId.equals(rl);
        } catch (Throwable t) {
            return false;
        }
    }

    /** AmmoItemBuilder.create().setId(ammoId).setCount(n).build() → 凝结的弹药物品 */
    private static ItemStack taczBuildAmmo(ResourceLocation ammoId, int count) {
        try {
            if (taczAmmoBuilderClass == null) {
                taczAmmoBuilderClass = Class.forName("com.tacz.guns.api.item.builder.AmmoItemBuilder");
            }
            if (taczAmmoBuilderCreate == null) taczAmmoBuilderCreate = taczAmmoBuilderClass.getMethod("create");
            if (taczAmmoBuilderSetId == null) taczAmmoBuilderSetId = taczAmmoBuilderClass.getMethod("setId", ResourceLocation.class);
            if (taczAmmoBuilderSetCount == null) taczAmmoBuilderSetCount = taczAmmoBuilderClass.getMethod("setCount", int.class);
            if (taczAmmoBuilderBuild == null) taczAmmoBuilderBuild = taczAmmoBuilderClass.getMethod("build");
            Object builder = taczAmmoBuilderCreate.invoke(null);
            taczAmmoBuilderSetId.invoke(builder, ammoId);
            taczAmmoBuilderSetCount.invoke(builder, Math.max(1, count));
            Object built = taczAmmoBuilderBuild.invoke(builder);
            return built instanceof ItemStack stack ? stack : ItemStack.EMPTY;
        } catch (Throwable t) {
            return ItemStack.EMPTY;
        }
    }

    // ============================================================
    //  拟造（服务端入口，由 PacketConstructSelect 调用）
    // ============================================================

    /**
     * 校验并开始拟造临时物品：咒力立即扣除（不返还），按 1 咒力 = 1 tick
     * 进入拟造状态，期间移动减半、受击打断；完成后发放 60 秒临时物。
     *
     * @return 0 开始拟造；1 无此术式/物品无效；2 无合成配方；3 咒力不足；
     *         5 熔断；6 已有拟造进行中
     */
    public static int forge(ServerPlayer player, String itemId) {
        if (!Modifiers.CONSTRUCT.getId().equals(com.mofengbaizhi.tinkersnewlife.content.curse.TechniqueHandler.getSelectedTechniqueId(player))) {
            return 1;
        }
        // ⭐ 熔断期间禁止拟造（与反转键一致）
        if (CursePowerHelper.isBurnout(player)) {
            return 5;
        }
        // ⭐ 已有拟造进行中 → 拒绝再次开始
        if (isForging(player)) {
            return 6;
        }
        ResourceLocation id = ResourceLocation.tryParse(itemId);
        if (id == null) return 1;
        Item item = ForgeRegistries.ITEMS.getValue(id);
        if (item == null || item == Items.AIR) return 1;
        // 必须有至少一个合成配方（服务端权威校验）
        if (!hasCraftingRecipe(player, item)) return 2;
        // 换算费用：珍贵程度（稀有度）× 威力（攻击/护甲/耐久）
        int cost = computeCost(player, item);
        if (cost <= 0) return 2;
        if (!CursePowerHelper.isCurseInfinite(player)
                && CursePowerHelper.payCurseWithSoulFallback(player, cost) < 0) {
            return 3;
        }
        // 拟造耗时 = 咒力数（1 咒力 = 1 tick），即时扣除咒力
        // ⭐ 「咒术速吟（咒速输出）」同时加速拟造：耗时按 max(0.1, 1/(等级+1)) 缩放——**价格不变**（咒力照扣）。
        double speed = com.mofengbaizhi.tinkersnewlife.content.modifier.CurseSpeedModifier.chantScale(player);
        int forgeTicks = Math.max(1, (int) Math.round(cost * speed));
        var data = player.getPersistentData();
        data.putString(KEY_FORGE_ITEM, itemId);
        data.putLong(KEY_FORGE_END, player.serverLevel().getGameTime() + forgeTicks);
        data.putLong(KEY_FORGE_TOTAL, forgeTicks);
        // 立即推送进度条（start=now, end=now+cost）
        syncForge(player, player.serverLevel().getGameTime());
        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(),
                net.minecraft.sounds.SoundEvents.ENCHANTMENT_TABLE_USE,
                net.minecraft.sounds.SoundSource.PLAYERS, 0.6F, 1.4F);
        player.displayClientMessage(Component.translatable(
                "message.tinkersnewlife.construct.forge_start", stackName(item), cost,
                (forgeTicks + 19) / 20), false);
        return 0;
    }

    private static Component stackName(Item item) {
        return new ItemStack(item).getHoverName();
    }

    /**
     * 物品是否有"可产出它的配方"——<b>覆盖所有配方类型</b>（工作台/熔炉/高炉/烟熏/营火/切石机/锻造台，
     * 以及模组自定义的配方类型），并应用配置黑名单。
     */
    public static boolean hasCraftingRecipe(ServerPlayer player, Item item) {
        return constructibleMap(player.serverLevel().getRecipeManager(),
                player.serverLevel().registryAccess()).containsKey(item);
    }

    // ============================================================
    //  可拟造物品表（物品 → 产出它的配方类型集合）+ 黑名单
    // ============================================================

    /** 每个配方管理器一份缓存（集成服务器里客户端/服务端是两个管理器，用 IdentityHashMap 各自缓存） */
    private record ConstructCache(int recipeCount,
                                  Map<Item, java.util.Set<net.minecraft.world.item.crafting.RecipeType<?>>> outputs,
                                  Map<Item, Double> ingredientTerms,
                                  Map<Item, ItemStack> samples,
                                  Map<Item, Double> functionTerms,
                                  Map<Item, Double> lootTerms) {}

    private static final Map<net.minecraft.world.item.crafting.RecipeManager, ConstructCache> CONSTRUCT_CACHE =
            new java.util.IdentityHashMap<>();

    /** 原料价值递归深度上限（链子长一点，才能把"高级墨水→卷轴"这类价值传下去） */
    private static final int VALUE_MAX_DEPTH = 3;
    /** 递归传播时的价值上限（防止 9 个一组的那种配方把价格炸飞） */
    private static final double INGREDIENT_VALUE_CAP = 80.0;
    /** 单个原料（标签型可能上百候选）最多取前几个候选估值，避免建表过慢 */
    private static final int VALUE_MAX_CANDIDATES = 8;

    /**
     * 构建"可拟造物品 → 产出它的配方类型集合"。服务端判定与客户端列表<b>共用同一份逻辑</b>，
     * 因此黑名单在两边一致。缓存按（配方管理器 + 配方数量）失效，`/reload` 后自动重建。
     */
    public static Map<Item, java.util.Set<net.minecraft.world.item.crafting.RecipeType<?>>> constructibleMap(
            net.minecraft.world.item.crafting.RecipeManager manager,
            net.minecraft.core.RegistryAccess access) {
        return cacheFor(manager, access).outputs();
    }

    /**
     * 一条配方的"成本描述"：产物 + <b>产出数量</b> + 物品原料（每个原料保留候选列表，按候选平均）+ 流体投入。
     * 预抽一次，之后每轮迭代只做求和，避免反复反射/解包。
     */
    private record RecipeCost(Item resultItem, int outputCount, java.util.List<Item[]> ingredients,
                              java.util.List<FluidAmount> fluidsIn) {}

    /** 不动点迭代轮数（每轮把"上游价值"往上游再传一层；4 轮足够覆盖大多数合成链） */
    private static final int VALUE_ITERATIONS = 4;

    /** 反射兜底：按类缓存"Ingredient 类型的字段"（用于 getIngredients() 返回空表的配方，见 describeRecipe） */
    private static final Map<Class<?>, java.util.List<java.lang.reflect.Field>> INGREDIENT_FIELDS =
            new java.util.HashMap<>();

    /**
     * 抽出一条配方的成本描述（取不到产物就返回 null）。
     *
     * <p>⭐ 两个关键坑：
     * <ol>
     *   <li>{@code Recipe#getIngredients()} 是<b>默认空实现</b>，很多配方类型不覆写它——最典型的是
     *       1.20.1 的 {@code SmithingTransformRecipe}（锻造台升级）：它把 template/base/addition
     *       存成自己的字段，{@code getIngredients()} 返回空表 → "用神灵金属锭升级出的盔甲"原料价值算成 0，
     *       造价只剩盔甲自身分（200 咒力），比原材料还便宜。这里补一层反射兜底。</li>
     *   <li>配方可能有<b>多产物</b>（如神灵金属锭：8 黑暗锭 → <b>9</b> 锭）。
     *       成本必须除以此数量，否则会把 8 个锭的成本全算到 1 个锭头上（曾导致该锭 1200+ 咒力）。</li>
     * </ol>
     */
    private static RecipeCost describeRecipe(net.minecraft.world.item.crafting.Recipe<?> recipe,
                                             net.minecraft.core.RegistryAccess access) {
        try {
            ItemStack out = recipe.getResultItem(access);
            if (out.isEmpty() || out.getItem() == Items.AIR) return null;
            java.util.List<net.minecraft.world.item.crafting.Ingredient> raw = new java.util.ArrayList<>();
            try {
                raw.addAll(recipe.getIngredients());
                if (raw.isEmpty()) raw.addAll(reflectIngredients(recipe));   // 兜底
            } catch (Throwable ignored) {
                raw.addAll(reflectIngredients(recipe));
            }
            java.util.List<Item[]> ingredients = new java.util.ArrayList<>();
            for (net.minecraft.world.item.crafting.Ingredient ingredient : raw) {
                if (ingredient == null || ingredient.isEmpty()) continue;
                ItemStack[] cands = ingredient.getItems();
                if (cands == null || cands.length == 0) continue;
                int limit = Math.min(cands.length, VALUE_MAX_CANDIDATES);
                Item[] items = new Item[limit];
                for (int i = 0; i < limit; i++) items[i] = cands[i].getItem();
                ingredients.add(items);
            }
            var fluids = ConstructFluidValues.enabled()
                    ? ConstructFluidValues.inputsOf(recipe)
                    : java.util.List.<FluidAmount>of();
            return new RecipeCost(out.getItem(), Math.max(1, out.getCount()), ingredients, fluids);
        } catch (Throwable t) {
            return null;
        }
    }

    /** 一条配方的<b>单位产出</b>成本 = 总投入 ÷ 产出数量（多产物配方必须除，否则单个产物被算成整批的价） */
    private static double unitCostOf(RecipeCost cost, Map<Item, Double> itemValues, Map<Fluid, Double> fluidValues) {
        return costOf(cost, itemValues, fluidValues) / Math.max(1, cost.outputCount());
    }

    /** 反射兜底取原料：类里所有 Ingredient 类型的字段（含 Ingredient[]、List&lt;Ingredient&gt;） */
    private static java.util.List<net.minecraft.world.item.crafting.Ingredient> reflectIngredients(
            net.minecraft.world.item.crafting.Recipe<?> recipe) {
        java.util.List<net.minecraft.world.item.crafting.Ingredient> out = new java.util.ArrayList<>();
        try {
            var fields = INGREDIENT_FIELDS.computeIfAbsent(recipe.getClass(), ConstructTechnique::scanIngredientFields);
            for (var f : fields) {
                Object v = f.get(recipe);
                if (v instanceof net.minecraft.world.item.crafting.Ingredient ing) {
                    out.add(ing);
                } else if (v instanceof net.minecraft.world.item.crafting.Ingredient[] arr) {
                    for (var ing : arr) out.add(ing);
                } else if (v instanceof java.util.Collection<?> col) {
                    for (Object o : col) {
                        if (o instanceof net.minecraft.world.item.crafting.Ingredient ing) out.add(ing);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return out;
    }

    /** 扫描类层次里所有"像原料"的字段（Ingredient / Ingredient[] / List&lt;Ingredient&gt;） */
    private static java.util.List<java.lang.reflect.Field> scanIngredientFields(Class<?> type) {
        java.util.List<java.lang.reflect.Field> list = new java.util.ArrayList<>();
        Class<?> c = type;
        while (c != null && c != Object.class) {
            for (var f : c.getDeclaredFields()) {
                if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                Class<?> ft = f.getType();
                boolean ok = net.minecraft.world.item.crafting.Ingredient.class.isAssignableFrom(ft)
                        || ft == net.minecraft.world.item.crafting.Ingredient[].class
                        || (java.util.Collection.class.isAssignableFrom(ft)
                        && f.getGenericType().getTypeName().contains("Ingredient"));
                if (!ok) continue;
                try {
                    f.setAccessible(true);
                    list.add(f);
                } catch (Throwable ignored) {
                }
            }
            c = c.getSuperclass();
        }
        return list;
    }

    /** 一条配方的投入总价值 = Σ(物品原料，候选取平均) + Σ(流体投入 mB × 每 mB 价值) */
    private static double costOf(RecipeCost cost, Map<Item, Double> itemValues, Map<Fluid, Double> fluidValues) {
        double total = 0;
        for (Item[] cands : cost.ingredients()) {
            double sum = 0;
            for (Item it : cands) {
                Double v = itemValues.get(it);
                sum += v != null ? v : intrinsicScore(it);
            }
            total += sum / cands.length;
        }
        if (!cost.fluidsIn().isEmpty()) {
            for (var fa : cost.fluidsIn()) {
                double perMb = fluidValues.getOrDefault(fa.fluid(), 0.0);
                total += fa.mb() / 1000.0 * perMb;
            }
        }
        return total;
    }

    /** 流体的"地板价"（每 mB）：桶代理 与 流标签表 取最大，再被单 mB 上限夹住 */
    private static double fluidFloor(Fluid fluid, Map<Item, Double> itemValues) {
        try {
            double bucket = ConstructFluidValues.bucketProxy(fluid,
                    item -> {
                        Double v = itemValues.get(item);
                        return v != null ? v : intrinsicScore(item);
                    });
            double tag = ConstructFluidValues.tagProxy(fluid);
            return Math.min(ConstructFluidValues.perMbCap(), Math.max(bucket, tag));
        } catch (Throwable t) {
            return 0.0;
        }
    }

    /** 取（必要时重建）某个配方管理器的缓存 */
    private static ConstructCache cacheFor(net.minecraft.world.item.crafting.RecipeManager manager,
                                           net.minecraft.core.RegistryAccess access) {
        java.util.Collection<net.minecraft.world.item.crafting.Recipe<?>> all = manager.getRecipes();
        ConstructCache cached = CONSTRUCT_CACHE.get(manager);
        if (cached != null && cached.recipeCount() == all.size()) return cached;

        // 1) 物品 → 产出它的所有配方（顺便留一份"配方真实产物"作为模板）
        Map<Item, java.util.List<net.minecraft.world.item.crafting.Recipe<?>>> byItem = new java.util.HashMap<>();
        Map<Item, ItemStack> samples = new java.util.HashMap<>();
        for (net.minecraft.world.item.crafting.Recipe<?> recipe : all) {
            try {
                ItemStack out = recipe.getResultItem(access);
                if (out.isEmpty() || out.getItem() == Items.AIR) continue;
                byItem.computeIfAbsent(out.getItem(), k -> new java.util.ArrayList<>()).add(recipe);
                samples.putIfAbsent(out.getItem(), out.copy());
            } catch (Throwable ignored) {
                // CustomRecipe 等取产物需要容器上下文 → 跳过
            }
        }

        // 2) 原料价值项 = 该物品**各配方原料价值合计的平均值**（多配方取平均），
        //    原料价值包含<b>物品原料</b>与<b>流体投入</b>（P3/P4：桶代理 + 标签 + 软依赖反射适配器）。
        //
        //    实现方式从"递归"改成**不动点迭代**（Gauss-Seidel 风格）：
        //      * 递归需要深度上限 + 环检测，而且折损会让多级链（高级墨水那种）价值归零；
        //      * 迭代则天然处理环（木板↔原木）与物品↔流体的互相引用，单调上升、每轮都被上限夹住。
        Map<Fluid, java.util.List<RecipeCost>> fluidProducers = new java.util.HashMap<>();
        Map<Item, java.util.List<RecipeCost>> itemProducers = new java.util.HashMap<>();
        for (net.minecraft.world.item.crafting.Recipe<?> r : all) {
            RecipeCost cost = describeRecipe(r, access);
            if (cost == null) continue;
            for (FluidAmount fa : cost.fluidsIn()) {
                fluidProducers.computeIfAbsent(fa.fluid(), k -> new java.util.ArrayList<>()).add(cost);
            }
            ItemStack out = samples.get(cost.resultItem());
            if (out != null) {
                itemProducers.computeIfAbsent(cost.resultItem(), k -> new java.util.ArrayList<>()).add(cost);
            }
        }

        Map<Fluid, Double> fluidValues = new java.util.HashMap<>();
        Map<Item, Double> itemValues = new java.util.HashMap<>();
        // 初值：物品取自身分；流体取"桶代理 / 标签表"地板价
        for (Map.Entry<Item, java.util.List<RecipeCost>> e : itemProducers.entrySet()) {
            itemValues.put(e.getKey(), intrinsicScore(e.getKey()));
        }
        if (ConstructFluidValues.enabled()) {
            for (Fluid f : fluidProducers.keySet()) {
                fluidValues.put(f, fluidFloor(f, itemValues));
            }
        }
        for (int pass = 0; pass < VALUE_ITERATIONS; pass++) {
            // 流体：先把桶/标签地板价夹住，再用产出它的配方的投入成本抬升
            for (Map.Entry<Fluid, java.util.List<RecipeCost>> e : fluidProducers.entrySet()) {
                double sum = 0;
                for (RecipeCost c : e.getValue()) sum += unitCostOf(c, itemValues, fluidValues);
                double avg = sum / e.getValue().size();
                double floor = fluidFloor(e.getKey(), itemValues);
                double v = Math.max(floor, Math.min(INGREDIENT_VALUE_CAP, avg));
                fluidValues.put(e.getKey(), Math.max(fluidValues.getOrDefault(e.getKey(), 0.0), v));
            }
            // 物品：自身分与"配方投入成本"取大（同样被上限夹住）
            for (Map.Entry<Item, java.util.List<RecipeCost>> e : itemProducers.entrySet()) {
                double sum = 0;
                for (RecipeCost c : e.getValue()) sum += unitCostOf(c, itemValues, fluidValues);
                double avg = sum / e.getValue().size();
                double v = Math.max(intrinsicScore(e.getKey()), Math.min(INGREDIENT_VALUE_CAP, avg));
                itemValues.put(e.getKey(), Math.max(itemValues.getOrDefault(e.getKey(), 0.0), v));
            }
        }
        Map<Item, Double> terms = new java.util.HashMap<>();
        for (Map.Entry<Item, java.util.List<RecipeCost>> e : itemProducers.entrySet()) {
            double sum = 0;
            for (RecipeCost c : e.getValue()) sum += unitCostOf(c, itemValues, fluidValues);
            terms.put(e.getKey(), sum / e.getValue().size());
        }

        // 3) 物品 → 配方类型集合 + 黑名单过滤
        Map<Item, java.util.Set<net.minecraft.world.item.crafting.RecipeType<?>>> outputs = new java.util.HashMap<>();
        for (Map.Entry<Item, java.util.List<net.minecraft.world.item.crafting.Recipe<?>>> e : byItem.entrySet()) {
            java.util.Set<net.minecraft.world.item.crafting.RecipeType<?>> types = new java.util.HashSet<>();
            for (net.minecraft.world.item.crafting.Recipe<?> r : e.getValue()) types.add(r.getType());
            outputs.put(e.getKey(), types);
        }
        outputs.keySet().removeIf(item -> isBlacklisted(item, outputs.get(item)));

        // 4) "功能价值"项：高功能魔法类物品（法术卷轴 / 聚晶 / 法术书 / 符文 …）自身分极低，
        //    但实际价值远高于同材料的手工品 → 单独加一笔权重
        Map<Item, Double> functionTerms = new java.util.HashMap<>();
        for (Item item : outputs.keySet()) {
            functionTerms.put(item, functionValue(item));
        }

        // 5) "掉落来源"项（缺省证据）：只在 loot_source_auto_apply=true 时生效，
        //    且仅对"无配方 + 非方块 + 可堆叠 + 未被覆盖 + 不在黑名单"的物品加价（见 ConstructLootIndex）
        Map<Item, Double> lootTerms = new java.util.HashMap<>();
        if (ConstructLootIndex.enabled() && ConstructLootIndex.autoApply()) {
            ConstructLootIndex.loadCachedIndex();
            for (Item item : outputs.keySet()) {
                ResourceLocation key = ForgeRegistries.ITEMS.getKey(item);
                if (key == null) continue;
                // 有配方的物品不走掉落项（配方链已经能定价）
                if (byItem.containsKey(item)) continue;
                double v = ConstructLootIndex.lootScoreFor(key.toString());
                if (v > 0) lootTerms.put(item, v);
            }
        }

        if (CONSTRUCT_CACHE.size() > 2) CONSTRUCT_CACHE.clear();
        ConstructCache fresh = new ConstructCache(all.size(), outputs, terms, samples, functionTerms, lootTerms);
        CONSTRUCT_CACHE.put(manager, fresh);
        TinkersNewlife.LOGGER.debug("[构筑] 可拟造物品表已重建：{} 项（黑名单后）", outputs.size());
        return fresh;
    }

    // ============================================================
    //  高功能魔法类物品的价值加成
    // ============================================================

    /**
     * 判定并返回一件物品的"功能价值"加成（默认 0）。
     *
     * <p>为什么需要它：法术卷轴 / 聚晶 / 法术书这类东西，<b>稀有度和攻防耐久全是垫底</b>
     * （普通稀有度、非方块、没攻击没护甲、无耐久），按原公式只值最低档的几咒力，
     * 但它们的功能性远超同材料的普通物品。
     *
     * <p>判定方式（两者任一命中即算）：
     * <ol>
     *   <li><b>标签</b>：内置 {@code #curios:scroll} / {@code #curios:spellbook} / {@code #curios:spellstone}
     *       / {@code #irons_spellbooks:school_focus} / {@code #irons_spellbooks:inscribed_rune}，
     *       外加配置 {@code magic_extra_tags}；</li>
     *   <li><b>类名关键词</b>：沿着物品类的继承链与接口看名字，命中 scroll/focus/spellbook/rune/… 任一
     *       （软依赖：只看名字，不 import 任何模组类），外加配置 {@code magic_extra_keywords}。</li>
     * </ol>
     * 加成大小由配置 {@code magic_item_bonus} 决定（默认 40 分，0 = 关闭）。
     */
    private static double functionValue(Item item) {
        double bonus = magicBonus();
        if (bonus <= 0) return 0.0;
        // 标签
        for (String tagText : magicTags()) {
            ResourceLocation tagId = ResourceLocation.tryParse(tagText.startsWith("#") ? tagText.substring(1) : tagText);
            if (tagId == null) continue;
            if (item.builtInRegistryHolder().is(TagKey.create(Registries.ITEM, tagId))) return bonus;
        }
        // 类名关键词
        String[] keywords = magicKeywords();
        Class<?> c = item.getClass();
        while (c != null && c != Object.class) {
            String name = c.getName().toLowerCase(java.util.Locale.ROOT);
            for (String k : keywords) {
                if (!k.isEmpty() && name.contains(k)) return bonus;
            }
            for (Class<?> itf : c.getInterfaces()) {
                String itfName = itf.getName().toLowerCase(java.util.Locale.ROOT);
                for (String k : keywords) {
                    if (!k.isEmpty() && itfName.contains(k)) return bonus;
                }
            }
            c = c.getSuperclass();
        }
        return 0.0;
    }

    /** 内置魔法类关键词（类名/接口名子串，全小写） */
    private static final String[] DEFAULT_MAGIC_KEYWORDS = {
            "scroll", "focus", "spellbook", "grimoire", "tome", "codex",
            "rune", "talisman", "charm", "amulet", "phylactery",
            "wand", "staff", "scepter", "sceptre", "elixir", "incant"
    };

    /** 内置魔法类标签 */
    private static final String[] DEFAULT_MAGIC_TAGS = {
            "#curios:scroll", "#curios:spellbook", "#curios:spellstone",
            "#irons_spellbooks:school_focus", "#irons_spellbooks:inscribed_rune"
    };

    private static double magicBonus() {
        try {
            return Math.max(0.0, com.mofengbaizhi.tinkersnewlife.config.ModConfig.CONSTRUCT_MAGIC_BONUS.get());
        } catch (Throwable t) {
            return 40.0;
        }
    }

    private static String[] magicKeywords() {
        try {
            var extra = com.mofengbaizhi.tinkersnewlife.config.ModConfig.CONSTRUCT_MAGIC_EXTRA_KEYWORDS.get();
            if (extra == null || extra.isEmpty()) return DEFAULT_MAGIC_KEYWORDS;
            java.util.List<String> all = new java.util.ArrayList<>(java.util.List.of(DEFAULT_MAGIC_KEYWORDS));
            for (String s : extra) {
                if (s != null && !s.isBlank()) all.add(s.trim().toLowerCase(java.util.Locale.ROOT));
            }
            return all.toArray(new String[0]);
        } catch (Throwable t) {
            return DEFAULT_MAGIC_KEYWORDS;
        }
    }

    private static java.util.List<String> magicTags() {
        try {
            var extra = com.mofengbaizhi.tinkersnewlife.config.ModConfig.CONSTRUCT_MAGIC_EXTRA_TAGS.get();
            if (extra == null || extra.isEmpty()) return java.util.List.of(DEFAULT_MAGIC_TAGS);
            java.util.List<String> all = new java.util.ArrayList<>(java.util.List.of(DEFAULT_MAGIC_TAGS));
            for (String s : extra) {
                if (s != null && !s.isBlank()) all.add(s.trim());
            }
            return all;
        } catch (Throwable t) {
            return java.util.List.of(DEFAULT_MAGIC_TAGS);
        }
    }

    /** 该物品的"原料价值项"（= 各配方原料价值合计的平均值；没有配方 → 0） */
    public static double ingredientTerm(net.minecraft.world.item.crafting.RecipeManager manager,
                                        net.minecraft.core.RegistryAccess access, Item item) {
        try {
            return cacheFor(manager, access).ingredientTerms().getOrDefault(item, 0.0);
        } catch (Throwable t) {
            return 0.0;
        }
    }

    /** 一条配方里所有原料的价值合计（标签型原料取候选物品的平均值） */
    private static double ingredientValue(net.minecraft.world.item.crafting.Recipe<?> recipe,
                                          Map<Item, java.util.List<net.minecraft.world.item.crafting.Recipe<?>>> byItem,
                                          Map<Item, Double> valueCache,
                                          java.util.Set<Item> visiting, int depth) {
        double total = 0;
        try {
            for (var ingredient : recipe.getIngredients()) {
                if (ingredient == null || ingredient.isEmpty()) continue;
                ItemStack[] candidates = ingredient.getItems();
                if (candidates == null || candidates.length == 0) continue;
                int limit = Math.min(candidates.length, VALUE_MAX_CANDIDATES);
                double sum = 0;
                for (int i = 0; i < limit; i++) {
                    sum += itemValue(candidates[i].getItem(), byItem, valueCache, visiting, depth + 1);
                }
                total += sum / limit;
            }
        } catch (Throwable ignored) {
        }
        return total;
    }

    /**
     * 单个物品的"价值"：取<b>自身分</b>与<b>原料价值×0.5</b>的较大者。
     * 记忆化 + 深度上限 + 环检测（如"木板 ↔ 原木"互相引用）保证不会递归爆掉。
     */
    private static double itemValue(Item item,
                                    Map<Item, java.util.List<net.minecraft.world.item.crafting.Recipe<?>>> byItem,
                                    Map<Item, Double> valueCache,
                                    java.util.Set<Item> visiting, int depth) {
        Double hit = valueCache.get(item);
        if (hit != null) return hit;
        double base = intrinsicScore(item);
        double value = base;
        var recipes = byItem.get(item);
        if (recipes != null && !recipes.isEmpty() && depth < VALUE_MAX_DEPTH && visiting.add(item)) {
            double sum = 0;
            for (var r : recipes) sum += ingredientValue(r, byItem, valueCache, visiting, depth);
            // ⭐ 不再打 0.5 折：折损会让"多级合成链"上的价值迅速归零（高级墨水就废了）；
            //    改为全额传播 + 上限兜底，环检测与深度上限照旧。
            value = Math.max(base, Math.min(INGREDIENT_VALUE_CAP, sum / recipes.size()));
            visiting.remove(item);
        }
        valueCache.put(item, value);
        return value;
    }

    /**
     * 拟造黑名单判定。配置项格式：
     * <pre>
     *   goety                      整个模组
     *   iceandfire:*               整个模组（等价写法）
     *   minecraft:bedrock          单个物品
     *   #forge:ingots              物品标签
     *   *:*_shard                  通配符（* 匹配任意字符，可写 "*:raw_*" 等）
     *   recipe:minecraft:smelting  凡能被该配方类型产出的物品（也可写 type:...）
     *   // 开头                 注释，忽略
     * </pre>
     * 内置默认名单（{@link #DEFAULT_BLACKLIST}，可用配置 {@code use_default_blacklist} 关闭）会先匹配。
     */
    public static boolean isBlacklisted(Item item,
                                        java.util.Set<net.minecraft.world.item.crafting.RecipeType<?>> types) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(item);
        String itemId = id == null ? "" : id.toString();

        // 内置默认：矿石 / 粗矿 / 矿锭 / 矿粒 / 矿粉 / 宝石 / 碎片
        if (useDefaultBlacklist() && matchEntry(DEFAULT_BLACKLIST, item, itemId, types)) return true;

        // 用户配置的额外条目
        java.util.List<? extends String> list;
        try {
            list = com.mofengbaizhi.tinkersnewlife.config.ModConfig.CONSTRUCT_BLACKLIST.get();
        } catch (Throwable t) {
            return false;
        }
        return list != null && !list.isEmpty() && matchEntry(list, item, itemId, types);
    }

    /** 内置默认黑名单：跨模组的通用标签 + 通配符兜底（矿石/粗矿/矿锭/矿粒/矿粉/宝石/碎片） */
    private static final java.util.List<String> DEFAULT_BLACKLIST = java.util.List.of(
            // Forge 通用标签（1.20.1 的主流约定，已确认本整合包在用）
            "#forge:ores",            // 各类矿石（含深层/下界/模组矿）
            "#forge:raw_materials",   // 粗矿
            "#forge:ingots",          // 矿锭
            "#forge:nuggets",         // 矿粒
            "#forge:dusts",           // 矿粉
            "#forge:gems",            // 宝石（钻石/绿宝石等）
            // 少数模组用的是 c: 约定，一并兜住
            "#c:ores", "#c:raw_materials", "#c:ingots", "#c:nuggets", "#c:dusts", "#c:gems",
            // 没有通用标签的：用通配符兜底
            "*:*_shard", "*:*_shards",        // 矿碎片
            "*:*_fragment", "*:*_fragments",  // 矿碎片（另一种写法）
            "*:*_dust",                       // 未被 #forge:dusts 收录的矿粉
            "*:*_nugget",                     // 未被 #forge:nuggets 收录的矿粒
            // ---- 流体容器：桶 / 药水瓶 / 流体瓶（含有内容物的瓶装流体）----
            "#forge:buckets", "#c:buckets",   // 通用桶标签（存在则生效）
            "*:*_bucket", "*:bucket_*",       // 各类命名习惯的桶（molten_iron_bucket / bucket_ethanol …）
            "minecraft:potion", "minecraft:splash_potion", "minecraft:lingering_potion",
            "minecraft:glass_bottle",         // 空瓶
            "*:*_potion", "*:potion_*",       // 模组药水
            "*:*_bottle", "*:bottle_*",       // 流体瓶（blood_bottle / slime_bottle / lightning_bottle …）
            "#forge:potion", "#c:potion"      // 药水标签
    );

    private static boolean useDefaultBlacklist() {
        try {
            return com.mofengbaizhi.tinkersnewlife.config.ModConfig.CONSTRUCT_USE_DEFAULT_BLACKLIST.get();
        } catch (Throwable t) {
            return true;
        }
    }

    /** 逐条匹配名单（标签 / 配方类型 / mod / 通配符 / 单物品） */
    private static boolean matchEntry(java.util.List<? extends String> list, Item item, String itemId,
                                      java.util.Set<net.minecraft.world.item.crafting.RecipeType<?>> types) {
        String modId = itemId.contains(":") ? itemId.substring(0, itemId.indexOf(':')) : itemId;
        for (String raw : list) {
            if (raw == null) continue;
            String e = raw.trim();
            if (e.isEmpty() || e.startsWith("//")) continue;

            // 标签：#modid:tag
            if (e.startsWith("#")) {
                ResourceLocation tagId = ResourceLocation.tryParse(e.substring(1));
                if (tagId != null) {
                    var tag = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, tagId);
                    if (item.builtInRegistryHolder().is(tag)) return true;
                }
                continue;
            }
            // 配方类型：recipe:modid:type / type:modid:type
            if (e.startsWith("recipe:") || e.startsWith("type:")) {
                String typeId = e.substring(e.indexOf(':') + 1);
                ResourceLocation want = ResourceLocation.tryParse(typeId);
                if (want == null || types == null) continue;
                for (net.minecraft.world.item.crafting.RecipeType<?> type : types) {
                    if (want.equals(ForgeRegistries.RECIPE_TYPES.getKey(type))) return true;
                }
                continue;
            }
            // 整个模组：只写 modid
            if (!e.contains(":")) {
                if (e.equalsIgnoreCase(modId)) return true;
                continue;
            }
            // 通配符：* 匹配任意字符（也覆盖 modid:* 与 *:*_shard 这类写法）
            if (e.indexOf('*') >= 0) {
                if (globMatch(e, itemId)) return true;
                continue;
            }
            // 单个物品：modid:item
            if (e.equalsIgnoreCase(itemId)) return true;
        }
        return false;
    }

    /** 简单的 '*' 通配匹配（大小写不敏感） */
    private static boolean globMatch(String pattern, String value) {
        String p = pattern.toLowerCase(java.util.Locale.ROOT);
        String v = value.toLowerCase(java.util.Locale.ROOT);
        String[] parts = p.split("\\*", -1);
        int idx = 0;
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i];
            if (part.isEmpty()) continue;
            if (i == 0) {
                if (!v.startsWith(part)) return false;
                idx = part.length();
                continue;
            }
            int found = v.indexOf(part, idx);
            if (found < 0) return false;
            if (i == parts.length - 1 && p.charAt(p.length() - 1) != '*'
                    && found + part.length() != v.length()) {
                return false;
            }
            idx = found + part.length();
        }
        return true;
    }

    // ============================================================
    //  费用换算：珍贵程度 × 威力
    // ============================================================

    /**
     * 拟造费用：
     * <pre>
     * 基础 = 稀有度分（普通1 / 少见3 / 稀有6 / 史诗12）＋ 方块 0、材料/食物 1
     * 威力加成 = 攻击 ×4 ＋ 护甲(防御+韧性) ×3 ＋ 耐久/300（封顶 20）
     * 最终 = 上限(3, ceil(分数 × (1-亲和/100) × (1 + 输出×0.2)))
     * </pre>
     */
    public static int computeCost(ServerPlayer player, Item item) {
        double term = 0.0;
        try {
            var level = player.serverLevel();
            term = ingredientTerm(level.getRecipeManager(), level.registryAccess(), item);
        } catch (Throwable ignored) {
        }
        double fn = 0.0;
        try {
            var level = player.serverLevel();
            fn = Math.max(0.0, functionValue(item));
        } catch (Throwable ignored) {
        }
        double loot = 0.0;
        try {
            ResourceLocation ik = ForgeRegistries.ITEMS.getKey(item);
            if (ik != null) loot = ConstructLootIndex.lootScoreFor(ik.toString());
        } catch (Throwable ignored) {
        }
        return computeCost(CursePowerHelper.getCurseAffinity(player),
                CursePowerHelper.getCurseOutputLevel(player), item, term, fn, loot);
    }

    /** 兼容旧调用（不含原料项） */
    public static int computeCost(int affinity, int output, Item item) {
        return computeCost(affinity, output, item, 0.0);
    }

    /**
     * 拟造费用（纯函数，服务端权威扣费 / 客户端界面预估共用）：
     * <pre>
     * 自身分 = 稀有度分（普通1 / 少见3 / 稀有6 / 史诗12）＋ 方块 0、材料/食物 1
     *          ＋ 攻击 ×4 ＋ 护甲(防御+韧性) ×3 ＋ 耐久/300（封顶 20）
     * 原料项 = 产出它的各配方"原料价值合计"的**平均值** × 配置权重（多配方取平均）
     * 分数   = 自身分 ＋ 原料项
     * 最终   = round( 上限(3, ceil(分数 × max(0.25, 1-亲和/100) × (1+输出×0.2))) × 配置倍率 )
     * </pre>
     */
    public static int computeCost(int affinity, int output, Item item, double ingredientTerm) {
        return computeCost(affinity, output, item, ingredientTerm, 0.0, 0.0);
    }

    public static int computeCost(int affinity, int output, Item item, double ingredientTerm, double functionTerm) {
        return computeCost(affinity, output, item, ingredientTerm, functionTerm, 0.0);
    }

    /** 完整版：自身分 + 原料项×权重 + 功能价值项(魔法类) + 掉落来源项 */
    public static int computeCost(int affinity, int output, Item item, double ingredientTerm, double functionTerm,
                                  double lootTerm) {
        double score = intrinsicScore(item)
                + Math.max(0.0, ingredientTerm) * ingredientWeight()
                + Math.max(0.0, functionTerm)
                + Math.max(0.0, lootTerm);
        double affinityMul = Math.max(0.25, 1.0 - Math.max(0, affinity) / 100.0);
        double raw = Math.max(3.0, Math.ceil(score * affinityMul * (1.0 + output * 0.2)));
        double cost = raw * costMultiplier();
        return (int) Math.min(Integer.MAX_VALUE, Math.max(1.0, Math.round(cost)));
    }

    /** 物品"自身分"：稀有度 + 材料/方块 + 攻击 + 护甲 + 耐久（不含原料项） */
    public static double intrinsicScore(Item item) {
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(item);
        String itemId = key == null ? "" : key.toString().toLowerCase(java.util.Locale.ROOT);
        // ① 手动指定价值（优先级最高，直接**替代**计算结果）
        Double override = overrideValue(item, itemId);
        if (override != null) return Math.max(0.0, override);
        try {
            ItemStack probe = new ItemStack(item);
            Rarity rarity = item.getRarity(probe);
            // ⚠ 不用 switch-on-enum：javac 会为枚举 switch 生成合成 SwitchMap 类，
            // 经 reobf/热重载后可能触发 IncompatibleClassChangeError → 用 if-else
            double base;
            if (rarity == Rarity.EPIC) {
                base = 12;
            } else if (rarity == Rarity.RARE) {
                base = 6;
            } else if (rarity == Rarity.UNCOMMON) {
                base = 3;
            } else {
                base = 1;
            }
            double score = base;
            if (!(item instanceof BlockItem)) {
                score += 1; // 非方块的基础材料分
            }
            // 威力：攻击
            var attrs = item.getDefaultAttributeModifiers(EquipmentSlot.MAINHAND);
            double attack = attrs.get(Attributes.ATTACK_DAMAGE).stream()
                    .mapToDouble(m -> m.getAmount()).sum();
            score += attack * 4.0;
            // 威力：护甲
            if (item instanceof ArmorItem armor) {
                score += (armor.getDefense() + armor.getToughness()) * 3.0;
            }
            // 威力：耐久（工具/武器/护甲）
            int maxDamage = item.getMaxDamage(probe);
            if (maxDamage > 0) {
                score += Math.min(20.0, maxDamage / 300.0);
            }
            // ② 品质词加成：不同品质的墨水/精华/结晶这类物品，稀有度普通、无攻防耐久，
            //    档次全写在名字里（common/uncommon/rare/epic/legendary…）→ 按词给分；
            //    这一分会被"原料价值"递归带到下游产物（比如卷轴）上。
            score += tierBonus(itemId);

            // ③ "获取难度"代理：不少高价材料<b>根本没有配方</b>（挖矿/采集/掉落），
            //    配方链估值对它们无能为力，只能靠下面几条代理把价值补回来。
            //    a) 不可堆叠（堆叠上限 1）几乎都是独特之物：鞘翅/图腾/三叉戟…
            try {
                if (item.getMaxStackSize() == 1) {
                    score += uniqueItemBonus();
                }
            } catch (Throwable ignored) {
            }
            //    b) 方块硬度：黑曜石 50、远古残骸 30、铁矿 3、泥土 0.5 → 采起来越费劲越值钱
            if (item instanceof BlockItem blockItem) {
                try {
                    float hardness = blockItem.getBlock().defaultBlockState().getDestroySpeed(null, null);
                    if (hardness > 0) {
                        score += Math.min(hardnessCap(), hardness / 2.0);
                    }
                } catch (Throwable ignored) {
                }
            }
            //    c) 通用标签价值：矿石/粗矿/矿锭/宝石/矿粉…（可配，可叠加但有总上限）
            score += tagValue(item);
            return score;
        } catch (Throwable t) {
            return 1.0;
        }
    }

    // ============================================================
    //  获取难度代理：独特物品 / 方块硬度 / 标签价值
    // ============================================================

    /** 内置标签价值（对所有物品叠加计算；矿石等"没有配方"的材料靠它定价） */
    private static Map<String, Double> DEFAULT_TAG_VALUES() {
        Map<String, Double> m = new java.util.LinkedHashMap<>();
        m.put("#forge:ores", 12.0);
        m.put("#forge:raw_materials", 8.0);
        m.put("#forge:ingots", 10.0);
        m.put("#forge:gems", 25.0);
        m.put("#forge:dusts", 6.0);
        m.put("#forge:nuggets", 2.0);
        m.put("#forge:storage_blocks", 20.0);
        m.put("#minecraft:coals", 5.0);
        return m;
    }

    private static Map<String, Double> tagValueTable;

    private static void ensureTagValues() {
        if (tagValueTable != null) return;
        tagValueTable = DEFAULT_TAG_VALUES();
        try {
            for (String s : com.mofengbaizhi.tinkersnewlife.config.ModConfig.CONSTRUCT_TAG_VALUES.get()) {
                String[] kv = splitPair(s);
                if (kv != null && kv[0].startsWith("#")) {
                    tagValueTable.put(kv[0], parseDouble(kv[1], 0));
                }
            }
        } catch (Throwable ignored) {
        }
    }

    /** 标签价值（多个标签相加，但有总上限） */
    private static double tagValue(Item item) {
        ensureTagValues();
        double total = 0;
        for (Map.Entry<String, Double> e : tagValueTable.entrySet()) {
            ResourceLocation tagId = ResourceLocation.tryParse(e.getKey().substring(1));
            if (tagId == null) continue;
            if (item.builtInRegistryHolder().is(TagKey.create(Registries.ITEM, tagId))) {
                total += e.getValue();
            }
        }
        return Math.min(tagValueCap(), total);
    }

    private static double uniqueItemBonus() {
        try {
            return Math.max(0.0, com.mofengbaizhi.tinkersnewlife.config.ModConfig.CONSTRUCT_UNIQUE_ITEM_BONUS.get());
        } catch (Throwable t) {
            return 8.0;
        }
    }

    private static double hardnessCap() {
        try {
            return Math.max(0.0, com.mofengbaizhi.tinkersnewlife.config.ModConfig.CONSTRUCT_HARDNESS_CAP.get());
        } catch (Throwable t) {
            return 25.0;
        }
    }

    private static double tagValueCap() {
        try {
            return Math.max(0.0, com.mofengbaizhi.tinkersnewlife.config.ModConfig.CONSTRUCT_TAG_VALUE_CAP.get());
        } catch (Throwable t) {
            return 60.0;
        }
    }

    // ============================================================
    //  品质词加成 / 手动指定价值
    // ============================================================

    /** 内置品质词 → 分数（对物品 id 做子串匹配） */
    private static final Map<String, Double> DEFAULT_TIER_BONUS = Map.of(
            "uncommon", 6.0,
            "rare", 14.0,
            "epic", 30.0,
            "legendary", 60.0,
            "mythic", 90.0,
            "divine", 90.0,
            "supreme", 120.0,
            "ultimate", 120.0
    );

    private static Map<String, Double> tierBonusTable;
    private static Map<String, Double> overrideTable;
    private static java.util.List<String> overridePatterns;
    private static boolean valueTablesLoaded = false;

    private static void ensureTables() {
        if (valueTablesLoaded) return;
        valueTablesLoaded = true;
        tierBonusTable = new java.util.LinkedHashMap<>(DEFAULT_TIER_BONUS);
        overrideTable = new java.util.LinkedHashMap<>();
        overridePatterns = new java.util.ArrayList<>();
        try {
            for (String s : com.mofengbaizhi.tinkersnewlife.config.ModConfig.CONSTRUCT_TIER_BONUS.get()) {
                String[] kv = splitPair(s);
                if (kv != null && !kv[1].isEmpty()) {
                    tierBonusTable.put(kv[0].toLowerCase(java.util.Locale.ROOT), parseDouble(kv[1], 0));
                }
            }
            for (String s : com.mofengbaizhi.tinkersnewlife.config.ModConfig.CONSTRUCT_VALUE_OVERRIDES.get()) {
                String[] kv = splitPair(s);
                if (kv == null) continue;
                String k = kv[0];
                double v = parseDouble(kv[1], -1);
                if (v < 0) continue;
                if (k.startsWith("#") || k.indexOf(42) >= 0) {          // 42 = '*'，标签/通配符
                    overridePatterns.add(k + "=" + v);
                } else {
                    overrideTable.put(k.toLowerCase(java.util.Locale.ROOT), v);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    /** 解析 "键=值" */
    private static String[] splitPair(String s) {
        if (s == null) return null;
        String t = s.trim();
        int i = t.indexOf(61);                                          // 61 = '='
        if (i <= 0 || i == t.length() - 1) return null;
        return new String[]{t.substring(0, i).trim(), t.substring(i + 1).trim()};
    }

    private static double parseDouble(String s, double fallback) {
        try {
            return Double.parseDouble(s);
        } catch (Throwable t) {
            return fallback;
        }
    }

    /** 品质词加成（命中多个词取最高分，不叠加） */
    private static double tierBonus(String itemId) {
        ensureTables();
        double best = 0;
        for (Map.Entry<String, Double> e : tierBonusTable.entrySet()) {
            if (itemId.contains(e.getKey()) && e.getValue() > best) best = e.getValue();
        }
        return best;
    }

    /** 手动指定价值：精确 id → 通配符 → 标签（都没有返回 null，走正常计算） */
    private static Double overrideValue(Item item, String itemId) {
        ensureTables();
        Double exact = overrideTable.get(itemId);
        if (exact != null) return exact;
        for (String entry : overridePatterns) {
            String[] kv = splitPair(entry);
            if (kv == null) continue;
            String pattern = kv[0];
            double v = parseDouble(kv[1], -1);
            if (v < 0) continue;
            if (pattern.startsWith("#")) {
                ResourceLocation tagId = ResourceLocation.tryParse(pattern.substring(1));
                if (tagId != null && item.builtInRegistryHolder().is(TagKey.create(Registries.ITEM, tagId))) return v;
                continue;
            }
            if (globMatch(pattern, itemId)) return v;
        }
        return null;
    }

    /** 配置里的拟造费用倍率（读不到时按默认 10 倍） */
    private static double costMultiplier() {
        try {
            return Math.max(0.0, com.mofengbaizhi.tinkersnewlife.config.ModConfig.CONSTRUCT_COST_MULTIPLIER.get());
        } catch (Throwable t) {
            return 10.0;
        }
    }

    /**
     * 取该物品的"配方真实产物"模板（取不到则退回裸 new ItemStack）。
     *
     * <p>⭐ 匠魂装备必须特殊处理：匠魂的装备配方是 {@code tconstruct:tool_building}，
     * 它的 {@code getResultItem()} 就是 <b>{@code new ItemStack(盔甲/工具)}——一点材料数据都没有</b>
     * （真正的成品要等玩家在工匠站里选好材料才组装出来）。直接拿它当模板，拟造出来的就是一件
     * <b>"空材料"的匠魂装备</b>：没有材料 → 名字退化成裸物品名、没有材料决定的属性/耐久/外观，
     * 玩家看到的就是"拟造的神灵金盔甲穿不上、还显示成一坨空气"。
     * 所以这里替它补上材料：<b>优先照抄玩家身上/背包里同一件装备的材料</b>（想复刻什么材料就穿/带什么），
     * 找不到就用匠魂自带的随机材料构建入口。
     */
    public static ItemStack sampleResult(ServerPlayer player, Item item) {
        try {
            var level = player.serverLevel();
            ItemStack sample = cacheFor(level.getRecipeManager(), level.registryAccess()).samples().get(item);
            ItemStack base = sample != null && !sample.isEmpty() ? sample.copy() : new ItemStack(item);
            ItemStack tcon = materializeTCon(player, base);
            return tcon != null && !tcon.isEmpty() ? tcon : base;
        } catch (Throwable ignored) {
        }
        return new ItemStack(item);
    }

    /**
     * 匠魂装备（{@code IModifiable}）补材料：返回一件真正可用的成品栈；不是匠魂物品 / 已有材料 / 失败 → null。
     * <p>材料来源优先级：主手 → 副手 → 护甲槽 → 背包里<b>同一件物品</b>（跳过拟造物本身）。
     */
    @javax.annotation.Nullable
    private static ItemStack materializeTCon(ServerPlayer player, ItemStack bare) {
        try {
            if (!(bare.getItem() instanceof slimeknights.tconstruct.library.tools.item.IModifiable modifiable)) return null;
            // 自带材料数据（例如配方产物本来就带）→ 不动它
            // TNL1305 空栈（没有 NBT）⇒ 材料必然为空 ✓ 不要 from()（会刷警告）✓
            if (slimeknights.tconstruct.library.tools.nbt.ToolStack.isInitialized(bare)
                    && !slimeknights.tconstruct.library.tools.nbt.ToolStack.from(bare).getMaterials().isEmpty()) return null;
            slimeknights.tconstruct.library.tools.nbt.MaterialNBT same = sameItemMaterials(player, bare.getItem());
            if (same != null && !same.isEmpty()) {
                return slimeknights.tconstruct.library.tools.helper.ToolBuildHandler
                        .buildItemFromMaterials(modifiable, same);
            }
            return slimeknights.tconstruct.library.tools.helper.ToolBuildHandler
                    .buildItemRandomMaterials(modifiable, player.getRandom());
        } catch (Throwable t) {
            return null;
        }
    }

    /** 在玩家身上找同一件匠魂装备的材料（主手/副手 → 护甲 → 背包；拟造物不算） */
    @javax.annotation.Nullable
    private static slimeknights.tconstruct.library.tools.nbt.MaterialNBT sameItemMaterials(ServerPlayer player, Item item) {
        slimeknights.tconstruct.library.tools.nbt.MaterialNBT m = materialsOf(player.getMainHandItem(), item);
        if (m != null) return m;
        m = materialsOf(player.getOffhandItem(), item);
        if (m != null) return m;
        net.minecraft.world.entity.player.Inventory inv = player.getInventory();
        for (ItemStack s : inv.armor) {
            m = materialsOf(s, item);
            if (m != null) return m;
        }
        for (ItemStack s : inv.items) {
            m = materialsOf(s, item);
            if (m != null) return m;
        }
        return null;
    }

    @javax.annotation.Nullable
    private static slimeknights.tconstruct.library.tools.nbt.MaterialNBT materialsOf(ItemStack stack, Item item) {
        if (stack == null || stack.isEmpty() || stack.getItem() != item || isTemp(stack)) return null;
        // TNL1305 没有 NBT 的匠魂栈 ⇒ 材料为空 ✓ 不调 from()（避免 tconstruct 刷警告）
        if (!slimeknights.tconstruct.library.tools.nbt.ToolStack.isInitialized(stack)) return null;
        try {
            slimeknights.tconstruct.library.tools.nbt.MaterialNBT m =
                    slimeknights.tconstruct.library.tools.nbt.ToolStack.from(stack).getMaterials();
            return m.isEmpty() ? null : m;
        } catch (Throwable t) {
            return null;
        }
    }

    /** 该物品的功能价值项（魔法类加成；客户端列表预览用） */
    public static double functionTerm(net.minecraft.world.item.crafting.RecipeManager manager,
                                      net.minecraft.core.RegistryAccess access, Item item) {
        try {
            return cacheFor(manager, access).functionTerms().getOrDefault(item, 0.0);
        } catch (Throwable t) {
            return functionValue(item);
        }
    }

    /** 配置里的"原料价值项"权重（读不到时默认 0.75） */
    private static double ingredientWeight() {
        try {
            return Math.max(0.0, com.mofengbaizhi.tinkersnewlife.config.ModConfig.CONSTRUCT_INGREDIENT_WEIGHT.get());
        } catch (Throwable t) {
            return 0.75;
        }
    }

    // ============================================================
    //  临时物到期清理
    // ============================================================

    /** 扫描玩家背包与当前打开的容器菜单中的拟造物，移除到期的（防放容器躲避清理） */
    private static void sweepTemps(ServerPlayer player, long now) {
        boolean removed = false;
        net.minecraft.world.entity.player.Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.isEmpty() || !stack.hasTag()) continue;
            long until = stack.getTag().getLong(KEY_TEMP_UNTIL);
            if (until > 0 && until <= now) {
                inv.setItem(i, ItemStack.EMPTY);
                removed = true;
            }
        }
        // 玩家正打开的容器（箱子等）中如果有过期的拟造物，一并清除
        if (player.containerMenu != null) {
            for (net.minecraft.world.inventory.Slot slot : player.containerMenu.slots) {
                if (slot.container == inv) continue; // 跳过玩家背包槽（上面已清）
                ItemStack stack = slot.getItem();
                if (stack.isEmpty() || !stack.hasTag()) continue;
                long until = stack.getTag().getLong(KEY_TEMP_UNTIL);
                if (until > 0 && until <= now) {
                    slot.set(ItemStack.EMPTY);
                    removed = true;
                }
            }
        }
        if (removed) {
            player.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE,
                    player.getX(), player.getY() + 1.2, player.getZ(), 8, 0.4, 0.5, 0.4, 0);
            player.displayClientMessage(Component.translatable(
                    "message.tinkersnewlife.construct.expired"), true);
        }
    }

    /** 拟造物掉落地上的 ItemEntity：限制 lifespan，60 秒内自然消散（与背包清理互补） */
    private static final int ITEM_ENTITY_LIFESPAN_CAP = 72000;

    /** 拟造物掉落地上的 ItemEntity：限制 lifespan，60 秒内自然消散（与背包清理互补） */
    @net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID,
            bus = net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus.FORGE)
    public static class ConstructEvents {

        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void onItemEntityJoin(net.minecraftforge.event.entity.EntityJoinLevelEvent event) {
            if (event.getLevel().isClientSide) return;
            if (!(event.getEntity() instanceof net.minecraft.world.entity.item.ItemEntity item)) return;
            ItemStack stack = item.getItem();
            if (stack.isEmpty() || !stack.hasTag()) return;
            long until = stack.getTag().getLong(KEY_TEMP_UNTIL);
            if (until <= 0) return;
            long now = event.getLevel().getGameTime();
            // ⭐ 拟造物"离手即散"：不再允许它躺在地上等自动化来捡。
            //    地上有拟造物 = 漏斗/管道/传送带/风扇、甚至直接吃地上物品的机器都能把它送进配方，
            //    而流体产物（熔融金属）没有 NBT，一旦被熔炼就再也追不回来。
            //    所以干脆让它在落地这一瞬间就消散（静默：只给烟雾）。
            if (vanishOnDrop() || until <= now) {
                event.setCanceled(true);
                ((ServerLevel) event.getLevel()).sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE,
                        item.getX(), item.getY() + 0.2, item.getZ(), 8, 0.25, 0.25, 0.25, 0.02);
                return;
            }
            // 加入跟踪集：服务端每 tick 精确按 gameTime 到期移除（不依赖实体 tick/lifespan）
            item.lifespan = (int) Math.min(until - now + 20, ITEM_ENTITY_LIFESPAN_CAP);
            TRACKED_TEMP_ITEMS.add(item);
        }

        /**
         * ⭐ 诡厄巫法（Goety）仪式祭坛 / 基座：拟造物一律不许上供。
         * <p>
         * 祭坛（{@code goety:dark_altar*}）与基座（{@code goety:pedestal*}）都用
         * Forge {@code ITEM_HANDLER} 存供品，仪式一激活就<b>当场消耗</b>：
         * 全局扫描根本来不及拦。所以在这里（{@code RightClickBlock}，HIGHEST 优先级）
         * 直接拒绝交互，并顺手把祭坛/周围基座上"已经被管道塞进去"的拟造供品清掉，
         * 让仪式的配方判定自然失败。
         * <p>
         * 软依赖：只按方块注册名判断，不 import Goety 任何类。
         */
        @net.minecraftforge.eventbus.api.SubscribeEvent(
                priority = net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
        public static void onGoetyRitualInteract(
                net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
            if (event.getLevel().isClientSide()) return;
            if (!blockGoetyRitual()) return;
            if (!(event.getEntity() instanceof ServerPlayer sp)) return;
            if (!(event.getLevel() instanceof ServerLevel level)) return;
            BlockState state = level.getBlockState(event.getPos());
            if (!isGoetyRitualBlock(state)) return;
            // 1) 先清掉已经躺在祭坛/基座上的拟造供品（可能来自管道/漏斗）
            boolean cleansed = cleanseConstructedAround(level, event.getPos());
            // 2) 手里的拟造物：直接不让上供（静默 + 粒子/音效）
            ItemStack held = event.getItemStack();
            if (!isConstructed(held)) {
                if (cleansed) {
                    sp.displayClientMessage(Component.translatable(
                            "message.tinkersnewlife.construct.ritual_cleansed"), true);
                }
                return;
            }
            event.setCanceled(true);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE,
                    event.getPos().getX() + 0.5, event.getPos().getY() + 1.1, event.getPos().getZ() + 0.5,
                    12, 0.3, 0.2, 0.3, 0.02);
            level.playSound(null, event.getPos(), net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH,
                    net.minecraft.sounds.SoundSource.BLOCKS, 0.7F, 0.8F);
            sp.displayClientMessage(Component.translatable(
                    "message.tinkersnewlife.construct.ritual_denied"), true);
        }

        /** 是否是诡厄的仪式祭坛/基座（按注册名判断，软依赖） */
        private static boolean isGoetyRitualBlock(BlockState state) {
            net.minecraft.resources.ResourceLocation id =
                    net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(state.getBlock());
            if (id == null || !"goety".equals(id.getNamespace())) return false;
            String path = id.getPath();
            return path.contains("altar") || path.contains("pedestal");
        }

        /** 清掉以 pos 为中心 8 格内所有方块实体里的拟造物（祭坛 + 周围基座），返回是否有清除 */
        private static boolean cleanseConstructedAround(ServerLevel level, BlockPos pos) {
            boolean any = false;
            for (BlockPos p : BlockPos.betweenClosed(pos.offset(-8, -4, -8), pos.offset(8, 4, 8))) {
                if (!level.isLoaded(p)) continue;   // 不为了扫一格容器去同步加载区块
                BlockEntity be = level.getBlockEntity(p);
                if (be == null || be.isRemoved()
                        || com.mofengbaizhi.tinkersnewlife.content.rate.VanillaContainerRateProvider.isUntouchedLootContainer(be)) continue;
                var cap = be.getCapability(
                        net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER, null);
                if (!cap.isPresent()) continue;
                var handler = cap.resolve().orElse(null);
                if (handler == null) continue;
                for (int i = 0; i < handler.getSlots(); i++) {
                    if (isConstructed(handler.getStackInSlot(i))) {
                        handler.extractItem(i, handler.getStackInSlot(i).getCount(), false);
                        any = true;
                        level.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE,
                                p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5, 8, 0.25, 0.2, 0.25, 0.02);
                    }
                }
            }
            return any;
        }

        /**
         * 拟造物在空中右键（不点方块）时也可能召唤实体（假人 / 盔甲架等），同样拍快照。
         * 这里只负责"记一笔"，真正的登记与到期清除都在 onServerTick 里统一处理。
         */
        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void onRightClickItem(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickItem event) {
            if (event.getLevel().isClientSide()) return;
            if (!(event.getEntity() instanceof ServerPlayer sp)) return;
            if (!(event.getLevel() instanceof ServerLevel level)) return;
            ItemStack held = event.getItemStack();
            long until = held.hasTag() ? held.getTag().getLong(KEY_TEMP_UNTIL) : 0;
            if (until <= 0) {
                held = sp.getOffhandItem();
                until = held.hasTag() ? held.getTag().getLong(KEY_TEMP_UNTIL) : 0;
            }
            if (until <= 0) return;
            Item item = blueprintEnabled()
                    ? com.mofengbaizhi.tinkersnewlife.content.item.ConstructedBlueprintItem.targetItem(held)
                    : held.getItem();
            if (item == null) item = held.getItem();
            watchEntitySpawn(level, sp, until, item);
        }

        /** 拟造中受击 → 打断拟造（咒力已扣，不返还） */
        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void onLivingHurt(net.minecraftforge.event.entity.living.LivingHurtEvent event) {
            if (event.getEntity().level().isClientSide) return;
            if (event.getEntity() instanceof ServerPlayer sp) {
                interruptForge(sp);
            }
        }

        /** 拟造物"召唤实体"：给玩家附近实体拍 id 快照，2 tick 后对比出新出现的那批 */
        private static void watchEntitySpawn(ServerLevel level, ServerPlayer player, long until, Item sourceItem) {
            if (until <= 0) return;
            java.util.Set<Integer> before = new java.util.HashSet<>();
            for (net.minecraft.world.entity.Entity e : level.getEntitiesOfClass(
                    net.minecraft.world.entity.Entity.class, player.getBoundingBox().inflate(6.0))) {
                before.add(e.getId());
            }
            PENDING_MOB_SPAWNS.add(new PendingEntitySpawn(level, player, until, level.getGameTime() + 2, before, sourceItem));
            // ⭐ 同时记一笔"刚用拟造物右键"：新实体加入世界时（EntityJoinLevelEvent）直接认领，
            //    不再依赖"2 tick 后玩家 6 格内的快照对比"——延迟生成 / 生成点稍远 / 玩家走开都能覆盖。
            long now = level.getGameTime();
            RECENT_USES.removeIf(u -> u.level != level || now - u.at > CLAIM_TICKS);
            RECENT_USES.add(new RecentUse(level, until, now, player.position(), sourceItem));
        }

        /**
         * ⭐ 拟造"实体"登记与跟踪：
         * <ol>
         *   <li><b>新实体认领</b>：刚用拟造物右键后（{@link #CLAIM_TICKS} tick 内、同一维度、
         *       使用点 {@link #CLAIM_RADIUS} 格内）加入世界的实体 → 登记到期时间；</li>
         *   <li><b>重新纳入跟踪</b>：实体自带拟造到期标记（区块重载/读档回来的）→ 重新登记，
         *       否则跨区块加载后就再也不会到期。</li>
         * </ol>
         */
        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void onEntityJoin(net.minecraftforge.event.entity.EntityJoinLevelEvent event) {
            if (event.getLevel().isClientSide()) return;
            if (!(event.getLevel() instanceof ServerLevel level)) return;
            net.minecraft.world.entity.Entity e = event.getEntity();
            if (e instanceof ServerPlayer) return;

            // ⭐ 拟造的"重力方块"（沙/砾石/铁砧/龙蛋…）不下落：
            //    一旦变成下落实体，方块就不在原位了（记录失效），落地后在别处变成真方块/掉落物 → 洗白。
            //    直接取消这个下落实体并把方块放回原位（下落实体此时已经把原位清空了，见 FallingBlockEntity#fall）。
            if (e instanceof net.minecraft.world.entity.item.FallingBlockEntity fe) {
                net.minecraft.core.BlockPos fpos = fe.blockPosition();
                PlacedTempBlock frec = findPlacedTemp(level, fpos);
                if (frec != null && frec.state.getBlock() == fe.getBlockState().getBlock()) {
                    event.setCanceled(true);
                    level.setBlock(fpos, frec.state, 3);
                    level.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE,
                            fpos.getX() + 0.5, fpos.getY() + 0.5, fpos.getZ() + 0.5, 6, 0.25, 0.25, 0.25, 0.01);
                    return;
                }
            }

            // ⭐ 拟造方块刚消失 → 短时间内在原位掉出来的"该方块的掉落物"按拟造物处理（不留真材料）
            if (e instanceof net.minecraft.world.entity.item.ItemEntity ie) {
                long jnow = level.getGameTime();
                ItemStack ist = ie.getItem();
                if (ist.isEmpty() || isTemp(ist)) return;
                // (a) 5 tick 认领窗口（方块在前几 tick 就没了，掉落物现在才出现）
                for (TempBreakClaim c : TEMP_BREAK_CLAIMS) {
                    if (c.level != level) continue;
                    if (jnow - c.at > CLAIM_ITEM_TICKS) continue;
                    if (!ist.is(c.item)) continue;
                    if (ie.position().distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(c.pos))
                            > CLAIM_ITEM_RADIUS * CLAIM_ITEM_RADIUS) continue;
                    claimDroppedTemp(ie, c.until);
                    return;
                }
                // (b) ⭐ 同 tick 竞态兜底：机器（钻头/破坏面板/矿机）常常在同一 tick 里"先毁方块、再产掉落物"，
                //     而此时本 tick 的原位校验还没跑到；直接看"登记过的拟造方块位置现在还有没有那个方块"
                //     —— 没有（=刚被毁）且掉落物正是该方块 → 当场认领。
                for (PlacedTempBlock p : PLACED_TEMPS) {
                    if (p.level != level) continue;
                    if (p.state.getBlock().asItem() != ist.getItem()) continue;
                    if (ie.position().distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(p.pos))
                            > CLAIM_ITEM_RADIUS * CLAIM_ITEM_RADIUS) continue;
                    if (level.getBlockState(p.pos).getBlock() == p.state.getBlock()) continue;  // 方块还在 → 不是它掉的
                    claimDroppedTemp(ie, p.expireUntil);
                    return;
                }
                return;
            }

            long existing = e.getPersistentData().getLong(KEY_TEMP_UNTIL);
            if (existing > 0) {
                if (!TRACKED_TEMP_MOBS.contains(e)) TRACKED_TEMP_MOBS.add(e);
                return;
            }
            long now = level.getGameTime();
            for (RecentUse u : RECENT_USES) {
                if (u.level != level) continue;
                if (now - u.at > CLAIM_TICKS) continue;
                if (e.position().distanceToSqr(u.pos) > CLAIM_RADIUS * CLAIM_RADIUS) continue;
                markTempMob(level, e, u.until, u.sourceItem);
                TinkersNewlife.LOGGER.info("[构筑] 拟造实体登记：{}（{} tick 后消散）",
                        e.getType().getDescription().getString(), u.until - now);
                return;
            }
        }

        /**
         * 拟造实体到期清理（由 ServerTickEvent 与 {@code ConstructTechnique#tickServer} 双双驱动，
         * 保证任何一条链路失效时拟造实体仍会消散）。
         *
         * @param onlyLevel 只处理该维度（每玩家 tick 的调用传自己的维度）；传 null 表示处理所有维度
         */
        static void tickTempMobs(ServerLevel onlyLevel) {
            if (TRACKED_TEMP_MOBS.isEmpty()) return;
            Iterator<net.minecraft.world.entity.Entity> mobIt = TRACKED_TEMP_MOBS.iterator();
            while (mobIt.hasNext()) {
                net.minecraft.world.entity.Entity e = mobIt.next();
                if (e == null) {
                    mobIt.remove();
                    continue;
                }
                if (e.isRemoved()) {
                    // ⭐ 没到点就被移除（试验假人被"捡起来换个地方放"、被拆掉、被别的模组收走……）：
                    //    它会掉出那件拟造物本体。开一个认领窗口，把掉出来的物品换回"带原到期时间的拟造物"——
                    //    否则玩家捡起来换个地方放下，新实体没有任何标记 → 永远不再消散（实测报的就是这条）。
                    registerRemovalClaim(e);
                    mobIt.remove();
                    continue;
                }
                if (!(e.level() instanceof ServerLevel slevel)) {
                    mobIt.remove();
                    continue;
                }
                if (onlyLevel != null && slevel != onlyLevel) continue;
                long until = e.getPersistentData().getLong(KEY_TEMP_UNTIL);
                if (until <= 0 || until > slevel.getGameTime()) continue;
                slevel.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE,
                        e.getX(), e.getY() + e.getBbHeight() * 0.5, e.getZ(), 10, 0.3, 0.3, 0.3, 0.02);
                TinkersNewlife.LOGGER.info("[构筑] 拟造实体到期消散：{}",
                        e.getType().getDescription().getString());
                e.discard();
                mobIt.remove();
            }
        }

        /** 拟造实体的"认领"参数：右键后多久内 / 多远内的新实体算作拟造召唤物 */
        private static final long CLAIM_TICKS = 10L;
        private static final double CLAIM_RADIUS = 24.0;        /** 最近的"用拟造物右键"记录（见 {@link #watchEntitySpawn} / {@link #onEntityJoin}） */
        private static final List<RecentUse> RECENT_USES = new ArrayList<>();

        /** 一次"刚用拟造物右键"的记录（认领新实体用） */
        private static final class RecentUse {
            final ServerLevel level;
            final long until;
            final long at;
            final net.minecraft.world.phys.Vec3 pos;
            /** 这次用的是<哪件>拟造物（目标物品）——登记实体时记到实体上，供"被收起后认领掉落物"用 */
            final Item sourceItem;

            RecentUse(ServerLevel level, long until, long at, net.minecraft.world.phys.Vec3 pos, Item sourceItem) {
                this.level = level;
                this.until = until;
                this.at = at;
                this.pos = pos;
                this.sourceItem = sourceItem;
            }
        }

        // ============================================================
        //  拟造方块的"下落认领"：方块不在原位后，短时间内在原位掉出来的东西一律按拟造物处理
        //  （水流冲走 / 机器挖掉 / 活塞推掉 / 其它模组替换……都不是"玩家挖掘"，也拦不到破坏事件）
        // ============================================================

        /** 拟造方块刚消失的认领窗口 */
        private static final List<TempBreakClaim> TEMP_BREAK_CLAIMS = new ArrayList<>();
        private static final long CLAIM_ITEM_TICKS = 5L;
        private static final double CLAIM_ITEM_RADIUS = 2.0;

        /**
         * 一次"拟造物消失"的记录：位置 + 消失时刻 + 对应物品 + <b>该拟造物原本的到期时间</b>。
         * <p>
         * 认领时不销毁掉落物，而是把它<b>换回"带原到期时间的拟造物本体"</b>——
         * 玩家可以换个地方重新放下（时间不重置），不放下就在背包里到点消散。
         */
        private static final class TempBreakClaim {
            final ServerLevel level;
            final net.minecraft.core.BlockPos pos;
            final long at;
            final Item item;
            final long until;

            TempBreakClaim(ServerLevel level, net.minecraft.core.BlockPos pos, long at, Item item, long until) {
                this.level = level;
                this.pos = pos;
                this.at = at;
                this.item = item;
                this.until = until;
            }
        }

        /**
         * ⭐ 每 tick 校验拟造方块是否还在原位（开销极小：拟造方块通常只有几颗）。
         * <p>
         * 不在了就注销记录并<b>开一个认领窗口</b>：接下来几 tick 内出现在该位置、且正是该方块对应的掉落物
         * → 直接认领为拟造物（下一 tick 静默消散），不让它变成玩家手里的真材料。
         * 覆盖"玩家挖掘/爆炸"之外的所有破坏途径（水流、活塞、机器、其它模组替换方块……）。
         */
        private static void validatePlacedTemps(ServerLevel level) {
            long now = level.getGameTime();
            TEMP_BREAK_CLAIMS.removeIf(c -> c.level == level && now - c.at > CLAIM_ITEM_TICKS);
            if (PLACED_TEMPS.isEmpty()) return;
            Iterator<PlacedTempBlock> it = PLACED_TEMPS.iterator();
            while (it.hasNext()) {
                PlacedTempBlock p = it.next();
                if (p.level != level || !level.isLoaded(p.pos)) continue;
                if (level.getBlockState(p.pos).getBlock() == p.state.getBlock()) continue;
                it.remove();
                // "改宿主状态"的记录：宿主被换掉就没什么可撤回的，直接放弃
                if (p.previousState != null && !p.previousState.isAir()) continue;
                Item dropItem = p.state.getBlock().asItem();
                if (dropItem == net.minecraft.world.item.Items.AIR) continue;
                TEMP_BREAK_CLAIMS.add(new TempBreakClaim(level, p.pos, now, dropItem, p.expireUntil));
                // 已经掉出来的（水流/机器/活塞往往在同一 tick 就产生掉落物）：就地认领
                for (net.minecraft.world.entity.item.ItemEntity ie :
                        level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                                new net.minecraft.world.phys.AABB(p.pos).inflate(CLAIM_ITEM_RADIUS))) {
                    if (ie.getItem().is(dropItem)) claimDroppedTemp(ie, p.expireUntil);
                }
            }
        }

        /**
         * 拟造实体"没到点就被移除" → 开一个掉落物认领窗口。
         * <p>
         * 典型就是<b>试验假人被捡起来想换个地方放</b>：假人拆解走的是 {@code spawnAtLocation}（不经掉落表），
         * 实体也没了；那件掉出来的物品如果不认领，玩家换个地方放下就是一只"永不消散"的假人。
         * 这里把掉出来的本体换回"带原到期时间的拟造物"，可以再放一次、时间不重置。
         */
        private static void registerRemovalClaim(net.minecraft.world.entity.Entity e) {
            if (!(e.level() instanceof ServerLevel level)) return;
            var tag = e.getPersistentData();
            long until = tag.getLong(KEY_TEMP_UNTIL);
            if (until <= 0) return;
            String src = tag.getString(KEY_TEMP_SOURCE);
            if (src.isEmpty()) return;
            net.minecraft.resources.ResourceLocation rl = net.minecraft.resources.ResourceLocation.tryParse(src);
            Item item = rl == null ? null : net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(rl);
            if (item == null || item == Items.AIR) return;
            net.minecraft.core.BlockPos pos = e.blockPosition();
            long now = level.getGameTime();
            TEMP_BREAK_CLAIMS.add(new TempBreakClaim(level, pos, now, item, until));
            // 拆解通常在同一 tick 就 spawnAtLocation：就地扫一遍认领
            for (net.minecraft.world.entity.item.ItemEntity ie :
                    level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                            new net.minecraft.world.phys.AABB(pos).inflate(CLAIM_ITEM_RADIUS))) {
                if (ie.getItem().is(item)) claimDroppedTemp(ie, until);
            }
            TinkersNewlife.LOGGER.info("[构筑] 拟造实体被提前移除（{}），已开掉落物认领窗口",
                    e.getType().getDescription().getString());
        }

        /** 全部维度都校验一遍（ServerTickEvent 用；每玩家 tick 的那条只校验自己所在维度） */
        private static void validatePlacedTempsAll(MinecraftServer server) {
            if (server == null) return;
            for (ServerLevel level : server.getAllLevels()) validatePlacedTemps(level);
        }

        /**
         * 认领一颗"拟造物掉出来的"掉落物：把它<b>换回带原到期时间的拟造物本体</b>。
         * <p>
         * 为什么不直接销毁：拟造方块被水流/机器弄掉、或<b>试验假人被捡起来想换个地方放</b>时，
         * 玩家手上那件东西本来就是他欠着时间的拟造物——还给他一件"同样欠着时间"的拟造物，
         * 既能让他重新放下（时间不重置），又不会让它变成真材料（到期照样消散）。
         *
         * @param until 该拟造物原本的到期 gameTime
         */
        private static void claimDroppedTemp(net.minecraft.world.entity.item.ItemEntity ie, long until) {
            ItemStack st = ie.getItem();
            if (st.isEmpty() || isTemp(st)) return;
            ItemStack replacement = makeTempStack(st.copy(), until);
            ie.setItem(replacement);
            TinkersNewlife.LOGGER.info("[构筑] 拟造物掉落物已认领并换回本体（保留原到期时间）：{}",
                    replacement.getHoverName().getString());
        }

        /**
         * ⭐ 拟造方块不被活塞推动/顶掉。
         * <p>
         * 活塞推动等于<b>把方块搬家</b>：新位置没有临时标记 → 又是永久方块（和"挖掉换地方放"同一个漏洞）。
         * 这里提前用 {@link net.minecraftforge.event.level.PistonEvent.Pre#getStructureHelper()} 算一遍
         * 这次推动会动到哪些格子，碰到拟造方块就取消整次推动（活塞原地不动，方块照旧到期消散）。
         */
        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void onPistonPre(net.minecraftforge.event.level.PistonEvent.Pre event) {
            if (event.getLevel().isClientSide()) return;
            if (PLACED_TEMPS.isEmpty()) return;
            if (!(event.getLevel() instanceof ServerLevel level)) return;
            net.minecraft.world.level.block.piston.PistonStructureResolver helper = event.getStructureHelper();
            if (helper == null) return;
            if (!helper.resolve()) return;
            for (net.minecraft.core.BlockPos pos : helper.getToPush()) {
                if (findPlacedTemp(level, pos) != null) {
                    event.setCanceled(true);
                    return;
                }
            }
            for (net.minecraft.core.BlockPos pos : helper.getToDestroy()) {
                if (findPlacedTemp(level, pos) != null) {
                    event.setCanceled(true);
                    return;
                }
            }
        }

        /**
         * 玩家用拟造物"改动世界" → 记录到期时间。到期行为分两种：
         * <ul>
         *   <li><b>凭空放下一个新方块</b>（原位置是空气）→ 整块收回（原行为）。</li>
         *   <li><b>只改了宿主方块的状态</b>（末影之眼塞进传送门框架、锄头翻地、打火石点火、斧头去皮……）→
         *       到期把<b>旧状态撤回</b>，<b>绝不删宿主方块</b>。</li>
         * </ul>
         *
         * <p>⭐ 这里的坑：{@code ItemStack#useOn} → {@code ForgeHooks.onPlaceItemIntoWorld} 会打开
         * {@code Level#captureBlockSnapshots}，于是<b>任何 useOn 内部的 setBlock 都会被当成一次"放置"</b>
         * 并触发本事件。末影之眼就是典型：它把传送门框架的 {@code has_eye} 从 false 改成 true，
         * 快照里的"被替换方块"是<b>同一个传送门框架</b>。老代码无条件按"放下的方块"记录，
         * 到期时 {@code current.getBlock() == 记录方块} 成立（还是那个框架），于是把<b>框架本身</b>炸成空气。
         * 所以必须区分"新方块"与"改状态"，后者要记下被替换掉的旧状态。
         *
         * <p>另外 {@code EntityMultiPlaceEvent}（门/床/高植物一次改两格）也走这里，
         * 每个快照都要记，否则另一半会永远留着。
         */
        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void onBlockPlaced(net.minecraftforge.event.level.BlockEvent.EntityPlaceEvent event) {
            if (event.getLevel().isClientSide()) return;
            if (!(event.getEntity() instanceof ServerPlayer sp)) return;
            if (!(event.getLevel() instanceof ServerLevel level)) return;
            ItemStack held = sp.getMainHandItem();
            long until = held.hasTag() ? held.getTag().getLong(KEY_TEMP_UNTIL) : 0;
            if (until <= 0) {
                held = sp.getOffhandItem();
                until = held.hasTag() ? held.getTag().getLong(KEY_TEMP_UNTIL) : 0;
            }
            if (until <= 0) return;
            // 多方块放置：逐个快照记录（每格各自带"放下的状态 + 被替换的旧状态"）
            if (event instanceof net.minecraftforge.event.level.BlockEvent.EntityMultiPlaceEvent multi) {
                var snaps = multi.getReplacedBlockSnapshots();
                if (snaps != null && !snaps.isEmpty()) {
                    for (var snap : snaps) {
                        if (snap == null) continue;
                        PLACED_TEMPS.add(new PlacedTempBlock(level, snap.getPos(),
                                snap.getCurrentBlock(), snap.getReplacedBlock(), until));
                    }
                    return;
                }
            }
            net.minecraftforge.common.util.BlockSnapshot snap = event.getBlockSnapshot();
            PLACED_TEMPS.add(new PlacedTempBlock(level, event.getPos(), event.getPlacedBlock(),
                    snap == null ? null : snap.getReplacedBlock(), until));
        }

        /**
         * ⭐ 兜底记录：右键用拟造物"安装"的东西<b>不会</b>触发 {@code EntityPlaceEvent}
         * （典型例子：AE2 的 ME 输入接口 / 各种线缆部件 —— 它们不是方块，而是挂在方块上的 part，
         * 由模组自己的网络包处理放置）。
         *
         * <p>为了<b>精确到实例</b>（同一根线缆上可能还挂着玩家正常合成的同款部件，不能删错），
         * 这里在右键瞬间给宿主拍"已占用面"快照，几 tick 后（部件真正装上了）对比出新增面，
         * 只记那一面。
         */
        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void onRightClickBlock(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
            if (event.getLevel().isClientSide()) return;
            if (!(event.getEntity() instanceof ServerPlayer sp)) return;
            if (!(event.getLevel() instanceof ServerLevel level)) return;
            ItemStack held = sp.getMainHandItem();
            long until = held.hasTag() ? held.getTag().getLong(KEY_TEMP_UNTIL) : 0;
            if (until <= 0) {
                held = sp.getOffhandItem();
                until = held.hasTag() ? held.getTag().getLong(KEY_TEMP_UNTIL) : 0;
            }
            if (until <= 0 || held.isEmpty()) return;
            // ⭐ 蓝本模式下 held 是代理物品：身份要用「目标物品」才认得出
            Item item = blueprintEnabled()
                    ? com.mofengbaizhi.tinkersnewlife.content.item.ConstructedBlueprintItem.targetItem(held)
                    : held.getItem();
            if (item == null) item = held.getItem();
            // ⭐ 拟造物"用物品生成实体"（假人 / 盔甲架 / 刷怪蛋……）不会走 EntityPlaceEvent，
            //    这里先给玩家附近的实体拍 id 快照，2 tick 后对比出"新增实体"再登记到期时间；
            //    同时把"是哪件拟造物"记到实体上（供实体被收起时认领掉落物）。
            watchEntitySpawn(level, sp, until, item);
            net.minecraft.core.BlockPos pos = event.getPos();
            long now = level.getGameTime();
            PartHost host = findPartHost(level, pos);
            int before = host == null ? -1 : occupiedMask(host);
            net.minecraft.core.BlockPos hostPos = host == null ? pos.immutable() : host.pos;
            PENDING_PARTS.add(new PendingPartPlace(level, hostPos, item, until, before, now + 2));
            net.minecraft.core.Direction face = event.getFace();
            if (face != null && host == null) {
                // 也可能在点击面的邻位新拉一根线缆承载部件
                PENDING_PARTS.add(new PendingPartPlace(level, pos.relative(face).immutable(), item, until, -1, now + 2));
            }
        }

        /** 服务端每 tick：到期拟造物实体消散 + 拟造方块移除 */
        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void onServerTick(net.minecraftforge.event.TickEvent.ServerTickEvent event) {
            if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
            // 掉落来源扫描（分帧推进；未在扫描时是空操作）
            ConstructLootIndex.tick(event.getServer());
            // 掉落地上的拟造物实体：按各自世界的 gameTime 到期消散
            if (!TRACKED_TEMP_ITEMS.isEmpty()) {
                Iterator<net.minecraft.world.entity.item.ItemEntity> eit = TRACKED_TEMP_ITEMS.iterator();
                while (eit.hasNext()) {
                    net.minecraft.world.entity.item.ItemEntity item = eit.next();
                    if (item == null || item.isRemoved() || !item.isAlive()) {
                        eit.remove();
                        continue;
                    }
                    var itemLevel = item.level();
                    if (itemLevel.isClientSide || !(itemLevel instanceof ServerLevel slevel)) {
                        eit.remove();
                        continue;
                    }
                    ItemStack stack = item.getItem();
                    long until = stack.hasTag() ? stack.getTag().getLong(KEY_TEMP_UNTIL) : 0;
                    if (until <= 0 || until <= slevel.getGameTime()) {
                        // 到期（或标记丢失）→ 让物品实体消散
                        slevel.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE,
                                item.getX(), item.getY() + 0.3, item.getZ(), 6, 0.2, 0.2, 0.2, 0.02);
                        item.discard();
                        eit.remove();
                    }
                }
            }
            // ⭐ 拟造实体：待确认的新增实体（2 tick 后对比）+ 到期消散
            if (!PENDING_MOB_SPAWNS.isEmpty()) {
                Iterator<PendingEntitySpawn> mit = PENDING_MOB_SPAWNS.iterator();
                while (mit.hasNext()) {
                    PendingEntitySpawn q = mit.next();
                    ServerLevel lvl = q.level;
                    if (lvl == null) {
                        mit.remove();
                        continue;
                    }
                    if (lvl.getGameTime() < q.scanAt) continue;
                    mit.remove();
                    ServerPlayer owner = q.player;
                    if (owner == null || !owner.isAlive()) continue;
                    for (net.minecraft.world.entity.Entity e :
                            lvl.getEntitiesOfClass(net.minecraft.world.entity.Entity.class,
                                    owner.getBoundingBox().inflate(6.0))) {
                        if (e == owner) continue;
                        if (e instanceof net.minecraft.world.entity.item.ItemEntity) continue;
                        if (q.before.contains(e.getId())) continue;
                        markTempMob(lvl, e, q.until, q.sourceItem);
                    }
                }
            }
            if (!TRACKED_TEMP_MOBS.isEmpty()) {
                tickTempMobs((ServerLevel) null);
            }
            // 拟造方块原位校验（每 tick、全维度；拟造方块通常只有几颗，开销可忽略）
            validatePlacedTempsAll(event.getServer());
            if (PLACED_TEMPS.isEmpty() && PLACED_TEMP_PARTS.isEmpty() && SWEEP_QUEUE.isEmpty()) {
                tickChunkSweeps(event.getServer());
                return;
            }
            // ⭐ 待确认的部件放置：右键后 2 tick 对比"新增面"，精确锁定拟造部件所在的那一面
            if (!PENDING_PARTS.isEmpty()) {
                long now = 0;
                Iterator<PendingPartPlace> qit = PENDING_PARTS.iterator();
                while (qit.hasNext()) {
                    PendingPartPlace q = qit.next();
                    ServerLevel level = q.level;
                    if (level == null) {
                        qit.remove();
                        continue;
                    }
                    now = level.getGameTime();
                    if (now < q.scanAt) continue;
                    qit.remove();
                    if (!level.isLoaded(q.hostPos)) continue;
                    PartHost host = findPartHostExact(level, q.hostPos);
                    if (host == null) continue;
                    int after = occupiedMask(host);
                    int added = q.sidesBefore < 0 ? 0 : (after & ~q.sidesBefore);
                    if (added == 0) {
                        // 快照失效（新拉线缆 / 没装上）：退化为"该宿主上刚好只有一个同款部件"才认
                        int single = singleMatchingSide(host, q.item);
                        if (single == 0) continue;
                        added = single;
                    }
                    PLACED_TEMP_PARTS.add(new PlacedTempPart(level, host.pos, q.item, q.until, added));
                }
            }
            // ⭐ 拟造"部件"（AE2 ME 输入接口等非方块形态）到期移除：只摘当初记下的那一面
            if (!PLACED_TEMP_PARTS.isEmpty()) {
                Iterator<PlacedTempPart> pit = PLACED_TEMP_PARTS.iterator();
                while (pit.hasNext()) {
                    PlacedTempPart p = pit.next();
                    ServerLevel level = p.level;
                    if (level == null || !level.isLoaded(p.pos)) continue;
                    long now = level.getGameTime();
                    if (now < p.until) continue;
                    // 先按"线缆部件"尝试摘掉（AE2 软依赖，纯反射），失败再按方块处理
                    if (!removeRecordedSides(level, p)) {
                        net.minecraft.world.level.block.state.BlockState cur = level.getBlockState(p.pos);
                        if (p.item instanceof net.minecraft.world.item.BlockItem bi
                                && cur.getBlock() == bi.getBlock()) {
                            level.levelEvent(2001, p.pos, net.minecraft.world.level.block.Block.getId(cur));
                            ejectContainerContents(level, p.pos);
                            level.setBlock(p.pos, Blocks.AIR.defaultBlockState(), 3);
                            smoke(level, p.pos);
                        }
                    }
                    pit.remove();
                }
            }
            tickChunkSweeps(event.getServer());
            if (PLACED_TEMPS.isEmpty()) return;
            Iterator<PlacedTempBlock> it = PLACED_TEMPS.iterator();
            while (it.hasNext()) {
                PlacedTempBlock p = it.next();
                ServerLevel level = p.level;
                if (level == null || !level.isLoaded(p.pos)) continue;
                long now = level.getGameTime();
                if (now < p.expireUntil) continue;
                // 到期：仅当该位置仍旧是当初记录的那个方块时才动它（避免误删被替换的方块）
                BlockState current = level.getBlockState(p.pos);
                if (current.getBlock() == p.state.getBlock()) {
                    if (p.previousState == null || p.previousState.isAir()) {
                        // ① 当初是"凭空放下一个新方块" → 整块收回（无掉落：拟造方块永远不会掉出真物品）
                        dissolveTempBlock(level, p);
                    } else if (current == p.state) {
                        // ② 当初只是"改了宿主方块的状态"（末影之眼塞框架 / 翻地 / 点火 / 去皮）→
                        //    只把旧状态撤回，宿主方块原地保留（末影之眼到期 = 框架恢复成"没镶眼"）
                        level.setBlock(p.pos, p.previousState, 3);
                        level.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE,
                                p.pos.getX() + 0.5, p.pos.getY() + 0.7, p.pos.getZ() + 0.5, 6,
                                0.25, 0.25, 0.25, 0.02);
                    }
                }
                it.remove();
            }
        }

        /**
         * ⭐ 拟造方块被"挖掉"时拦下原版破坏。
         *
         * <p>不拦会怎样（这是个真实漏洞，用户问到的正是这条）：拟造方块放下后只是<b>记录</b>了这个位置，
         * 方块本身不带任何标记 → 玩家在到期前把它挖掉，原版按掉落表掉出的是<b>真物品</b>；
         * 记录因为"该位置已经不是那个方块"而失效，于是这个真物品可以随便换个地方放下 → <b>永久方块</b>，
         * 拟造物就这么"洗白"了。
         *
         * <p>处理：方块<b>直接消散</b>（无任何掉落、带烟尘），并把拟造物本体还给破坏者——
         * 想搬家就再放下（<b>到期时间不变</b>，不能靠搬来续期），不搬就在背包里到期消散。
         * 注意只处理"凭空放下"的记录：{@code previousState} 非空气的是"改宿主状态"
         * （末影之眼塞框架等），宿主方块该正常掉落，不能被拦。
         */
        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void onBlockBreak(net.minecraftforge.event.level.BlockEvent.BreakEvent event) {
            if (event.getLevel().isClientSide()) return;
            if (!(event.getLevel() instanceof ServerLevel level)) return;
            if (PLACED_TEMPS.isEmpty()) return;
            PlacedTempBlock rec = findPlacedTemp(level, event.getPos());
            if (rec == null) return;
            if (rec.previousState != null && !rec.previousState.isAir()) return;
            BlockState cur = level.getBlockState(event.getPos());
            if (cur.getBlock() != rec.state.getBlock()) return;

            event.setCanceled(true);
            dissolveTempBlock(level, rec);
            PLACED_TEMPS.remove(rec);

            if (event.getPlayer() instanceof ServerPlayer sp) {
                Item item = cur.getBlock().asItem();
                if (item != net.minecraft.world.item.Items.AIR) {
                    ItemStack back = makeTempStack(new ItemStack(item), rec.expireUntil);
                    if (!sp.getInventory().add(back)) {
                        net.minecraft.world.entity.item.ItemEntity drop =
                                new net.minecraft.world.entity.item.ItemEntity(level,
                                        rec.pos.getX() + 0.5, rec.pos.getY() + 0.5, rec.pos.getZ() + 0.5, back);
                        drop.setPickUpDelay(0);
                        level.addFreshEntity(drop);
                    }
                    sp.displayClientMessage(Component.translatable(
                            "message.tinkersnewlife.construct.block_reclaimed"), true);
                }
            }
        }

        /**
         * ⭐ 爆炸（TNT/苦力怕……）波及拟造方块时，把它从爆炸列表里摘掉并直接消散：
         * 否则爆炸同样会按掉落表炸出真物品，等于换个方式"洗白"。
         */
        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void onExplosionDetonate(net.minecraftforge.event.level.ExplosionEvent.Detonate event) {
            if (event.getLevel().isClientSide()) return;
            if (PLACED_TEMPS.isEmpty()) return;
            if (!(event.getLevel() instanceof ServerLevel level)) return;
            java.util.List<BlockPos> toBlow = event.getExplosion().getToBlow();
            if (toBlow.isEmpty()) return;
            java.util.Iterator<BlockPos> it = toBlow.iterator();
            while (it.hasNext()) {
                BlockPos pos = it.next();
                PlacedTempBlock rec = findPlacedTemp(level, pos);
                if (rec == null) continue;
                if (rec.previousState != null && !rec.previousState.isAir()) continue;
                if (level.getBlockState(pos).getBlock() != rec.state.getBlock()) continue;
                it.remove();
                dissolveTempBlock(level, rec);
                PLACED_TEMPS.remove(rec);
            }
        }

        /** 找到该位置上的拟造方块记录（同一位置同一维度） */
        private static PlacedTempBlock findPlacedTemp(ServerLevel level, BlockPos pos) {
            for (PlacedTempBlock rec : PLACED_TEMPS) {
                if (rec.level == level && rec.pos.equals(pos)) return rec;
            }
            return null;
        }

        /**
         * 让一颗拟造方块"直接消散"：无掉落 + 烟尘特效（容器先把内容弹出）。
         * <b>不</b>负责从 {@link #PLACED_TEMPS} 里移除记录——调用方在各自的迭代方式下自行移除，
         * 避免迭代中直接改列表触发 ConcurrentModificationException。
         */
        private static void dissolveTempBlock(ServerLevel level, PlacedTempBlock rec) {
            BlockState cur = level.getBlockState(rec.pos);
            if (cur.getBlock() != rec.state.getBlock()) return;
            level.levelEvent(2001, rec.pos, net.minecraft.world.level.block.Block.getId(cur));
            ejectContainerContents(level, rec.pos);
            level.setBlock(rec.pos, Blocks.AIR.defaultBlockState(), 3);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE,
                    rec.pos.getX() + 0.5, rec.pos.getY() + 0.5, rec.pos.getZ() + 0.5, 10,
                    0.3, 0.3, 0.3, 0.02);
        }

        /**
         * 方块到期消失前，把其容器内容弹出到世界中（掉落物/拟造物掉地同样会到期消散）。
         * 兼容原版 {@link net.minecraft.world.Container} 与 Forge ITEM_HANDLER capability。
         */
        private static void ejectContainerContents(ServerLevel level, BlockPos pos) {
            net.minecraft.world.level.block.entity.BlockEntity be = level.getBlockEntity(pos);
            if (be == null) return;
            // 原版容器（箱子/潜影盒/漏斗等）
            if (be instanceof net.minecraft.world.Container container) {
                for (int i = 0; i < container.getContainerSize(); i++) {
                    ItemStack s = container.getItem(i);
                    if (s.isEmpty()) continue;
                    container.setItem(i, ItemStack.EMPTY);
                    spawnItemAt(level, pos, s);
                }
                return;
            }
            // Forge ITEM_HANDLER capability（模组机器/背包类方块）
            var cap = be.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER, null);
            if (cap.isPresent()) {
                cap.ifPresent(handler -> {
                    for (int i = 0; i < handler.getSlots(); i++) {
                        ItemStack s = handler.extractItem(i, handler.getSlotLimit(i), false);
                        if (!s.isEmpty()) {
                            spawnItemAt(level, pos, s);
                        }
                    }
                });
            }
        }

        private static void spawnItemAt(ServerLevel level, BlockPos pos, ItemStack stack) {
            net.minecraft.world.entity.item.ItemEntity drop = new net.minecraft.world.entity.item.ItemEntity(
                    level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
            drop.setPickUpDelay(10);
            level.addFreshEntity(drop);
        }

        private static void smoke(ServerLevel level, BlockPos pos) {
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE,
                    pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 10, 0.3, 0.3, 0.3, 0.02);
        }

        // ============================================================
        //  ⭐ 拟造物进入容器后也会到期消失（防自动化吸取后永久保留）
        // ============================================================

        /** 扫描半径（区块）：玩家附近的"快扫"范围 */
        private static final int SWEEP_RADIUS_CHUNKS = 8;
        /** 每 tick 扫描的区块数（预算式，避免卡服）——玩家附近的快扫 */
        private static final int SWEEP_CHUNKS_PER_TICK = 2;

        // ---- 全局轮询（覆盖"离玩家很远"的容器/机器）----
        /** 各维度已加载区块（由 ChunkEvent.Load/Unload 维护，避免反射拿 ChunkMap） */
        private static final java.util.Map<ServerLevel, java.util.Set<Long>> LOADED_CHUNKS =
                new java.util.concurrent.ConcurrentHashMap<>();
        /** 各维度待扫区块（用 ConcurrentLinkedDeque，新加载的区块 addFirst 优先扫） */
        private static final java.util.Map<ServerLevel, java.util.concurrent.ConcurrentLinkedDeque<Long>> GLOBAL_QUEUES =
                new java.util.concurrent.ConcurrentHashMap<>();

        /** 服务器启动：生成一次"拟造蓝本兼容报告"（用户要的"检测"结果，落在 config 目录） */
        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void onServerStarted(net.minecraftforge.event.server.ServerStartedEvent event) {
            try {
                if (!com.mofengbaizhi.tinkersnewlife.config.ModConfig
                        .CONSTRUCT_BLUEPRINT_REPORT_ON_START.get()) {
                    return;
                }
            } catch (Throwable ignored) {
                return;
            }
            try {
                BlueprintCompat.Report r = BlueprintCompat.generateReport();
                TinkersNewlife.LOGGER.info(
                        "[构筑] 拟造蓝本兼容报告：可蓝本 {} / 退回真副本 {}（总 {}），已写入 {}",
                        r.blueprint(), r.legacy(), r.total(),
                        r.file() == null ? "?" : r.file().getPath());
            } catch (Throwable t) {
                TinkersNewlife.LOGGER.warn("[构筑] 生成蓝本兼容报告失败: {}", t.toString());
            }
        }

        /** 区块加载：登记 + 插队优先扫（机器可能刚加载就开始干活） */
        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void onChunkLoad(net.minecraftforge.event.level.ChunkEvent.Load event) {
            if (!(event.getLevel() instanceof ServerLevel level)) return;
            long key = event.getChunk().getPos().toLong();
            LOADED_CHUNKS.computeIfAbsent(level,
                    k -> java.util.concurrent.ConcurrentHashMap.newKeySet()).add(key);
            GLOBAL_QUEUES.computeIfAbsent(level,
                    k -> new java.util.concurrent.ConcurrentLinkedDeque<>()).addFirst(key);
        }

        /** 区块卸载：移出登记（别让队列无限增长） */
        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void onChunkUnload(net.minecraftforge.event.level.ChunkEvent.Unload event) {
            if (!(event.getLevel() instanceof ServerLevel level)) return;
            java.util.Set<Long> set = LOADED_CHUNKS.get(level);
            if (set != null) set.remove(event.getChunk().getPos().toLong());
        }

        /**
         * 全局轮询清扫：每 tick 按预算扫 N 个<b>已加载区块</b>（跨所有维度轮转）。
         * <p>
         * 原来的扫描只围着一个随机在线玩家 8 区块、每 tick 2 个区块 —— 一个区块约 7 秒才轮到一次，
         * 而<b>玩家下线/别的基地/别的维度</b>里的容器永远扫不到。这里补上全局覆盖，
         * 让"被管道送进远处机器"的拟造物也能在 1~2 秒内被清掉。
         */
        private static void tickGlobalSweep(MinecraftServer server, java.util.Set<SweepChunkKey> visited) {
            int budget = globalSweepChunks();
            if (budget <= 0 || server == null) return;
            int scanned = 0;
            while (scanned < budget) {
                boolean any = false;
                for (ServerLevel level : server.getAllLevels()) {
                    if (scanned >= budget) break;
                    Long key = nextGlobalChunk(level);
                    if (key == null) continue;
                    any = true;
                    scanned++;
                    sweepChunkOnce(level, key, visited);
                }
                if (!any) break;
            }
        }

        /** 取该维度下一个待扫区块；队列空了就从"已加载集合"重新装满一轮 */
        private static Long nextGlobalChunk(ServerLevel level) {
            var queue = GLOBAL_QUEUES.computeIfAbsent(level,
                    k -> new java.util.concurrent.ConcurrentLinkedDeque<>());
            Long key = queue.pollFirst();
            if (key != null) return key;
            java.util.Set<Long> set = LOADED_CHUNKS.get(level);
            if (set == null || set.isEmpty()) return null;
            for (Long k : set) queue.addLast(k);
            return queue.pollFirst();
        }
        /** 待扫区块队列（围绕某个玩家，轮流换人） */
        private static final java.util.ArrayDeque<net.minecraft.world.level.ChunkPos> SWEEP_QUEUE =
                new java.util.ArrayDeque<>();
        private static java.util.UUID sweepPlayerId;
        private static ServerLevel sweepLevel;

        private record SweepChunkKey(ServerLevel level, long chunkPos) {}

        private static void tickChunkSweeps(MinecraftServer server) {
            // The near-player pass and the global fallback share this tick's deduplication only.
            java.util.Set<SweepChunkKey> visited = new java.util.HashSet<>();
            tickContainerSweep(server, visited);
            tickGlobalSweep(server, visited);
        }

        private static void sweepChunkOnce(ServerLevel level, long key, java.util.Set<SweepChunkKey> visited) {
            if (!visited.add(new SweepChunkKey(level, key))) return;
            net.minecraft.world.level.chunk.LevelChunk chunk = level.getChunkSource()
                    .getChunkNow(net.minecraft.world.level.ChunkPos.getX(key),
                            net.minecraft.world.level.ChunkPos.getZ(key));
            if (chunk != null) sweepChunk(level, chunk, level.getGameTime());
        }

        /**
         * 漏斗/管道/机器把拟造物吸进容器后，原来那套清理（玩家背包 + 正打开的容器 + 掉落物）就够不着了，
         * 物品会一直留着。这里<b>预算式</b>扫已加载区块的方块实体：每 tick 只处理
         * {@link #SWEEP_CHUNKS_PER_TICK} 个区块，围着在线玩家轮流推进，
         * 把到期拟造物从中抽出来。扫不完也不会卡服。
         */
        private static void tickContainerSweep(MinecraftServer server, java.util.Set<SweepChunkKey> visited) {
            if (server == null) return;
            for (int n = 0; n < SWEEP_CHUNKS_PER_TICK; n++) {
                if (SWEEP_QUEUE.isEmpty() && !buildSweepQueue(server)) return;
                net.minecraft.world.level.ChunkPos cp = SWEEP_QUEUE.poll();
                ServerPlayer owner = sweepPlayerId == null ? null
                        : server.getPlayerList().getPlayer(sweepPlayerId);
                if (owner == null || owner.serverLevel() != sweepLevel) {
                    clearNearSweep();
                    return;
                }
                sweepChunkOnce(sweepLevel, cp.toLong(), visited);
            }
        }

        private static void clearNearSweep() {
            SWEEP_QUEUE.clear();
            sweepPlayerId = null;
            sweepLevel = null;
        }

        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void onSweepLevelUnload(net.minecraftforge.event.level.LevelEvent.Unload event) {
            if (!(event.getLevel() instanceof ServerLevel level)) return;
            LOADED_CHUNKS.remove(level);
            GLOBAL_QUEUES.remove(level);
            if (sweepLevel == level) clearNearSweep();
        }

        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void onSweepServerStopped(net.minecraftforge.event.server.ServerStoppedEvent event) {
            ConstructLootIndex.clearSession();
            LOADED_CHUNKS.clear();
            GLOBAL_QUEUES.clear();
            clearNearSweep();
        }

        /** 挑一个在线玩家，把它周围的已加载区块排进队列 */
        private static boolean buildSweepQueue(MinecraftServer server) {
            var players = server.getPlayerList().getPlayers();
            if (players.isEmpty()) return false;
            ServerPlayer sp = players.get(RANDOM.nextInt(players.size()));
            sweepPlayerId = sp.getUUID();
            ServerLevel level = sp.serverLevel();
            sweepLevel = level;
            net.minecraft.world.level.ChunkPos center = new net.minecraft.world.level.ChunkPos(sp.blockPosition());
            for (int dx = -SWEEP_RADIUS_CHUNKS; dx <= SWEEP_RADIUS_CHUNKS; dx++) {
                for (int dz = -SWEEP_RADIUS_CHUNKS; dz <= SWEEP_RADIUS_CHUNKS; dz++) {
                    int x = center.x + dx, z = center.z + dz;
                    if (level.getChunkSource().getChunkNow(x, z) != null) {
                        SWEEP_QUEUE.add(new net.minecraft.world.level.ChunkPos(x, z));
                    }
                }
            }
            return !SWEEP_QUEUE.isEmpty();
        }

        /**
         * 扫一个区块里的方块实体：容器 / ITEM_HANDLER capability 里的拟造物清除。
         * <p>
         * ⭐ {@code container_instant_purge=true}（默认）时<b>不看到期时间</b>——只要容器里出现拟造物就清掉。
         * 理由：机器消耗往往在几秒内完成（熔炼 dwell、管道瞬时消耗），"等到期"永远抢不过它；
         * 而"拟造物只能存在于主人身上"才是我们要守住的不变量。
         */
        private static void sweepChunk(ServerLevel level, net.minecraft.world.level.chunk.LevelChunk chunk, long now) {
            boolean instant = containerInstantPurge();
            for (BlockEntity be : chunk.getBlockEntities().values()) {
                if (be == null || be.isRemoved()
                        || com.mofengbaizhi.tinkersnewlife.content.rate.VanillaContainerRateProvider.isUntouchedLootContainer(be)) continue;
                try {
                    if (be instanceof net.minecraft.world.Container container) {
                        for (int i = 0; i < container.getContainerSize(); i++) {
                            if (isPurgeTarget(container.getItem(i), now, instant)) {
                                container.setItem(i, ItemStack.EMPTY);
                            }
                        }
                        continue;
                    }
                    var cap = be.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER, null);
                    if (cap.isPresent()) {
                        var handler = cap.resolve().orElse(null);
                        if (handler == null) continue;
                        for (int i = 0; i < handler.getSlots(); i++) {
                            ItemStack s = handler.getStackInSlot(i);
                            if (isPurgeTarget(s, now, instant)) {
                                handler.extractItem(i, s.getCount(), false);
                            }
                        }
                    }
                } catch (Throwable ignored) {
                    // 单个方块实体出问题不影响整体扫描
                }
            }
        }

        /** 容器里的这一格该不该清：立即清除模式看"是不是拟造物"，否则只看"到没到期" */
        private static boolean isPurgeTarget(ItemStack stack, long now, boolean instant) {
            if (instant) return isConstructed(stack);
            return isExpiredTemp(stack, now);
        }

        private static boolean isExpiredTemp(ItemStack stack, long now) {
            if (stack == null || stack.isEmpty() || !stack.hasTag()) return false;
            long until = stack.getTag().getLong(KEY_TEMP_UNTIL);
            return until > 0 && until <= now;
        }

        // ============================================================
        //  ⭐ 线缆部件（AE2 ME 输入接口这类非方块形态）到期摘除：精确到"哪一面"
        // ============================================================

        /** 带反射句柄的部件宿主（AE2 的 {@code appeng.api.parts.IPartHost}） */
        private static final class PartHost {
            final BlockEntity be;
            final BlockPos pos;
            final java.lang.reflect.Method getPart;
            final java.lang.reflect.Method removeFromSide;

            PartHost(BlockEntity be, Class<?> iface) throws NoSuchMethodException {
                this.be = be;
                this.pos = be.getBlockPos().immutable();
                this.getPart = iface.getMethod("getPart", net.minecraft.core.Direction.class);
                this.removeFromSide = iface.getMethod("removePartFromSide", net.minecraft.core.Direction.class);
            }

            Object part(net.minecraft.core.Direction d) {
                try {
                    return getPart.invoke(be, d);
                } catch (Throwable t) {
                    return null;
                }
            }

            boolean remove(net.minecraft.core.Direction d) {
                try {
                    removeFromSide.invoke(be, d);
                    return true;
                } catch (Throwable t) {
                    return false;
                }
            }
        }

        /** 该位置或其六个邻居上的部件宿主（软依赖：找不到 AE2 就是 null） */
        private static PartHost findPartHost(ServerLevel level, BlockPos pos) {
            PartHost h = findPartHostExact(level, pos);
            if (h != null) return h;
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
                h = findPartHostExact(level, pos.relative(d));
                if (h != null) return h;
            }
            return null;
        }

        private static PartHost findPartHostExact(ServerLevel level, BlockPos pos) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be == null) return null;
            Class<?> iface = findInterface(be.getClass(), "appeng.api.parts.IPartHost");
            if (iface == null) return null;
            try {
                return new PartHost(be, iface);
            } catch (Throwable t) {
                return null;
            }
        }

        /** 六个面里哪些被占用（位掩码），用于"新增面"对比 */
        private static int occupiedMask(PartHost host) {
            int mask = 0;
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
                if (host.part(d) != null) mask |= 1 << d.ordinal();
            }
            return mask;
        }

        /** 该宿主上"物品匹配且全局唯一"的那一面（0 = 没有或不止一个，无法确定就不动） */
        private static int singleMatchingSide(PartHost host, Item item) {
            int mask = 0;
            int count = 0;
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
                if (partItemOf(host.part(d)) == item) {
                    mask |= 1 << d.ordinal();
                    count++;
                }
            }
            return count == 1 ? mask : 0;
        }

        private static Item partItemOf(Object part) {
            if (part == null) return null;
            try {
                Object partItem = part.getClass().getMethod("getPartItem").invoke(part);
                if (partItem instanceof net.minecraft.world.level.ItemLike like) return like.asItem();
            } catch (Throwable ignored) {
            }
            return null;
        }

        /**
         * 到期摘除：<b>只摘当初记录的那一面</b>，并且那一面上还得是同款物品才动。
         * 这样同一根线缆上玩家后来正常合成的同款部件不会被误删。
         *
         * @return true = 按部件处理过了（无论是否真摘掉）
         */
        private static boolean removeRecordedSides(ServerLevel level, PlacedTempPart p) {
            PartHost host = findPartHostExact(level, p.pos);
            if (host == null) return false;
            boolean handled = false;
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
                if ((p.sidesMask & (1 << d.ordinal())) == 0) continue;
                handled = true;
                if (partItemOf(host.part(d)) != p.item) continue;   // 那一面已被换掉 → 不动
                if (host.remove(d)) {
                    smoke(level, host.pos);
                    TinkersNewlife.LOGGER.info("[构筑] 已摘除到期拟造部件: {} @ {} {}", p.item, host.pos, d);
                }
            }
            return handled;
        }

        /** 在类层次（含接口继承）里找指定名称的接口 */
        private static Class<?> findInterface(Class<?> type, String name) {
            Class<?> c = type;
            while (c != null && c != Object.class) {
                for (Class<?> itf : c.getInterfaces()) {
                    if (name.equals(itf.getName())) return itf;
                    Class<?> deep = findInterface(itf, name);
                    if (deep != null) return deep;
                }
                c = c.getSuperclass();
            }
            return null;
        }
    }

    /** 待确认的部件放置（右键快照 → 2 tick 后对比新增面） */
    private static final class PendingPartPlace {
        final ServerLevel level;
        final BlockPos hostPos;
        final Item item;
        final long until;
        /** -1 = 放置前没有宿主（快照不可用） */
        final int sidesBefore;
        final long scanAt;

        PendingPartPlace(ServerLevel level, BlockPos hostPos, Item item, long until, int sidesBefore, long scanAt) {
            this.level = level;
            this.hostPos = hostPos;
            this.item = item;
            this.until = until;
            this.sidesBefore = sidesBefore;
            this.scanAt = scanAt;
        }
    }

    /** 给"拟造召唤出来的实体"打上到期标记并纳入跟踪（幂等） */
    private static void markTempMob(ServerLevel level, net.minecraft.world.entity.Entity e, long until,
                                     @javax.annotation.Nullable Item sourceItem) {
        e.getPersistentData().putLong(KEY_TEMP_UNTIL, until);
        // ⭐ 记下"是哪个拟造物把它弄出来的"：这个生物若被拆掉/收起（假人可以被捡起来换个地方放），
        //    掉出来的正是这件物品 —— 靠它精确认领，避免把旁边无关的掉落物也一起吸走。
        if (sourceItem != null && sourceItem != Items.AIR) {
            net.minecraft.resources.ResourceLocation key =
                    net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(sourceItem);
            if (key != null) e.getPersistentData().putString(KEY_TEMP_SOURCE, key.toString());
        }
        if (!TRACKED_TEMP_MOBS.contains(e)) {
            TRACKED_TEMP_MOBS.add(e);
        }
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE,
                e.getX(), e.getY() + e.getBbHeight() * 0.5, e.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
    }

    /** 一次"拟造物召唤实体"的待确认快照：右键瞬间的实体 id 集合 + 到期时间 */
    private static final class PendingEntitySpawn {
        final ServerLevel level;
        final ServerPlayer player;
        final long until;
        final long scanAt;
        final java.util.Set<Integer> before;
        /** 这次用的是哪件拟造物（目标物品），登记时记到实体上 */
        final Item sourceItem;

        PendingEntitySpawn(ServerLevel level, ServerPlayer player, long until, long scanAt,
                           java.util.Set<Integer> before, Item sourceItem) {
            this.level = level;
            this.player = player;
            this.until = until;
            this.scanAt = scanAt;
            this.before = before;
            this.sourceItem = sourceItem;
        }
    }

    /** 一个"被右键安装的拟造部件"记录（AE2 线缆部件等非方块形态；sidesMask 精确到哪一面） */
    private static final class PlacedTempPart {
        final ServerLevel level;
        final BlockPos pos;
        final Item item;
        final long until;
        /** 位掩码：Direction.ordinal() 位；哪个面上是这颗拟造部件 */
        final int sidesMask;

        PlacedTempPart(ServerLevel level, BlockPos pos, Item item, long until, int sidesMask) {
            this.level = level;
            this.pos = pos;
            this.item = item;
            this.until = until;
            this.sidesMask = sidesMask;
        }
    }

    /** 一个已放置的拟造方块记录 */
    private static final class PlacedTempBlock {
        final ServerLevel level;
        final BlockPos pos;
        /** 拟造物"放下"之后的方块状态 */
        final BlockState state;
        /**
         * 放下之前的旧状态（null 当作空气）。
         * <p>非空气 → 说明拟造物只是"改了宿主方块的状态"（末影之眼 → 传送门框架 has_eye、
         * 锄头 → 耕地、打火石 → 火……），到期只把旧状态撤回，<b>不能删宿主方块</b>。
         */
        final BlockState previousState;
        final long expireUntil;

        PlacedTempBlock(ServerLevel level, BlockPos pos, BlockState state, BlockState previousState, long expireUntil) {
            this.level = level;
            this.pos = pos.immutable();
            this.state = state;
            this.previousState = previousState;
            this.expireUntil = expireUntil;
        }
    }
}
