package dev.endlessnightmare.block;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class CannonTurretBlock extends AutomatedTurretBlock {
    public CannonTurretBlock() {
        super(BlockBehaviour.Properties.of().strength(5.0F, 8.0F).sound(SoundType.METAL));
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
        return 350;
    }

    @Override
    protected int magazineCapacity() {
        return 24;
    }
}
