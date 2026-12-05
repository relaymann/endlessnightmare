package dev.endlessnightmare.game;

import dev.endlessnightmare.config.ENConfig;
import dev.endlessnightmare.entity.ModEntities;
import dev.endlessnightmare.entity.HollowEntity;
import dev.endlessnightmare.entity.WatcherEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.registries.BuiltInRegistries;

public final class StrayEncounterDirector {
    private StrayEncounterDirector() {
    }

    public static void tick(ServerLevel level, EndlessWorldData data) {
        if (data.getPhase() != EndlessWorldData.Phase.PREPARATION || data.isFailed()) {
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
            return;
        }

        for (ServerPlayer player : level.players()) {
            if (!player.isAlive() || player.isCreative() || player.isSpectator()) continue;
            if (active >= ENConfig.MAX_ACTIVE_HOSTILES.get()) {
                return;
            }
            if (level.random.nextDouble() < ENConfig.STRAY_ENCOUNTER_CHANCE.get()) {
                if (spawnWatcher(level, data, player)) {
                    active++;
                }
            }
            if (active < ENConfig.MAX_ACTIVE_HOSTILES.get()
                    && level.random.nextDouble() < ENConfig.STRAY_ATTACK_CHANCE.get()
                    && spawnHollow(level, data, player)) {
                active++;
            }
            if (level.random.nextDouble() < 0.22D) createDisturbance(level, player);
        }
    }

    private static void createDisturbance(ServerLevel level, ServerPlayer player) {
        double angle = level.random.nextDouble() * Math.PI * 2.0D;
        double distance = 9.0D + level.random.nextDouble() * 13.0D;
        BlockPos column = BlockPos.containing(player.getX() + Math.cos(angle) * distance, player.getY(),
                player.getZ() + Math.sin(angle) * distance);
        if (!level.hasChunkAt(column)) return;
        BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
        if (!level.hasChunkAt(pos) || !level.getBlockState(pos).isAir()) return;
        if (level.random.nextBoolean()) {
            level.playSound(null, pos, SoundEvents.WOODEN_DOOR_OPEN, SoundSource.BLOCKS, 0.45F, 0.7F);
        } else {
            level.playSound(null, pos, SoundEvents.STONE_HIT, SoundSource.BLOCKS, 0.35F, 0.45F);
            level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5D, pos.getY() + 0.2D,
                    pos.getZ() + 0.5D, 3, 0.25D, 0.1D, 0.25D, 0.005D);
        }
    }
    private static boolean spawnHollow(ServerLevel level, EndlessWorldData data, ServerPlayer player) {
        double angle = level.random.nextDouble() * Math.PI * 2.0D;
        int distance = 12 + level.random.nextInt(7);
        int x = net.minecraft.util.Mth.floor(player.getX() + Math.cos(angle) * distance);
        int z = net.minecraft.util.Mth.floor(player.getZ() + Math.sin(angle) * distance);
        BlockPos column = new BlockPos(x, level.getMinBuildHeight(), z);
        if (!level.hasChunkAt(column)) {
            return false;
        }
        BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
        if (!level.getBlockState(pos).isAir() || !level.getBlockState(pos.above()).isAir()
                || !level.getFluidState(pos).isEmpty() || level.getMaxLocalRawBrightness(pos) > 8
                || pos.distToCenterSqr(data.getCorePos().getCenter()) < 144.0D) {
            return false;
        }
        HollowEntity hollow = ModEntities.HOLLOW.get().create(level);
        if (hollow == null) {
            return false;
        }
        hollow.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D,
                level.random.nextFloat() * 360.0F, 0.0F);
        if (!level.noCollision(hollow)) return false;
        hollow.getPersistentData().putString("EndlessRank", "REGULAR_1");
        return level.addFreshEntity(hollow);
    }

    private static boolean spawnWatcher(ServerLevel level, EndlessWorldData data, ServerPlayer player) {
        for (int attempt = 0; attempt < 6; attempt++) {
            double angle = level.random.nextDouble() * Math.PI * 2.0D;
            int distance = 20 + level.random.nextInt(13);
            int x = net.minecraft.util.Mth.floor(player.getX() + Math.cos(angle) * distance);
            int z = net.minecraft.util.Mth.floor(player.getZ() + Math.sin(angle) * distance);
            BlockPos column = new BlockPos(x, level.getMinBuildHeight(), z);
            if (!level.hasChunkAt(column)) {
                continue;
            }
            BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);

            if (!level.hasChunkAt(pos) || !level.getBlockState(pos).isAir()
                    || !level.getBlockState(pos.above()).isAir() || !level.getFluidState(pos).isEmpty()
                    || level.getMaxLocalRawBrightness(pos) > 8
                    || pos.distToCenterSqr(data.getCorePos().getCenter()) < 144.0D) {
                continue;
            }

            WatcherEntity watcher = ModEntities.WATCHER.get().create(level);
            if (watcher == null) {
                return false;
            }
            watcher.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D,
                    level.random.nextFloat() * 360.0F, 0.0F);
            if (!level.noCollision(watcher)) continue;
            watcher.getPersistentData().putBoolean("EndlessNoReward", true);
            watcher.setSilent(true);
            return level.addFreshEntity(watcher);
        }
        return false;
    }
}
