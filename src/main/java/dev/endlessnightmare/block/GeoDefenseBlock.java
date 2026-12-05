package dev.endlessnightmare.block;

import dev.endlessnightmare.block.entity.DefenseBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class GeoDefenseBlock extends BaseEntityBlock {
    public GeoDefenseBlock(Properties properties) {
        super(properties.noOcclusion());
    }

    @Override
    public final BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DefenseBlockEntity(pos, state);
    }

    @Override
    protected final RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }
}