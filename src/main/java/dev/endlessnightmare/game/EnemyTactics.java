package dev.endlessnightmare.game;

import dev.endlessnightmare.entity.HollowEntity;
import dev.endlessnightmare.entity.DisruptorEntity;
import dev.endlessnightmare.entity.ClimberEntity;
import dev.endlessnightmare.entity.SiegebreakerEntity;
import dev.endlessnightmare.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

public final class EnemyTactics {
    private record WeakPointCache(BlockPos target, long expiresAt, long scanAfter) {
    }

    private static final Map<ServerLevel, Map<String, WeakPointCache>> WEAK_POINT_CACHE = new WeakHashMap<>();

    private EnemyTactics() {
    }

    public static void rememberTarget(HollowEntity enemy, net.minecraft.world.entity.LivingEntity target,
                                      ServerLevel level) {
        var memory = enemy.getPersistentData();
        memory.putInt("EndlessLastSeenX", net.minecraft.util.Mth.floor(target.getX()));
        memory.putInt("EndlessLastSeenY", net.minecraft.util.Mth.floor(target.getY()));
        memory.putInt("EndlessLastSeenZ", net.minecraft.util.Mth.floor(target.getZ()));
        memory.putLong("EndlessLastSeenUntil", level.getGameTime() + (EndlessWorldData.get(level).isNightmareMode() ? 360L : 240L));
        memory.remove("EndlessFailedSearchUntil");
        memory.remove("EndlessFailedNoiseUntil");
        memory.putInt("EndlessSearchAttempts", 0);
        memory.putLong("EndlessSearchWaitUntil", 0L);
        memory.remove("EndlessSearchPathX");
        memory.remove("EndlessSearchPathY");
        memory.remove("EndlessSearchPathZ");
    }

    public static boolean searchLastKnown(HollowEntity enemy, ServerLevel level) {
        var memory = enemy.getPersistentData();
        long now = level.getGameTime();
        if (memory.getLong("EndlessLastSeenUntil") < now) {
            if (memory.getLong("EndlessKnownHideUntil") >= now
                    && memory.getInt("EndlessKnownHideCount") >= 2) {
                memory.putInt("EndlessLastSeenX", memory.getInt("EndlessKnownHideX"));
                memory.putInt("EndlessLastSeenY", memory.getInt("EndlessKnownHideY"));
                memory.putInt("EndlessLastSeenZ", memory.getInt("EndlessKnownHideZ"));
                memory.putLong("EndlessLastSeenUntil", now + (EndlessWorldData.get(level).isNightmareMode() ? 180L : 100L));
            } else {
                memory.remove("EndlessLastSeenUntil");
                memory.remove("EndlessSearchPathX");
                memory.remove("EndlessSearchPathY");
                memory.remove("EndlessSearchPathZ");
                return false;
            }
        }
        BlockPos lastSeen = new BlockPos(memory.getInt("EndlessLastSeenX"),
                memory.getInt("EndlessLastSeenY"), memory.getInt("EndlessLastSeenZ"));
        if (memory.getLong("EndlessHideUntil") >= now) {
            lastSeen = new BlockPos(memory.getInt("EndlessHideX"),
                    memory.getInt("EndlessHideY"), memory.getInt("EndlessHideZ"));
        }
        if (memory.getLong("EndlessFailedSearchUntil") > now) return false;
        if (!level.hasChunkAt(lastSeen)) {
            memory.remove("EndlessLastSeenUntil");
            return false;
        }
        if (enemy.blockPosition().distSqr(lastSeen) <= 9.0D) {
            int attempts = memory.getInt("EndlessSearchAttempts");
            if (attempts >= 8) {
                memory.remove("EndlessLastSeenUntil");
                memory.remove("EndlessSearchAttempts");
                memory.remove("EndlessSearchPathX");
                memory.remove("EndlessSearchPathY");
                memory.remove("EndlessSearchPathZ");
                return false;
            }
            if (memory.getLong("EndlessSearchWaitUntil") > now) return true;
            int[][] offsets = {{4, 0}, {-4, 0}, {0, 4}, {0, -4}, {3, 3}, {-3, 3}, {3, -3}, {-3, -3}};
            int[] offset = offsets[attempts];
            BlockPos waypoint = lastSeen.offset(offset[0], 0, offset[1]);
            memory.putInt("EndlessSearchAttempts", attempts + 1);
            memory.putLong("EndlessSearchWaitUntil", now + 35L);
            if (level.hasChunkAt(waypoint)) {
                enemy.getNavigation().moveTo(waypoint.getX() + 0.5D, waypoint.getY(),
                        waypoint.getZ() + 0.5D, 0.85D);
            }
            return true;
        }
        boolean changed = !memory.contains("EndlessSearchPathX")
                || memory.getInt("EndlessSearchPathX") != lastSeen.getX()
                || memory.getInt("EndlessSearchPathY") != lastSeen.getY()
                || memory.getInt("EndlessSearchPathZ") != lastSeen.getZ();
        if (changed || enemy.getNavigation().isDone()) {
            if (!enemy.getNavigation().moveTo(lastSeen.getX() + 0.5D, lastSeen.getY(),
                    lastSeen.getZ() + 0.5D, 1.0D)) {
                memory.putLong("EndlessFailedSearchUntil", now + 160L);
                memory.remove("EndlessLastSeenUntil");
                memory.remove("EndlessSearchPathX");
                memory.remove("EndlessSearchPathY");
                memory.remove("EndlessSearchPathZ");
                enemy.getNavigation().stop();
                return false;
            }
            memory.putInt("EndlessSearchPathX", lastSeen.getX());
            memory.putInt("EndlessSearchPathY", lastSeen.getY());
            memory.putInt("EndlessSearchPathZ", lastSeen.getZ());
        }
        return true;
    }

