package dev.endlessnightmare.block;

import com.mojang.serialization.MapCodec;
import dev.endlessnightmare.block.entity.DefenseBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class GeoDefenseBlock extends BaseEntityBlock {
    public static final MapCodec<GeoDefenseBlock> CODEC = simpleCodec(GeoDefenseBlock::new);

    public GeoDefenseBlock(Properties properties) {
        super(properties.noOcclusion());
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public final BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DefenseBlockEntity(pos, state);
    }

    @Override
    public final RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }
}
