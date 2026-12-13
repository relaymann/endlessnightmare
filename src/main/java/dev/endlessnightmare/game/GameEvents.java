package dev.endlessnightmare.game;

import dev.endlessnightmare.EndlessNightmare;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraft.tags.BlockTags;
import dev.endlessnightmare.registry.ModBlocks;
import net.minecraft.world.InteractionHand;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import java.util.Locale;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = EndlessNightmare.MOD_ID)
public final class GameEvents {
    private GameEvents() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        EndlessWorldData data = EndlessWorldData.get(level);
        data.initialize(level.getGameTime(), level);
        if (level.getGameTime() % 20L == 0L) {
            data.tick(level);
            WaveSpawnDirector.tick(level, data);
        }
        if (level.getGameTime() % 600L == 0L) {
            StrayEncounterDirector.tick(level, data);
        }
    }


    private static boolean affectsPowerNetwork(net.minecraft.world.level.block.state.BlockState state) {
        return state.is(ModBlocks.POWER_GENERATOR.get())
                || state.is(ModBlocks.ADVANCED_GENERATOR.get())
                || state.is(ModBlocks.POWER_CABLE.get())
                || state.is(ModBlocks.ELECTRIC_FENCE.get())
                || state.is(ModBlocks.RESEARCH_STATION.get())
                || state.is(ModBlocks.SPIKE_TRAP.get())
                || state.is(ModBlocks.MACHINE_GUN_TURRET.get())
                || state.is(ModBlocks.SNIPER_TURRET.get())
                || state.is(ModBlocks.CANNON_TURRET.get())
                || state.is(ModBlocks.HEAVY_TURRET.get())
                || state.is(ModBlocks.AMMO_DEPOT.get())
                || state.is(ModBlocks.JUNCTION_BOX.get())
                || state.is(ModBlocks.TRANSFORMER.get())
                || state.is(ModBlocks.POWER_SWITCH.get())
                || state.is(ModBlocks.BATTERY_BANK.get())
                || state.is(ModBlocks.LARGE_BATTERY_BANK.get())
                || state.is(ModBlocks.CAPACITOR.get())
                || state.is(ModBlocks.DIESEL_BACKUP_GENERATOR.get())
                || state.is(ModBlocks.ELECTRICAL_BACKUP_GENERATOR.get());
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            var state = level.getBlockState(event.getPos());
            if (state.is(ModBlocks.BASE_CORE.get())) {
                EndlessWorldData.get(level).failWorld(level, "The Base Core has been destroyed.");
                return;
            }
            if (affectsPowerNetwork(state)) PowerNetwork.invalidate(level);
            EnemyTactics.reportNoise(level, event.getPos(), 24.0D);
        }
    }

    @SubscribeEvent
    public static void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            if (affectsPowerNetwork(level.getBlockState(event.getPos()))) PowerNetwork.invalidate(level);
            EnemyTactics.reportNoise(level, event.getPos(), 20.0D);
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawnDelay(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)
                || !player.getPersistentData().getBoolean("EndlessRespawning")
                || !(player.level() instanceof ServerLevel level)) {
            return;
        }

        long now = level.getServer().overworld().getGameTime();
        long remaining = player.getPersistentData().getLong("EndlessRespawnAt") - now;
        if (remaining > 0L) {
            if (player.tickCount % 20 == 0) {
                player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "Respawning in " + ((remaining + 19L) / 20L) + " seconds"), true);
            }
            return;
        }

        double x = player.getPersistentData().getDouble("EndlessRespawnX");
        double y = player.getPersistentData().getDouble("EndlessRespawnY");
        double z = player.getPersistentData().getDouble("EndlessRespawnZ");
        String dimension = player.getPersistentData().getString("EndlessRespawnDimension");
        int gameModeId = player.getPersistentData().getInt("EndlessRespawnGameMode");
        ServerLevel respawnLevel = level;
        if (!dimension.isEmpty()) {
            for (ServerLevel candidate : level.getServer().getAllLevels()) {
                if (candidate.dimension().location().toString().equals(dimension)) {
                    respawnLevel = candidate;
                    break;
                }
            }
        }
        player.getPersistentData().remove("EndlessRespawning");
        player.getPersistentData().remove("EndlessRespawnAt");
        player.getPersistentData().remove("EndlessRespawnX");
        player.getPersistentData().remove("EndlessRespawnY");
        player.getPersistentData().remove("EndlessRespawnZ");
        player.getPersistentData().remove("EndlessRespawnDimension");
        player.getPersistentData().remove("EndlessRespawnGameMode");
        player.teleportTo(respawnLevel, x, y, z, java.util.Set.of(),
                player.getYRot(), player.getXRot());
        player.setGameMode(net.minecraft.world.level.GameType.byId(gameModeId));
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);
        player.setDeltaMovement(0.0D, 0.0D, 0.0D);
        player.displayClientMessage(net.minecraft.network.chat.Component.literal("You have respawned."), true);
        level.getServer().getPlayerList().broadcastSystemMessage(
                net.minecraft.network.chat.Component.literal(player.getGameProfile().getName() + " has respawned."),
                false);
    }

    @SubscribeEvent
    public static void onPlayerFootsteps(PlayerTickEvent.Post event) {
        if (event.getEntity().isCreative() || event.getEntity().isSpectator()
                || event.getEntity().tickCount % 20 != 0 || !event.getEntity().onGround()
                || event.getEntity().getDeltaMovement().horizontalDistanceSqr() < 0.012D
                || !(event.getEntity().level() instanceof ServerLevel level)) {
            return;
        }
        double radius = event.getEntity().isCrouching() ? 7.0D
                : event.getEntity().isSprinting() ? 28.0D : 15.0D;
        EnemyTactics.reportNoise(level, event.getEntity().blockPosition(), radius);
    }


    @SubscribeEvent
    public static void onPowerReadout(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND
                || !(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)
                || !(event.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = event.getPos();
        var state = level.getBlockState(pos);
        if (state.is(ModBlocks.POWER_GENERATOR.get()) || state.is(ModBlocks.ADVANCED_GENERATOR.get())) {
            int output = PowerNetwork.getGeneratorOutputWatts(level, pos);
            int supplied = PowerNetwork.getGeneratorSuppliedWatts(level, pos);
            int available = PowerNetwork.getAvailableWatts(level, pos);
            player.displayClientMessage(Component.literal(String.format(Locale.ROOT,
                    "Generator · %,d W output · %,d W load · %,d W available",
                    output, supplied, available)), true);
            event.setCanceled(true);
            return;
        }
        if (state.is(ModBlocks.RESEARCH_STATION.get())) {
            int watts = PowerNetwork.getResearchStationWatts(level, pos);
            double points = EndlessWorldData.get(level).getResearchPoints(player.getUUID());
            player.displayClientMessage(Component.literal(String.format(Locale.ROOT,
                    "Research Station · %,d W · %.1f RP/s · %.1f RP", watts, watts / 100.0D, points)), true);
            event.setCanceled(true);
            return;
        }
        int demand = PowerNetwork.getMachineDemandWatts(level, pos);
        if (demand > 0) {
            int received = PowerNetwork.getMachineReceivedWatts(level, pos);
            double speed = PowerNetwork.getMachineSpeedMultiplier(level, pos) * 100.0D;
            String status = received <= 0 ? "OFFLINE" : String.format(Locale.ROOT, "%.0f%% speed", speed);
            player.displayClientMessage(Component.literal(String.format(Locale.ROOT,
                    "Power · %,d W / %,d W · %s", received, demand, status)), true);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onDoorInteraction(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel() instanceof ServerLevel level
                && level.getBlockState(event.getPos()).is(BlockTags.DOORS)) {
            EnemyTactics.reportNoise(level, event.getPos(), 20.0D);
        }
    }

    @SubscribeEvent
    public static void onPlayerAttack(AttackEntityEvent event) {
        if (event.getEntity().level() instanceof ServerLevel level
                && !event.getEntity().isCreative() && !event.getEntity().isSpectator()) {
            EnemyTactics.reportNoise(level, event.getEntity().blockPosition(), 22.0D);
        }
    }

    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level) {
            var affectedBlocks = event.getExplosion().getToBlow();
            for (BlockPos pos : affectedBlocks) {
                if (level.getBlockState(pos).is(ModBlocks.BASE_CORE.get())) {
                    EndlessWorldData.get(level).failWorld(level, "The Base Core has been destroyed.");
                    break;
                }
            }
            affectedBlocks.stream().findFirst()
                    .ifPresent(pos -> EnemyTactics.reportNoise(level, pos, 48.0D));
        }
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity().level() instanceof ServerLevel level) {
            EndlessWorldData data = EndlessWorldData.get(level);
            net.minecraft.server.level.ServerPlayer player = (net.minecraft.server.level.ServerPlayer) event.getEntity();
            if (data.isFailed()) {
                player.connection.disconnect(net.minecraft.network.chat.Component.literal("This Endless Nightmare world is locked."));
                return;
            }
            String state = switch (data.getPhase()) {
                case WAITING_FOR_CORE -> "Place the Base Core before the deadline.";
                case PREPARATION -> {
                    long seconds = data.getRemainingTicks(level.getServer().overworld().getGameTime()) / 20L;
                    yield "Preparation: " + (seconds / 60L) + "m " + (seconds % 60L) + "s remaining.";
                }
                case INVASION -> "Invasion " + data.getWave() + " · " + data.getWaveEnemiesAlive()
                        + " active · " + data.getWaveEnemiesToSpawn() + " yet to spawn.";
                case FAILED -> "This world is locked.";
            };
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "Endless Nightmare · " + state + " Base Core: " + data.getCoreHealth() + "% · Coins: "
                            + String.format("%.2f", data.getCoins(player.getUUID()))));
        }
    }
}
