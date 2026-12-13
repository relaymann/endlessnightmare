package dev.endlessnightmare.game;

import dev.endlessnightmare.config.ENConfig;
import dev.endlessnightmare.entity.HollowEntity;
import dev.endlessnightmare.entity.ModEntities;
import dev.endlessnightmare.entity.SiegebreakerEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.levelgen.Heightmap;

public final class WaveSpawnDirector {
    private WaveSpawnDirector() {
    }

    public static void tick(ServerLevel level, EndlessWorldData data) {
        if (data.getPhase() != EndlessWorldData.Phase.INVASION
                || data.getWaveEnemiesToSpawn() <= 0
                || level.getGameTime() < data.getNextWaveSpawnTick()) {
            return;
        }

        BlockPos corePosition = data.getCorePos();
        AABB defenseArea = new AABB(corePosition).inflate(128.0D, 64.0D, 128.0D);
        int active = level.getEntitiesOfClass(Monster.class, defenseArea, entity ->
                entity.isAlive() && entity.getType() != ModEntities.WATCHER.get()
                        && BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType())
                        .getNamespace().equals("endlessnightmare")).size();
        if (active >= ENConfig.MAX_ACTIVE_HOSTILES.get()) {
            data.deferWaveSpawn(level.getGameTime(), data.isNightmareMode() ? 60L : 100L);
            return;
        }

        if (data.hasBossPending()) {
            if (spawnBoss(level, data)) {
                data.bossSpawned();
                data.waveEnemySpawned(level.getGameTime());
            } else {
                data.deferWaveSpawn(level.getGameTime());
            }
            return;
        }
        if (data.hasMiniBossPending()) {
            if (spawnMiniBoss(level, data)) {
                data.miniBossSpawned();
                data.waveEnemySpawned(level.getGameTime());
            } else {
                data.deferWaveSpawn(level.getGameTime());
            }
            return;
        }

