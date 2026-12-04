package com.mofengbaizhi.tinkersnewlife.content.entity;

import com.mofengbaizhi.tinkersnewlife.content.curse.shikigami.ShikigamiType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;

/** 玉犬：继承原版狼，渲染/动画/纹理/碰撞箱全复用原版 */
public class ShikigamiWolf extends Wolf implements ShikigamiMob {

    private final ShikigamiState state = new ShikigamiState();

    public ShikigamiWolf(EntityType<? extends Wolf> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Wolf.createAttributes()
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override public ShikigamiState getState() { return state; }

    @Override
    public ServerPlayer getOwner() {
        // 显式覆盖原版狼的主人查询，统一使用式神状态中的主人 UUID。
        return ShikigamiMob.super.getOwner();
    }

    @Override
    public void initStats(ServerPlayer player, ShikigamiType type, boolean tamed, @Nullable LivingEntity locked, int variant) {
        ShikigamiBehavior.initStats(this, this, player, type, tamed, locked, variant);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide) {
            ShikigamiBehavior.tick(this, this);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return super.hurt(source, ShikigamiBehavior.adaptDamage(this, this, amount));
    }

    @Override
    public void die(DamageSource source) {
        ShikigamiBehavior.onDeath(this, this);
        super.die(source);
    }

    @Override
    public net.minecraft.world.entity.EntityDimensions getDimensions(Pose pose) {
        // 保持原版狼尺寸（双端一致：渲染模型与碰撞箱均为原版大小）
        return net.minecraft.world.entity.EntityDimensions.fixed(0.6F, 0.85F);
    }

    @Override
    protected void registerGoals() {
        // 完全清空原版狼的 AI（不调用 super）
    }

    @Override
    public boolean canBeLeashed(net.minecraft.world.entity.player.Player player) { return false; }
}
