package dev.endlessnightmare.game;

import dev.endlessnightmare.registry.ModBlocks;
import dev.endlessnightmare.block.PowerGridComponentBlock;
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
    private static final int MAX_CABLE_LENGTH = 2048;
    private static final int MAX_CACHED_MACHINES = 8192;
    private static final long CACHE_TICKS = 10L;
    private static final Map<ServerLevel, Map<Long, CacheEntry>> CACHE = new WeakHashMap<>();

    private record GridSnapshot(Set<Long> generators, Set<Long> machines, int output, int demand) {}
    private record CacheEntry(GridSnapshot grid, long expiresAt) {}

    private PowerNetwork() {}

    public static void invalidate(ServerLevel level) {
        CACHE.remove(level);
    }

    private static boolean isGenerator(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).is(ModBlocks.POWER_GENERATOR.get())
                || level.getBlockState(pos).is(ModBlocks.ADVANCED_GENERATOR.get());
    }

    public static int getGeneratorOutputWatts(ServerLevel level, BlockPos generator) {
        if (level.getBlockState(generator).is(ModBlocks.ADVANCED_GENERATOR.get())) return 3000;
        return level.getBlockState(generator).is(ModBlocks.POWER_GENERATOR.get())
                ? GENERATOR_OUTPUT_WATTS : 0;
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

    /*
     * A machine or generator is part of a grid only when a cable directly
     * touches it. Merely standing beside a generator never creates a connection.
     */
    private static GridSnapshot discoverGrid(ServerLevel level, BlockPos origin) {
        Set<Long> cables = new HashSet<>();
        Set<Long> generators = new HashSet<>();
        Set<Long> machines = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();

        if (level.getBlockState(origin).is(ModBlocks.POWER_CABLE.get())) {
            cables.add(origin.asLong());
            queue.add(origin.immutable());
        } else {
            for (Direction direction : Direction.values()) {
                BlockPos adjacent = origin.relative(direction);
                if (level.hasChunkAt(adjacent)
                        && level.getBlockState(adjacent).is(ModBlocks.POWER_CABLE.get())
                        && cables.add(adjacent.asLong())) {
                    queue.addLast(adjacent.immutable());
                }
            }
        }

        int examined = 0;
        while (!queue.isEmpty() && examined++ < MAX_CABLE_LENGTH) {
            BlockPos cable = queue.removeFirst();
            for (Direction direction : Direction.values()) {
                BlockPos next = cable.relative(direction);
                if (!level.hasChunkAt(next)) continue;
                if (level.getBlockState(next).is(ModBlocks.POWER_CABLE.get())) {
                    if (cables.add(next.asLong())) queue.addLast(next.immutable());
                    continue;
                }
                if (isGenerator(level, next)) {
                    generators.add(next.asLong());
                } else if (getMachineDemandWatts(level, next) > 0) {
                    machines.add(next.asLong());
                } else if (level.getBlockState(next).getBlock() instanceof PowerGridComponentBlock component) {
                    PowerGridComponentBlock.Kind kind = component.kind();
                    if (kind == PowerGridComponentBlock.Kind.SWITCH
                            && !level.getBlockState(next).getValue(PowerGridComponentBlock.ENABLED)) continue;
                    if (kind == PowerGridComponentBlock.Kind.JUNCTION || kind == PowerGridComponentBlock.Kind.SWITCH) {
                        for (Direction branch : Direction.values()) {
                            BlockPos branchCable = next.relative(branch);
                            if (level.hasChunkAt(branchCable)
                                    && level.getBlockState(branchCable).is(ModBlocks.POWER_CABLE.get())
                                    && cables.add(branchCable.asLong())) queue.addLast(branchCable.immutable());
                        }
                    } else if (kind == PowerGridComponentBlock.Kind.TRANSFORMER) {
                        Direction connectedSide = direction.getOpposite();
                        Direction output = level.getBlockState(next).getValue(PowerGridComponentBlock.FACING);
                        if (connectedSide == output || connectedSide == output.getOpposite()) {
                            for (Direction side : new Direction[]{output, output.getOpposite()}) {
                                BlockPos branchCable = next.relative(side);
                                if (level.hasChunkAt(branchCable)
                                        && level.getBlockState(branchCable).is(ModBlocks.POWER_CABLE.get())
                                        && cables.add(branchCable.asLong())) queue.addLast(branchCable.immutable());
                            }
                        }
                    }
            }
        }

        int output = 0;
        for (long packed : generators) {
            output = (int) Math.min(Integer.MAX_VALUE,
                    (long) output + getGeneratorOutputWatts(level, BlockPos.of(packed)));
        }
        int demand = 0;
        for (long packed : machines) {
            demand = (int) Math.min(Integer.MAX_VALUE,
                    (long) demand + getMachineDemandWatts(level, BlockPos.of(packed)));
        }
        return new GridSnapshot(Set.copyOf(generators), Set.copyOf(machines), output, demand);
    }

    private static GridSnapshot gridFor(ServerLevel level, BlockPos component) {
        Map<Long, CacheEntry> entries = CACHE.computeIfAbsent(level, ignored -> new HashMap<>());
        long now = level.getGameTime();
        long key = component.asLong();
        CacheEntry cached = entries.get(key);
        if (cached != null && now < cached.expiresAt()) return cached.grid();
        GridSnapshot grid = discoverGrid(level, component);
        if (entries.size() >= MAX_CACHED_MACHINES) entries.clear();
        entries.put(key, new CacheEntry(grid, now + CACHE_TICKS));
        return grid;
    }

    public static BlockPos findGenerator(ServerLevel level, BlockPos machine) {
        return gridFor(level, machine).generators().stream()
                .findFirst().map(BlockPos::of).orElse(null);
    }

    public static int getGeneratorDemandWatts(ServerLevel level, BlockPos generator) {
        return gridFor(level, generator).demand();
    }

    public static int getGeneratorSuppliedWatts(ServerLevel level, BlockPos generator) {
        GridSnapshot grid = gridFor(level, generator);
        return Math.min(grid.output(), grid.demand());
    }

    public static int getAvailableWatts(ServerLevel level, BlockPos component) {
        GridSnapshot grid = gridFor(level, component);
        return Math.max(0, grid.output() - grid.demand());
    }

    public static double getMachineSpeedMultiplier(ServerLevel level, BlockPos machine) {
        int demand = getMachineDemandWatts(level, machine);
        if (demand <= 0) return 0.0D;
        GridSnapshot grid = gridFor(level, machine);
        if (grid.output() <= 0 || grid.demand() <= 0
                || !grid.machines().contains(machine.asLong())) return 0.0D;
        return Math.max(0.0D, Math.min(1.50D, (double) grid.output() / grid.demand()));
    }

    public static int getResearchStationWatts(ServerLevel level, BlockPos station) {
        if (!level.getBlockState(station).is(ModBlocks.RESEARCH_STATION.get())) return 0;
        GridSnapshot grid = gridFor(level, station);
        if (grid.output() <= 0 || grid.demand() <= 0
                || !grid.machines().contains(station.asLong())) return 0;
        // Research output deliberately has no ordinary-machine 1.5x cap.
        double suppliedShare = (double) getMachineDemandWatts(level, station)
                * ((double) grid.output() / grid.demand());
        return (int) Math.min(Integer.MAX_VALUE, Math.floor(suppliedShare));
    }

    public static int getMachineReceivedWatts(ServerLevel level, BlockPos machine) {
        return (int) Math.round(getMachineDemandWatts(level, machine)
                * getMachineSpeedMultiplier(level, machine));
    }

    public static boolean consume(ServerLevel level, BlockPos machine, int ignoredLegacyAmount) {
        return getMachineSpeedMultiplier(level, machine) > 0.0D;
    }

    public static int charge(ServerLevel level, BlockPos machine) {
        return getMachineReceivedWatts(level, machine);
    }
}
