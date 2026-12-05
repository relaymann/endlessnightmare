package dev.endlessnightmare.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class PowerCableBlock extends Block {
    public PowerCableBlock() {
        super(BlockBehaviour.Properties.ofFullCopy(Blocks.REDSTONE_BLOCK).strength(1.5F, 3.0F));
    }
}
