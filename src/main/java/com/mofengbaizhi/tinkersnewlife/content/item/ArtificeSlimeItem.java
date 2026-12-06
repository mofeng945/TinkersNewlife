package com.mofengbaizhi.tinkersnewlife.content.item;

import com.mofengbaizhi.tinkersnewlife.content.ModEntities;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

public final class ArtificeSlimeItem extends Item {
    public ArtificeSlimeItem(Properties properties) {
        super(properties);
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        var player = context.getPlayer();
        if (player == null || context.getClickedFace() != Direction.UP) return InteractionResult.PASS;
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;

        var pos = context.getClickedPos();
        var shape = level.getBlockState(pos).getCollisionShape(level, pos);
        if (shape.isEmpty() || !level.mayInteract(player, pos)
                || !player.mayUseItemAt(pos.above(), Direction.UP, context.getItemInHand())) return InteractionResult.FAIL;

        var slime = ModEntities.ARTIFICE_SLIME.get().create(level);
        if (slime == null) return InteractionResult.FAIL;
        slime.moveTo(pos.getX() + .5, pos.getY() + shape.max(Direction.Axis.Y), pos.getZ() + .5,
                player.getYRot(), 0);
        if (!level.getWorldBorder().isWithinBounds(slime.getBoundingBox())
                || !level.noCollision(slime) || !level.isUnobstructed(slime)
                || !level.addFreshEntity(slime)) return InteractionResult.FAIL;

        if (!player.getAbilities().instabuild) context.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }
}
