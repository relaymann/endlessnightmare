package dev.endlessnightmare.game;

import dev.endlessnightmare.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

public final class PowerNetwork {
    private PowerNetwork() {
    }

    public static BlockPos findGenerator(ServerLevel level, BlockPos defense) {
        for (BlockPos pos : BlockPos.betweenClosed(
                defense.offset(-8, -8, -8), defense.offset(8, 8, 8))) {
            if (level.hasChunkAt(pos) && level.getBlockState(pos).is(ModBlocks.POWER_GENERATOR.get())
                    && pos.distSqr(defense) <= 64.0D) {
                return pos.immutable();
            }
        }

        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        Set<Long> visited = new HashSet<>();
        for (Direction direction : Direction.values()) {
            BlockPos cable = defense.relative(direction);
            if (level.hasChunkAt(cable) && level.getBlockState(cable).is(ModBlocks.POWER_CABLE.get())
                    && visited.add(cable.asLong())) {
                queue.add(cable.immutable());
            }
        }

        int examined = 0;
        while (!queue.isEmpty() && examined++ < 128) {
            BlockPos cable = queue.removeFirst();
            for (Direction direction : Direction.values()) {
                BlockPos next = cable.relative(direction);
                if (!level.hasChunkAt(next)) {
                    continue;
                }
                if (level.getBlockState(next).is(ModBlocks.POWER_GENERATOR.get())) {
                    return next;
                }
                if (level.getBlockState(next).is(ModBlocks.POWER_CABLE.get())
                        && visited.add(next.asLong())) {
                    queue.addLast(next.immutable());
                }
            }
        }
        return null;
    }

    public static boolean consume(ServerLevel level, BlockPos defense, int amount) {
        BlockPos generator = findGenerator(level, defense);
        return generator != null && PowerGridData.get(level).consume(generator.asLong(), amount);
    }

    public static int charge(ServerLevel level, BlockPos defense) {
        BlockPos generator = findGenerator(level, defense);
        return generator == null ? 0 : PowerGridData.get(level).getCharge(generator.asLong());
    }
}
