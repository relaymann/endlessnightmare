package dev.endlessnightmare.block;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class CannonTurretBlock extends AutomatedTurretBlock {
    public CannonTurretBlock() {
        super(BlockBehaviour.Properties.ofFullCopy(Blocks.BLAST_FURNACE).strength(5.0F, 8.0F));
    }

    @Override
    protected double range() {
        return 20.0D;
    }

    @Override
    protected float damage() {
        return 5.0F;
    }

    @Override
    protected int cooldown() {
        return 20;
    }

    @Override
    protected int energyUse() {
        return 3;
    }
}
