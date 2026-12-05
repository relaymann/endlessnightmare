package dev.endlessnightmare.entity;

import dev.endlessnightmare.game.EndlessWorldData;
import dev.endlessnightmare.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class SiegebreakerEntity extends HollowEntity {
    public SiegebreakerEntity(EntityType<? extends net.minecraft.world.entity.monster.Monster> type, Level level) {
        super(type, level);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel serverLevel) || getTarget() != null || tickCount % 40 != 0) {
            return;
        }

        BlockPos front = blockPosition().relative(getDirection());
        BlockState state = serverLevel.getBlockState(front);
        if (state.is(ModBlocks.BASE_CORE.get())) {
            EndlessWorldData.get(serverLevel).damageCore(serverLevel, getPersistentData().getBoolean("EndlessBoss") ? 12 : 5);
            return;
        }
        if (!state.isAir() && state.getDestroySpeed(serverLevel, front) >= 0.0F && !state.hasBlockEntity()) {
            serverLevel.destroyBlock(front, true, this);
        }
    }
}
