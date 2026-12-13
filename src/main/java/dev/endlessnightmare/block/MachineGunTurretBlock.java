package dev.endlessnightmare.block;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class MachineGunTurretBlock extends AutomatedTurretBlock {
    public MachineGunTurretBlock() {
        super(BlockBehaviour.Properties.ofFullCopy(Blocks.DISPENSER).strength(4.0F, 6.0F));
    }

    @Override
    protected double range() {
        return 14.0D;
    }

    @Override
    protected float damage() {
        return 2.0F;
    }

    @Override
    protected int cooldown() {
        return 8;
    }

    @Override
    protected int energyUse() {
        return 100;
    }

    @Override
    protected int magazineCapacity() {
        return 48;
    }
}
