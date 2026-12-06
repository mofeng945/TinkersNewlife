package com.mofengbaizhi.tinkersnewlife.content.entity;

import com.mofengbaizhi.tinkersnewlife.integration.irons_spellbooks.SlimeContraptionSpell;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

import java.util.UUID;

public final class ContraptionShot extends ThrowableItemProjectile {
    private UUID contraptionId;
    private boolean ranged;
    private boolean returning;
    private boolean thrownTool;
    private float damage;
    private int returnTicks;

    public ContraptionShot(EntityType<? extends ContraptionShot> type, Level level) { super(type, level); }

    @Override public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() {
        return net.minecraftforge.network.NetworkHooks.getEntitySpawningPacket(this);
    }

    public void launch(SlimeContraption contraption, Player owner, LivingEntity target, ItemStack tool,
                       boolean ranged, float damage, float velocity) {
        this.contraptionId = contraption.getUUID();
        this.ranged = ranged;
        this.damage = damage;
        thrownTool = !ranged && !tool.isEmpty();
        setOwner(owner);
        setItem(ranged ? new ItemStack(Items.ARROW) : thrownTool ? tool.copyWithCount(1) : new ItemStack(Items.SLIME_BALL));
        Vec3 origin = contraption.mountPosition();
        setPos(origin.x, origin.y, origin.z);
        Vec3 aim = target.getEyePosition().subtract(origin);
        if (!thrownTool) aim = aim.add(0, aim.horizontalDistance() * (ranged ? .035 : .11), 0);
        shoot(aim.x, aim.y, aim.z, velocity, 0);
    }

    @Override protected Item getDefaultItem() { return Items.SLIME_BALL; }
    @Override protected float getGravity() { return getItem().getItem() instanceof slimeknights.tconstruct.library.tools.item.IModifiable ? 0 : super.getGravity(); }
    @Override protected boolean canHitEntity(Entity entity) {
        return !returning && (!(getOwner() instanceof Player owner) || (entity != owner && !owner.isAlliedTo(entity)
                && (!(entity instanceof Player player) || owner.canHarmPlayer(player))))
                && !entity.getUUID().equals(contraptionId) && super.canHitEntity(entity);
    }

    @Override protected void onHitEntity(EntityHitResult hit) {
        if (level().isClientSide || !canHitEntity(hit.getEntity())) return;
        if (getOwner() instanceof Player owner && SpellRegistry.getSpell(SlimeContraptionSpell.ID) instanceof SlimeContraptionSpell spell) {
            float impact = ranged ? damage * (float) getDeltaMovement().length() : damage;
            hit.getEntity().hurt(spell.shotDamage(this, owner, ranged), impact);
        }
        Vec3 contact = hit.getEntity().getBoundingBox().clip(position(), position().add(getDeltaMovement()))
                .orElseGet(() -> hit.getEntity().getBoundingBox().getCenter());
        finish(contact, hit.getEntity());
    }

    @Override protected void onHitBlock(BlockHitResult hit) {
        if (!level().isClientSide) finish(hit.getLocation(), null);
    }

    private SlimeContraption contraption(ServerLevel world) {
        return contraptionId != null && world.getEntity(contraptionId) instanceof SlimeContraption slime && slime.isAlive() ? slime : null;
    }

    @Override public void tick() {
        if (level() instanceof ServerLevel world) {
            if (returning) {
                SlimeContraption slime = contraption(world);
                if (slime == null || ++returnTicks > 30) { discard(); return; }
                Vec3 delta = slime.mountPosition().subtract(position());
                if (delta.lengthSqr() < 1.6) { discard(); return; }
                Vec3 move = delta.normalize().scale(1.35);
                setDeltaMovement(move);
                setPos(getX() + move.x, getY() + move.y, getZ() + move.z);
                return;
            }
            if (thrownTool && tickCount >= 16) { returning = true; return; }
            if (tickCount >= 80 || getOwner() == null) { discard(); return; }
        }
        super.tick();
    }

    @Override public void remove(RemovalReason reason) {
        if (thrownTool && level() instanceof ServerLevel world) {
            SlimeContraption slime = contraption(world);
            if (slime != null) slime.setToolAway(false);
        }
        super.remove(reason);
    }

    private void finish(Vec3 point, Entity target) {
        if (thrownTool) { returning = true; return; }
        if (!ranged && level() instanceof ServerLevel world) {
            world.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.SLIME_BALL)),
                    point.x, point.y, point.z, 9, .15, .09, .15, .025);
            SlimePuddle.spawn(world, point, target, getDeltaMovement());
            playSound(SoundEvents.SLIME_SQUISH, .75F, 1.1F);
        }
        discard();
    }
}
