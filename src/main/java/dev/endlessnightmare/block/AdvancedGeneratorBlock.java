package dev.endlessnightmare.block;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class AdvancedGeneratorBlock extends PowerGeneratorBlock {
    public AdvancedGeneratorBlock() {
        super(BlockBehaviour.Properties.ofFullCopy(Blocks.BLAST_FURNACE)
                .strength(7.0F, 10.0F).lightLevel(state -> 12).noOcclusion());
    }
}
