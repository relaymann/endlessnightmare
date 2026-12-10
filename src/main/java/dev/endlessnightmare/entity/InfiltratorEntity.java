package dev.endlessnightmare.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

public final class InfiltratorEntity extends HollowEntity {
    public InfiltratorEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    protected void playStepSound(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        if (!getPersistentData().getBoolean("EndlessNightmareVariant")) {
            super.playStepSound(pos, state);
        }
    }
}
