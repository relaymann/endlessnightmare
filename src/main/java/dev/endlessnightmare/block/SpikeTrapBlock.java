package dev.endlessnightmare.block;

import dev.endlessnightmare.entity.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

public final class SpikeTrapBlock extends Block {
    public SpikeTrapBlock() {
        super(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK)
                .strength(3.0F, 5.0F)
                .noOcclusion());
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (level.isClientSide || !(entity instanceof Monster monster)
                || !monster.isAlive() || monster.getType() == ModEntities.WATCHER.get()) {
            return;
        }
        long lastHit = entity.getPersistentData().getLong("EndlessSpikeHit");
        if (level.getGameTime() - lastHit < 20L) {
            return;
        }
        entity.getPersistentData().putLong("EndlessSpikeHit", level.getGameTime());
        monster.hurt(level.damageSources().magic(), 2.0F);
    }
}
