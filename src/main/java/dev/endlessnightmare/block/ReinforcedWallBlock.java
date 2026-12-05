package dev.endlessnightmare.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class ReinforcedWallBlock extends Block {
    public ReinforcedWallBlock() {
        super(BlockBehaviour.Properties.ofFullCopy(Blocks.REINFORCED_DEEPSLATE)
                .strength(12.0F, 24.0F)
                .sound(SoundType.NETHERITE_BLOCK));
    }
}
