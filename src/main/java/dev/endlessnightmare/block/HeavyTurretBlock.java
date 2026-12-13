package dev.endlessnightmare.block;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class HeavyTurretBlock extends AutomatedTurretBlock {
    public HeavyTurretBlock() {
        super(BlockBehaviour.Properties.ofFullCopy(Blocks.DISPENSER).strength(6.0F, 9.0F));
    }

    @Override protected double range() { return 20.0D; }
    @Override protected float damage() { return 6.0F; }
    @Override protected int cooldown() { return 20; }
    @Override protected int energyUse() { return 650; }
    @Override protected int magazineCapacity() { return 24; }
}
