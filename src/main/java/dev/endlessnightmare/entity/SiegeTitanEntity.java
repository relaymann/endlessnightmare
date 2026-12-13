package dev.endlessnightmare.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;

public final class SiegeTitanEntity extends SiegebreakerEntity {
    public SiegeTitanEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        boolean nightmareVariant = getPersistentData().getBoolean("EndlessNightmareVariant");
        if (!(level() instanceof ServerLevel serverLevel)
                || tickCount % (nightmareVariant ? 24 : 40) != 0) return;

        BlockPos center = blockPosition();
        int radius = nightmareVariant ? 3 : 2;
        int height = nightmareVariant ? 3 : 2;
        int maxDestroyed = nightmareVariant ? 20 : 12;
        int destroyed = 0;

        for (BlockPos pos : BlockPos.betweenClosed(
                center.offset(-radius, 0, -radius), center.offset(radius, height, radius))) {
            if (destroyed >= maxDestroyed) break;
            if (pos.equals(center) || !serverLevel.hasChunkAt(pos)) continue;

            var state = serverLevel.getBlockState(pos);
            if (state.isAir() || state.getBlock() instanceof EntityBlock
                    || serverLevel.getBlockEntity(pos) != null) continue;

            float hardness = state.getDestroySpeed(serverLevel, pos);
            if (hardness < 0.0F || hardness > 8.0F
                    || state.is(dev.endlessnightmare.registry.ModBlocks.BASE_CORE.get())
                    || state.is(dev.endlessnightmare.registry.ModBlocks.SHOP_TERMINAL.get())) continue;

            if (serverLevel.destroyBlock(pos, false, this)) destroyed++;
        }

        if (destroyed == 0) return;
        serverLevel.playSound(null, center, net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE.value(),
                net.minecraft.sounds.SoundSource.HOSTILE, 1.3F, 0.55F);
        serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION,
                getX(), getY() + 0.8D, getZ(), 2, 0.8D, 0.4D, 0.8D, 0.0D);
    }
}
