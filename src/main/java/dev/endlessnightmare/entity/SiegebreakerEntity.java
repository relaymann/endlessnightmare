package dev.endlessnightmare.entity;

import dev.endlessnightmare.game.EndlessWorldData;
import dev.endlessnightmare.game.EnemyTactics;
import dev.endlessnightmare.game.EnemyTactics;
import dev.endlessnightmare.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
            if (level() instanceof ServerLevel bossLevel) {
                bossLevel.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.25D, getZ(), 20, 1.5D, 0.15D, 1.5D, 0.03D);
                bossLevel.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.8F, 0.65F);
            }
            for (Player player : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(4.5D))) {
                if (player.isAlive() && !player.isCreative() && !player.isSpectator()) {
                    player.hurt(damageSources().mobAttack(this), 4.0F);
                    net.minecraft.world.phys.Vec3 push = player.position().subtract(position()).normalize();
                    player.push(push.x * 1.15D, 0.35D, push.z * 1.15D);
                    player.hurtMarked = true;
                }
            }
        }
        if (!(level() instanceof ServerLevel serverLevel) || getTarget() != null || tickCount % 20 != 0) {
            return;
        }

        EndlessWorldData data = EndlessWorldData.get(serverLevel);
        if (!data.hasCore() || !serverLevel.hasChunkAt(data.getCorePos())) {
            return;
        }
        BlockPos core = data.getCorePos();
        if (distanceToSqr(core.getCenter()) <= 9.0D) {
            if (tickCount % 40 == 0) {
                data.damageCore(serverLevel, getPersistentData().getBoolean("EndlessBoss") ? 12 : 5);
            }
            return;
        }

        BlockPos weakPoint = EnemyTactics.coordinateSiege(this, serverLevel, core);
        if (weakPoint == null) {
            getNavigation().moveTo(core.getX() + 0.5D, core.getY(), core.getZ() + 0.5D, 0.9D);
            return;
        }
        if (distanceToSqr(weakPoint.getCenter()) <= 4.0D) {
            serverLevel.destroyBlock(weakPoint, true, this);
        } else {
            getNavigation().moveTo(weakPoint.getX() + 0.5D, weakPoint.getY(), weakPoint.getZ() + 0.5D, 0.85D);
        }
    }
}
