package dev.endlessnightmare.game;

import dev.endlessnightmare.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public final class AdaptiveWaveDirector {
    private static final int SCAN_RADIUS = 32;
    private static final int SCAN_VERTICAL_RANGE = 8;

    private record Profile(int turrets, int heavyTurrets, int reinforcedWalls,
                           int generatorCount, int defenseBlocks,
                           int northScore, int eastScore, int southScore, int westScore,
                           int northWalls, int eastWalls, int southWalls, int westWalls,
                           List<BlockPos> exposedGenerators) {
        private int score(int sector) {
            return switch (sector) {
                case 0 -> northScore;
                case 1 -> eastScore;
                case 2 -> southScore;
                default -> westScore;
            };
        }

        private int wallScore(int sector) {
            return switch (sector) {
                case 0 -> northWalls;
                case 1 -> eastWalls;
                case 2 -> southWalls;
                default -> westWalls;
            };
        }
    }

    private record CachedProfile(int wave, Profile profile) {
    }

    private static final Map<ServerLevel, CachedProfile> PROFILES = new WeakHashMap<>();

    private AdaptiveWaveDirector() {
    }

    private static Profile profile(ServerLevel level, EndlessWorldData data) {
        CachedProfile cached = PROFILES.get(level);
        if (cached != null && cached.wave() == data.getWave()) {
            return cached.profile();
        }
        Profile scanned = scanBase(level, data.getCorePos());
        PROFILES.put(level, new CachedProfile(data.getWave(), scanned));
        return scanned;
    }

    private static Profile scanBase(ServerLevel level, BlockPos core) {
        int[] scores = new int[4];
        int[] wallScores = new int[4];
        List<BlockPos> turrets = new ArrayList<>();
        List<BlockPos> generators = new ArrayList<>();
        int turretCount = 0;
        int heavyTurretCount = 0;
        int reinforcedWallCount = 0;
        int generatorCount = 0;
        int defenseBlocks = 0;

        int minY = Math.max(level.getMinBuildHeight(), core.getY() - SCAN_VERTICAL_RANGE);
        int maxY = Math.min(level.getMaxBuildHeight() - 1, core.getY() + SCAN_VERTICAL_RANGE);
        for (int x = core.getX() - SCAN_RADIUS; x <= core.getX() + SCAN_RADIUS; x++) {
            for (int z = core.getZ() - SCAN_RADIUS; z <= core.getZ() + SCAN_RADIUS; z++) {
                for (int y = minY; y <= maxY; y++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (!level.hasChunkAt(pos)) {
                        continue;
                    }

                    BlockState state = level.getBlockState(pos);
                    int sector = sectorFor(core, pos);
                    if (state.is(ModBlocks.HEAVY_TURRET.get())) {
                        turretCount++;
                        heavyTurretCount++;
                        defenseBlocks++;
                        scores[sector] += 12;
                        if (turrets.size() < 512) turrets.add(pos.immutable());
                    } else if (state.is(ModBlocks.MACHINE_GUN_TURRET.get())
                            || state.is(ModBlocks.SNIPER_TURRET.get())
                            || state.is(ModBlocks.CANNON_TURRET.get())) {
                        turretCount++;
                        defenseBlocks++;
                        scores[sector] += 8;
                        if (turrets.size() < 512) turrets.add(pos.immutable());
                    } else if (state.is(ModBlocks.REINFORCED_WALL.get())) {
                        reinforcedWallCount++;
                        defenseBlocks++;
                        scores[sector]++;
                        wallScores[sector]++;
                    } else if (state.is(ModBlocks.SPIKE_TRAP.get())
                            || state.is(ModBlocks.ELECTRIC_FENCE.get())) {
                        defenseBlocks++;
                        scores[sector] += 4;
                    }

                    if (state.is(ModBlocks.POWER_GENERATOR.get())
                            || state.is(ModBlocks.ADVANCED_GENERATOR.get())) {
                        generatorCount++;
                        if (generators.size() < 128) generators.add(pos.immutable());
                        scores[sector] += 3;
                    }
                }
            }
        }

        List<BlockPos> exposedGenerators = new ArrayList<>();
        for (BlockPos generator : generators) {
            boolean coveredByTurret = false;
            for (BlockPos turret : turrets) {
                if (generator.distSqr(turret) <= 100.0D) {
                    coveredByTurret = true;
                    break;
                }
            }
            if (!coveredByTurret) exposedGenerators.add(generator);
        }

        return new Profile(turretCount, heavyTurretCount, reinforcedWallCount,
                generatorCount, defenseBlocks, scores[0], scores[1], scores[2], scores[3],
                wallScores[0], wallScores[1], wallScores[2], wallScores[3],
                List.copyOf(exposedGenerators));
    }

    public static int chooseAttackSector(ServerLevel level, EndlessWorldData data) {
        Profile profile = profile(level, data);
        double bias = profile.turrets() >= 2 ? 0.72D
                : profile.reinforcedWalls() >= 16 ? 0.62D
                : profile.generatorCount() > 0 ? 0.54D
                : profile.defenseBlocks() >= 8 ? 0.45D : 0.0D;
        if (level.random.nextDouble() >= bias) {
            return level.random.nextInt(4);
        }

        int lowest = Integer.MAX_VALUE;
        for (int sector = 0; sector < 4; sector++) {
            lowest = Math.min(lowest, profile.score(sector));
        }
        int tolerance = Math.max(3, lowest / 3);
        int[] candidates = new int[4];
        int count = 0;
        for (int sector = 0; sector < 4; sector++) {
            if (profile.score(sector) <= lowest + tolerance) {
                candidates[count++] = sector;
            }
        }
        return candidates[level.random.nextInt(count)];
    }

    public static int chooseBreachSector(ServerLevel level, EndlessWorldData data) {
        Profile profile = profile(level, data);
        if (profile.reinforcedWalls() < 12 || level.random.nextDouble() >= 0.72D) {
            return chooseAttackSector(level, data);
        }

        int highest = 0;
        for (int sector = 1; sector < 4; sector++) {
            highest = Math.max(highest, profile.wallScore(sector));
        }
        if (highest <= 0) {
            return chooseAttackSector(level, data);
        }

        int tolerance = Math.max(2, highest / 5);
        int[] candidates = new int[4];
        int count = 0;
        for (int sector = 0; sector < 4; sector++) {
            if (profile.wallScore(sector) >= highest - tolerance) {
                candidates[count++] = sector;
            }
        }
        return candidates[level.random.nextInt(count)];
    }

    public static int chooseSaboteurSector(ServerLevel level, EndlessWorldData data) {
        List<BlockPos> exposed = profile(level, data).exposedGenerators();
        if (exposed.isEmpty()) {
            return chooseAttackSector(level, data);
        }
        return sectorFor(data.getCorePos(), exposed.get(level.random.nextInt(exposed.size())));
    }

    public static double angleForSector(ServerLevel level, int sector) {
        double center = switch (Math.floorMod(sector, 4)) {
            case 0 -> -Math.PI / 2.0D;
            case 1 -> 0.0D;
            case 2 -> Math.PI / 2.0D;
            default -> Math.PI;
        };
        return center + (level.random.nextDouble() - 0.5D) * 0.85D;
    }

    public static double adjustSiegeChance(ServerLevel level, EndlessWorldData data, double baseChance) {
        int walls = profile(level, data).reinforcedWalls();
        if (baseChance <= 0.0D || walls < 12) {
            return baseChance;
        }
        return Math.min(0.50D, baseChance + Math.min(0.12D, walls * 0.002D));
    }

    public static double adjustDisruptorThreshold(ServerLevel level, EndlessWorldData data,
                                                   double baseThreshold) {
        int exposed = profile(level, data).exposedGenerators().size();
        return Math.min(0.48D, baseThreshold + Math.min(0.12D, exposed * 0.035D));
    }

    public static void assignAttackSector(Monster enemy, int sector) {
        enemy.getPersistentData().putInt("EndlessAdaptiveLane", Math.floorMod(sector, 4));
    }

    private static int sectorFor(BlockPos core, BlockPos pos) {
        int dx = pos.getX() - core.getX();
        int dz = pos.getZ() - core.getZ();
        if (Math.abs(dx) > Math.abs(dz)) {
            return dx >= 0 ? 1 : 3;
        }
        return dz >= 0 ? 2 : 0;
    }
}
