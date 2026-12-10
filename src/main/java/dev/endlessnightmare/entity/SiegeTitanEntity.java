package dev.endlessnightmare.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

public final class SiegeTitanEntity extends SiegebreakerEntity {
    public SiegeTitanEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        boolean nightmareVariant = getPersistentData().getBoolean("EndlessNightmareVariant");
        if (!(level() instanceof ServerLevel serverLevel) || tickCount % (nightmareVariant ? 24 : 40) != 0) return;
        BlockPos center = blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(nightmareVariant ? -3 : -2, 0, nightmareVariant ? -3 : -2),
                center.offset(nightmareVariant ? 3 : 2, nightmareVariant ? 3 : 2, nightmareVariant ? 3 : 2))) {
            if (pos.equals(center) || !serverLevel.hasChunkAt(pos)) continue;
            var state = serverLevel.getBlockState(pos);
            float hardness = state.getDestroySpeed(serverLevel, pos);
            if (state.isAir() || state.getBlock() instanceof net.minecraft.world.level.block.EntityBlock
                    || hardness < 0.0F || hardness > 8.0F) continue;
            if (state.is(dev.endlessnightmare.registry.ModBlocks.BASE_CORE.get())
                    || state.is(dev.endlessnightmare.registry.ModBlocks.SHOP_TERMINAL.get())) continue;
            serverLevel.destroyBlock(pos, false, this);
        }
        serverLevel.playSound(null, center, net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE.value(),
                net.minecraft.sounds.SoundSource.HOSTILE, 1.3F, 0.55F);
        serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION,
                getX(), getY() + 0.8D, getZ(), 2, 0.8D, 0.4D, 0.8D, 0.0D);
    }
}
