package dev.endlessnightmare.block;

import net.minecraft.world.level.BlockGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class PowerCableBlock extends Block {
    private static final VoxelShape CABLE_SHAPE = Shapes.or(
            Block.box(0, 5, 6, 16, 11, 10),
            Block.box(6, 5, 0, 10, 11, 16),
            Block.box(6, 0, 6, 10, 16, 10));

    public PowerCableBlock() {
        super(BlockBehaviour.Properties.ofFullCopy(Blocks.REDSTONE_BLOCK)
                .strength(1.5F, 3.0F).noOcclusion());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return CABLE_SHAPE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return CABLE_SHAPE;
    }
}
