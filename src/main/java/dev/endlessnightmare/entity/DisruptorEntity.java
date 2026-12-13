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
        if (!(level() instanceof ServerLevel serverLevel)) return;

        var memory = getPersistentData();
        long now = serverLevel.getGameTime();
        if (!memory.contains("EndlessNextDisruption")) {
            memory.putLong("EndlessNextDisruption", now + Math.floorMod(getId(), 80));
            return;
        }
        if (now < memory.getLong("EndlessNextDisruption")) return;

        boolean nightmareVariant = memory.getBoolean("EndlessNightmareVariant");
        int range = nightmareVariant ? 12 : 9;
        double rangeSqr = (double) range * range;
        BlockPos origin = blockPosition();
        BlockPos generator = null;
        double nearest = rangeSqr;

        for (BlockPos pos : BlockPos.betweenClosed(
                origin.offset(-range, -4, -range), origin.offset(range, 4, range))) {
            double distance = pos.distSqr(origin);
            if (distance > rangeSqr || !serverLevel.hasChunkAt(pos)) continue;

            var state = serverLevel.getBlockState(pos);
            if (!state.is(ModBlocks.POWER_GENERATOR.get())
                    && !state.is(ModBlocks.ADVANCED_GENERATOR.get())) continue;

            if (distance < nearest) {
                nearest = distance;
                generator = pos.immutable();
            }
        }

        if (generator == null) {
            memory.putLong("EndlessNextDisruption", now + 100L);
            return;
        }

        PowerGridData.get(serverLevel).disruptGenerator(serverLevel, generator.asLong(),
                nightmareVariant ? 160L : 100L);
        dev.endlessnightmare.game.PowerNetwork.invalidate(serverLevel);
        memory.putLong("EndlessNextDisruption", now + (nightmareVariant ? 300L : 360L));
        triggerAbilityAnimation();
        serverLevel.playSound(null, generator, net.minecraft.sounds.SoundEvents.BEACON_DEACTIVATE,
                net.minecraft.sounds.SoundSource.HOSTILE, 0.7F, 0.55F);
        serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE,
                generator.getX() + 0.5D, generator.getY() + 0.8D, generator.getZ() + 0.5D,
                12, 0.35D, 0.3D, 0.35D, 0.015D);
    }
}
