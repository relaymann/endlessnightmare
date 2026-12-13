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
    private static final Map<ServerLevel, Map<Long, Integer>> ENERGY_REMAINDER_TICKS = new WeakHashMap<>();
    private static final Map<ServerLevel, Map<Long, Integer>> DIESEL_RUN_TICKS = new WeakHashMap<>();
    private static final Map<ServerLevel, Map<Long, Long>> MACHINE_ENERGY_TICKS = new WeakHashMap<>();
    private record GridSnapshot(Set<Long> generators, Set<Long> machines, Set<Long> storage,
                                Set<Long> dieselBackups, Set<Long> electricBackups, Set<Long> members,
                                int output, int demand, long key) {}
    private record CacheEntry(GridSnapshot grid, long expiresAt) {}

    private PowerNetwork() {}

    public static void invalidate(ServerLevel level) {
        CACHE.remove(level);
        ENERGY_TICKS.remove(level);
        ENERGY_REMAINDER_TICKS.remove(level);
        STORAGE_OUTPUT.remove(level);
    }

    public static void onComponentRemoved(ServerLevel level, BlockPos pos) {
        Map<Long, Integer> runtime = DIESEL_RUN_TICKS.get(level);
        if (runtime != null) runtime.remove(pos.asLong());
        PowerGridData.get(level).remove(level, pos.asLong());
        invalidate(level);
    }

    private static boolean isGenerator(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).is(ModBlocks.POWER_GENERATOR.get())
                || level.getBlockState(pos).is(ModBlocks.ADVANCED_GENERATOR.get());
    }

    public static int getGeneratorOutputWatts(ServerLevel level, BlockPos generator) {
        boolean advanced = level.getBlockState(generator).is(ModBlocks.ADVANCED_GENERATOR.get());
        boolean standard = level.getBlockState(generator).is(ModBlocks.POWER_GENERATOR.get());
        if (!advanced && !standard) return 0;
        if (PowerGridData.get(level).isGeneratorDisrupted(level, generator.asLong())) return 0;
        double efficiency = 1.0D;
        EndlessWorldData research = EndlessWorldData.get(level);
        if (research.hasAnyResearch("industrial_power")) efficiency += 0.10D;
        if (research.hasAnyResearch("generator_efficiency")) efficiency += 0.15D;
        return (int) Math.floor((advanced ? 3000.0D : GENERATOR_OUTPUT_WATTS) * efficiency);
    }

    public static int getMachineDemandWatts(ServerLevel level, BlockPos pos) {
        Block block = level.getBlockState(pos).getBlock();
        if (block == ModBlocks.MACHINE_GUN_TURRET.get()) return 250;
        if (block == ModBlocks.HEAVY_TURRET.get()) return 650;
        if (block == ModBlocks.SNIPER_TURRET.get()) return 400;
        if (block == ModBlocks.CANNON_TURRET.get()) return 350;
        if (block == ModBlocks.AMMO_DEPOT.get()) return 100;
        if (block == ModBlocks.ARC_EMITTER.get()) return 450;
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
        Set<Long> members = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        members.add(origin.asLong());

        var originState = level.getBlockState(origin);
        if (originState.is(ModBlocks.POWER_CABLE.get())) {
            cables.add(origin.asLong());
            queue.add(origin.immutable());
        } else {
            Direction[] seedDirections = Direction.values();
            if (isGenerator(level, origin)) {
                generators.add(origin.asLong());
            } else if (getMachineDemandWatts(level, origin) > 0) {
                machines.add(origin.asLong());
            } else if (originState.getBlock() instanceof PowerGridComponentBlock originComponent) {
                PowerGridComponentBlock.Kind kind = originComponent.kind();
                if (kind == PowerGridComponentBlock.Kind.SWITCH
                        && !originState.getValue(PowerGridComponentBlock.ENABLED)) {
                    return new GridSnapshot(Set.of(), Set.of(), Set.of(), Set.of(), Set.of(),
                            Set.copyOf(members), 0, 0, origin.asLong());
                }
                if (kind == PowerGridComponentBlock.Kind.BATTERY
                        || kind == PowerGridComponentBlock.Kind.LARGE_BATTERY
                        || kind == PowerGridComponentBlock.Kind.CAPACITOR) storage.add(origin.asLong());
                if (kind == PowerGridComponentBlock.Kind.DIESEL_BACKUP) diesel.add(origin.asLong());
                if (kind == PowerGridComponentBlock.Kind.ELECTRIC_BACKUP) electric.add(origin.asLong());
                if (kind == PowerGridComponentBlock.Kind.TRANSFORMER) {
                    Direction outputSide = originState.getValue(PowerGridComponentBlock.FACING);
                    seedDirections = new Direction[]{outputSide, outputSide.getOpposite()};
                }
            }
            for (Direction direction : seedDirections) {
                BlockPos adjacent = origin.relative(direction);
                if (level.hasChunkAt(adjacent)
                        && level.getBlockState(adjacent).is(ModBlocks.POWER_CABLE.get())
                        && cables.add(adjacent.asLong())) queue.addLast(adjacent.immutable());
            }
        }

        int examined = 0;
        while (!queue.isEmpty() && examined++ < MAX_CABLE_LENGTH) {
            BlockPos cable = queue.removeFirst();
            members.add(cable.asLong());
            for (Direction direction : Direction.values()) {
                BlockPos next = cable.relative(direction);
                if (!level.hasChunkAt(next)) continue;
                if (level.getBlockState(next).is(ModBlocks.POWER_CABLE.get())) {
                    if (cables.add(next.asLong())) queue.addLast(next.immutable());
                    continue;
                }
                if (isGenerator(level, next)) {
                    generators.add(next.asLong());
                    members.add(next.asLong());
                    continue;
                }
                if (getMachineDemandWatts(level, next) > 0) {
                    machines.add(next.asLong());
                    members.add(next.asLong());
                    continue;
                }
                if (!(level.getBlockState(next).getBlock() instanceof PowerGridComponentBlock component)) continue;
                var componentState = level.getBlockState(next);
                PowerGridComponentBlock.Kind kind = component.kind();
                if (kind == PowerGridComponentBlock.Kind.SWITCH
                        && !componentState.getValue(PowerGridComponentBlock.ENABLED)) continue;
                if (kind == PowerGridComponentBlock.Kind.TRANSFORMER) {
                    Direction outputSide = componentState.getValue(PowerGridComponentBlock.FACING);
                    Direction inputSide = outputSide.getOpposite();
                    Direction connectedSide = direction.getOpposite();
                    if (connectedSide != inputSide && connectedSide != outputSide) continue;
                }

                members.add(next.asLong());
                if (kind == PowerGridComponentBlock.Kind.BATTERY
                        || kind == PowerGridComponentBlock.Kind.LARGE_BATTERY
                        || kind == PowerGridComponentBlock.Kind.CAPACITOR) storage.add(next.asLong());
                if (kind == PowerGridComponentBlock.Kind.DIESEL_BACKUP) diesel.add(next.asLong());
                if (kind == PowerGridComponentBlock.Kind.ELECTRIC_BACKUP) electric.add(next.asLong());

                if (kind == PowerGridComponentBlock.Kind.TRANSFORMER) {
                    Direction outputSide = componentState.getValue(PowerGridComponentBlock.FACING);
                    Direction inputSide = outputSide.getOpposite();
                    for (Direction side : new Direction[]{inputSide, outputSide}) {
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
                Set.copyOf(diesel), Set.copyOf(electric), Set.copyOf(members), output, demand, key);
    }

    private static GridSnapshot gridFor(ServerLevel level, BlockPos component) {
        Map<Long, CacheEntry> entries = CACHE.computeIfAbsent(level, ignored -> new HashMap<>());
        long now = level.getGameTime();
        CacheEntry cached = entries.get(component.asLong());
        if (cached != null && now < cached.expiresAt()) return cached.grid();
        GridSnapshot grid = discoverGrid(level, component);
        if (entries.size() + grid.members().size() >= MAX_CACHED_MACHINES) entries.clear();
        CacheEntry entry = new CacheEntry(grid, now + CACHE_TICKS);
        for (long member : grid.members()) entries.put(member, entry);
        entries.put(component.asLong(), entry);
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
        Long previous = ticks.put(grid.key(), now);
        if (previous == null) {
            STORAGE_OUTPUT.computeIfAbsent(level, ignored -> new HashMap<>()).put(grid.key(), 0);
            return;
        }

        long elapsedTicks = now - previous;
        if (elapsedTicks <= 0L) return;
        Map<Long, Integer> remainders = ENERGY_REMAINDER_TICKS.computeIfAbsent(level, ignored -> new HashMap<>());
        int carry = remainders.getOrDefault(grid.key(), 0);
        if (elapsedTicks > 40L) {
            elapsedTicks = 20L;
            carry = 0;
        }
        long totalTicks = elapsedTicks + carry;
        int elapsedSeconds = (int) (totalTicks / 20L);
        remainders.put(grid.key(), (int) (totalTicks % 20L));
        if (elapsedSeconds <= 0) return;

        PowerGridData data = PowerGridData.get(level);
        EndlessWorldData research = EndlessWorldData.get(level);
        boolean batteryOptimization = research.hasAnyResearch("battery_efficiency");
        boolean emergencyPowerManagement = research.hasAnyResearch("emergency_power_management");
        long surplusEnergy = (long) Math.max(0, grid.output() - grid.demand()) * elapsedSeconds;
        long deficitEnergy = (long) Math.max(0, grid.demand() - grid.output()) * elapsedSeconds;
        long deliveredEnergy = 0L;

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
            int chargingRate = chargeRate(kind);
            int dischargingRate = dischargeRate(kind);
            if (batteryOptimization) {
                capacity = (int) Math.ceil(capacity * 1.50D);
                chargingRate = (int) Math.ceil(chargingRate * 1.25D);
                dischargingRate = (int) Math.ceil(dischargingRate * 1.25D);
            }
            if (emergencyPowerManagement) dischargingRate = (int) Math.ceil(dischargingRate * 1.50D);
            if (surplusEnergy > 0L) {
                long rateEnergy = (long) chargingRate * elapsedSeconds;
                int added = (int) Math.min(Math.min(surplusEnergy, rateEnergy), capacity - current);
                if (added > 0) {
                    data.setCharge(level, packed, current + added);
                    surplusEnergy -= added;
                }
            } else if (deficitEnergy > 0L) {
                long rateEnergy = (long) dischargingRate * elapsedSeconds;
                int used = (int) Math.min(Math.min(deficitEnergy, rateEnergy), current);
                if (used > 0) {
                    data.setCharge(level, packed, current - used);
                    deficitEnergy -= used;
                    deliveredEnergy += used;
                }
            }
        }

        List<Long> electricUnits = new ArrayList<>(grid.electricBackups());
        electricUnits.sort(Long::compare);
        for (long packed : electricUnits) {
            if (!level.hasChunkAt(BlockPos.of(packed))) continue;
            int current = data.getCharge(level, packed);
            int capacity = batteryOptimization ? 180000 : 120000;
            int chargingRate = batteryOptimization ? 1250 : 1000;
            int dischargingRate = batteryOptimization ? 3125 : 2500;
            if (emergencyPowerManagement) dischargingRate = (int) Math.ceil(dischargingRate * 1.50D);
            if (surplusEnergy > 0L) {
                long rateEnergy = (long) chargingRate * elapsedSeconds;
                int added = (int) Math.min(Math.min(surplusEnergy, rateEnergy), capacity - current);
                if (added > 0) {
                    data.setCharge(level, packed, current + added);
                    surplusEnergy -= added;
                }
            } else if (deficitEnergy > 0L) {
                long rateEnergy = (long) dischargingRate * elapsedSeconds;
                int used = (int) Math.min(Math.min(deficitEnergy, rateEnergy), current);
                if (used > 0) {
                    data.setCharge(level, packed, current - used);
                    deficitEnergy -= used;
                    deliveredEnergy += used;
                }
            }
        }

        int dieselOutput = 0;
        Map<Long, Integer> dieselRuntime = DIESEL_RUN_TICKS.computeIfAbsent(level, ignored -> new HashMap<>());
        if (deficitEnergy > 0L) {
            List<Long> dieselUnits = new ArrayList<>(grid.dieselBackups());
            dieselUnits.sort(Long::compare);
            for (long packed : dieselUnits) {
                if (!level.hasChunkAt(BlockPos.of(packed)) || data.getDieselFuel(level, packed) <= 0) continue;
                int remainingWatts = (int) Math.min(Integer.MAX_VALUE,
                        (deficitEnergy + elapsedSeconds - 1L) / elapsedSeconds);
                int dieselCapacity = emergencyPowerManagement ? 2500 : 2000;
                int fuelInterval = emergencyPowerManagement ? 1800 : 1200;
                int supplied = Math.min(dieselCapacity, remainingWatts);
                if (supplied <= 0) continue;
                dieselOutput += supplied;
                deficitEnergy = Math.max(0L, deficitEnergy - (long) supplied * elapsedSeconds);
                int runtime = dieselRuntime.getOrDefault(packed, 0) + elapsedSeconds * 20;
                if (runtime >= fuelInterval && data.consumeDieselFuel(level, packed)) runtime -= fuelInterval;
                dieselRuntime.put(packed, runtime);
                if (deficitEnergy <= 0L) break;
            }
        }

        int storedOutput = (int) Math.min(Integer.MAX_VALUE, deliveredEnergy / elapsedSeconds) + dieselOutput;
        STORAGE_OUTPUT.computeIfAbsent(level, ignored -> new HashMap<>()).put(grid.key(), storedOutput);
    }

    private static int effectiveOutput(ServerLevel level, GridSnapshot grid) {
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
        int demand = getMachineDemandWatts(level, station);
        if (output <= 0 || demand <= 0 || grid.demand() <= 0
                || !grid.machines().contains(station.asLong())) return 0;
        double allocation = (double) demand * output / grid.demand();
        int maximumAllocation = (int) Math.ceil(demand * 1.5D);
        return (int) Math.max(0L, Math.min(maximumAllocation, (long) Math.floor(allocation)));
    }

    public static int getMachineReceivedWatts(ServerLevel level, BlockPos machine) {
        return (int) Math.round(getMachineDemandWatts(level, machine) * getMachineSpeedMultiplier(level, machine));
    }

    public static boolean consume(ServerLevel level, BlockPos machine, int energyPerShot) {
        if (energyPerShot <= 0 || !level.hasChunkAt(machine)) return false;

        long now = level.getGameTime();
        Map<Long, Long> tickMap = MACHINE_ENERGY_TICKS.computeIfAbsent(level, ignored -> new HashMap<>());
        Long previous = tickMap.put(machine.asLong(), now);
        long elapsed = previous == null ? 20L : Math.max(0L, Math.min(40L, now - previous));
        int receivedWatts = getMachineReceivedWatts(level, machine);
        PowerGridData data = PowerGridData.get(level);
        int capacity = Math.min(250_000, energyPerShot * 2);
        if (receivedWatts > 0 && elapsed > 0L) {
            long recharge = (long) receivedWatts * elapsed / 20L;
            if (recharge > 0L) {
                data.addMachineEnergy(level, machine.asLong(),
                        (int) Math.min(Integer.MAX_VALUE, recharge), capacity);
            }
        }
        return data.consumeMachineEnergy(level, machine.asLong(), energyPerShot);
    }

    public static void removeMachineEnergy(ServerLevel level, BlockPos machine) {
        Map<Long, Long> tickMap = MACHINE_ENERGY_TICKS.get(level);
        if (tickMap != null) tickMap.remove(machine.asLong());
        PowerGridData.get(level).removeMachineEnergy(level, machine.asLong());
    }

    public static int charge(ServerLevel level, BlockPos machine) {
        return getMachineReceivedWatts(level, machine);
    }
}
