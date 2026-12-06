package dev.endlessnightmare.game;

import dev.endlessnightmare.entity.HollowEntity;
import dev.endlessnightmare.entity.SiegebreakerEntity;
import dev.endlessnightmare.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;

public final class EnemyTactics {
    private EnemyTactics() {
    }

    public static void rememberTarget(HollowEntity enemy, net.minecraft.world.entity.LivingEntity target,
                                      ServerLevel level) {
        var memory = enemy.getPersistentData();
        memory.putInt("EndlessLastSeenX", net.minecraft.util.Mth.floor(target.getX()));
        memory.putInt("EndlessLastSeenY", net.minecraft.util.Mth.floor(target.getY()));
        memory.putInt("EndlessLastSeenZ", net.minecraft.util.Mth.floor(target.getZ()));
        memory.putLong("EndlessLastSeenUntil", level.getGameTime() + 240L);
        memory.remove("EndlessFailedSearchUntil");
        memory.remove("EndlessFailedNoiseUntil");
        memory.putInt("EndlessSearchAttempts", 0);
        memory.putLong("EndlessSearchWaitUntil", 0L);
        memory.remove("EndlessSearchPathX");
        memory.remove("EndlessSearchPathY");
        memory.remove("EndlessSearchPathZ");
    }

    public static boolean searchLastKnown(HollowEntity enemy, ServerLevel level) {
        var memory = enemy.getPersistentData();
        long now = level.getGameTime();
        if (memory.getLong("EndlessLastSeenUntil") < now) {
            memory.remove("EndlessLastSeenUntil");
            memory.remove("EndlessSearchPathX");
            memory.remove("EndlessSearchPathY");
            memory.remove("EndlessSearchPathZ");
            return false;
        }
        BlockPos lastSeen = new BlockPos(memory.getInt("EndlessLastSeenX"),
                memory.getInt("EndlessLastSeenY"), memory.getInt("EndlessLastSeenZ"));
        if (memory.getLong("EndlessHideUntil") >= now) {
            lastSeen = new BlockPos(memory.getInt("EndlessHideX"),
                    memory.getInt("EndlessHideY"), memory.getInt("EndlessHideZ"));
        }
        if (memory.getLong("EndlessFailedSearchUntil") > now) return false;
        if (!level.hasChunkAt(lastSeen)) {
            memory.remove("EndlessLastSeenUntil");
            return false;
        }
        if (enemy.blockPosition().distSqr(lastSeen) <= 9.0D) {
            int attempts = memory.getInt("EndlessSearchAttempts");
            if (attempts >= 4) {
                memory.remove("EndlessLastSeenUntil");
                memory.remove("EndlessSearchAttempts");
                memory.remove("EndlessSearchPathX");
                memory.remove("EndlessSearchPathY");
                memory.remove("EndlessSearchPathZ");
                return false;
            }
            if (memory.getLong("EndlessSearchWaitUntil") > now) return true;
            int[][] offsets = {{4, 0}, {-4, 0}, {0, 4}, {0, -4}};
            int[] offset = offsets[attempts];
            BlockPos waypoint = lastSeen.offset(offset[0], 0, offset[1]);
            memory.putInt("EndlessSearchAttempts", attempts + 1);
            memory.putLong("EndlessSearchWaitUntil", now + 35L);
            if (level.hasChunkAt(waypoint)) {
                enemy.getNavigation().moveTo(waypoint.getX() + 0.5D, waypoint.getY(),
                        waypoint.getZ() + 0.5D, 0.85D);
            }
            return true;
        }
        boolean changed = !memory.contains("EndlessSearchPathX")
                || memory.getInt("EndlessSearchPathX") != lastSeen.getX()
                || memory.getInt("EndlessSearchPathY") != lastSeen.getY()
                || memory.getInt("EndlessSearchPathZ") != lastSeen.getZ();
        if (changed || enemy.getNavigation().isDone()) {
            if (!enemy.getNavigation().moveTo(lastSeen.getX() + 0.5D, lastSeen.getY(),
                    lastSeen.getZ() + 0.5D, 1.0D)) {
                memory.putLong("EndlessFailedSearchUntil", now + 160L);
                memory.remove("EndlessLastSeenUntil");
                memory.remove("EndlessSearchPathX");
                memory.remove("EndlessSearchPathY");
                memory.remove("EndlessSearchPathZ");
                enemy.getNavigation().stop();
                return false;
            }
            memory.putInt("EndlessSearchPathX", lastSeen.getX());
            memory.putInt("EndlessSearchPathY", lastSeen.getY());
            memory.putInt("EndlessSearchPathZ", lastSeen.getZ());
        }
        return true;
    }

