package dev.endlessnightmare.game;

import dev.endlessnightmare.block.PowerGridComponentBlock;
import dev.endlessnightmare.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

public final class PowerNetwork {
    public static final int GENERATOR_OUTPUT_WATTS = 1200;
    private static final int MAX_CABLE_LENGTH = 2048;
    private static final int MAX_CACHED_MACHINES = 8192;
    private static final long CACHE_TICKS = 10L;
    private static final Map<ServerLevel, Map<Long, CacheEntry>> CACHE = new WeakHashMap<>();
    private static final Map<ServerLevel, Map<Long, Long>> ENERGY_TICKS = new WeakHashMap<>();
    private static final Map<ServerLevel, Map<Long, Integer>> STORAGE_OUTPUT = new WeakHashMap<>();
    private static final Map<ServerLevel, Map<Long, Long>> DIESEL_LAST_BURN = new WeakHashMap<>();
    private record GridSnapshot(Set<Long> generators, Set<Long> machines, Set<Long> storage,
                                Set<Long> dieselBackups, Set<Long> electricBackups,
                                int output, int demand, long key) {}
    private record CacheEntry(GridSnapshot grid, long expiresAt) {}

    private PowerNetwork() {}

    public static void invalidate(ServerLevel level) {
        CACHE.remove(level);
        ENERGY_TICKS.remove(level);
        STORAGE_OUTPUT.remove(level);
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

    private static GridSnapshot discoverGrid(ServerLevel level, BlockPos origin) {
        Set<Long> cables = new HashSet<>();
        Set<Long> generators = new HashSet<>();
        Set<Long> machines = new HashSet<>();
        Set<Long> storage = new HashSet<>();
        Set<Long> diesel = new HashSet<>();
        Set<Long> electric = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();

        if (level.getBlockState(origin).is(ModBlocks.POWER_CABLE.get())) {
            cables.add(origin.asLong());
            queue.add(origin.immutable());
        } else {
            for (Direction direction : Direction.values()) {
                BlockPos adjacent = origin.relative(direction);
                if (level.hasChunkAt(adjacent)
                        && level.getBlockState(adjacent).is(ModBlocks.POWER_CABLE.get())
                        && cables.add(adjacent.asLong())) queue.addLast(adjacent.immutable());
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
                    continue;
                }
                if (getMachineDemandWatts(level, next) > 0) {
                    machines.add(next.asLong());
                    continue;
                }
                if (!(level.getBlockState(next).getBlock() instanceof PowerGridComponentBlock component)) continue;
                PowerGridComponentBlock.Kind kind = component.kind();
                BlockStateCheck:
                {
                    if (kind == PowerGridComponentBlock.Kind.SWITCH
                            && !level.getBlockState(next).getValue(PowerGridComponentBlock.ENABLED)) break BlockStateCheck;
                    if (kind == PowerGridComponentBlock.Kind.BATTERY
                            || kind == PowerGridComponentBlock.Kind.LARGE_BATTERY
                            || kind == PowerGridComponentBlock.Kind.CAPACITOR) storage.add(next.asLong());
                    if (kind == PowerGridComponentBlock.Kind.DIESEL_BACKUP) diesel.add(next.asLong());
                    if (kind == PowerGridComponentBlock.Kind.ELECTRIC_BACKUP) electric.add(next.asLong());

                    if (kind == PowerGridComponentBlock.Kind.TRANSFORMER) {
                        Direction input = level.getBlockState(next).getValue(PowerGridComponentBlock.FACING).getOpposite();
                        Direction connectedSide = direction.getOpposite();
                        if (connectedSide != input && connectedSide != input.getOpposite()) break BlockStateCheck;
                        for (Direction side : new Direction[]{input, input.getOpposite()}) {
                            BlockPos branchCable = next.relative(side);
                            if (level.hasChunkAt(branchCable)
                                    && level.getBlockState(branchCable).is(ModBlocks.POWER_CABLE.get())
                                    && cables.add(branchCable.asLong())) queue.addLast(branchCable.immutable());
                        }
                    } else {
                        for (Direction branch : Direction.values()) {
                            BlockPos branchCable = next.relative(branch);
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
        long key = cables.stream().min(Long::compare).orElse(origin.asLong());
        return new GridSnapshot(Set.copyOf(generators), Set.copyOf(machines), Set.copyOf(storage),
                Set.copyOf(diesel), Set.copyOf(electric), output, demand, key);
    }

    private static GridSnapshot gridFor(ServerLevel level, BlockPos component) {
        Map<Long, CacheEntry> entries = CACHE.computeIfAbsent(level, ignored -> new HashMap<>());
        long now = level.getGameTime();
        CacheEntry cached = entries.get(component.asLong());
        if (cached != null && now < cached.expiresAt()) return cached.grid();
        GridSnapshot grid = discoverGrid(level, component);
        if (entries.size() >= MAX_CACHED_MACHINES) entries.clear();
        entries.put(component.asLong(), new CacheEntry(grid, now + CACHE_TICKS));
        return grid;
    }

    private static int batteryCapacity(PowerGridComponentBlock.Kind kind) {
        return switch (kind) {
            case BATTERY -> 12000;
            case LARGE_BATTERY -> 60000;
            case CAPACITOR -> 3000;
            case ELECTRIC_BACKUP -> 120000;
            default -> 0;
        };
    }

    private static int chargeRate(PowerGridComponentBlock.Kind kind) {
        return switch (kind) {
            case BATTERY -> 500;
            case LARGE_BATTERY -> 1500;
            case CAPACITOR -> 2500;
            case ELECTRIC_BACKUP -> 1000;
            default -> 0;
        };
    }

    private static int dischargeRate(PowerGridComponentBlock.Kind kind) {
        return switch (kind) {
            case BATTERY -> 500;
            case LARGE_BATTERY -> 1500;
            case CAPACITOR -> 2500;
            case ELECTRIC_BACKUP -> 2500;
            default -> 0;
        };
    }

    private static void updateGridEnergy(ServerLevel level, GridSnapshot grid) {
        long now = level.getGameTime();
        Map<Long, Long> ticks = ENERGY_TICKS.computeIfAbsent(level, ignored -> new HashMap<>());
        if (ticks.getOrDefault(grid.key(), Long.MIN_VALUE) == now) return;
        ticks.put(grid.key(), now);

        PowerGridData data = PowerGridData.get(level);
        int surplus = Math.max(0, grid.output() - grid.demand());
        int deficit = Math.max(0, grid.demand() - grid.output());
        int delivered = 0;
        List<Long> stores = new ArrayList<>(grid.storage());
        stores.sort(Comparator.comparingInt(pos -> {
            var block = level.getBlockState(BlockPos.of(pos)).getBlock();
            if (block instanceof PowerGridComponentBlock component) return component.kind().ordinal();
            return Integer.MAX_VALUE;
        }));

        for (long packed : stores) {
            if (!level.hasChunkAt(BlockPos.of(packed))) continue;
            var block = level.getBlockState(BlockPos.of(packed)).getBlock();
            if (!(block instanceof PowerGridComponentBlock component)) continue;
            PowerGridComponentBlock.Kind kind = component.kind();
            int current = data.getCharge(level, packed);
            int capacity = batteryCapacity(kind);
            if (surplus > 0) {
                int added = Math.min(Math.min(surplus, chargeRate(kind)), capacity - current);
                if (added > 0) {
                    data.setCharge(level, packed, current + added);
                    surplus -= added;
                }
            } else if (deficit > 0) {
                int used = Math.min(Math.min(deficit, dischargeRate(kind)), current);
                if (used > 0) {
                    data.setCharge(level, packed, current - used);
                    deficit -= used;
                    delivered += used;
                }
            }
        }

        List<Long> electricUnits = new ArrayList<>(grid.electricBackups());
        electricUnits.sort(Long::compare);
        for (long packed : electricUnits) {
            if (!level.hasChunkAt(BlockPos.of(packed))) continue;
            int current = data.getCharge(level, packed);
            if (surplus > 0) {
                int added = Math.min(Math.min(surplus, 1000), 120000 - current);
                if (added > 0) { data.setCharge(level, packed, current + added); surplus -= added; }
            } else if (deficit > 0) {
                int used = Math.min(Math.min(deficit, 2500), current);
                if (used > 0) { data.setCharge(level, packed, current - used); deficit -= used; delivered += used; }
            }
        }

        int dieselOutput = 0;
        if (deficit > 0) {
            List<Long> dieselUnits = new ArrayList<>(grid.dieselBackups());
            dieselUnits.sort(Long::compare);
            for (long packed : dieselUnits) {
                if (!level.hasChunkAt(BlockPos.of(packed)) || data.getDieselFuel(level, packed) <= 0) continue;
                int supplied = Math.min(2000, deficit);
                dieselOutput += supplied;
                deficit -= supplied;
                Map<Long, Long> lastBurns = DIESEL_LAST_BURN.computeIfAbsent(level, ignored -> new HashMap<>());
                Long lastBurn = lastBurns.get(packed);
                if (lastBurn == null) {
                    lastBurns.put(packed, now);
                } else if (now - lastBurn >= 1200L && data.consumeDieselFuel(level, packed)) {
                    lastBurns.put(packed, now);
                }
                if (deficit <= 0) break;
            }
        }
        STORAGE_OUTPUT.computeIfAbsent(level, ignored -> new HashMap<>())
                .put(grid.key(), delivered + dieselOutput);
    }

    private static int effectiveOutput(ServerLevel level, GridSnapshot grid) {
        updateGridEnergy(level, grid);
        return (int) Math.min(Integer.MAX_VALUE, (long) grid.output()
                + STORAGE_OUTPUT.getOrDefault(level, Map.of()).getOrDefault(grid.key(), 0));
    }

    public static void tickGrid(ServerLevel level, BlockPos component) {
        updateGridEnergy(level, gridFor(level, component));
    }

    public static BlockPos findGenerator(ServerLevel level, BlockPos machine) {
        return gridFor(level, machine).generators().stream().findFirst().map(BlockPos::of).orElse(null);
    }

    public static int getGeneratorDemandWatts(ServerLevel level, BlockPos generator) {
        return gridFor(level, generator).demand();
    }

    public static int getGeneratorSuppliedWatts(ServerLevel level, BlockPos generator) {
        GridSnapshot grid = gridFor(level, generator);
        return Math.min(effectiveOutput(level, grid), grid.demand());
    }

    public static int getAvailableWatts(ServerLevel level, BlockPos component) {
        GridSnapshot grid = gridFor(level, component);
        return Math.max(0, effectiveOutput(level, grid) - grid.demand());
    }

    public static double getMachineSpeedMultiplier(ServerLevel level, BlockPos machine) {
        int demand = getMachineDemandWatts(level, machine);
        if (demand <= 0) return 0.0D;
        GridSnapshot grid = gridFor(level, machine);
        int output = effectiveOutput(level, grid);
        if (output <= 0 || grid.demand() <= 0 || !grid.machines().contains(machine.asLong())) return 0.0D;
        return Math.max(0.0D, Math.min(1.50D, (double) output / grid.demand()));
    }

    public static int getResearchStationWatts(ServerLevel level, BlockPos station) {
        if (!level.getBlockState(station).is(ModBlocks.RESEARCH_STATION.get())) return 0;
        GridSnapshot grid = gridFor(level, station);
        int output = effectiveOutput(level, grid);
        if (output <= 0 || grid.demand() <= 0 || !grid.machines().contains(station.asLong())) return 0;
        double suppliedShare = (double) getMachineDemandWatts(level, station) * ((double) output / grid.demand());
        return (int) Math.min(Integer.MAX_VALUE, Math.floor(suppliedShare));
    }

    public static int getMachineReceivedWatts(ServerLevel level, BlockPos machine) {
        return (int) Math.round(getMachineDemandWatts(level, machine) * getMachineSpeedMultiplier(level, machine));
    }

    public static boolean consume(ServerLevel level, BlockPos machine, int ignoredLegacyAmount) {
        return getMachineSpeedMultiplier(level, machine) > 0.0D;
    }

    public static int charge(ServerLevel level, BlockPos machine) {
        return getMachineReceivedWatts(level, machine);
    }
}
