package dev.endlessnightmare.game;

import dev.endlessnightmare.config.ENConfig;
import dev.endlessnightmare.entity.HollowEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import dev.endlessnightmare.entity.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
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

        int active = 0;
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof Monster && entity.isAlive()
                    && BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace().equals("endlessnightmare")) {
                active++;
            }
        }
        if (active >= ENConfig.MAX_ACTIVE_HOSTILES.get()) {
            data.deferWaveSpawn(level.getGameTime());
            return;
        }

        if (spawnHollow(level, data)) {
            data.waveEnemySpawned(level.getGameTime());
        } else {
            data.deferWaveSpawn(level.getGameTime());
        }
    }

    private static boolean spawnHollow(ServerLevel level, EndlessWorldData data) {
        BlockPos core = data.getCorePos();
        for (int attempt = 0; attempt < 10; attempt++) {
            double angle = level.random.nextDouble() * Math.PI * 2.0D;
            int distance = 14 + level.random.nextInt(9);
            int x = net.minecraft.util.Mth.floor(core.getX() + Math.cos(angle) * distance);
            int z = net.minecraft.util.Mth.floor(core.getZ() + Math.sin(angle) * distance);
            BlockPos column = new BlockPos(x, level.getMinBuildHeight(), z);
            if (!level.hasChunkAt(column)) {
                continue;
            }
            BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);

            if (!level.hasChunkAt(pos)
                    || !level.getBlockState(pos).isAir()
                    || !level.getBlockState(pos.above()).isAir()
                    || !level.getBlockState(pos.below()).isSolid()) {
                continue;
            }

            HollowEntity hollow = ModEntities.HOLLOW.get().create(level);
            if (hollow == null) {
                return false;
            }
            hollow.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D,
                    level.random.nextFloat() * 360.0F, 0.0F);
            int wave = data.getWave();
            double health = 12.0D + Math.min(12.0D, wave / 20.0D);
            double damage = 2.0D + Math.min(4.0D, wave / 50.0D);
            double speed = 0.24D + Math.min(0.08D, wave / 5000.0D);
            hollow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
            hollow.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(damage);
            hollow.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(speed);
            hollow.setHealth((float) health);
            hollow.getPersistentData().putString("EndlessRank", "REGULAR_1");
            hollow.getPersistentData().putBoolean("EndlessWaveEnemy", true);
            return level.addFreshEntity(hollow);
        }
        return false;
    }
}
