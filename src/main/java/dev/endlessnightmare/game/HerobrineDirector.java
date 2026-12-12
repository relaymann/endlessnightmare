package dev.endlessnightmare.game;

import dev.endlessnightmare.entity.HerobrineEntity;
import dev.endlessnightmare.entity.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;

public final class HerobrineDirector {
    private HerobrineDirector() {
    }

    public static void tick(ServerLevel level, EndlessWorldData data) {
        if (data.isFailed() || data.getPhase() == EndlessWorldData.Phase.WAITING_FOR_CORE
                || data.getPhase() == EndlessWorldData.Phase.FAILED) return;

        for (ServerPlayer player : level.players()) {
            if (!player.isAlive() || player.isCreative() || player.isSpectator()) continue;
            if (!level.getEntitiesOfClass(HerobrineEntity.class, player.getBoundingBox().inflate(128.0D)).isEmpty()) continue;
            if (level.random.nextDouble() > 0.04D) continue;

            HerobrineEntity herobrine = findStalkingPosition(level, data, player);
            if (herobrine != null && level.addFreshEntity(herobrine)) return;
        }
    }

    private static HerobrineEntity findStalkingPosition(ServerLevel level, EndlessWorldData data, ServerPlayer player) {
        for (int attempt = 0; attempt < 18; attempt++) {
            double angle = level.random.nextDouble() * Math.PI * 2.0D;
            double distance = 18.0D + level.random.nextDouble() * 10.0D;
            double x = player.getX() + Math.cos(angle) * distance;
            double z = player.getZ() + Math.sin(angle) * distance;
            BlockPos column = BlockPos.containing(x, level.getMinBuildHeight(), z);
            if (!level.hasChunkAt(column)) continue;

            BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
            if (!level.hasChunkAt(pos) || !level.getBlockState(pos).isAir()
                    || !level.getBlockState(pos.above()).isAir()
                    || !level.getBlockState(pos.below()).isSolid()
                    || !level.getFluidState(pos).isEmpty()
                    || pos.distToCenterSqr(data.getCorePos().getCenter()) < 100.0D) continue;

            double dx = x - player.getX();
            double dz = z - player.getZ();
            double horizontalLength = Math.sqrt(dx * dx + dz * dz);
            double facingDot = (player.getLookAngle().x * dx + player.getLookAngle().z * dz)
                    / Math.max(0.001D, horizontalLength);
            if (facingDot < 0.22D || facingDot > 0.68D) continue;

            if (!hasNearbyTree(level, pos)) continue;

            HerobrineEntity herobrine = ModEntities.HEROBRINE.get().create(level);
            if (herobrine == null) return null;
            float yaw = (float) (Math.atan2(player.getX() - x, z - player.getZ()) * 180.0D / Math.PI);
            herobrine.moveTo(x, pos.getY(), z, yaw, 0.0F);
            if (!level.noCollision(herobrine) || !player.hasLineOfSight(herobrine)) {
                herobrine.discard();
                continue;
            }
            herobrine.setSilent(true);
            herobrine.getPersistentData().putBoolean("EndlessNoReward", true);
            return herobrine;
        }
        return null;
    }

    private static boolean hasNearbyTree(ServerLevel level, BlockPos pos) {
        for (BlockPos nearby : BlockPos.betweenClosed(pos.offset(-3, -2, -3), pos.offset(3, 5, 3))) {
            var state = level.getBlockState(nearby);
            if (state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES)) return true;
        }
        return false;
    }
}
