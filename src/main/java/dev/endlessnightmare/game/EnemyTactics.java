package dev.endlessnightmare.game;

import dev.endlessnightmare.entity.HollowEntity;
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
        }
    }

    public static boolean investigateNoise(HollowEntity enemy, ServerLevel level) {
        var memory = enemy.getPersistentData();
        long until = memory.getLong("EndlessNoiseUntil");
        if (until < level.getGameTime()) {
            return false;
        }
        BlockPos noise = new BlockPos(memory.getInt("EndlessNoiseX"), memory.getInt("EndlessNoiseY"), memory.getInt("EndlessNoiseZ"));
        if (enemy.blockPosition().distSqr(noise) <= 4.0D) {
            memory.remove("EndlessNoiseUntil");
            return false;
        }
        enemy.getNavigation().moveTo(noise.getX() + 0.5D, noise.getY(), noise.getZ() + 0.5D, 1.05D);
        return true;
    }

    public static BlockPos findWeakPoint(ServerLevel level, BlockPos core) {
        BlockPos best = null;
        float bestScore = Float.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(core.offset(-10, -3, -10), core.offset(10, 3, 10))) {
            if (!level.hasChunkAt(pos) || pos.equals(core)) {
                continue;
            }
            var state = level.getBlockState(pos);
            if (state.isAir() || state.hasBlockEntity()
                    || !(state.is(ModBlocks.REINFORCED_WALL.get())
                    || state.is(ModBlocks.MACHINE_GUN_TURRET.get())
                    || state.is(ModBlocks.SNIPER_TURRET.get())
                    || state.is(ModBlocks.CANNON_TURRET.get())
                    || state.is(ModBlocks.SPIKE_TRAP.get()))) {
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
