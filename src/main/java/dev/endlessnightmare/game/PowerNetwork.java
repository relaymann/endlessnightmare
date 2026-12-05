
package dev.endlessnightmare.game;

import dev.endlessnightmare.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

public final class PowerNetwork {
    private record CacheEntry(BlockPos generator, long expiresAt) {
    }

    private static final Map<ServerLevel, Map<Long, CacheEntry>> CACHE = new WeakHashMap<>();
    private static final int MAX_CACHED_DEFENSES = 8192;
    private static final int MAX_CABLE_LENGTH = 128;
    private static final long NEGATIVE_CACHE_TICKS = 100L;

    private PowerNetwork() {
    }

    public static void invalidate(ServerLevel level) {
        CACHE.remove(level);
    }

    public static BlockPos findGenerator(ServerLevel level, BlockPos defense) {
        Map<Long, CacheEntry> entries = CACHE.computeIfAbsent(level, ignored -> new HashMap<>());
        long key = defense.asLong();
        long now = level.getGameTime();
        CacheEntry cached = entries.get(key);
        if (cached != null) {
            if (cached.generator() == null) {
                if (now < cached.expiresAt()) return null;
            } else if (level.hasChunkAt(cached.generator())
                    && level.getBlockState(cached.generator()).is(ModBlocks.POWER_GENERATOR.get())) {
                return cached.generator();
            }
            entries.remove(key);
        }

        BlockPos generator = findNearbyGenerator(level, defense);
        if (generator == null) generator = findCableGenerator(level, defense);
        if (entries.size() >= MAX_CACHED_DEFENSES) entries.clear();
        entries.put(key, new CacheEntry(generator == null ? null : generator.immutable(),
                generator == null ? now + NEGATIVE_CACHE_TICKS : Long.MAX_VALUE));
        return generator;
    }

    private static BlockPos findNearbyGenerator(ServerLevel level, BlockPos defense) {
        for (BlockPos pos : BlockPos.betweenClosed(
                defense.offset(-8, -8, -8), defense.offset(8, 8, 8))) {
            if (pos.distSqr(defense) <= 64.0D && level.hasChunkAt(pos)
                    && level.getBlockState(pos).is(ModBlocks.POWER_GENERATOR.get())) {
                return pos.immutable();
            }
        }
        return null;
    }

    private static BlockPos findCableGenerator(ServerLevel level, BlockPos defense) {
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        Set<Long> visited = new HashSet<>();
        for (Direction direction : Direction.values()) {
            BlockPos cable = defense.relative(direction);
            if (level.hasChunkAt(cable) && level.getBlockState(cable).is(ModBlocks.POWER_CABLE.get())
                    && visited.add(cable.asLong())) {
                queue.addLast(cable.immutable());
            }
        }

        int examined = 0;
        while (!queue.isEmpty() && examined < MAX_CABLE_LENGTH) {
            BlockPos cable = queue.removeFirst();
            examined++;
            for (Direction direction : Direction.values()) {
                BlockPos next = cable.relative(direction);
                if (!level.hasChunkAt(next)) continue;
                if (level.getBlockState(next).is(ModBlocks.POWER_GENERATOR.get())) return next.immutable();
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
        if (generator == null || !PowerGridData.get(level).consume(level, generator.asLong(), amount)) {
            return false;
        }
        level.scheduleTick(generator, ModBlocks.POWER_GENERATOR.get(), 20);
        return true;
    }

    public static int charge(ServerLevel level, BlockPos defense) {
        BlockPos generator = findGenerator(level, defense);
        return generator == null ? 0 : PowerGridData.get(level).getCharge(level, generator.asLong());
    }
}
