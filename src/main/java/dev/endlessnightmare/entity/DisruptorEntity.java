package dev.endlessnightmare.entity;

import dev.endlessnightmare.game.PowerGridData;
import dev.endlessnightmare.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

public final class DisruptorEntity extends HollowEntity {
    public DisruptorEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        boolean nightmareVariant = getPersistentData().getBoolean("EndlessNightmareVariant");
        if (!(level() instanceof ServerLevel serverLevel)) return;
        long now = serverLevel.getGameTime();
        if (now < getPersistentData().getLong("EndlessNextDisruption")) return;
        BlockPos origin = blockPosition();
        BlockPos generator = null;
        double range = nightmareVariant ? 12.0D : 9.0D;
        double nearest = range * range;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-(int) range, -4, -(int) range), origin.offset((int) range, 4, (int) range))) {
            if (!serverLevel.hasChunkAt(pos)
                    || !serverLevel.getBlockState(pos).is(ModBlocks.POWER_GENERATOR.get())
                    && !serverLevel.getBlockState(pos).is(ModBlocks.ADVANCED_GENERATOR.get())) continue;
            double distance = pos.distSqr(origin);
            if (distance < nearest) {
                nearest = distance;
                generator = pos.immutable();
            }
        }
        if (generator == null) {
            getPersistentData().putLong("EndlessNextDisruption", now + 40L);
            return;
        }
        PowerGridData.get(serverLevel).disruptGenerator(serverLevel, generator.asLong(),
                nightmareVariant ? 160L : 100L);
        dev.endlessnightmare.game.PowerNetwork.invalidate(serverLevel);
        getPersistentData().putLong("EndlessNextDisruption", now + (nightmareVariant ? 180L : 240L));
        triggerAbilityAnimation();
        serverLevel.playSound(null, generator, net.minecraft.sounds.SoundEvents.BEACON_DEACTIVATE,
                net.minecraft.sounds.SoundSource.HOSTILE, 0.7F, 0.55F);
        serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE,
                generator.getX() + 0.5D, generator.getY() + 0.8D, generator.getZ() + 0.5D,
                12, 0.35D, 0.3D, 0.35D, 0.015D);
    }
}
