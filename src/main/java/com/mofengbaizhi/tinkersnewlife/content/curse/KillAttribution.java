package com.mofengbaizhi.tinkersnewlife.content.curse;

import com.mofengbaizhi.starall_lib.api.combat.KillLedger;
import com.mofengbaizhi.tinkersnewlife.TinkersNewlife;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;

/**
 * <b>击杀归属记忆</b>：把"这个目标最后一击是谁打的"记下来，供<b>死亡事件回溯归属</b>用。
 *
 * <h2>为什么需要它（用户实测：杀死诡厄巫法使徒没有记录）</h2>
 * 无为转变的形态记录（{@code WuWeiHandler#onKill}）只认
 * {@code LivingDeathEvent.getSource().getEntity() instanceof ServerPlayer} ✗ ——
 * 但本模组**大量伤害源是 entity-less 的**（见 {@link CurseDeath} 的同一段说明）：
 * <ul>
 *   <li>领域直伤、咒言、反转术式兜底…用 {@code damageSources().magic()}（无来源实体 ✗）；</li>
 *   <li><b>穿透/真伤</b>：{@code util/TruePierce} 在"带攻击者的源打不动"时会**换无主源**再打一遍，
 *       这一段的 {@code getEntity()} 就是 null ✗（天逆鉾打受限 Boss 正是这条链 ✗）；</li>
 *   <li>狱门疆、部分处决兜底用 {@code genericKill()}（无来源实体 ✗）。</li>
 * </ul>
 * 于是"被无主伤害收尾"的 Boss（诡厄巫法的使徒/亚波伦这类需要穿透才打得动的）→
 * 死亡事件里根本没有玩家 ⇒ 形态记录永远写不进去 ✗。
 *
 * <h2>做法</h2>
 * 在伤害**发生时**记一笔"谁是这一下的主人"（玩家本人 / 投射物主人 / 玩家拥有的生物 ✓，
 * 见 {@link #playerBehind}），死亡时只要直接来源拿不到玩家，就回查这一笔 ✓
 * （{@link #find}，带 {@value #TTL_TICKS} tick 有效期）。命中链路不变、数值不变，
 * 只补"归属"这一件事 ✓。
 *
 * <p>有效期取 20 秒：Boss 战的收尾一击通常紧跟在玩家自己的一次命中之后 ✓；
 * 太短（如 1 秒）会让"隔几秒才被领域磨死"漏掉 ✗，太长则会让玩家只是路过打了一下的野怪
 * 也被算进形态列表 ✗。
 *
 * <p>与"共享术式"无关：归属只记到**真正动手的那位玩家**头上 ✓，
 * 同心戒共享的一方通过 {@code WuWeiHandler.getRecordedForms} 合并同伴记录来看到 ✓。
 */
@Mod.EventBusSubscriber(modid = TinkersNewlife.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class KillAttribution {

    private KillAttribution() {}
    private static final KillLedger LEDGER = new KillLedger(400, 512, KillLedger::playerBehind);

    @SubscribeEvent
    public static void stopped(net.minecraftforge.event.server.ServerStoppedEvent event) {
        LEDGER.clear();
    }

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        DamageSource source = event.getSource();
        Entity attacker = source.getEntity() != null ? source.getEntity() : source.getDirectEntity();
        LivingEntity victim = event.getEntity();
        if (attacker != null) {
            remember(victim, attacker);
            return;
        }
        // ⭐ <b>无主伤害</b>（穿透/真伤 TruePierce、领域直伤、咒言…）：
        //   这一段 {@code getEntity()} 是 null ✗ ⇒ 原版不会把"玩家击杀"写进目标的
        //   {@code lastHurtByPlayer} ⇒ 战利品表里带 {@code killed_by_player} 的怪**什么都不掉** ✗
        //   （用户实测：带穿透的法杖打怪不掉东西 ✓；关掉混沌之流就正常 ✓ —— 因为那一刀会被拆段并再次走无主穿透 ✗）
        //   ⇒ 这里把"最近一次打这个目标的玩家"补回到目标的击杀归属上 ✓，让死亡结算认得玩家 ✓。
        try {
            ServerPlayer owner = find(victim);
            if (owner != null) {
                victim.setLastHurtByPlayer(owner);
                victim.setLastHurtByMob(owner);
            }
        } catch (Throwable ignored) {
            // 补归属失败不影响伤害结算 ✓
        }
    }

    /**
     * 记下"这一下是 {@code attacker}（或其主人）打的"。
     * <p>没有玩家归属（野怪互殴、纯环境伤害）→ 不记 ✓（否则会把无主伤害错记成某个玩家）。
     */
    public static void remember(@Nullable Entity victim, @Nullable Entity attacker) {
        LEDGER.remember(victim, attacker);
    }

    public static void credit(@Nullable LivingEntity victim, @Nullable Entity attacker) {
        LEDGER.credit(victim, attacker);
    }

    @Nullable public static ServerPlayer find(@Nullable LivingEntity victim) { return LEDGER.find(victim); }
    @Nullable public static ServerPlayer playerBehind(@Nullable Entity attacker) { return KillLedger.playerBehind(attacker); }
    public static void forget(@Nullable Entity victim) { LEDGER.forget(victim); }
}
