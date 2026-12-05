package com.mofengbaizhi.tinkersnewlife.client.handler;

import com.mofengbaizhi.tinkersnewlife.content.goety.ModularStaffGoety;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.WeakHashMap;

public final class ModularStaffCastVisual {
    private static final WeakHashMap<LivingEntity, State[]> STATES = new WeakHashMap<>();

    private ModularStaffCastVisual() {}

    public static Frame sample(LivingEntity entity, InteractionHand hand) {
        if (!ModularStaffGoety.isCastingStaff(entity.getItemInHand(hand))) return null;
        State[] hands = STATES.computeIfAbsent(entity, key -> new State[]{new State(), new State()});
        State state = hands[hand.ordinal()];
        double now = entity.tickCount + (double) Mth.clamp(Minecraft.getInstance().getFrameTime(), 0F, 1F);
        boolean active = entity.isUsingItem() && entity.getUsedItemHand() == hand
                && ModularStaffGoety.isCastingStaff(entity.getUseItem());
        ItemStack held = entity.getItemInHand(hand);
        if (state.stack != held || now < state.last) {
            state.stack = held;
            state.phase = (System.nanoTime() / 1_000_000L % 4800L) / 4800D;
            state.last = now;
            state.active = false;
            state.release = Double.NEGATIVE_INFINITY;
        }
        state.phase = (state.phase + (now - state.last) * (state.active ? 2.5 : 1) / 96) % 1;
        if (!active && state.active) {
            state.release = now;
            state.releaseWeight = state.weight;
        }
        float elapsed = active ? entity.getTicksUsingItem() + Minecraft.getInstance().getFrameTime() : 0F;
        state.weight = active ? ModularStaffCastPose.ease(elapsed / 5F)
                : state.releaseWeight * (1F - ModularStaffCastPose.ease((float) (now - state.release) / 7F));
        state.active = active;
        state.last = now;
        return new Frame(state.weight, (float) state.phase, elapsed, active);
    }

    public record Frame(float weight, float phase, float ticks, boolean active) {}

    private static final class State {
        ItemStack stack = ItemStack.EMPTY;
        double last, phase, release;
        float releaseWeight, weight;
        boolean active;
    }
}
