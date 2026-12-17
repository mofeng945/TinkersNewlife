package com.mofengbaizhi.tinkersnewlife.content.handler;

import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import com.mofengbaizhi.tinkersnewlife.content.astral.AstralProjection;
import com.mofengbaizhi.tinkersnewlife.content.Modifiers;
import com.mofengbaizhi.tinkersnewlife.content.entity.FlyingSwordFootEntity;
import com.mofengbaizhi.tinkersnewlife.content.item.FlyingSwordItem;
import com.mofengbaizhi.tinkersnewlife.util.ToolHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.event.CurioEquipEvent;
import top.theillusivec4.curios.api.event.CurioUnequipEvent;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Maintains session-scoped flight permission for the equipped flying sword. */
@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class FlyingSwordCuriosHandler {

    private static int tickCounter = 0;
    /** 飞剑所在的飞剑饰品槽标识 */
    public static final String SWORD_SLOT = "flying_sword";

    /** 旧版本写进**持久数据**的键（遗留：登录时清理 ✓） */
    private static final String LEGACY_ACTIVE = "flying_sword_active";
    private static final String LEGACY_PREV_MAYFLY = "flying_sword_prev_mayfly";

    /** 本会话内"由飞剑授予过飞行"的玩家（不写持久数据 ✓，见类注释） */
    private static final Set<UUID> GRANTED = ConcurrentHashMap.newKeySet();
    /** 本会话内记下的"授予前玩家能不能飞"快照（只在第一次授予时写入，绝不覆盖 ✓） */
    private static final Map<UUID, Boolean> PREV_MAYFLY = new ConcurrentHashMap<>();

    private static boolean isFlyingSwordBroken(ItemStack stack) {
        if (stack.isEmpty()) return true;
        // ✅ 使用 ToolHelper 安全获取，避免 "non-modifiable tool" 警告
        ToolStack tool = ToolHelper.getToolStack(stack);
        return tool == null || tool.isBroken();
    }

    /**
     * 飞剑是否<b>确实装备在飞剑饰品位</b>（严格版）。
     * 不使用 {@code findFirstCurio}——它会无视槽位类型，是"飞行被错误开启"的根源。
     */
    public static boolean hasEquippedSword(Player player) {
        try {
            var curios = CuriosApi.getCuriosInventory(player).resolve();
            if (curios.isEmpty()) return false;
            var handler = curios.get().getStacksHandler(SWORD_SLOT);
            if (handler.isEmpty()) return false;
            var stacks = handler.get().getStacks();
            for (int i = 0; i < stacks.getSlots(); i++) {
                if (stacks.getStackInSlot(i).getItem() instanceof FlyingSwordItem) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** 飞剑槽位里的那把飞剑（没有则 EMPTY） */
    private static ItemStack getEquippedSword(Player player) {
        try {
            var curios = CuriosApi.getCuriosInventory(player).resolve();
            if (curios.isEmpty()) return ItemStack.EMPTY;
            var handler = curios.get().getStacksHandler(SWORD_SLOT);
            if (handler.isEmpty()) return ItemStack.EMPTY;
            var stacks = handler.get().getStacks();
            for (int i = 0; i < stacks.getSlots(); i++) {
                ItemStack stack = stacks.getStackInSlot(i);
                if (stack.getItem() instanceof FlyingSwordItem) return stack;
            }
        } catch (Throwable ignored) {
        }
        return ItemStack.EMPTY;
    }

    /** 飞剑槽里那把飞剑（客户端渲染层也要用，见 FlyingSwordFootRenderHandler） */
    public static ItemStack equippedSwordOf(Player player) {
        return getEquippedSword(player);
    }

    /** Move an old equipped sword when the new slot has space, preserving the actual stack. */
    private static void migrateLegacySlot(Player player) {
        var inventory = CuriosApi.getCuriosInventory(player).resolve();
        if (inventory.isEmpty()) return;
        var legacy = inventory.get().getStacksHandler("feet");
        var current = inventory.get().getStacksHandler(SWORD_SLOT);
        if (legacy.isEmpty() || current.isEmpty()) return;
        var source = legacy.get().getStacks();
        var destination = current.get().getStacks();
        for (int slot = 0; slot < destination.getSlots(); slot++) {
            if (!destination.getStackInSlot(slot).isEmpty()) continue;
            for (int oldSlot = 0; oldSlot < source.getSlots(); oldSlot++) {
                ItemStack stack = source.getStackInSlot(oldSlot);
                if (!(stack.getItem() instanceof FlyingSwordItem)) continue;
                source.setStackInSlot(oldSlot, ItemStack.EMPTY);
                destination.setStackInSlot(slot, stack);
                return;
            }
        }
    }

    public static boolean usesCreativeFlight(Player player) {
        if (player.isCreative() || player.isSpectator()) return true;
        return ToolHelper.getActiveModifierLevel(ToolHelper.getToolStack(getEquippedSword(player)),
                Modifiers.QI_CONTROL.getId()) > 0;
    }

    /** Guided flight borrows vanilla's no-gravity permission only for its active session. */
    public static void updateFlightPermission(Player player) {
        ItemStack sword = getEquippedSword(player);
        if (!sword.isEmpty() && !isFlyingSwordBroken(sword)
                && (usesCreativeFlight(player) || FlyingSwordFlight.isActive(player))) {
            grantFlight(player);
        } else {
            revokeFlight(player);
        }
    }

    // ============================================================
    //  授予 / 撤销（幂等，会话内记忆）
    // ============================================================

    /** 授予飞行权限：只在"本会话第一次由飞剑授予"时记快照 ✓（绝不覆盖 ✓） */
    public static boolean mayFlyWithoutSword(Player player) {
        if (player.level().isClientSide) {
            return net.minecraftforge.fml.DistExecutor.unsafeCallWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                    () -> () -> com.mofengbaizhi.tinkersnewlife.client.handler.FlyingSwordFlightInput.mayFlyBeforeSword(player));
        }
        return PREV_MAYFLY.getOrDefault(player.getUUID(), player.getAbilities().mayfly);
    }

    private static void grantFlight(Player player) {
        if (player.isCreative() || player.isSpectator()) return;   // 本来就会飞：不记快照也不授予 ✓
        // Reassert permission if a game-mode or ability update reset it during this session.
        if (GRANTED.add(player.getUUID())) {
            PREV_MAYFLY.put(player.getUUID(), AstralProjection.active(player)
                    ? AstralProjection.mayFlyBeforeProjection(player) : player.getAbilities().mayfly);
        }
        if (!player.getAbilities().mayfly) {
            player.getAbilities().mayfly = true;
            player.onUpdateAbilities();
            TinkersNewlife.LOGGER.info("[飞剑] 授予飞行能力（飞剑饰品）：玩家={}", player.getName().getString());
        }
    }

    /** 撤销飞剑授予的飞行：还原本会话记下的快照 ✓（没授予过则什么都不动 ✓） */
    private static void revokeFlight(Player player) {
        if (!GRANTED.remove(player.getUUID())) return;
        Boolean prev = PREV_MAYFLY.remove(player.getUUID());
        if (!player.isCreative() && !player.isSpectator() && !AstralProjection.active(player)) {
            player.getAbilities().mayfly = prev != null && prev;   // 快照缺失时保守收回 ✓
            if (!player.getAbilities().mayfly) player.getAbilities().flying = false;
            player.onUpdateAbilities();
            TinkersNewlife.LOGGER.info("[飞剑] 撤销飞行能力：玩家={}", player.getName().getString());
        }
    }

    // ============================================================
    //  事件
    // ============================================================

    @SubscribeEvent
    public static void onCurioEquip(CurioEquipEvent event) {
        ItemStack stack = event.getStack();
        if (!(stack.getItem() instanceof FlyingSwordItem)) return;
        if (!SWORD_SLOT.equals(event.getSlotContext().identifier())) return;   // 只认飞剑槽

        Player player = (Player) event.getEntity();
        if (player.level().isClientSide) return;

        // 右键发射飞剑时 TCon 会更新工具 NBT，可能连带触发一次伪装备事件 → 忽略
        UUID emittingId = FlyingSwordItem.EMITTING_PLAYER.get();
        if (emittingId != null && emittingId.equals(player.getUUID())) {
            return;
        }
        // 损坏的飞剑不授予飞行
        if (isFlyingSwordBroken(stack)) return;

        updateFlightPermission(player);
    }

    @SubscribeEvent
    public static void onCurioUnequip(CurioUnequipEvent event) {
        ItemStack stack = event.getStack();
        if (!(stack.getItem() instanceof FlyingSwordItem)) return;
        if (!SWORD_SLOT.equals(event.getSlotContext().identifier())) return;

        Player player = (Player) event.getEntity();
        if (!player.level().isClientSide) {
            clearFlyingState(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) return;

        // 死亡复活后先清空遗留的飞行状态（避免 curios 重放 equip 造成状态错乱）
        clearFlyingState(player);

        // 若飞剑槽仍装备着未损坏的飞剑，重新授予飞行权限（不强制起飞 ✓）
        ItemStack stack = getEquippedSword(player);
        if (stack.isEmpty() || isFlyingSwordBroken(stack)) return;
        updateFlightPermission(player);
        player.getAbilities().flying = false;
        player.onUpdateAbilities();
    }

    /**
     * 登录：清掉旧版遗留的持久键与会话表条目 + 残留的脚部实体。
     * <p>旧版把 {@code flying_sword_active}/{@code flying_sword_prev_mayfly} 写进持久数据，
     * 其中快照可能是被污染的 `true` ✗ —— 一律删除 ✓（{@code mayfly} 本身不是持久数据：
     * 登录时服务端已按游戏模式重新设过 ✓，所以删掉键就干净了 ✓）；
     * 之后的授予由每 tick 的自愈逻辑用**正确的新快照**重新完成 ✓。
     */
    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) return;
        var data = player.getPersistentData();
        data.remove(LEGACY_ACTIVE);
        data.remove(LEGACY_PREV_MAYFLY);
        GRANTED.remove(player.getUUID());
        PREV_MAYFLY.remove(player.getUUID());
        // 脚部飞剑的渲染已改为客户端直接画（见 FlyingSwordFootRenderHandler），
        // 这里清掉旧存档可能残留的实体，免得和新渲染叠成两把 ✓
        removeFootEntity(player);
        migrateLegacySlot(player);
    }

    /** 登出：丢掉会话表条目（下次登录重新按当次状态取快照 ✓） */
    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        GRANTED.remove(event.getEntity().getUUID());
        PREV_MAYFLY.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Player player = event.player;
        if (player.level().isClientSide) return;
        if (player.tickCount % 20 == 0) migrateLegacySlot(player);
        if (player.isCreative()) return; // 创造性玩家不干预

        updateFlightPermission(player);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        tickCounter++;
        if (tickCounter % 100 != 0) return;

        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (!player.isAlive() || !player.getAbilities().flying || AstralProjection.active(player)
                    || !FlyingSwordFlight.isActive(player)) continue;
            // ⭐ 只有飞剑饰品槽的飞剑才消耗耐久（手持的不消耗）
            ItemStack stack = getEquippedSword(player);
            if (stack.isEmpty()) continue;
            if (isFlyingSwordBroken(stack)) {
                clearFlyingState(player);
                continue;
            }

            // ✅ 走匠魂正常耐久逻辑：受粘液覆层（slime covering）等 onDamageTool 钩子减免
            ToolStack tool = ToolHelper.getToolStack(stack);
            if (tool != null) {
                slimeknights.tconstruct.library.tools.helper.ToolDamageUtil.damage(tool, 1, player, stack);
            }
        }
    }

    // ===== 摔落伤害逻辑修正 =====
    @SubscribeEvent
    public static void onLivingFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (player.level().isClientSide) return;

        // 只在飞行状态下取消摔伤
        if (player.getAbilities().flying) {
            event.setCanceled(true);
        }
        // 关闭飞行后，正常计算摔伤，由原版处理
    }

    // ===== 辅助方法 =====

    /** 清除飞剑带来的飞行状态（撤销权限 + 移除残留的脚部实体 ✓） */
    private static void clearFlyingState(Player player) {
        revokeFlight(player);
        removeFootEntity(player);
    }

    private static void removeFootEntity(Player player) {
        if (player.level().isClientSide) return;
        player.level().getEntitiesOfClass(FlyingSwordFootEntity.class, player.getBoundingBox().inflate(3))
                .stream()
                .filter(e -> e.getOwnerUUID() != null && e.getOwnerUUID().equals(player.getUUID()))
                .findFirst()
                .ifPresent(Entity::discard);
    }
}
