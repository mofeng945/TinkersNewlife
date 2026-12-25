package com.mofengbaizhi.tinkersnewlife.util;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;

import javax.annotation.Nullable;

/**
 * 按注册名"安全"取注册表对象——**没这个类很容易踩 Forge 的默认值陷阱**。
 *
 * <h2>⚠ 陷阱（2026-09-13 实测崩溃）</h2>
 * {@code ForgeRegistries.X.getValue(id)} 对**不存在的 id 不是返回 null**，而是返回该注册表的
 * <b>默认值</b>（源码 {@code ForgeRegistry#getValue}：{@code return ret == null ? this.defaultValue : ret;}）：
 * <ul>
 *   <li>{@code ITEMS} → {@code Items.AIR}：`new ItemStack(AIR)` 的 {@code getCount()} 是 <b>0</b>
 *       （{@code getCount()} 对空栈直接返回 0），塞进创造栏会抛
 *       {@code IllegalArgumentException: The stack count must be 1}；</li>
 *   <li>{@code FLUIDS} → {@code Fluids.EMPTY}（`fluid == null` 判空永远不成立）；</li>
 *   <li>{@code BLOCKS} → {@code Blocks.AIR}。</li>
 * </ul>
 * 联动内容按注册名取用时（模组不在场 → 该注册项根本不存在）**必须**走本类，
 * 与 {@code containsKey} 一起判定，才能得到干净的 {@code null}。
 */
public final class SafeRegistry {

    private SafeRegistry() {
    }

    /** 物品；不存在返回 null（而不是 {@code Items.AIR}） */
    @Nullable
    public static Item item(@Nullable ResourceLocation id) {
        return com.mofengbaizhi.starall_lib.api.SafeRegistry.item(id);
    }

    @Nullable
    public static Item item(String namespace, String path) {
        return com.mofengbaizhi.starall_lib.api.SafeRegistry.item(namespace, path);
    }

    /** 流体；不存在返回 null（而不是 {@code Fluids.EMPTY}） */
    @Nullable
    public static Fluid fluid(@Nullable ResourceLocation id) {
        return com.mofengbaizhi.starall_lib.api.SafeRegistry.fluid(id);
    }

    @Nullable
    public static Fluid fluid(String namespace, String path) {
        return com.mofengbaizhi.starall_lib.api.SafeRegistry.fluid(namespace, path);
    }

    /** 方块；不存在返回 null（而不是 {@code Blocks.AIR}） */
    @Nullable
    public static Block block(@Nullable ResourceLocation id) {
        return com.mofengbaizhi.starall_lib.api.SafeRegistry.block(id);
    }

    @Nullable
    public static Block block(String namespace, String path) {
        return com.mofengbaizhi.starall_lib.api.SafeRegistry.block(namespace, path);
    }

    /** 实体类型；不存在返回 null */
    @Nullable
    public static EntityType<?> entityType(@Nullable ResourceLocation id) {
        return com.mofengbaizhi.starall_lib.api.SafeRegistry.entityType(id);
    }

    /** 音效；不存在返回 null */
    @Nullable
    public static net.minecraft.sounds.SoundEvent sound(@Nullable ResourceLocation id) {
        return com.mofengbaizhi.starall_lib.api.SafeRegistry.sound(id);
    }
}
