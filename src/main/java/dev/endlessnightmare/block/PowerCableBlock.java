package dev.endlessnightmare.block;

import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import dev.endlessnightmare.game.PowerNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class PowerCableBlock extends Block {
    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;
    public static final BooleanProperty UP = BlockStateProperties.UP;
    public static final BooleanProperty DOWN = BlockStateProperties.DOWN;
    private static VoxelShape connectionShape(BlockState state) {
        VoxelShape shape = Block.box(5, 5, 5, 11, 11, 11);
        if (state.getValue(NORTH)) shape = Shapes.or(shape, Block.box(6, 6, 0, 10, 10, 8));
        if (state.getValue(EAST)) shape = Shapes.or(shape, Block.box(8, 6, 6, 16, 10, 10));
        if (state.getValue(SOUTH)) shape = Shapes.or(shape, Block.box(6, 6, 8, 10, 10, 16));
        if (state.getValue(WEST)) shape = Shapes.or(shape, Block.box(0, 6, 6, 8, 10, 10));
        if (state.getValue(UP)) shape = Shapes.or(shape, Block.box(6, 8, 6, 10, 16, 10));
        if (state.getValue(DOWN)) shape = Shapes.or(shape, Block.box(6, 0, 6, 10, 8, 10));
        return shape;
    }

    public PowerCableBlock() {
        super(BlockBehaviour.Properties.ofFullCopy(Blocks.REDSTONE_BLOCK)
                .strength(1.5F, 3.0F).noOcclusion());
        registerDefaultState(stateDefinition.any()
                .setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false)
                .setValue(WEST, false).setValue(UP, false).setValue(DOWN, false));
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && !state.is(oldState.getBlock()) && level instanceof ServerLevel serverLevel) {
            PowerNetwork.invalidate(serverLevel);
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide && !state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel) {
            PowerNetwork.invalidate(serverLevel);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST, UP, DOWN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        var level = context.getLevel();
        return defaultBlockState()
                .setValue(NORTH, connects(level.getBlockState(pos.north())))
                .setValue(EAST, connects(level.getBlockState(pos.east())))
                .setValue(SOUTH, connects(level.getBlockState(pos.south())))
                .setValue(WEST, connects(level.getBlockState(pos.west())))
                .setValue(UP, connects(level.getBlockState(pos.above())))
                .setValue(DOWN, connects(level.getBlockState(pos.below())));
    }

    @Override
    public BlockState updateShape(BlockState state, net.minecraft.core.Direction direction,
                                  BlockState neighborState, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        BlockState updated = state.setValue(property(direction), connects(neighborState));
        if (!level.isClientSide() && level instanceof ServerLevel serverLevel && updated != state) {
            PowerNetwork.invalidate(serverLevel);
        }
        return updated;
    }

    private BooleanProperty property(net.minecraft.core.Direction direction) {
        return switch (direction) {
            case NORTH -> NORTH;
            case EAST -> EAST;
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            case UP -> UP;
            case DOWN -> DOWN;
        };
    }

    private boolean connects(BlockState state) {
        return state.is(this)
                || state.is(dev.endlessnightmare.registry.ModBlocks.POWER_GENERATOR.get())
                || state.is(dev.endlessnightmare.registry.ModBlocks.ADVANCED_GENERATOR.get())
                || state.is(dev.endlessnightmare.registry.ModBlocks.MACHINE_GUN_TURRET.get())
                || state.is(dev.endlessnightmare.registry.ModBlocks.SNIPER_TURRET.get())
                || state.is(dev.endlessnightmare.registry.ModBlocks.CANNON_TURRET.get())
                || state.is(dev.endlessnightmare.registry.ModBlocks.HEAVY_TURRET.get())
                || state.is(dev.endlessnightmare.registry.ModBlocks.RESEARCH_STATION.get())
                || state.is(dev.endlessnightmare.registry.ModBlocks.SPIKE_TRAP.get())
                || state.is(dev.endlessnightmare.registry.ModBlocks.ELECTRIC_FENCE.get())
                || state.is(dev.endlessnightmare.registry.ModBlocks.JUNCTION_BOX.get())
                || state.is(dev.endlessnightmare.registry.ModBlocks.TRANSFORMER.get())
                || state.is(dev.endlessnightmare.registry.ModBlocks.POWER_SWITCH.get())
                || state.is(dev.endlessnightmare.registry.ModBlocks.BATTERY_BANK.get())
                || state.is(dev.endlessnightmare.registry.ModBlocks.LARGE_BATTERY_BANK.get())
                || state.is(dev.endlessnightmare.registry.ModBlocks.CAPACITOR.get())
                || state.is(dev.endlessnightmare.registry.ModBlocks.DIESEL_BACKUP_GENERATOR.get())
                || state.is(dev.endlessnightmare.registry.ModBlocks.ELECTRICAL_BACKUP_GENERATOR.get());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return connectionShape(state);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return connectionShape(state);
    }
}
