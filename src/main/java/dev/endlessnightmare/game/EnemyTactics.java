package dev.endlessnightmare.game;

import dev.endlessnightmare.entity.HollowEntity;
import dev.endlessnightmare.entity.SiegebreakerEntity;
import dev.endlessnightmare.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.phys.AABB;

public final class EnemyTactics {
    private EnemyTactics() {
    }

    public static void reportNoise(ServerLevel level, BlockPos pos, double radius) {
        AABB area = new AABB(pos).inflate(radius);
        for (HollowEntity enemy : level.getEntitiesOfClass(HollowEntity.class, area)) {
            enemy.getPersistentData().putInt("EndlessNoiseX", pos.getX());
            enemy.getPersistentData().putInt("EndlessNoiseY", pos.getY());
            enemy.getPersistentData().putInt("EndlessNoiseZ", pos.getZ());
            enemy.getPersistentData().putLong("EndlessNoiseUntil", level.getGameTime() + 160L);
            enemy.getPersistentData().putInt("EndlessRouteX", pos.getX());
            enemy.getPersistentData().putInt("EndlessRouteY", pos.getY());
            enemy.getPersistentData().putInt("EndlessRouteZ", pos.getZ());
            enemy.getPersistentData().putLong("EndlessRouteUntil", level.getGameTime() + 600L);
        }
    }

    public static boolean investigateNoise(HollowEntity enemy, ServerLevel level) {
        var memory = enemy.getPersistentData();
        long until = memory.getLong("EndlessNoiseUntil");
        BlockPos noise;
        if (until >= level.getGameTime()) {
            noise = new BlockPos(memory.getInt("EndlessNoiseX"), memory.getInt("EndlessNoiseY"), memory.getInt("EndlessNoiseZ"));
        } else if (memory.getLong("EndlessRouteUntil") >= level.getGameTime()) {
            noise = new BlockPos(memory.getInt("EndlessRouteX"), memory.getInt("EndlessRouteY"), memory.getInt("EndlessRouteZ"));
        } else {
            return false;
        }
        if (enemy.blockPosition().distSqr(noise) <= 4.0D) {
            memory.remove("EndlessNoiseUntil");
            return false;
        }
        enemy.getNavigation().moveTo(noise.getX() + 0.5D, noise.getY(), noise.getZ() + 0.5D, 1.05D);
        return true;
    }

    public static BlockPos coordinateSiege(SiegebreakerEntity leader, ServerLevel level, BlockPos core) {
        var memory = leader.getPersistentData();
        BlockPos target;
        if (memory.getLong("EndlessSiegeTargetUntil") >= level.getGameTime()) {
            target = new BlockPos(memory.getInt("EndlessSiegeTargetX"),
                    memory.getInt("EndlessSiegeTargetY"), memory.getInt("EndlessSiegeTargetZ"));
        } else {
            target = findWeakPoint(level, core);
            if (target == null) {
                return null;
            }
            for (SiegebreakerEntity ally : level.getEntitiesOfClass(
                    SiegebreakerEntity.class, new AABB(leader.blockPosition()).inflate(24.0D))) {
                ally.getPersistentData().putInt("EndlessSiegeTargetX", target.getX());
                ally.getPersistentData().putInt("EndlessSiegeTargetY", target.getY());
                ally.getPersistentData().putInt("EndlessSiegeTargetZ", target.getZ());
                ally.getPersistentData().putLong("EndlessSiegeTargetUntil", level.getGameTime() + 160L);
            }
        }
        return target;
    }

    public static BlockPos findWeakPoint(ServerLevel level, BlockPos core) {
        BlockPos best = null;
        float bestScore = Float.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(core.offset(-10, -3, -10), core.offset(10, 3, 10))) {
            if (!level.hasChunkAt(pos) || pos.equals(core)) {
                continue;
            }
            var state = level.getBlockState(pos);
            if (state.isAir()
                    || !(state.is(ModBlocks.REINFORCED_WALL.get())
                    || state.is(ModBlocks.MACHINE_GUN_TURRET.get())
                    || state.is(ModBlocks.SNIPER_TURRET.get())
                    || state.is(ModBlocks.CANNON_TURRET.get())
                    || state.is(ModBlocks.SPIKE_TRAP.get())
                    || state.is(ModBlocks.POWER_GENERATOR.get())
                    || state.is(ModBlocks.ELECTRIC_FENCE.get())
                    || state.is(ModBlocks.POWER_CABLE.get()))) {
                continue;
            }
            double distance = Math.sqrt(pos.distSqr(core));
            if (distance < 3.0D || distance > 10.0D) {
                continue;
            }
            float hardness = state.getDestroySpeed(level, pos);
            if (hardness < 0.0F || hardness > 30.0F) {
                continue;
            }
            float score = hardness + (float) Math.abs(distance - 6.0D) * 0.12F;
            if (score < bestScore) {
                bestScore = score;
                best = pos.immutable();
            }
        }
        return best;
    }
}
