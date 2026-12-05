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
        memory.putLong("EndlessLastSeenUntil", level.getGameTime() + 200L);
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
        if (!level.hasChunkAt(lastSeen)) {
            memory.remove("EndlessLastSeenUntil");
            return false;
        }
        if (enemy.blockPosition().distSqr(lastSeen) <= 4.0D) {
            memory.remove("EndlessLastSeenUntil");
            memory.remove("EndlessSearchPathX");
            memory.remove("EndlessSearchPathY");
            memory.remove("EndlessSearchPathZ");
            return false;
        }
        boolean changed = !memory.contains("EndlessSearchPathX")
                || memory.getInt("EndlessSearchPathX") != lastSeen.getX()
                || memory.getInt("EndlessSearchPathY") != lastSeen.getY()
                || memory.getInt("EndlessSearchPathZ") != lastSeen.getZ();
        if (changed || enemy.getNavigation().isDone()) {
            if (!enemy.getNavigation().moveTo(lastSeen.getX() + 0.5D, lastSeen.getY(),
                    lastSeen.getZ() + 0.5D, 1.0D)) {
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
        if (enemy.blockPosition().distSqr(noise) <= 4.0D) {
            memory.remove("EndlessNoiseUntil");
            memory.remove("EndlessRouteUntil");
            memory.remove("EndlessPathX");
            memory.remove("EndlessPathY");
            memory.remove("EndlessPathZ");
            return false;
        }
        boolean destinationChanged = !memory.contains("EndlessPathX")
                || memory.getInt("EndlessPathX") != noise.getX()
                || memory.getInt("EndlessPathY") != noise.getY()
                || memory.getInt("EndlessPathZ") != noise.getZ();
        if (destinationChanged || enemy.getNavigation().isDone()) {
            if (!enemy.getNavigation().moveTo(noise.getX() + 0.5D, noise.getY() + 0.5D, noise.getZ() + 0.5D, 1.05D)) {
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
