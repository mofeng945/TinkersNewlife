package com.mofengbaizhi.tinkersnewlife.content.block;

import com.mofengbaizhi.tinkersnewlife.content.modifier.EtherealHeldLight;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Itemless, server-placed light whose expiry tick is saved with its chunk. */
public final class EtherealLightBlock extends Block {
    public static final BooleanProperty CAVE_AIR = BooleanProperty.create("cave_air");
    public static final int UPDATE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int CHECK_INTERVAL = 8;

    public EtherealLightBlock() {
        super(Properties.of().noCollission().noOcclusion().replaceable().noLootTable()
                .pushReaction(PushReaction.DESTROY).lightLevel(state -> 8));
        registerDefaultState(stateDefinition.any().setValue(CAVE_AIR, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CAVE_AIR);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moving) {
        if (level instanceof ServerLevel server && !oldState.is(this)) {
            server.scheduleTick(pos, this, CHECK_INTERVAL);
        }
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (EtherealHeldLight.isInUse(level, pos)) {
            level.scheduleTick(pos, this, CHECK_INTERVAL);
        } else {
            Block originalAir = state.getValue(CAVE_AIR) ? Blocks.CAVE_AIR : Blocks.AIR;
            level.setBlock(pos, originalAir.defaultBlockState(), UPDATE_FLAGS);
        }
    }
}
