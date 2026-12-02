package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.content.handler.FlyingSwordFlight;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
abstract class FlyingSwordFlightMovementMixin extends LivingEntity {
    protected FlyingSwordFlightMovementMixin(EntityType<? extends LivingEntity> type, Level level) {
        super(type, level);
    }

    @Inject(method = {"travel(Lnet/minecraft/world/phys/Vec3;)V", "m_7023_(Lnet/minecraft/world/phys/Vec3;)V"},
            at = @At("HEAD"), cancellable = true, remap = false, require = 1)
    private void tnl$followSwordHeading(Vec3 input, CallbackInfo ci) {
        var player = (Player) (Object) this;
        if (!FlyingSwordFlight.isGuided(player)) return;
        if (isControlledByLocalInstance()) {
            Vec3 before = position();
            setDeltaMovement(getLookAngle().scale(FlyingSwordFlight.GUIDED_SPEED));
            move(MoverType.SELF, getDeltaMovement());
            resetFallDistance();
            Vec3 distance = position().subtract(before);
            player.checkMovementStatistics(distance.x, distance.y, distance.z);
        }
        calculateEntityAnimation(false);
        ci.cancel();
    }
}
