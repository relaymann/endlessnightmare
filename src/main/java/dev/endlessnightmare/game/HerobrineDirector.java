package dev.endlessnightmare.game;

import dev.endlessnightmare.entity.HerobrineEntity;
import dev.endlessnightmare.entity.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;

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
        for (int attempt = 0; attempt < 24; attempt++) {
            if (level.random.nextFloat() < 0.18F) {
                HerobrineEntity tunnelStalker = findTunnelPosition(level, data, player);
                if (tunnelStalker != null) return tunnelStalker;
                continue;
            }

            boolean caveAttempt = level.random.nextFloat() < 0.25F;
            double angle = level.random.nextDouble() * Math.PI * 2.0D;
            double distance = 19.0D + level.random.nextDouble() * 9.0D;
            double x = player.getX() + Math.cos(angle) * distance;
            double z = player.getZ() + Math.sin(angle) * distance;
            BlockPos column = BlockPos.containing(x, level.getMinBuildHeight(), z);
            if (!level.hasChunkAt(column)) continue;

            BlockPos pos;
            if (caveAttempt) {
                int y = net.minecraft.util.Mth.clamp(
                        player.blockPosition().getY() - 16 + level.random.nextInt(23),
                        level.getMinBuildHeight() + 2, level.getMaxBuildHeight() - 4);
                pos = findLargeCaveFloor(level, BlockPos.containing(x, y, z));
                if (pos == null) continue;
            } else {
                pos = SurfaceSpawnFinder.find(level, column);
                if (pos == null || !hasNearbyTree(level, pos)) continue;
            }

            if (!level.hasChunkAt(pos) || !level.getBlockState(pos).isAir()
                    || !level.getBlockState(pos.above()).isAir()
                    || !level.getBlockState(pos.below()).blocksMotion()
                    || !level.getFluidState(pos).isEmpty()
                    || pos.distToCenterSqr(data.getCorePos().getCenter()) < 100.0D) continue;

            double dx = x - player.getX();
            double dz = z - player.getZ();
            double horizontalLength = Math.sqrt(dx * dx + dz * dz);
            double facingDot = (player.getLookAngle().x * dx + player.getLookAngle().z * dz)
                    / Math.max(0.001D, horizontalLength);
            // Keep him in the player's peripheral vision, not directly in front.
            if (facingDot < 0.08D || facingDot > 0.42D) continue;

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

    private static HerobrineEntity findTunnelPosition(ServerLevel level, EndlessWorldData data, ServerPlayer player) {
        if (level.canSeeSky(player.blockPosition())) return null;

        net.minecraft.world.phys.Vec3 look = player.getLookAngle();
        double horizontalLength = Math.sqrt(look.x * look.x + look.z * look.z);
        if (horizontalLength < 0.2D) return null;
        double dirX = look.x / horizontalLength;
        double dirZ = look.z / horizontalLength;
        double distance = 25.0D + level.random.nextDouble() * 10.0D;
        BlockPos playerPos = player.blockPosition();

        for (double step = 3.0D; step <= distance; step += 2.0D) {
            BlockPos sample = BlockPos.containing(
                    player.getX() + dirX * step, playerPos.getY(), player.getZ() + dirZ * step);
            if (!level.hasChunkAt(sample) || level.canSeeSky(sample)) return null;
            if (!level.getBlockState(sample).isAir()
                    || !level.getBlockState(sample.above()).isAir()
                    || !level.getBlockState(sample.below()).blocksMotion()
                    || !level.getFluidState(sample).isEmpty()) return null;
        }

        BlockPos spawnPos = BlockPos.containing(
                player.getX() + dirX * distance, playerPos.getY(), player.getZ() + dirZ * distance);
        if (!level.hasChunkAt(spawnPos) || spawnPos.distToCenterSqr(data.getCorePos().getCenter()) < 100.0D
                || !level.getBlockState(spawnPos).isAir()
                || !level.getBlockState(spawnPos.above()).isAir()
                || !level.getBlockState(spawnPos.below()).blocksMotion()
                || !level.getFluidState(spawnPos).isEmpty()) return null;

        HerobrineEntity herobrine = ModEntities.HEROBRINE.get().create(level);
        if (herobrine == null) return null;
        float yaw = (float) (Math.atan2(player.getX() - spawnPos.getX(),
                spawnPos.getZ() - player.getZ()) * 180.0D / Math.PI);
        herobrine.moveTo(spawnPos.getX() + 0.5D, spawnPos.getY(), spawnPos.getZ() + 0.5D, yaw, 0.0F);
        if (!level.noCollision(herobrine) || !player.hasLineOfSight(herobrine)) {
            herobrine.discard();
            return null;
        }
        herobrine.setSilent(true);
        herobrine.getPersistentData().putBoolean("EndlessNoReward", true);
        return herobrine;
    }

    private static BlockPos findLargeCaveFloor(ServerLevel level, BlockPos around) {
        for (int dy = 0; dy >= -5; dy--) {
            BlockPos feet = around.offset(0, dy, 0);
            if (!level.hasChunkAt(feet) || level.canSeeSky(feet)) continue;
            if (!level.getBlockState(feet).isAir() || !level.getBlockState(feet.above()).isAir()
                    || !level.getBlockState(feet.below()).blocksMotion()
                    || !level.getFluidState(feet).isEmpty()) continue;
            if (isLargeOpenCave(level, feet)) return feet;
        }
        return null;
    }

    private static boolean isLargeOpenCave(ServerLevel level, BlockPos center) {
        int open = 0;
        int checked = 0;
        for (BlockPos sample : BlockPos.betweenClosed(
                center.offset(-2, 0, -2), center.offset(2, 3, 2))) {
            if (!level.hasChunkAt(sample)) return false;
            checked++;
            if (level.getBlockState(sample).isAir() && level.getFluidState(sample).isEmpty()) open++;
        }
        return checked > 0 && open >= checked * 0.78D;
    }

    private static boolean hasNearbyTree(ServerLevel level, BlockPos pos) {
        for (BlockPos nearby : BlockPos.betweenClosed(pos.offset(-3, -2, -3), pos.offset(3, 5, 3))) {
            var state = level.getBlockState(nearby);
            if (state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES)) return true;
        }
        return false;
    }
}
