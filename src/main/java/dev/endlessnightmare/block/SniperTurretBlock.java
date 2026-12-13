package dev.endlessnightmare.block;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class SniperTurretBlock extends AutomatedTurretBlock {
    public SniperTurretBlock() {
        super(BlockBehaviour.Properties.ofFullCopy(Blocks.OBSERVER).strength(4.0F, 6.0F));
    }

    @Override
    protected double range() {
        return 32.0D;
    }

    @Override
    protected float damage() {
        return 8.0F;
    }

    @Override
    protected int cooldown() {
        return 30;
    }

    @Override
    protected int energyUse() {
        return 600;
    }

    @Override
    protected int magazineCapacity() {
        return 16;
    }
}
