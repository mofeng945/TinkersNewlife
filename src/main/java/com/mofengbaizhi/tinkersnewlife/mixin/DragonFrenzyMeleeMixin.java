package com.mofengbaizhi.tinkersnewlife.mixin;

import com.mofengbaizhi.tinkersnewlife.content.handler.DragonFrenzy;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.github.alexthe666.iceandfire.entity.ai.DragonAIAttackMelee", remap = false)
abstract class DragonFrenzyMeleeMixin {
    @Unique private LivingEntity tnl$frenzyDragon;
    @Unique private boolean tnl$frenzyResolved;

    @Shadow private int attackTick;

    // The first write decrements the timer. The second sets the next melee interval.
    @Inject(method = "m_8037_", at = @At(value = "FIELD", opcode = org.objectweb.asm.Opcodes.PUTFIELD,
            target = "Lcom/github/alexthe666/iceandfire/entity/ai/DragonAIAttackMelee;attackTick:I",
            ordinal = 1, shift = At.Shift.AFTER), require = 0)
    private void tnl$adjustMeleeInterval(CallbackInfo ci) {
        if (!tnl$frenzyResolved) {
            tnl$frenzyResolved = true;
            for (Class<?> type = getClass(); type != null; type = type.getSuperclass()) {
                try {
                    var field = type.getDeclaredField("dragon");
                    if (field.trySetAccessible() && field.get(this) instanceof LivingEntity dragon) tnl$frenzyDragon = dragon;
                    break;
                } catch (NoSuchFieldException ignored) {
                    // A goal subclass can inherit the field.
                } catch (IllegalAccessException ignored) {
                    break;
                }
            }
        }
        if (tnl$frenzyDragon != null) attackTick = DragonFrenzy.meleeInterval(tnl$frenzyDragon, attackTick);
    }
}
