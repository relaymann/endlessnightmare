package dev.endlessnightmare.entity;

import dev.endlessnightmare.game.EndlessWorldData;
import dev.endlessnightmare.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class SiegebreakerEntity extends HollowEntity {
    public SiegebreakerEntity(EntityType<? extends net.minecraft.world.entity.monster.Monster> type, Level level) {
        super(type, level);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (getPersistentData().getBoolean("EndlessBoss") && tickCount % 100 == 0) {
            for (Player player : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(4.5D))) {
                if (player.isAlive() && !player.isCreative() && !player.isSpectator()) {
                    player.hurt(damageSources().mobAttack(this), 4.0F);
                    net.minecraft.world.phys.Vec3 push = player.position().subtract(position()).normalize();
                    player.push(push.x * 1.15D, 0.35D, push.z * 1.15D);
                    player.hurtMarked = true;
                }
            }
        }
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