    public static void reportNoise(ServerLevel level, BlockPos pos, double radius) {
        double radiusSqr = radius * radius;
        AABB area = new AABB(pos).inflate(radius);
        long now = level.getGameTime();
        for (HollowEntity enemy : level.getEntitiesOfClass(HollowEntity.class, area,
                entity -> entity.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) <= radiusSqr)) {
            var memory = enemy.getPersistentData();
            long previousReport = memory.getLong("EndlessNoiseLastReport");
            double previousStrength = memory.getDouble("EndlessNoiseStrength");
            if (now - previousReport < 20L && radius <= previousStrength) continue;
            boolean newNoise = memory.getLong("EndlessNoiseUntil") < now
                    || memory.getInt("EndlessNoiseX") != pos.getX()
                    || memory.getInt("EndlessNoiseY") != pos.getY()
                    || memory.getInt("EndlessNoiseZ") != pos.getZ();
            if (newNoise) {
                memory.putInt("EndlessNoiseSearchAttempts", 0);
                memory.putLong("EndlessNoiseSearchWaitUntil", 0L);
                memory.remove("EndlessPathX");
                memory.remove("EndlessPathY");
                memory.remove("EndlessPathZ");
                memory.remove("EndlessFailedNoiseUntil");
            }
            memory.putInt("EndlessNoiseX", pos.getX());
            memory.putInt("EndlessNoiseY", pos.getY());
            memory.putInt("EndlessNoiseZ", pos.getZ());
            memory.putLong("EndlessNoiseUntil", now + 160L);
            memory.putLong("EndlessNoiseLastReport", now);
            memory.putDouble("EndlessNoiseStrength", radius);
            memory.putInt("EndlessRouteX", pos.getX());
            memory.putInt("EndlessRouteY", pos.getY());
            memory.putInt("EndlessRouteZ", pos.getZ());
            memory.putLong("EndlessRouteUntil", now + 600L);
        }
    }

    public static boolean investigateNoise(HollowEntity enemy, ServerLevel level) {
        var memory = enemy.getPersistentData();
        long now = level.getGameTime();
        long until = memory.getLong("EndlessNoiseUntil");
        BlockPos noise;
        if (memory.getLong("EndlessFailedNoiseUntil") > now) return false;
        if (until >= now) {
            noise = new BlockPos(memory.getInt("EndlessNoiseX"), memory.getInt("EndlessNoiseY"), memory.getInt("EndlessNoiseZ"));
        } else if (memory.getLong("EndlessRouteUntil") >= now) {
            noise = new BlockPos(memory.getInt("EndlessRouteX"), memory.getInt("EndlessRouteY"), memory.getInt("EndlessRouteZ"));
        } else {
            memory.remove("EndlessNoiseUntil");
            memory.remove("EndlessRouteUntil");
            return false;
        }
        if (!level.hasChunkAt(noise)) {
            memory.remove("EndlessNoiseUntil");
            memory.remove("EndlessRouteUntil");
            enemy.getNavigation().stop();
            return false;
        }
        if (enemy.blockPosition().distSqr(noise) <= 9.0D) {
            memory.remove("EndlessNoiseUntil");
            int attempts = memory.getInt("EndlessNoiseSearchAttempts");
            if (attempts >= 3) {
                memory.remove("EndlessRouteUntil");
                memory.remove("EndlessNoiseSearchAttempts");
                memory.remove("EndlessPathX");
                memory.remove("EndlessPathY");
                memory.remove("EndlessPathZ");
                return false;
            }
            if (memory.getLong("EndlessNoiseSearchWaitUntil") <= now) {
                int[][] offsets = {{3, 0}, {-3, 0}, {0, 3}};
                int[] offset = offsets[attempts];
                BlockPos waypoint = noise.offset(offset[0], 0, offset[1]);
                memory.putInt("EndlessNoiseSearchAttempts", attempts + 1);
                memory.putLong("EndlessNoiseSearchWaitUntil", now + 30L);
                if (level.hasChunkAt(waypoint)) {
                    enemy.getNavigation().moveTo(waypoint.getX() + 0.5D, waypoint.getY(),
                            waypoint.getZ() + 0.5D, 0.85D);
                }
            }
            return true;
        }
        boolean destinationChanged = !memory.contains("EndlessPathX")
                || memory.getInt("EndlessPathX") != noise.getX()
                || memory.getInt("EndlessPathY") != noise.getY()
                || memory.getInt("EndlessPathZ") != noise.getZ();
        if (destinationChanged || enemy.getNavigation().isDone()) {
            if (!enemy.getNavigation().moveTo(noise.getX() + 0.5D, noise.getY() + 0.5D, noise.getZ() + 0.5D, 1.05D)) {
                memory.putLong("EndlessFailedNoiseUntil", now + 200L);
                memory.remove("EndlessNoiseUntil");
                memory.remove("EndlessRouteUntil");
                memory.remove("EndlessPathX");
                memory.remove("EndlessPathY");
                memory.remove("EndlessPathZ");
                enemy.getNavigation().stop();
                return false;
            }
            memory.putInt("EndlessPathX", noise.getX());
            memory.putInt("EndlessPathY", noise.getY());
            memory.putInt("EndlessPathZ", noise.getZ());
        }
        return true;
    }

    public static boolean mineCorePath(HollowEntity enemy, ServerLevel level, BlockPos core) {
        EndlessWorldData data = EndlessWorldData.get(level);
        if (data.getWave() <= 10 || data.getPhase() != EndlessWorldData.Phase.INVASION) {
            clearMining(enemy, level);
            return false;
        }

        BlockPos siegeTarget = null;
        if (enemy instanceof SiegebreakerEntity breaker) {
            siegeTarget = coordinateSiege(breaker, level, core);
        } else {
            var memory = enemy.getPersistentData();
            if (memory.getLong("EndlessDamagedBlockUntil") >= level.getGameTime()) {
                BlockPos damaged = new BlockPos(memory.getInt("EndlessDamagedBlockX"),
                        memory.getInt("EndlessDamagedBlockY"), memory.getInt("EndlessDamagedBlockZ"));
                if (isMineableObstruction(level, damaged)) siegeTarget = damaged;
            }
            if (siegeTarget == null && memory.getLong("EndlessSiegeTargetUntil") >= level.getGameTime()) {
                BlockPos cached = new BlockPos(memory.getInt("EndlessSiegeTargetX"),
                        memory.getInt("EndlessSiegeTargetY"), memory.getInt("EndlessSiegeTargetZ"));
                if (isWeakPoint(level, cached)) siegeTarget = cached;
            }
            if (siegeTarget == null && level.getGameTime() >= memory.getLong("EndlessNextSiegeScan")) {
                boolean infrastructureRaider = groupRole(enemy) == 3;
                siegeTarget = findWeakPoint(level, core, enemy.blockPosition(), infrastructureRaider, groupRole(enemy));
                memory.putLong("EndlessNextSiegeScan",
                        level.getGameTime() + (siegeTarget == null ? 20L : 100L));
                if (siegeTarget != null) {
                    memory.putInt("EndlessSiegeTargetX", siegeTarget.getX());
                    memory.putInt("EndlessSiegeTargetY", siegeTarget.getY());
                    memory.putInt("EndlessSiegeTargetZ", siegeTarget.getZ());
                    memory.putLong("EndlessSiegeTargetUntil", level.getGameTime() + 100L);
                }
            }
        }
        BlockPos destination = siegeTarget == null ? core : siegeTarget;
        net.minecraft.world.phys.Vec3 direction = new net.minecraft.world.phys.Vec3(
                destination.getX() + 0.5D - enemy.getX(), 0.0D,
                destination.getZ() + 0.5D - enemy.getZ());
        double targetDistance = direction.horizontalDistance();
        if (targetDistance < 1.0D) return false;
        direction = direction.scale(1.0D / targetDistance);

        var memory = enemy.getPersistentData();
        long now = level.getGameTime();
        BlockPos obstruction = null;
        if (memory.contains("EndlessMiningX") && now < memory.getLong("EndlessMiningNextScan")) {
            BlockPos cachedMining = new BlockPos(memory.getInt("EndlessMiningX"),
                    memory.getInt("EndlessMiningY"), memory.getInt("EndlessMiningZ"));
            if (isMineableObstruction(level, cachedMining)) obstruction = cachedMining;
        }
        if (obstruction == null) {
            int bodyY = net.minecraft.util.Mth.floor(enemy.getY());
            int maxHeight = enemy.isRunner() ? 0 : 1;
            for (double distance = 0.9D; distance <= Math.min(12.0D, targetDistance); distance += 0.55D) {
                int x = net.minecraft.util.Mth.floor(enemy.getX() + direction.x * distance);
                int z = net.minecraft.util.Mth.floor(enemy.getZ() + direction.z * distance);
                for (int yOffset = 0; yOffset <= maxHeight; yOffset++) {
                    BlockPos candidate = new BlockPos(x, bodyY + yOffset, z);
                    if (!candidate.equals(core) && isMineableObstruction(level, candidate)) {
                        obstruction = candidate;
                        break;
                    }
                }
                if (obstruction != null) break;
            }
            memory.putLong("EndlessMiningNextScan", now + (EndlessWorldData.get(level).isNightmareMode() ? 10L : 20L));
        }

        if (obstruction == null) {
            clearMining(enemy, level);
            memory.putLong("EndlessMiningNextScan", now + 20L);
            return false;
        }
        if (!memory.contains("EndlessMiningX")
                || memory.getInt("EndlessMiningX") != obstruction.getX()
                || memory.getInt("EndlessMiningY") != obstruction.getY()
                || memory.getInt("EndlessMiningZ") != obstruction.getZ()) {
            clearMining(enemy, level);
            memory.putInt("EndlessMiningX", obstruction.getX());
            memory.putInt("EndlessMiningY", obstruction.getY());
            memory.putInt("EndlessMiningZ", obstruction.getZ());
            memory.putInt("EndlessMiningProgress", 0);
            enemy.triggerBreachAnimation();
        }

        enemy.getNavigation().stop();
        var state = level.getBlockState(obstruction);
        float hardness = state.getDestroySpeed(level, obstruction);
        boolean nightmare = EndlessWorldData.get(level).isNightmareMode();
        boolean breachSurge = nightmare && EndlessWorldData.get(level).getNightmareEvent().equals("BREACHING_SURGE");
        int requiredTicks = Math.max(4, Math.min(2400, (int) Math.ceil(hardness * (breachSurge ? 12.0D : nightmare ? 16.0D : 20.0D))));
        int miningRate = enemy instanceof SiegebreakerEntity ? (breachSurge ? 28 : nightmare ? 24 : 20)
                : groupRole(enemy) == 2 ? (breachSurge ? 22 : nightmare ? 18 : 15) : (breachSurge ? 15 : nightmare ? 12 : 10);
        int progress = memory.getInt("EndlessMiningProgress") + miningRate;
        memory.putInt("EndlessMiningProgress", progress);
        memory.putInt("EndlessDamagedBlockX", obstruction.getX());
        memory.putInt("EndlessDamagedBlockY", obstruction.getY());
        memory.putInt("EndlessDamagedBlockZ", obstruction.getZ());
        memory.putLong("EndlessDamagedBlockUntil", level.getGameTime() + 400L);
        level.destroyBlockProgress(enemy.getId(), obstruction,
                Math.min(9, (int) (progress * 10L / requiredTicks)));

        if (level.getGameTime() % 10L == 0L) {
            level.playSound(null, obstruction, state.getSoundType().getHitSound(),
                    net.minecraft.sounds.SoundSource.HOSTILE, 0.45F, 0.75F + enemy.getRandom().nextFloat() * 0.2F);
            level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(
                            net.minecraft.core.particles.ParticleTypes.BLOCK, state),
                    obstruction.getX() + 0.5D, obstruction.getY() + 0.5D, obstruction.getZ() + 0.5D,
                    4, 0.18D, 0.18D, 0.18D, 0.035D);
        }

        if (progress >= requiredTicks) {
            level.destroyBlockProgress(enemy.getId(), obstruction, -1);
            BlockPos breached = obstruction.immutable();
            level.destroyBlock(obstruction, false, enemy);
            for (HollowEntity ally : level.getEntitiesOfClass(HollowEntity.class,
                    new AABB(breached).inflate(24.0D), entity -> entity != enemy)) {
                var allyMemory = ally.getPersistentData();
                allyMemory.putInt("EndlessBreachX", breached.getX());
                allyMemory.putInt("EndlessBreachY", breached.getY());
                allyMemory.putInt("EndlessBreachZ", breached.getZ());
                allyMemory.putLong("EndlessBreachUntil", level.getGameTime() + 240L);
                allyMemory.remove("EndlessSiegeTargetUntil");
            }
            if (enemy instanceof SiegebreakerEntity) {
                for (BlockPos adjacent : BlockPos.betweenClosed(breached.offset(-1, 0, -1), breached.offset(1, 1, 1))) {
                    if (adjacent.equals(breached) || !isMineableObstruction(level, adjacent)) continue;
                    var adjacentState = level.getBlockState(adjacent);
                    if (adjacentState.getDestroySpeed(level, adjacent) <= 3.0F) {
                        level.destroyBlock(adjacent, false, enemy);
                    }
                }
            }
            memory.remove("EndlessMiningX");
            memory.remove("EndlessMiningY");
            memory.remove("EndlessMiningZ");
            memory.remove("EndlessMiningProgress");
            enemy.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        }
        return true;
    }

    private static boolean isMineableObstruction(ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return false;
        var state = level.getBlockState(pos);
        if (level.getBlockEntity(pos) != null
                && (!isWeakPoint(level, pos) || state.is(ModBlocks.BASE_CORE.get())
                || state.is(ModBlocks.SHOP_TERMINAL.get()))) return false;
        float hardness = state.getDestroySpeed(level, pos);
        return state.blocksMotion() && !state.isAir() && state.getFluidState().isEmpty()
                && hardness >= 0.0F && hardness <= 120.0F
                && !state.is(ModBlocks.BASE_CORE.get()) && !state.is(ModBlocks.SHOP_TERMINAL.get());
    }

    private static void clearMining(HollowEntity enemy, ServerLevel level) {
        var memory = enemy.getPersistentData();
        if (memory.contains("EndlessMiningX")) {
            BlockPos previous = new BlockPos(memory.getInt("EndlessMiningX"),
                    memory.getInt("EndlessMiningY"), memory.getInt("EndlessMiningZ"));
            level.destroyBlockProgress(enemy.getId(), previous, -1);
        }
        memory.remove("EndlessMiningX");
        memory.remove("EndlessMiningY");
        memory.remove("EndlessMiningZ");
        memory.remove("EndlessMiningProgress");
    }

    public static BlockPos coordinateSiege(SiegebreakerEntity leader, ServerLevel level, BlockPos core) {
        var memory = leader.getPersistentData();
        long now = level.getGameTime();
        BlockPos target = null;
        if (memory.getLong("EndlessSiegeTargetUntil") >= now) {
            BlockPos cached = new BlockPos(memory.getInt("EndlessSiegeTargetX"),
                    memory.getInt("EndlessSiegeTargetY"), memory.getInt("EndlessSiegeTargetZ"));
            if (isWeakPoint(level, cached)) target = cached;
        }
        if (target == null) {
            if (memory.getLong("EndlessNoWeakPointUntil") > now) return null;
            target = findWeakPoint(level, core, leader.blockPosition(), true);
            if (target == null) {
                memory.remove("EndlessSiegeTargetUntil");
                memory.putLong("EndlessNoWeakPointUntil", now + 60L);
                return null;
            }
            memory.remove("EndlessNoWeakPointUntil");
            for (SiegebreakerEntity ally : level.getEntitiesOfClass(
                    SiegebreakerEntity.class, new AABB(leader.blockPosition()).inflate(24.0D))) {
                ally.getPersistentData().putInt("EndlessSiegeTargetX", target.getX());
                ally.getPersistentData().putInt("EndlessSiegeTargetY", target.getY());
                ally.getPersistentData().putInt("EndlessSiegeTargetZ", target.getZ());
                ally.getPersistentData().putLong("EndlessSiegeTargetUntil", now + 160L);
            }
        }
        return target;
    }

    private static boolean isWeakPoint(ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return false;
        var state = level.getBlockState(pos);
        boolean structural = state.is(BlockTags.DOORS) || state.is(BlockTags.FENCES)
                || state.is(BlockTags.WALLS);
        return state.is(ModBlocks.REINFORCED_WALL.get())
                || structural && isExposedStructuralWeakPoint(level, pos)
                || state.is(ModBlocks.MACHINE_GUN_TURRET.get())
                || state.is(ModBlocks.SNIPER_TURRET.get())
                || state.is(ModBlocks.CANNON_TURRET.get())
                || state.is(ModBlocks.HEAVY_TURRET.get())
                || state.is(ModBlocks.SPIKE_TRAP.get())
                || state.is(ModBlocks.POWER_GENERATOR.get())
                || state.is(ModBlocks.ADVANCED_GENERATOR.get())
                || state.is(ModBlocks.AMMO_DEPOT.get())
                || state.is(ModBlocks.ARC_EMITTER.get())
                || state.is(ModBlocks.ELECTRIC_FENCE.get())
                || state.is(ModBlocks.POWER_CABLE.get())
                || state.is(ModBlocks.JUNCTION_BOX.get())
                || state.is(ModBlocks.TRANSFORMER.get())
                || state.is(ModBlocks.POWER_SWITCH.get())
                || state.is(ModBlocks.BATTERY_BANK.get())
                || state.is(ModBlocks.LARGE_BATTERY_BANK.get())
                || state.is(ModBlocks.CAPACITOR.get())
                || state.is(ModBlocks.DIESEL_BACKUP_GENERATOR.get())
                || state.is(ModBlocks.ELECTRICAL_BACKUP_GENERATOR.get());
    }

    public static BlockPos findWeakPoint(ServerLevel level, BlockPos core) {
        return findWeakPoint(level, core, core);
    }

    public static BlockPos findWeakPoint(ServerLevel level, BlockPos core, BlockPos enemy) {
        return findWeakPoint(level, core, enemy, true);
    }

    public static BlockPos findWeakPoint(ServerLevel level, BlockPos core, BlockPos enemy,
                                          boolean targetInfrastructure) {
        return findWeakPoint(level, core, enemy, targetInfrastructure, -1);
    }

    private static BlockPos findWeakPoint(ServerLevel level, BlockPos core, BlockPos enemy,
                                           boolean targetInfrastructure, int role) {
        long now = level.getGameTime();
        String cacheKey = core.asLong() + ":" + role + ":" + targetInfrastructure;
        Map<String, WeakPointCache> levelCache = WEAK_POINT_CACHE.computeIfAbsent(level, ignored -> new HashMap<>());
        WeakPointCache cached = levelCache.get(cacheKey);
        if (cached != null && cached.target() != null && !isWeakPoint(level, cached.target())) {
            levelCache.remove(cacheKey);
            cached = null;
        }
        if (cached != null && cached.target() != null && now < cached.expiresAt()) return cached.target();
        if (cached != null && now < cached.scanAfter()) return cached.target();
        long stagger = role < 0 ? 0L : Math.floorMod(role * 4, 20);
        if (cached == null && stagger > 0L) {
            levelCache.put(cacheKey, new WeakPointCache(null, now + 80L, now + stagger));
            return null;
        }
        BlockPos best = null;
        float bestScore = Float.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(core.offset(-10, -3, -10), core.offset(10, 3, 10))) {
            if (!level.hasChunkAt(pos) || pos.equals(core) || !isWeakPoint(level, pos)) continue;
            var state = level.getBlockState(pos);
            boolean infrastructure = state.is(ModBlocks.POWER_GENERATOR.get())
                    || state.is(ModBlocks.ADVANCED_GENERATOR.get())
                    || state.is(ModBlocks.AMMO_DEPOT.get())
                    || state.is(ModBlocks.POWER_CABLE.get())
                    || state.is(ModBlocks.JUNCTION_BOX.get())
                    || state.is(ModBlocks.TRANSFORMER.get())
                    || state.is(ModBlocks.POWER_SWITCH.get())
                    || state.is(ModBlocks.BATTERY_BANK.get())
                    || state.is(ModBlocks.LARGE_BATTERY_BANK.get())
                    || state.is(ModBlocks.CAPACITOR.get())
                    || state.is(ModBlocks.DIESEL_BACKUP_GENERATOR.get())
                    || state.is(ModBlocks.ELECTRICAL_BACKUP_GENERATOR.get());
            boolean breachTarget = state.is(ModBlocks.REINFORCED_WALL.get())
                    || state.is(BlockTags.DOORS) || state.is(BlockTags.FENCES) || state.is(BlockTags.WALLS);
            boolean turret = state.is(ModBlocks.MACHINE_GUN_TURRET.get())
                    || state.is(ModBlocks.SNIPER_TURRET.get())
                    || state.is(ModBlocks.CANNON_TURRET.get())
                    || state.is(ModBlocks.HEAVY_TURRET.get())
                    || state.is(ModBlocks.ARC_EMITTER.get());
            boolean defenseTarget = turret || state.is(ModBlocks.ELECTRIC_FENCE.get())
                    || state.is(ModBlocks.SPIKE_TRAP.get());
            boolean exposedStructure = isExposedStructuralWeakPoint(level, pos);
            if (infrastructure && !targetInfrastructure) continue;
            if (role == 2 && !breachTarget && !exposedStructure) continue;
            if (role == 3 && !infrastructure) continue;
            if (role == 4 && (!defenseTarget || turret && PowerNetwork.charge(level, pos) <= 0)) continue;
            double distance = Math.sqrt(pos.distSqr(core));
            if (distance < 2.0D || distance > 11.0D) continue;
            float hardness = state.getDestroySpeed(level, pos);
            if (hardness < 0.0F || hardness > 120.0F) continue;
            float priority = state.is(ModBlocks.POWER_GENERATOR.get())
                    || state.is(ModBlocks.ADVANCED_GENERATOR.get()) ? 0.0F
                    : state.is(ModBlocks.AMMO_DEPOT.get())
                    || state.is(ModBlocks.POWER_CABLE.get())
                    || state.is(ModBlocks.JUNCTION_BOX.get())
                    || state.is(ModBlocks.TRANSFORMER.get())
                    || state.is(ModBlocks.POWER_SWITCH.get())
                    || state.is(ModBlocks.BATTERY_BANK.get())
                    || state.is(ModBlocks.LARGE_BATTERY_BANK.get())
                    || state.is(ModBlocks.CAPACITOR.get())
                    || state.is(ModBlocks.DIESEL_BACKUP_GENERATOR.get())
                    || state.is(ModBlocks.ELECTRICAL_BACKUP_GENERATOR.get()) ? 1.0F
                    : turret ? 2.0F
                    : state.is(ModBlocks.ELECTRIC_FENCE.get()) ? 3.0F
                    : state.is(ModBlocks.SPIKE_TRAP.get()) ? 4.0F
                    : state.is(BlockTags.DOORS) ? 5.0F : 6.0F;
            float structuralBonus = exposedStructure
                    ? structuralExposure(level, pos) * -2.5F : 0.0F;
            float score = priority * 14.0F + hardness + structuralBonus
                    + (float) Math.abs(distance - 6.0D) * 0.18F
                    + (float) Math.sqrt(pos.distSqr(enemy)) * 0.025F;
            if (score < bestScore) {
                bestScore = score;
                best = pos.immutable();
            }
        }
        long cacheTicks = EndlessWorldData.get(level).isNightmareMode() ? 40L : 80L;
        levelCache.put(cacheKey, new WeakPointCache(best, now + cacheTicks, now + cacheTicks));
        return best;
    }

    private static boolean isExposedStructuralWeakPoint(ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return false;
        var state = level.getBlockState(pos);
        if (!state.blocksMotion() || state.isAir() || state.getDestroySpeed(level, pos) < 0.0F
                || state.getDestroySpeed(level, pos) > 30.0F
                || state.is(ModBlocks.BASE_CORE.get()) || state.is(ModBlocks.SHOP_TERMINAL.get())) return false;
        return state.is(ModBlocks.REINFORCED_WALL.get())
                || state.is(BlockTags.DOORS) || state.is(BlockTags.FENCES)
                || state.is(BlockTags.WALLS);
    }

    private static int structuralExposure(ServerLevel level, BlockPos pos) {
        int exposed = 0;
        for (net.minecraft.core.Direction direction : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            BlockPos neighbor = pos.relative(direction);
            if (level.hasChunkAt(neighbor) && !level.getBlockState(neighbor).blocksMotion()) exposed++;
        }
        if (!level.getBlockState(pos.below()).blocksMotion()) exposed += 2;
        return exposed;
    }

    public static boolean shouldThrottleDistantAI(HollowEntity enemy, ServerLevel level) {
        int updateSlot = Math.floorMod(enemy.getId(), 2) * 10;
        if (Math.floorMod(enemy.tickCount, 20) == updateSlot) return false;
        EndlessWorldData data = EndlessWorldData.get(level);
        if (data.hasCore() && enemy.distanceToSqr(data.getCorePos().getCenter()) <= 4096.0D) return false;
        for (net.minecraft.world.entity.player.Player player : level.players()) {
            if (player.isAlive() && !player.isCreative() && !player.isSpectator()
                    && enemy.distanceToSqr(player) <= 2304.0D) return false;
        }
        return true;
    }

    public static boolean moveToEntity(HollowEntity enemy, net.minecraft.world.entity.LivingEntity target,
                                       double speed, ServerLevel level) {
        var memory = enemy.getPersistentData();
        long now = level.getGameTime();
        boolean sameTarget = memory.getInt("EndlessMoveTargetId") == target.getId();
        if (sameTarget && now < memory.getLong("EndlessMoveNext")) return true;
        if (sameTarget && now < memory.getLong("EndlessMoveFailedUntil")) return true;
        boolean started = enemy.getNavigation().moveTo(target, speed);
        memory.putInt("EndlessMoveTargetId", target.getId());
        memory.putLong("EndlessMoveNext", now + 20L);
        if (!started) memory.putLong("EndlessMoveFailedUntil", now + 40L);
        else memory.remove("EndlessMoveFailedUntil");
        return started || sameTarget;
    }

    public static boolean moveToPosition(HollowEntity enemy, BlockPos destination,
                                         double speed, ServerLevel level) {
        var memory = enemy.getPersistentData();
        long now = level.getGameTime();
        boolean sameTarget = memory.getInt("EndlessMoveX") == destination.getX()
                && memory.getInt("EndlessMoveY") == destination.getY()
                && memory.getInt("EndlessMoveZ") == destination.getZ();
        if (enemy.blockPosition().distSqr(destination) <= 4.0D) return true;
        if (sameTarget && now < memory.getLong("EndlessMoveNext")) return true;
        if (sameTarget && now < memory.getLong("EndlessMoveFailedUntil")) return true;
        boolean started = enemy.getNavigation().moveTo(destination.getX() + 0.5D, destination.getY(),
                destination.getZ() + 0.5D, speed);
        memory.putInt("EndlessMoveX", destination.getX());
        memory.putInt("EndlessMoveY", destination.getY());
        memory.putInt("EndlessMoveZ", destination.getZ());
        memory.putLong("EndlessMoveNext", now + 20L);
        if (!started) memory.putLong("EndlessMoveFailedUntil", now + 40L);
        else memory.remove("EndlessMoveFailedUntil");
        return started || sameTarget;
    }

    public static int groupRole(HollowEntity enemy) {
        var memory = enemy.getPersistentData();
        if (!memory.contains("EndlessGroupRole")) {
            memory.putInt("EndlessGroupRole", Math.floorMod(enemy.getId(), 5));
        }
        return Math.floorMod(memory.getInt("EndlessGroupRole"), 5);
    }

    public static boolean coordinateGroupAttack(HollowEntity enemy, ServerLevel level, BlockPos core) {
        var memory = enemy.getPersistentData();
        long now = level.getGameTime();
        int role = groupRole(enemy);
        if (Math.floorMod(enemy.tickCount + enemy.getId(), 20) != 0) return false;

        boolean routeFailed = memory.getLong("EndlessMoveFailedUntil") > now
                || memory.getLong("EndlessFailedRouteUntil") > now;
        if (routeFailed && memory.getLong("EndlessStrategyRetryAt") <= now) {
            int strategy = Math.floorMod(memory.getInt("EndlessSquadStrategy") + 1, 4);
            memory.putInt("EndlessSquadStrategy", strategy);
            memory.putLong("EndlessSquadStrategyUntil", now + (EndlessWorldData.get(level).isNightmareMode() ? 360L : 240L));
            memory.putLong("EndlessStrategyRetryAt", now + (EndlessWorldData.get(level).isNightmareMode() ? 180L : 240L));
            memory.remove("EndlessMoveFailedUntil");
            memory.remove("EndlessFailedRouteUntil");
            for (HollowEntity ally : level.getEntitiesOfClass(HollowEntity.class,
                    enemy.getBoundingBox().inflate(24.0D), entity -> entity != enemy)) {
                var allyMemory = ally.getPersistentData();
                allyMemory.putInt("EndlessSquadStrategy", strategy);
                allyMemory.putLong("EndlessSquadStrategyUntil", now + 240L);
                allyMemory.putLong("EndlessStrategyRetryAt", now + 240L);
            }
        }

        if (role == 4 && (enemy.getTarget() == null || !enemy.getTarget().isAlive())) {
            net.minecraft.world.entity.player.Player defender = level.getEntitiesOfClass(
                    net.minecraft.world.entity.player.Player.class, enemy.getBoundingBox().inflate(22.0D),
                    player -> player.isAlive() && !player.isCreative() && !player.isSpectator()
                            && player.distanceToSqr(core.getCenter()) <= 576.0D
                            && enemy.hasLineOfSight(player))
                    .stream().min(java.util.Comparator.comparingDouble(enemy::distanceToSqr)).orElse(null);
            if (defender != null) {
                enemy.setTarget(defender);
                memory.putLong("EndlessDistractionUntil", now + 160L);
            }
        }

        if (role == 1 && (enemy.getTarget() == null || !enemy.getTarget().isAlive())) {
            HollowEntity specialist = level.getEntitiesOfClass(HollowEntity.class,
                            enemy.getBoundingBox().inflate(16.0D),
                            ally -> ally != enemy && (ally instanceof DisruptorEntity
                                    || ally instanceof SiegebreakerEntity || ally instanceof ClimberEntity))
                    .stream().min(java.util.Comparator.comparingDouble(enemy::distanceToSqr)).orElse(null);
            if (specialist != null && enemy.distanceToSqr(specialist) <= 144.0D) {
                net.minecraft.world.entity.player.Player threat = level.getEntitiesOfClass(
                        net.minecraft.world.entity.player.Player.class, specialist.getBoundingBox().inflate(10.0D),
                        player -> player.isAlive() && !player.isCreative() && !player.isSpectator()
                                && player.distanceToSqr(specialist) <= 100.0D)
                        .stream().min(java.util.Comparator.comparingDouble(specialist::distanceToSqr)).orElse(null);
                if (threat != null) enemy.setTarget(threat);
            }
        }

        net.minecraft.world.entity.LivingEntity target = enemy.getTarget();
        if (target != null && target.isAlive() && enemy.hasLineOfSight(target)
                && Math.floorMod(enemy.tickCount + enemy.getId(), 60) == 0) {
            for (HollowEntity ally : level.getEntitiesOfClass(HollowEntity.class,
                    enemy.getBoundingBox().inflate(24.0D), entity -> entity != enemy
                            && entity.getTarget() == null)) {
                var allyMemory = ally.getPersistentData();
                allyMemory.putInt("EndlessLastSeenX", net.minecraft.util.Mth.floor(target.getX()));
                allyMemory.putInt("EndlessLastSeenY", net.minecraft.util.Mth.floor(target.getY()));
                allyMemory.putInt("EndlessLastSeenZ", net.minecraft.util.Mth.floor(target.getZ()));
                allyMemory.putLong("EndlessLastSeenUntil", now + 160L);
            }
        }
        if (role == 1 && target != null && target.isAlive()) {
            if (memory.getLong("EndlessFlankUntil") > now) {
                BlockPos flank = new BlockPos(memory.getInt("EndlessFlankX"),
                        memory.getInt("EndlessFlankY"), memory.getInt("EndlessFlankZ"));
                if (enemy.blockPosition().distSqr(flank) > 4.0D) {
                    moveToPosition(enemy, flank, 1.08D, level);
                    return true;
                }
                memory.remove("EndlessFlankUntil");
            }
            if (enemy.distanceToSqr(target) > 36.0D) {
                net.minecraft.world.phys.Vec3 toward = target.position().subtract(enemy.position());
                if (toward.horizontalDistanceSqr() > 0.01D) {
                    toward = toward.normalize();
                    double side = Math.floorMod(enemy.getId(), 2) == 0 ? 1.0D : -1.0D;
                    BlockPos flank = BlockPos.containing(target.getX() - toward.z * side * 4.0D,
                            target.getY(), target.getZ() + toward.x * side * 4.0D);
                    if (level.hasChunkAt(flank) && enemy.blockPosition().distSqr(flank) > 9.0D) {
                        memory.putInt("EndlessFlankX", flank.getX());
                        memory.putInt("EndlessFlankY", flank.getY());
                        memory.putInt("EndlessFlankZ", flank.getZ());
                        memory.putLong("EndlessFlankUntil", now + 80L);
                        moveToPosition(enemy, flank, 1.08D, level);
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public static void rememberHidingPlayers(HollowEntity enemy, ServerLevel level) {
        if (Math.floorMod(enemy.tickCount + enemy.getId(), 80) != 0) return;
        var memory = enemy.getPersistentData();
        long now = level.getGameTime();
        for (net.minecraft.world.entity.player.Player player : level.getEntitiesOfClass(
                net.minecraft.world.entity.player.Player.class, enemy.getBoundingBox().inflate(16.0D),
                player -> player.isAlive() && !player.isCreative() && !player.isSpectator()
                        && player.isCrouching()
                        && player.getDeltaMovement().horizontalDistanceSqr() < 0.0025D)) {
            int x = net.minecraft.util.Mth.floor(player.getX());
            int y = net.minecraft.util.Mth.floor(player.getY());
            int z = net.minecraft.util.Mth.floor(player.getZ());
            boolean sameSpot = memory.contains("EndlessObservedHideX")
                    && Math.abs(memory.getInt("EndlessObservedHideX") - x) <= 2
                    && Math.abs(memory.getInt("EndlessObservedHideY") - y) <= 1
                    && Math.abs(memory.getInt("EndlessObservedHideZ") - z) <= 2;
            if (sameSpot && now - memory.getLong("EndlessHideObservedAt") >= 160L) {
                memory.putInt("EndlessKnownHideCount", Math.min(5,
                        memory.getInt("EndlessKnownHideCount") + 1));
            } else if (!sameSpot) {
                memory.putInt("EndlessKnownHideCount", 1);
            }
            memory.putInt("EndlessObservedHideX", x);
            memory.putInt("EndlessObservedHideY", y);
            memory.putInt("EndlessObservedHideZ", z);
            memory.putLong("EndlessHideObservedAt", now);
            if (memory.getInt("EndlessKnownHideCount") >= 2) {
                memory.putInt("EndlessKnownHideX", x);
                memory.putInt("EndlessKnownHideY", y);
                memory.putInt("EndlessKnownHideZ", z);
                memory.putLong("EndlessKnownHideUntil", now + (EndlessWorldData.get(level).isNightmareMode() ? 1800L : 1200L));
            }
        }
    }

    public static boolean retreatOrReengage(HollowEntity enemy, ServerLevel level,
                                             net.minecraft.world.entity.LivingEntity target) {
        var memory = enemy.getPersistentData();
        long now = level.getGameTime();
        long retreatUntil = memory.getLong("EndlessRetreatUntil");
        if (retreatUntil > now) {
            BlockPos retreat = new BlockPos(memory.getInt("EndlessRetreatX"),
                    memory.getInt("EndlessRetreatY"), memory.getInt("EndlessRetreatZ"));
            if (enemy.blockPosition().distSqr(retreat) > 4.0D
                    && (enemy.getNavigation().isDone()
                    || !memory.contains("EndlessRetreatPathX")
                    || memory.getInt("EndlessRetreatPathX") != retreat.getX()
                    || memory.getInt("EndlessRetreatPathZ") != retreat.getZ())) {
                enemy.getNavigation().moveTo(retreat.getX() + 0.5D, retreat.getY(),
                        retreat.getZ() + 0.5D, 1.15D);
                memory.putInt("EndlessRetreatPathX", retreat.getX());
                memory.putInt("EndlessRetreatPathZ", retreat.getZ());
            } else if (enemy.blockPosition().distSqr(retreat) <= 4.0D) {
                enemy.getNavigation().stop();
            }
            return true;
        }
        if (retreatUntil > 0L) {
            memory.remove("EndlessRetreatUntil");
            memory.remove("EndlessRetreatPathX");
            memory.remove("EndlessRetreatPathZ");
            net.minecraft.world.phys.Vec3 toward = target.position().subtract(enemy.position());
            if (toward.horizontalDistanceSqr() < 0.01D) {
                toward = new net.minecraft.world.phys.Vec3(1.0D, 0.0D, 0.0D);
            }
            toward = toward.normalize();
            BlockPos returnRoute = BlockPos.containing(target.getX() - toward.z * 6.0D,
                    target.getY(), target.getZ() + toward.x * 6.0D);
            memory.putInt("EndlessReengageX", returnRoute.getX());
            memory.putInt("EndlessReengageY", returnRoute.getY());
            memory.putInt("EndlessReengageZ", returnRoute.getZ());
            memory.putLong("EndlessReengageUntil", now + 160L);
        }
        long reengageUntil = memory.getLong("EndlessReengageUntil");
        if (reengageUntil > now) {
            BlockPos route = new BlockPos(memory.getInt("EndlessReengageX"),
                    memory.getInt("EndlessReengageY"), memory.getInt("EndlessReengageZ"));
            if (enemy.blockPosition().distSqr(route) <= 9.0D) {
                memory.remove("EndlessReengageUntil");
                return false;
            }
            if (enemy.getNavigation().isDone()
                    && !enemy.getNavigation().moveTo(route.getX() + 0.5D, route.getY(),
                    route.getZ() + 0.5D, 1.05D)) {
                memory.remove("EndlessReengageUntil");
                memory.putLong("EndlessFailedRouteUntil", now + 200L);
                return false;
            }
            return true;
        }
        memory.remove("EndlessReengageUntil");
        if (enemy.getHealth() > enemy.getMaxHealth() * 0.30F
                || now < memory.getLong("EndlessRetreatCooldown")) return false;
        net.minecraft.world.phys.Vec3 away = enemy.position().subtract(target.position());
        if (away.horizontalDistanceSqr() < 0.01D) {
            away = new net.minecraft.world.phys.Vec3(
                    Math.floorMod(enemy.getId(), 2) == 0 ? 1.0D : -1.0D, 0.0D, 0.0D);
        }
        away = away.normalize();
        BlockPos retreat = BlockPos.containing(enemy.getX() + away.x * 8.0D,
                enemy.getY(), enemy.getZ() + away.z * 8.0D);
        if (!level.hasChunkAt(retreat)) return false;
        memory.putInt("EndlessRetreatX", retreat.getX());
        memory.putInt("EndlessRetreatY", retreat.getY());
        memory.putInt("EndlessRetreatZ", retreat.getZ());
        memory.putLong("EndlessRetreatUntil", now + 80L);
        memory.putLong("EndlessRetreatCooldown", now + 600L);
        enemy.getNavigation().stop();
        return true;
    }

    public static boolean stalkBase(HollowEntity enemy, ServerLevel level, BlockPos core) {
        if (groupRole(enemy) != 0) return false;
        var memory = enemy.getPersistentData();
        long now = level.getGameTime();
        if (now < memory.getLong("EndlessStalkCooldown")) return false;
        if (memory.getInt("EndlessStalkCount") >= 3) {
            memory.putLong("EndlessStalkCooldown", now + 600L);
            memory.putInt("EndlessStalkCount", 0);
            memory.remove("EndlessStalkUntil");
            memory.remove("EndlessStalkWatchUntil");
            return false;
        }
        if (!memory.contains("EndlessStalkX")) {
            int point = Math.floorMod(enemy.getId() + memory.getInt("EndlessStalkCount") * 3, 8);
            double angle = point * Math.PI / 4.0D;
            BlockPos watch = BlockPos.containing(core.getX() + Math.cos(angle) * 13.0D,
                    core.getY(), core.getZ() + Math.sin(angle) * 13.0D);
            if (!level.hasChunkAt(watch)) {
                memory.putLong("EndlessStalkCooldown", now + 200L);
                return false;
            }
            memory.putInt("EndlessStalkX", watch.getX());
            memory.putInt("EndlessStalkY", watch.getY());
            memory.putInt("EndlessStalkZ", watch.getZ());
            memory.putLong("EndlessStalkUntil", now + 180L);
        }
        BlockPos watch = new BlockPos(memory.getInt("EndlessStalkX"),
                memory.getInt("EndlessStalkY"), memory.getInt("EndlessStalkZ"));
        if (enemy.blockPosition().distSqr(watch) <= 9.0D) {
            enemy.getNavigation().stop();
            if (!memory.contains("EndlessStalkWatchUntil")) {
                memory.putLong("EndlessStalkWatchUntil", now + 60L);
            }
            if (now >= memory.getLong("EndlessStalkWatchUntil")) {
                memory.putInt("EndlessStalkCount", memory.getInt("EndlessStalkCount") + 1);
                memory.remove("EndlessStalkX");
                memory.remove("EndlessStalkY");
                memory.remove("EndlessStalkZ");
                memory.remove("EndlessStalkUntil");
                memory.remove("EndlessStalkWatchUntil");
            }
            return true;
        }
        if (now >= memory.getLong("EndlessStalkUntil")) {
            memory.remove("EndlessStalkX");
            memory.remove("EndlessStalkY");
            memory.remove("EndlessStalkZ");
            memory.remove("EndlessStalkUntil");
            return false;
        }
        if (enemy.getNavigation().isDone()
                && !enemy.getNavigation().moveTo(watch.getX() + 0.5D, watch.getY(),
                watch.getZ() + 0.5D, 0.82D)) {
            memory.remove("EndlessStalkX");
            memory.remove("EndlessStalkY");
            memory.remove("EndlessStalkZ");
            memory.putLong("EndlessStalkCooldown", now + 200L);
            return false;
        }
        return true;
    }

    public static boolean avoidNearbyDefenses(HollowEntity enemy, ServerLevel level, BlockPos destination) {
        var memory = enemy.getPersistentData();
        long now = level.getGameTime();
        if (now < memory.getLong("EndlessHazardAvoidUntil")) {
            BlockPos detour = new BlockPos(memory.getInt("EndlessHazardDetourX"),
                    memory.getInt("EndlessHazardDetourY"), memory.getInt("EndlessHazardDetourZ"));
            if (enemy.blockPosition().distSqr(detour) <= 4.0D) {
                memory.remove("EndlessHazardAvoidUntil");
                return false;
            }
            if (enemy.getNavigation().isDone()) {
                enemy.getNavigation().moveTo(detour.getX() + 0.5D, detour.getY(),
                        detour.getZ() + 0.5D, 1.0D);
            }
            return true;
        }
        if (!memory.contains("EndlessNextHazardScan")) {
            memory.putLong("EndlessNextHazardScan", now + Math.floorMod(enemy.getId(), 40));
            return false;
        }
        if (now < memory.getLong("EndlessNextHazardScan")) return false;
        memory.putLong("EndlessNextHazardScan", now + 80L);
        BlockPos hazard = null;
        for (BlockPos pos : BlockPos.betweenClosed(enemy.blockPosition().offset(-2, -1, -2),
                enemy.blockPosition().offset(2, 1, 2))) {
            if (!level.hasChunkAt(pos)) continue;
            var state = level.getBlockState(pos);
            boolean poweredTurret = (state.is(ModBlocks.MACHINE_GUN_TURRET.get())
                    || state.is(ModBlocks.SNIPER_TURRET.get())
                    || state.is(ModBlocks.CANNON_TURRET.get())
                    || state.is(ModBlocks.HEAVY_TURRET.get()))
                    && groupRole(enemy) != 4 && PowerNetwork.charge(level, pos) > 0;
            if (state.is(ModBlocks.SPIKE_TRAP.get()) || state.is(ModBlocks.ELECTRIC_FENCE.get())
                    || poweredTurret) {
                hazard = pos.immutable();
                break;
            }
        }
        if (hazard == null) return false;
        net.minecraft.world.phys.Vec3 toward = new net.minecraft.world.phys.Vec3(
                destination.getX() - enemy.getX(), 0.0D, destination.getZ() - enemy.getZ());
        if (toward.horizontalDistanceSqr() < 0.01D) return false;
        toward = toward.normalize();
        for (int side : new int[]{-1, 1}) {
            int x = net.minecraft.util.Mth.floor(enemy.getX() - toward.z * side * 3.0D);
            int z = net.minecraft.util.Mth.floor(enemy.getZ() + toward.x * side * 3.0D);
            BlockPos detour = new BlockPos(x, enemy.blockPosition().getY(), z);
            if (!level.hasChunkAt(detour) || !level.getBlockState(detour).isAir()
                    || !level.getBlockState(detour.below()).blocksMotion()) continue;
            memory.putInt("EndlessHazardDetourX", detour.getX());
            memory.putInt("EndlessHazardDetourY", detour.getY());
            memory.putInt("EndlessHazardDetourZ", detour.getZ());
            memory.putLong("EndlessHazardAvoidUntil", now + 100L);
            enemy.getNavigation().moveTo(detour.getX() + 0.5D, detour.getY(),
                    detour.getZ() + 0.5D, 1.0D);
            return true;
        }
        memory.putLong("EndlessFailedRouteUntil", now + 200L);
        return false;
    }

    public static boolean followBreach(HollowEntity enemy, ServerLevel level) {
        var memory = enemy.getPersistentData();
        long until = memory.getLong("EndlessBreachUntil");
        if (until < level.getGameTime()) return false;
        BlockPos breach = new BlockPos(memory.getInt("EndlessBreachX"),
                memory.getInt("EndlessBreachY"), memory.getInt("EndlessBreachZ"));
        if (!level.hasChunkAt(breach)) {
            memory.remove("EndlessBreachUntil");
            return false;
        }
        if (enemy.blockPosition().distSqr(breach) <= 4.0D) {
            memory.remove("EndlessBreachUntil");
            memory.remove("EndlessBreachPathX");
            memory.remove("EndlessBreachPathZ");
            return false;
        }
        if (enemy.getNavigation().isDone()
                || !memory.contains("EndlessBreachPathX")
                || memory.getInt("EndlessBreachPathX") != breach.getX()
                || memory.getInt("EndlessBreachPathZ") != breach.getZ()) {
            if (!enemy.getNavigation().moveTo(breach.getX() + 0.5D, breach.getY(),
                    breach.getZ() + 0.5D, 1.05D)) {
                memory.remove("EndlessBreachUntil");
                return false;
            }
            memory.putInt("EndlessBreachPathX", breach.getX());
            memory.putInt("EndlessBreachPathZ", breach.getZ());
        }
        return true;
    }

    public static boolean avoidBoatTrap(HollowEntity enemy, ServerLevel level) {
        var memory = enemy.getPersistentData();
        long now = level.getGameTime();
        long avoidUntil = memory.getLong("EndlessBoatAvoidUntil");
        if (now < avoidUntil) {
            BlockPos detour = new BlockPos(memory.getInt("EndlessBoatDetourX"),
                    memory.getInt("EndlessBoatDetourY"), memory.getInt("EndlessBoatDetourZ"));
            if (enemy.blockPosition().distSqr(detour) <= 4.0D) {
                memory.remove("EndlessBoatAvoidUntil");
                return false;
            }
            if (enemy.getNavigation().isDone()) {
                enemy.getNavigation().moveTo(detour.getX() + 0.5D, detour.getY(),
                        detour.getZ() + 0.5D, 1.0D);
            }
            return true;
        }
        if (now < memory.getLong("EndlessNextBoatScan")) return false;
        memory.putLong("EndlessNextBoatScan", now + 20L + Math.floorMod(enemy.getId(), 20));
        Boat boat = level.getEntitiesOfClass(Boat.class, enemy.getBoundingBox().inflate(4.0D),
                entity -> entity.getPassengers().isEmpty()
                        && entity.distanceToSqr(enemy) <= 10.0D)
                .stream().min(java.util.Comparator.comparingDouble(enemy::distanceToSqr)).orElse(null);
        if (boat == null) return false;
        net.minecraft.world.phys.Vec3 away = enemy.position().subtract(boat.position());
        if (away.horizontalDistanceSqr() < 0.01D) away = new net.minecraft.world.phys.Vec3(1, 0, 0);
        away = away.normalize();
        BlockPos detour = enemy.blockPosition().offset(
                net.minecraft.util.Mth.floor(away.x * 4.0D),
                0, net.minecraft.util.Mth.floor(away.z * 4.0D));
        memory.putInt("EndlessBoatDetourX", detour.getX());
        memory.putInt("EndlessBoatDetourY", detour.getY());
        memory.putInt("EndlessBoatDetourZ", detour.getZ());
        enemy.getNavigation().moveTo(detour.getX() + 0.5D, detour.getY(), detour.getZ() + 0.5D, 1.0D);
        memory.putLong("EndlessBoatAvoidUntil", now + 30L);
        return true;
    }

    public static BlockPos siegeApproach(HollowEntity enemy, BlockPos core) {
        if (enemy.blockPosition().distSqr(core) <= 25.0D) return core;
        int strategy = enemy.getPersistentData().getLong("EndlessSquadStrategyUntil") >= enemy.level().getGameTime()
                ? enemy.getPersistentData().getInt("EndlessSquadStrategy") : 0;
        int lane = enemy.getPersistentData().contains("EndlessAdaptiveLane")
                ? Math.floorMod(enemy.getPersistentData().getInt("EndlessAdaptiveLane") + strategy, 4)
                : Math.floorMod((groupRole(enemy) == 1
                ? enemy.getId() + 2 : enemy.getId()) + strategy, 4);
        return switch (lane) {
            case 0 -> core.north(4);
            case 1 -> core.east(4);
            case 2 -> core.south(4);
            default -> core.west(4);
        };
    }
}
