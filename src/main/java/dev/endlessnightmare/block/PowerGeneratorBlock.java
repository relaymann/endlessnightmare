package dev.endlessnightmare.block;

import dev.endlessnightmare.game.PowerGridData;
import dev.endlessnightmare.game.PowerNetwork;
import dev.endlessnightmare.game.EnemyTactics;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

public final class PowerGeneratorBlock extends GeoDefenseBlock {
    public PowerGeneratorBlock() {
        super(BlockBehaviour.Properties.ofFullCopy(Blocks.REDSTONE_LAMP)
                .strength(5.0F, 8.0F).lightLevel(state -> 8).noOcclusion());
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && !state.is(oldState.getBlock()) && level instanceof ServerLevel serverLevel) {
            PowerGridData.get(serverLevel).setCharge(serverLevel, pos.asLong(), 1200);
            PowerNetwork.invalidate(serverLevel);
            level.scheduleTick(pos, this, 20);
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide && !state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel) {
            PowerGridData.get(serverLevel).remove(serverLevel, pos.asLong());
            PowerNetwork.invalidate(serverLevel);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getGameTime() % 100L == 0L) {
            EnemyTactics.reportNoise(level, pos, 22.0D);
        }
        PowerGridData data = PowerGridData.get(level);
        int current = data.getCharge(level, pos.asLong());
        if (current < 3000) {
            int next = Math.min(3000, current + 5);
            data.setCharge(level, pos.asLong(), next);
            level.scheduleTick(pos, this, next < 3000 ? 20 : 100);
        } else {
            level.scheduleTick(pos, this, 100);
        }
    }
}