    public static void reportNoise(ServerLevel level, BlockPos pos, double radius) {
        double radiusSqr = radius * radius;
        AABB area = new AABB(pos).inflate(radius);
        long now = level.getGameTime();
        for (HollowEntity enemy : level.getEntitiesOfClass(HollowEntity.class, area,
                entity -> entity.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) <= radiusSqr)) {
            var memory = enemy.getPersistentData();
            long previousReport = memory.getLong("EndlessNoiseLastReport");
            double previousStrength = memory.getDouble("EndlessNoiseStrength");
            if (now - previousReport < 20L && radius <= previousStrength) continue;
            memory.putInt("EndlessNoiseX", pos.getX());
            memory.putInt("EndlessNoiseY", pos.getY());
            memory.putInt("EndlessNoiseZ", pos.getZ());
            memory.putLong("EndlessNoiseUntil", now + 160L);
            memory.putLong("EndlessNoiseLastReport", now);
            memory.putDouble("EndlessNoiseStrength", radius);
            memory.putInt("EndlessRouteX", pos.getX());
            memory.putInt("EndlessRouteY", pos.getY());
            memory.putInt("EndlessRouteZ", pos.getZ());
            memory.putLong("EndlessRouteUntil", now + 600L);
        }
    }

    public static boolean investigateNoise(HollowEntity enemy, ServerLevel level) {
        var memory = enemy.getPersistentData();
        long now = level.getGameTime();
        long until = memory.getLong("EndlessNoiseUntil");
        BlockPos noise;
        if (memory.getLong("EndlessFailedNoiseUntil") > now) return false;
        if (until >= now) {
            noise = new BlockPos(memory.getInt("EndlessNoiseX"), memory.getInt("EndlessNoiseY"), memory.getInt("EndlessNoiseZ"));
        } else if (memory.getLong("EndlessRouteUntil") >= now) {
            noise = new BlockPos(memory.getInt("EndlessRouteX"), memory.getInt("EndlessRouteY"), memory.getInt("EndlessRouteZ"));
        } else {
            memory.remove("EndlessNoiseUntil");
            memory.remove("EndlessRouteUntil");
            return false;
        }
        if (!level.hasChunkAt(noise)) {
            memory.remove("EndlessNoiseUntil");
            memory.remove("EndlessRouteUntil");
            enemy.getNavigation().stop();
            return false;
        }
        if (enemy.blockPosition().distSqr(noise) <= 9.0D) {
            memory.remove("EndlessNoiseUntil");
            int attempts = memory.getInt("EndlessNoiseSearchAttempts");
            if (attempts >= 3) {
                memory.remove("EndlessRouteUntil");
                memory.remove("EndlessNoiseSearchAttempts");
                memory.remove("EndlessPathX");
                memory.remove("EndlessPathY");
                memory.remove("EndlessPathZ");
                return false;
            }
            if (memory.getLong("EndlessNoiseSearchWaitUntil") <= now) {
                int[][] offsets = {{3, 0}, {-3, 0}, {0, 3}};
                int[] offset = offsets[attempts];
                BlockPos waypoint = noise.offset(offset[0], 0, offset[1]);
                memory.putInt("EndlessNoiseSearchAttempts", attempts + 1);
                memory.putLong("EndlessNoiseSearchWaitUntil", now + 30L);
                if (level.hasChunkAt(waypoint)) {
                    enemy.getNavigation().moveTo(waypoint.getX() + 0.5D, waypoint.getY(),
                            waypoint.getZ() + 0.5D, 0.85D);
                }
            }
            return true;
        }
        boolean destinationChanged = !memory.contains("EndlessPathX")
                || memory.getInt("EndlessPathX") != noise.getX()
                || memory.getInt("EndlessPathY") != noise.getY()
                || memory.getInt("EndlessPathZ") != noise.getZ();
        if (destinationChanged || enemy.getNavigation().isDone()) {
            if (!enemy.getNavigation().moveTo(noise.getX() + 0.5D, noise.getY() + 0.5D, noise.getZ() + 0.5D, 1.05D)) {
                memory.putLong("EndlessFailedNoiseUntil", now + 200L);
                memory.remove("EndlessNoiseUntil");
                memory.remove("EndlessRouteUntil");
                memory.remove("EndlessPathX");
                memory.remove("EndlessPathY");
                memory.remove("EndlessPathZ");
                enemy.getNavigation().stop();
                return false;
            }
            memory.putInt("EndlessPathX", noise.getX());
            memory.putInt("EndlessPathY", noise.getY());
            memory.putInt("EndlessPathZ", noise.getZ());
        }
        return true;
    }

    public static boolean mineCorePath(HollowEntity enemy, ServerLevel level, BlockPos core) {
        EndlessWorldData data = EndlessWorldData.get(level);
        if (data.getWave() <= 10 || data.getPhase() != EndlessWorldData.Phase.INVASION) {
            clearMining(enemy, level);
            return false;
        }

        net.minecraft.world.phys.Vec3 direction = new net.minecraft.world.phys.Vec3(
                core.getX() + 0.5D - enemy.getX(), 0.0D, core.getZ() + 0.5D - enemy.getZ());
        if (direction.horizontalDistanceSqr() < 0.01D) return false;
        direction = direction.normalize();

        BlockPos obstruction = null;
        for (double distance = 0.9D; distance <= 3.1D && obstruction == null; distance += 0.65D) {
            int x = net.minecraft.util.Mth.floor(enemy.getX() + direction.x * distance);
            int z = net.minecraft.util.Mth.floor(enemy.getZ() + direction.z * distance);
            for (int yOffset = 0; yOffset <= 1; yOffset++) {
                BlockPos candidate = new BlockPos(x, enemy.blockPosition().getY() + yOffset, z);
                if (!candidate.equals(core) && isMineableObstruction(level, candidate)) {
                    obstruction = candidate;
                    break;
                }
            }
        }

        if (obstruction == null) {
            clearMining(enemy, level);
            return false;
        }

        var memory = enemy.getPersistentData();
        if (!memory.contains("EndlessMiningX")
                || memory.getInt("EndlessMiningX") != obstruction.getX()
                || memory.getInt("EndlessMiningY") != obstruction.getY()
                || memory.getInt("EndlessMiningZ") != obstruction.getZ()) {
            clearMining(enemy, level);
            memory.putInt("EndlessMiningX", obstruction.getX());
            memory.putInt("EndlessMiningY", obstruction.getY());
            memory.putInt("EndlessMiningZ", obstruction.getZ());
            memory.putInt("EndlessMiningProgress", 0);
        }

        enemy.getNavigation().stop();
        var state = level.getBlockState(obstruction);
        float hardness = state.getDestroySpeed(level, obstruction);
        int requiredTicks = Math.max(4, Math.min(2400, (int) Math.ceil(hardness * 20.0D)));
        int progress = memory.getInt("EndlessMiningProgress") + 10;
        memory.putInt("EndlessMiningProgress", progress);
        level.destroyBlockProgress(enemy.getId(), obstruction,
                Math.min(9, (int) (progress * 10L / requiredTicks)));

        if (level.getGameTime() % 10L == 0L) {
            level.playSound(null, obstruction, state.getSoundType().getHitSound(),
                    net.minecraft.sounds.SoundSource.HOSTILE, 0.45F, 0.75F + enemy.getRandom().nextFloat() * 0.2F);
            level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(
                            net.minecraft.core.particles.ParticleTypes.BLOCK, state),
                    obstruction.getX() + 0.5D, obstruction.getY() + 0.5D, obstruction.getZ() + 0.5D,
                    4, 0.18D, 0.18D, 0.18D, 0.035D);
        }

        if (progress >= requiredTicks) {
            level.destroyBlockProgress(enemy.getId(), obstruction, -1);
            level.destroyBlock(obstruction, false, enemy);
            memory.remove("EndlessMiningX");
            memory.remove("EndlessMiningY");
            memory.remove("EndlessMiningZ");
            memory.remove("EndlessMiningProgress");
            enemy.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        }
        return true;
    }

    private static boolean isMineableObstruction(ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos) || level.getBlockEntity(pos) != null) return false;
        var state = level.getBlockState(pos);
        float hardness = state.getDestroySpeed(level, pos);
        return state.blocksMotion() && !state.isAir() && state.getFluidState().isEmpty()
                && hardness >= 0.0F && hardness <= 120.0F;
    }

    private static void clearMining(HollowEntity enemy, ServerLevel level) {
        var memory = enemy.getPersistentData();
        if (memory.contains("EndlessMiningX")) {
            BlockPos previous = new BlockPos(memory.getInt("EndlessMiningX"),
                    memory.getInt("EndlessMiningY"), memory.getInt("EndlessMiningZ"));
            level.destroyBlockProgress(enemy.getId(), previous, -1);
        }
        memory.remove("EndlessMiningX");
        memory.remove("EndlessMiningY");
        memory.remove("EndlessMiningZ");
        memory.remove("EndlessMiningProgress");
    }

    public static BlockPos coordinateSiege(SiegebreakerEntity leader, ServerLevel level, BlockPos core) {
        var memory = leader.getPersistentData();
        long now = level.getGameTime();
        BlockPos target = null;
        if (memory.getLong("EndlessSiegeTargetUntil") >= now) {
            BlockPos cached = new BlockPos(memory.getInt("EndlessSiegeTargetX"),
                    memory.getInt("EndlessSiegeTargetY"), memory.getInt("EndlessSiegeTargetZ"));
            if (isWeakPoint(level, cached)) target = cached;
        }
        if (target == null) {
            if (memory.getLong("EndlessNoWeakPointUntil") > now) return null;
            target = findWeakPoint(level, core);
            if (target == null) {
                memory.remove("EndlessSiegeTargetUntil");
                memory.putLong("EndlessNoWeakPointUntil", now + 60L);
                return null;
            }
            memory.remove("EndlessNoWeakPointUntil");
            for (SiegebreakerEntity ally : level.getEntitiesOfClass(
                    SiegebreakerEntity.class, new AABB(leader.blockPosition()).inflate(24.0D))) {
                ally.getPersistentData().putInt("EndlessSiegeTargetX", target.getX());
                ally.getPersistentData().putInt("EndlessSiegeTargetY", target.getY());
                ally.getPersistentData().putInt("EndlessSiegeTargetZ", target.getZ());
                ally.getPersistentData().putLong("EndlessSiegeTargetUntil", now + 160L);
            }
        }
        return target;
    }

    private static boolean isWeakPoint(ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return false;
        var state = level.getBlockState(pos);
        return state.is(ModBlocks.REINFORCED_WALL.get())
                || state.is(ModBlocks.MACHINE_GUN_TURRET.get())
                || state.is(ModBlocks.SNIPER_TURRET.get())
                || state.is(ModBlocks.CANNON_TURRET.get())
                || state.is(ModBlocks.SPIKE_TRAP.get())
                || state.is(ModBlocks.POWER_GENERATOR.get())
                || state.is(ModBlocks.ELECTRIC_FENCE.get())
                || state.is(ModBlocks.POWER_CABLE.get());
    }

    public static BlockPos findWeakPoint(ServerLevel level, BlockPos core) {
        BlockPos best = null;
        float bestScore = Float.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(core.offset(-10, -3, -10), core.offset(10, 3, 10))) {
            if (!level.hasChunkAt(pos) || pos.equals(core) || !isWeakPoint(level, pos)) continue;
            double distance = Math.sqrt(pos.distSqr(core));
            if (distance < 3.0D || distance > 10.0D) continue;
            float hardness = level.getBlockState(pos).getDestroySpeed(level, pos);
            if (hardness < 0.0F || hardness > 30.0F) continue;
            float score = hardness + (float) Math.abs(distance - 6.0D) * 0.12F;
            if (score < bestScore) {
                bestScore = score;
                best = pos.immutable();
            }
        }
        return best;
    }
}
