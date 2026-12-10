package dev.endlessnightmare.game;

import dev.endlessnightmare.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

public final class PowerNetwork {
    public static final int GENERATOR_OUTPUT_WATTS = 1200;
    private static final int MAX_CACHED_DEFENSES = 8192;
    private static final int MAX_CABLE_LENGTH = 2048;
    private static final long NEGATIVE_CACHE_TICKS = 100L;
    private static final Map<ServerLevel, Map<Long, CacheEntry>> CACHE = new WeakHashMap<>();

    private record CacheEntry(BlockPos generator, long expiresAt) {}
    private record GridLoad(int demand, int machines) {}
    private record GridLoadCache(GridLoad load, long expiresAt) {}
    private static final Map<ServerLevel, Map<Long, GridLoadCache>> LOAD_CACHE = new WeakHashMap<>();

    private PowerNetwork() {}

    private static boolean isGenerator(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).is(ModBlocks.POWER_GENERATOR.get())
                || level.getBlockState(pos).is(ModBlocks.ADVANCED_GENERATOR.get());
    }

    public static void invalidate(ServerLevel level) {
        CACHE.remove(level);
        LOAD_CACHE.remove(level);
    }

    public static BlockPos findGenerator(ServerLevel level, BlockPos machine) {
        Map<Long, CacheEntry> entries = CACHE.computeIfAbsent(level, ignored -> new HashMap<>());
        long key = machine.asLong();
        long now = level.getGameTime();
        CacheEntry cached = entries.get(key);
        if (cached != null) {
            if (cached.generator() == null && now < cached.expiresAt()) return null;
            if (cached.generator() != null && level.hasChunkAt(cached.generator())
                    && isGenerator(level, cached.generator())) {
                return cached.generator();
            }
            entries.remove(key);
        }

        BlockPos generator = findNearbyGenerator(level, machine);
        if (generator == null) generator = findCableGenerator(level, machine);
        if (entries.size() >= MAX_CACHED_DEFENSES) entries.clear();
        entries.put(key, new CacheEntry(generator == null ? null : generator.immutable(),
                generator == null ? now + NEGATIVE_CACHE_TICKS : Long.MAX_VALUE));
        return generator;
    }

    private static BlockPos findNearbyGenerator(ServerLevel level, BlockPos machine) {
        for (BlockPos pos : BlockPos.betweenClosed(machine.offset(-8, -8, -8), machine.offset(8, 8, 8))) {
            if (pos.distSqr(machine) <= 64.0D && level.hasChunkAt(pos)
                    && isGenerator(level, pos)) return pos.immutable();
        }
        return null;
    }

    private static BlockPos findCableGenerator(ServerLevel level, BlockPos machine) {
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        Set<Long> visited = new HashSet<>();
        for (Direction direction : Direction.values()) {
            BlockPos cable = machine.relative(direction);
            if (level.hasChunkAt(cable) && level.getBlockState(cable).is(ModBlocks.POWER_CABLE.get())
                    && visited.add(cable.asLong())) queue.addLast(cable.immutable());
        }
        int examined = 0;
        while (!queue.isEmpty() && examined++ < MAX_CABLE_LENGTH) {
            BlockPos cable = queue.removeFirst();
            for (Direction direction : Direction.values()) {
                BlockPos next = cable.relative(direction);
                if (!level.hasChunkAt(next)) continue;
                if (isGenerator(level, next)) return next.immutable();
                if (level.getBlockState(next).is(ModBlocks.POWER_CABLE.get()) && visited.add(next.asLong())) {
                    queue.addLast(next.immutable());
                }
            }
        }
        return null;
    }

    public static int getMachineDemandWatts(ServerLevel level, BlockPos pos) {
        Block block = level.getBlockState(pos).getBlock();
        if (block == ModBlocks.MACHINE_GUN_TURRET.get()) return 250;
        if (block == ModBlocks.HEAVY_TURRET.get()) return 650;
        if (block == ModBlocks.SNIPER_TURRET.get()) return 400;
        if (block == ModBlocks.CANNON_TURRET.get()) return 350;
        if (block == ModBlocks.ELECTRIC_FENCE.get()) return 150;
        if (block == ModBlocks.SPIKE_TRAP.get()) return 100;
        if (block == ModBlocks.RESEARCH_STATION.get()) return 1000;
        return 0;
    }

    private static GridLoad getGridLoad(ServerLevel level, BlockPos generator) {
        Set<Long> machines = new HashSet<>();
        for (BlockPos nearby : BlockPos.betweenClosed(generator.offset(-8, -8, -8), generator.offset(8, 8, 8))) {
            if (nearby.distSqr(generator) <= 64.0D && level.hasChunkAt(nearby)
                    && getMachineDemandWatts(level, nearby) > 0) machines.add(nearby.asLong());
        }
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        Set<Long> visitedCables = new HashSet<>();
        for (Direction direction : Direction.values()) {
            BlockPos adjacent = generator.relative(direction);
            if (!level.hasChunkAt(adjacent)) continue;
            if (level.getBlockState(adjacent).is(ModBlocks.POWER_CABLE.get())
                    && visitedCables.add(adjacent.asLong())) queue.addLast(adjacent.immutable());
            else if (getMachineDemandWatts(level, adjacent) > 0) machines.add(adjacent.asLong());
        }

        int examined = 0;
        while (!queue.isEmpty() && examined++ < MAX_CABLE_LENGTH) {
            BlockPos cable = queue.removeFirst();
            for (Direction direction : Direction.values()) {
                BlockPos next = cable.relative(direction);
                if (!level.hasChunkAt(next)) continue;
                if (level.getBlockState(next).is(ModBlocks.POWER_CABLE.get())) {
                    if (visitedCables.add(next.asLong())) queue.addLast(next.immutable());
                } else if (!next.equals(generator) && getMachineDemandWatts(level, next) > 0) {
                    machines.add(next.asLong());
                }
            }
        }

        int demand = 0;
        for (long packed : machines) demand += getMachineDemandWatts(level, BlockPos.of(packed));
        return new GridLoad(demand, machines.size());
    }

    public static int getGeneratorOutputWatts(ServerLevel level, BlockPos generator) {
        if (level.getBlockState(generator).is(ModBlocks.ADVANCED_GENERATOR.get())) return 3000;
        return level.getBlockState(generator).is(ModBlocks.POWER_GENERATOR.get()) ? GENERATOR_OUTPUT_WATTS : 0;
    }

    public static int getGeneratorDemandWatts(ServerLevel level, BlockPos generator) {
        Map<Long, GridLoadCache> entries = LOAD_CACHE.computeIfAbsent(level, ignored -> new HashMap<>());
        long key = generator.asLong();
        long now = level.getGameTime();
        GridLoadCache cached = entries.get(key);
        if (cached != null && now < cached.expiresAt()) return cached.load().demand();
        GridLoad load = getGridLoad(level, generator);
        if (entries.size() >= 2048) entries.clear();
        entries.put(key, new GridLoadCache(load, now + 10L));
        return load.demand();
    }

    public static int getGeneratorSuppliedWatts(ServerLevel level, BlockPos generator) {
        int output = getGeneratorOutputWatts(level, generator);
        int demand = getGeneratorDemandWatts(level, generator);
        if (output <= 0 || demand <= 0) return 0;
        return Math.min(output, (int) Math.round(demand * Math.min(1.50D, (double) output / demand)));
    }

    public static int getAvailableWatts(ServerLevel level, BlockPos generator) {
        return Math.max(0, getGeneratorOutputWatts(level, generator)
                - getGeneratorSuppliedWatts(level, generator));
    }

    public static double getMachineSpeedMultiplier(ServerLevel level, BlockPos machine) {
        BlockPos generator = findGenerator(level, machine);
        if (generator == null) return 0.0D;
        int demand = getMachineDemandWatts(level, machine);
        if (demand <= 0) return 0.0D;
        int gridDemand = getGeneratorDemandWatts(level, generator);
        if (gridDemand <= 0) return 0.0D;
        double multiplier = (double) getGeneratorOutputWatts(level, generator) / gridDemand;
        return Math.max(0.0D, Math.min(1.50D, multiplier));
    }

    public static int getResearchStationWatts(ServerLevel level, BlockPos station) {
        if (!level.getBlockState(station).is(ModBlocks.RESEARCH_STATION.get())) return 0;
        BlockPos generator = findGenerator(level, station);
        if (generator == null) return 0;
        int demand = getGeneratorDemandWatts(level, generator);
        if (demand <= 0) return 0;
        return (int) Math.floor(getMachineDemandWatts(level, station)
                * ((double) getGeneratorOutputWatts(level, generator) / demand));
    }

    public static int getMachineReceivedWatts(ServerLevel level, BlockPos machine) {
        int demand = getMachineDemandWatts(level, machine);
        return (int) Math.round(demand * getMachineSpeedMultiplier(level, machine));
    }

    public static boolean consume(ServerLevel level, BlockPos machine, int ignoredLegacyAmount) {
        return getMachineSpeedMultiplier(level, machine) > 0.0D;
    }

    public static int charge(ServerLevel level, BlockPos machine) {
        return getMachineReceivedWatts(level, machine);
    }
}
