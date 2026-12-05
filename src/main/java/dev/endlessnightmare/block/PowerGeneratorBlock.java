package dev.endlessnightmare.block;

import dev.endlessnightmare.game.PowerGridData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

public final class PowerGeneratorBlock extends Block {
    public PowerGeneratorBlock() {
        super(BlockBehaviour.Properties.ofFullCopy(Blocks.REDSTONE_LAMP).strength(5.0F, 8.0F).lightLevel(state -> 8));
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && !state.is(oldState.getBlock()) && level instanceof ServerLevel serverLevel) {
            PowerGridData.get(serverLevel).setCharge(pos.asLong(), 1200);
            level.scheduleTick(pos, this, 20);
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide && !state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel) {
            PowerGridData.get(serverLevel).remove(pos.asLong());
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        PowerGridData data = PowerGridData.get(level);
        int current = data.getCharge(pos.asLong());
        if (current < 3000) {
            data.setCharge(pos.asLong(), Math.min(3000, current + 5));
        }
        level.scheduleTick(pos, this, 20);
    }
}