        if (spawnEnemy(level, data)) {
            data.waveEnemySpawned(level.getGameTime());
        } else {
            data.deferWaveSpawn(level.getGameTime());
        }
    }

    private static boolean spawnBoss(ServerLevel level, EndlessWorldData data) {
        BlockPos core = data.getCorePos();
        int attackSector = AdaptiveWaveDirector.chooseAttackSector(level, data);
        for (int attempt = 0; attempt < 18; attempt++) {
            double angle = AdaptiveWaveDirector.angleForSector(level, attackSector);
            int distance = (data.isNightmareMode() ? 18 : 22) + level.random.nextInt(9);
            int x = net.minecraft.util.Mth.floor(core.getX() + Math.cos(angle) * distance);
            int z = net.minecraft.util.Mth.floor(core.getZ() + Math.sin(angle) * distance);
            BlockPos column = new BlockPos(x, level.getMinBuildHeight(), z);
            if (!level.hasChunkAt(column)) continue;
            BlockPos pos = SurfaceSpawnFinder.find(level, column);
            if (pos == null || !validSpawnSurface(level, pos) || tooCloseToPlayer(level, pos, 8.0D)) continue;

            SiegebreakerEntity boss = ModEntities.SIEGEBREAKER.get().create(level);
            if (boss == null) return false;
            int wave = data.getWave();
            double health = (120.0D + Math.min(280.0D, wave * 1.5D)) * (data.isNightmareMode() ? 1.2D : 1.0D);
            double damage = (8.0D + Math.min(12.0D, wave / 30.0D)) * (data.isNightmareMode() ? 1.15D : 1.0D);
            double speed = 0.22D + Math.min(0.08D, wave / 1500.0D);
            boss.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
            boss.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(damage);
            boss.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(speed);
            boss.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(48.0D);
            boss.setHealth((float) health);
            boss.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D,
                    level.random.nextFloat() * 360.0F, 0.0F);
            if (!level.noCollision(boss)) continue;
            String archetype = wave < 75 ? "HARBINGER" : wave < 200 ? "BASTION" : "RAVAGER";
            AdaptiveWaveDirector.assignAttackSector(boss, attackSector);
            boss.getPersistentData().putString("EndlessRank", bossRank(wave));
            boss.getPersistentData().putBoolean("EndlessWaveEnemy", true);
            boss.getPersistentData().putBoolean("EndlessBoss", true);
            boss.setEncounterType(archetype);
            String bossName = switch (archetype) {
                case "HARBINGER" -> "The Harbinger";
                case "BASTION" -> "The Bastion";
                case "RAVAGER" -> "The Ravager";
                default -> "The Harbinger";
            };
            boss.setCustomName(net.minecraft.network.chat.Component.literal(bossName));
            boss.setCustomNameVisible(true);
            return level.addFreshEntity(boss);
        }
        return false;
    }

    private static boolean spawnMiniBoss(ServerLevel level, EndlessWorldData data) {
        BlockPos core = data.getCorePos();
        int attackSector = AdaptiveWaveDirector.chooseAttackSector(level, data);
        for (int attempt = 0; attempt < 18; attempt++) {
            double angle = AdaptiveWaveDirector.angleForSector(level, attackSector);
            int distance = (data.isNightmareMode() ? 15 : 18) + level.random.nextInt(9);
            int x = net.minecraft.util.Mth.floor(core.getX() + Math.cos(angle) * distance);
            int z = net.minecraft.util.Mth.floor(core.getZ() + Math.sin(angle) * distance);
            BlockPos column = new BlockPos(x, level.getMinBuildHeight(), z);
            if (!level.hasChunkAt(column)) continue;
            BlockPos pos = SurfaceSpawnFinder.find(level, column);
            if (pos == null || !validSpawnSurface(level, pos) || tooCloseToPlayer(level, pos, 8.0D)) continue;

            SiegebreakerEntity mini = ModEntities.SIEGEBREAKER.get().create(level);
            if (mini == null) return false;
            int wave = data.getWave();
            double health = (65.0D + Math.min(115.0D, wave * 0.55D)) * (data.isNightmareMode() ? 1.15D : 1.0D);
            double damage = (6.0D + Math.min(5.0D, wave / 45.0D)) * (data.isNightmareMode() ? 1.12D : 1.0D);
            mini.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
            mini.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(damage);
            mini.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.27D);
            mini.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(40.0D);
            mini.setHealth((float) health);
            mini.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D,
                    level.random.nextFloat() * 360.0F, 0.0F);
            if (!level.noCollision(mini)) continue;

            String type = wave < 30 ? "BREACHER" : wave < 60 ? "HUNTER" : "WARDEN";
            String rank = wave < 20 ? "MINI_BOSS_1" : wave < 40 ? "MINI_BOSS_2"
                    : wave < 60 ? "MINI_BOSS_3" : wave < 100 ? "MINI_BOSS_4" : "MINI_BOSS_5";
            String name = switch (type) {
                case "HUNTER" -> "The Pursuer";
                case "WARDEN" -> "The Dread Warden";
                default -> "The Breacher";
            };
            AdaptiveWaveDirector.assignAttackSector(mini, attackSector);
            mini.getPersistentData().putString("EndlessRank", rank);
            mini.getPersistentData().putBoolean("EndlessWaveEnemy", true);
            mini.getPersistentData().putBoolean("EndlessMiniBoss", true);
            mini.setEncounterType(type);
            mini.setCustomName(net.minecraft.network.chat.Component.literal(name));
            mini.setCustomNameVisible(true);
            return level.addFreshEntity(mini);
        }
        return false;
    }

    private static String regularRank(int wave) {
        if (wave < 25) return "REGULAR_1";
        if (wave < 50) return "REGULAR_2";
        if (wave < 100) return "REGULAR_3";
        if (wave < 200) return "REGULAR_4";
        if (wave < 400) return "REGULAR_5";
        return "REGULAR_6";
    }

    private static String eliteRank(int wave) {
        if (wave < 50) return "ELITE_1";
        if (wave < 100) return "ELITE_2";
        if (wave < 200) return "ELITE_3";
        return "ELITE_4";
    }

    private static String bossRank(int wave) {
        if (wave < 50) return "BOSS_1";
        if (wave < 100) return "BOSS_2";
        if (wave < 200) return "BOSS_3";
        if (wave < 500) return "BOSS_4";
        return "BOSS_5";
    }

    private static boolean spawnEnemy(ServerLevel level, EndlessWorldData data) {
        BlockPos core = data.getCorePos();
        int wave = data.getWave();
        double siegeChance = AdaptiveWaveDirector.adjustSiegeChance(level, data,
                wave >= 10 ? Math.min(0.4D, wave / 500.0D) : 0.0D);
        double runnerChance = wave >= 5 ? Math.min(0.22D, 0.04D + wave / 300.0D) : 0.0D;
        double roll = level.random.nextDouble();
        boolean siege = roll < siegeChance;
        boolean runner = !siege && roll < siegeChance + runnerChance;
        double specialRoll = level.random.nextDouble();
        boolean titan = wave >= 30 && level.random.nextDouble() < (data.isNightmareMode() ? 0.012D : 0.004D);
        boolean climber = !titan && wave >= 4 && specialRoll < (data.isNightmareMode() ? 0.16D : 0.10D);
        double disruptorBaseThreshold = data.isNightmareMode()
                ? data.getNightmareEvent().equals("BLACKOUT_ASSAULT") ? 0.40D : 0.29D
                : 0.19D;
        double disruptorThreshold = AdaptiveWaveDirector.adjustDisruptorThreshold(
                level, data, disruptorBaseThreshold);
        boolean disruptor = !titan && !climber && wave >= 8 && specialRoll < disruptorThreshold;
        boolean infiltrator = !titan && !climber && !disruptor && wave >= 5 && specialRoll < (data.isNightmareMode() ? 0.42D : 0.30D);
        boolean mimic = !titan && !climber && !disruptor && !infiltrator && wave >= 3 && specialRoll < (data.isNightmareMode() ? 0.52D : 0.38D);
        int attackSector = disruptor ? AdaptiveWaveDirector.chooseSaboteurSector(level, data)
                : siege && !titan && !climber && !infiltrator && !mimic
                ? AdaptiveWaveDirector.chooseBreachSector(level, data)
                : AdaptiveWaveDirector.chooseAttackSector(level, data);

        for (int attempt = 0; attempt < 14; attempt++) {
            double angle = AdaptiveWaveDirector.angleForSector(level, attackSector);
            int distance = (data.isNightmareMode() ? 13 : 16) + level.random.nextInt(data.isNightmareMode() ? 8 : 11);
            int x = net.minecraft.util.Mth.floor(core.getX() + Math.cos(angle) * distance);
            int z = net.minecraft.util.Mth.floor(core.getZ() + Math.sin(angle) * distance);
            BlockPos column = new BlockPos(x, level.getMinBuildHeight(), z);
            if (!level.hasChunkAt(column)) continue;
            BlockPos pos = SurfaceSpawnFinder.find(level, column);
            if (pos == null || !validSpawnSurface(level, pos) || tooCloseToPlayer(level, pos, 8.0D)) continue;

            Monster enemy = titan ? ModEntities.SIEGE_TITAN.get().create(level)
                    : climber ? ModEntities.CLIMBER.get().create(level)
                    : disruptor ? ModEntities.DISRUPTOR.get().create(level)
                    : infiltrator ? ModEntities.INFILTRATOR.get().create(level)
                    : mimic ? ModEntities.MIMIC.get().create(level)
                    : siege ? ModEntities.SIEGEBREAKER.get().create(level)
                    : ModEntities.HOLLOW.get().create(level);
            if (enemy == null) return false;
            enemy.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D,
                    level.random.nextFloat() * 360.0F, 0.0F);
            if (!level.noCollision(enemy)) continue;

            boolean eliteEnemy = titan || siege && enemy instanceof SiegebreakerEntity;
            boolean runnerEnemy = runner && enemy.getType() == ModEntities.HOLLOW.get();
            AdaptiveWaveDirector.assignAttackSector(enemy, attackSector);
            enemy.getPersistentData().putString("EndlessRank", eliteEnemy ? eliteRank(wave)
                    : runnerEnemy ? regularRank(Math.max(5, wave)) : regularRank(wave));
            enemy.getPersistentData().putBoolean("EndlessWaveEnemy", true);
            if (data.isNightmareMode() && (titan || climber || disruptor || infiltrator || mimic)) {
                enemy.getPersistentData().putBoolean("EndlessNightmareVariant", true);
            }
            if (titan) {
                enemy.getPersistentData().putString("EndlessRank", eliteRank(wave));
                enemy.setCustomName(net.minecraft.network.chat.Component.literal("The Siege Titan"));
                enemy.setCustomNameVisible(true);
                enemy.getAttribute(Attributes.MAX_HEALTH).setBaseValue(260.0D + Math.min(140.0D, wave * 0.5D));
                enemy.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(12.0D + Math.min(8.0D, wave / 60.0D));
                enemy.setHealth((float) enemy.getAttribute(Attributes.MAX_HEALTH).getValue());
            } else if (climber) {
                enemy.setCustomName(net.minecraft.network.chat.Component.literal(data.isNightmareMode() ? "The Wallstalker" : "The Climber"));
                enemy.setCustomNameVisible(true);
            } else if (disruptor) {
                enemy.setCustomName(net.minecraft.network.chat.Component.literal(data.isNightmareMode() ? "The Blackout Disruptor" : "The Disruptor"));
                enemy.setCustomNameVisible(true);
            } else if (infiltrator) {
                enemy.setCustomName(net.minecraft.network.chat.Component.literal(data.isNightmareMode() ? "The Breachling" : "The Infiltrator"));
                enemy.setCustomNameVisible(true);
            } else if (mimic) {
                enemy.setCustomName(net.minecraft.network.chat.Component.literal(data.isNightmareMode() ? "The False Defender" : "The Mimic"));
                enemy.setCustomNameVisible(false);
            }

            if (siege && enemy instanceof SiegebreakerEntity breaker) {
                double health = (34.0D + Math.min(116.0D, wave * 0.35D)) * (data.isNightmareMode() ? 1.25D : 1.0D);
                double damage = (5.0D + Math.min(5.0D, wave / 80.0D)) * (data.isNightmareMode() ? 1.2D : 1.0D);
                double speed = 0.22D + Math.min(0.06D, wave / 2500.0D);
                breaker.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
                breaker.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(damage);
                breaker.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(speed);
                breaker.setHealth((float) health);
            } else if (enemy.getType() == ModEntities.HOLLOW.get() && enemy instanceof HollowEntity hollow) {
                double nightmareScale = data.isNightmareMode() ? 1.18D + Math.min(0.32D, wave / 300.0D) : 1.0D;
                double health = (12.0D + Math.min(12.0D, wave / 20.0D)) * nightmareScale;
                double damage = (2.0D + Math.min(4.0D, wave / 50.0D)) * (data.isNightmareMode() ? 1.18D : 1.0D);
                double speed = 0.24D + Math.min(0.08D, wave / 5000.0D) + (data.isNightmareMode() ? 0.025D : 0.0D);
                if (runner) {
                    health *= 0.8D;
                    damage *= 1.15D;
                    speed += 0.08D;
                    hollow.setRunner(true);
                }
                hollow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
                hollow.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(damage);
                hollow.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(Math.min(0.42D, speed));
                hollow.setHealth((float) health);
                if (data.isNightmareMode() && (wave >= 6 || data.getNightmareEvent().equals("BLACKOUT_ASSAULT"))
                        && level.random.nextFloat() < 0.12F) {
                    hollow.getPersistentData().putBoolean("EndlessNightmareVariant", true);
                    hollow.setCustomName(net.minecraft.network.chat.Component.literal("The Dreaded Hollow"));
                    hollow.setCustomNameVisible(true);
                }
            }
            if (data.isNightmareMode()) {
                if (enemy.getAttribute(Attributes.MAX_HEALTH) != null) {
                    enemy.getAttribute(Attributes.MAX_HEALTH).setBaseValue(enemy.getAttribute(Attributes.MAX_HEALTH).getBaseValue() * 1.12D);
                    enemy.setHealth((float) enemy.getAttribute(Attributes.MAX_HEALTH).getValue());
                }
                if (enemy.getAttribute(Attributes.ATTACK_DAMAGE) != null) {
                    enemy.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(enemy.getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue() * 1.10D);
                }
                if (enemy.getAttribute(Attributes.MOVEMENT_SPEED) != null) {
                    enemy.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(enemy.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue() * 1.04D);
                }
                if (data.getNightmareEvent().equals("BREACHING_SURGE")) {
                    enemy.getPersistentData().putBoolean("EndlessBreachSurge", true);
                }
            }
            return level.addFreshEntity(enemy);
        }
        return false;
    }

    private static boolean validSpawnSurface(ServerLevel level, BlockPos pos) {
        return level.hasChunkAt(pos)
                && level.getBlockState(pos).isAir()
                && level.getBlockState(pos.above()).isAir()
                && level.getBlockState(pos.below()).isSolid()
                && level.getFluidState(pos).isEmpty();
    }

    private static boolean tooCloseToPlayer(ServerLevel level, BlockPos pos, double minimumDistance) {
        double minimumDistanceSqr = minimumDistance * minimumDistance;
        return level.players().stream().anyMatch(player ->
                player.distanceToSqr(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D) < minimumDistanceSqr);
    }
}
