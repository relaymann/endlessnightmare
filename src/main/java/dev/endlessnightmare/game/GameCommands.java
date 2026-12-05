package dev.endlessnightmare.game;

import com.mojang.brigadier.Command;
import dev.endlessnightmare.EndlessNightmare;
import dev.endlessnightmare.config.ENConfig;
import dev.endlessnightmare.registry.ModItems;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@EventBusSubscriber(modid = EndlessNightmare.MOD_ID)
public final class GameCommands {
    private GameCommands() {
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("base")
                .executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    ServerLevel level = player.serverLevel();
                    EndlessWorldData data = EndlessWorldData.get(level);
                    if (level != level.getServer().overworld()) {
                        context.getSource().sendFailure(Component.literal("The Base Core must be placed in the Overworld."));
                        return 0;
                    }
                    if (data.isFailed() || data.hasCore()) {
                        context.getSource().sendFailure(Component.literal("A Base Core cannot be issued in this world."));
                        return 0;
                    }
                    net.minecraft.world.item.ItemStack core = ModItems.BASE_CORE.get().getDefaultInstance();
                    if (!player.getInventory().add(core)) {
                        player.drop(core, false);
                    }
                    context.getSource().sendSuccess(() -> Component.literal("Base Core received. Place it on a solid surface."), false);
                    return Command.SINGLE_SUCCESS;
                }));

        event.getDispatcher().register(Commands.literal("skip")
                .executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    ServerLevel level = player.serverLevel();
                    EndlessWorldData data = EndlessWorldData.get(level);
                    if (data.getPhase() != EndlessWorldData.Phase.PREPARATION) {
                        context.getSource().sendFailure(Component.literal("There is no preparation period to skip."));
                        return 0;
                    }
                    data.skipPreparation(level);
                    return Command.SINGLE_SUCCESS;
                }));

        event.getDispatcher().register(Commands.literal("status")
                .executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    ServerLevel level = player.serverLevel();
                    EndlessWorldData data = EndlessWorldData.get(level);
                    String state = switch (data.getPhase()) {
                        case WAITING_FOR_CORE -> "Waiting for Base Core";
                        case PREPARATION -> "Preparation";
                        case INVASION -> "Invasion";
                        case FAILED -> "World locked";
                    };
                    if (!data.hasCore()) {
                        context.getSource().sendSuccess(() -> Component.literal(state + " | Wave " + data.getWave() + " | Base Core not placed"), false);
                        return Command.SINGLE_SUCCESS;
                    }
                    if (data.getPhase() == EndlessWorldData.Phase.INVASION) {
                        context.getSource().sendSuccess(() -> Component.literal(
                                state + " | Wave " + data.getWave() + " | " + data.getWaveEnemiesRemaining() + " enemies remaining | Core " + data.getCoreHealth() + "%"), false);
                        return Command.SINGLE_SUCCESS;
                    }
                    long seconds = data.getRemainingTicks(level.getGameTime()) / 20L;
                    context.getSource().sendSuccess(() -> Component.literal(
                            state + " | Wave " + data.getWave() + " | " + (seconds / 60L) + "m " + (seconds % 60L) + "s remaining | Core " + data.getCoreHealth() + "%"), false);
                    return Command.SINGLE_SUCCESS;
                }));

        event.getDispatcher().register(Commands.literal("shop")
                .executes(context -> {
                    context.getSource().sendSuccess(() -> Component.literal(
                            "Machine Gun Turret: " + ENConfig.MACHINE_GUN_TURRET_PRICE.get()
                                    + " coins (/shop buy turret). Core repair: " + ENConfig.CORE_REPAIR_PRICE.get()
                                    + " coins per 10 health (/shop repair)."), false);
                    return Command.SINGLE_SUCCESS;
                })
                .then(Commands.literal("repair")
                        .executes(context -> {
                            ServerPlayer player = context.getSource().getPlayerOrException();
                            ServerLevel level = player.serverLevel();
                            EndlessWorldData data = EndlessWorldData.get(level);
                            if (level != level.getServer().overworld() || !data.hasCore()
                                    || player.blockPosition().distToCenterSqr(data.getCorePos().getCenter()) > 64.0D) {
                                context.getSource().sendFailure(Component.literal("Stand near the Base Core to repair it."));
                                return 0;
                            }
                            if (data.getCoreHealth() >= 100) {
                                context.getSource().sendFailure(Component.literal("The Base Core is already fully repaired."));
                                return 0;
                            }
                            double price = ENConfig.CORE_REPAIR_PRICE.get();
                            if (!data.spendCoins(player.getUUID(), price)) {
                                context.getSource().sendFailure(Component.literal("Not enough coins."));
                                return 0;
                            }
                            int repaired = data.repairCore(10);
                            context.getSource().sendSuccess(() -> Component.literal("Base Core repaired by " + repaired + " health."), false);
                            return Command.SINGLE_SUCCESS;
                        }))
                .then(Commands.literal("buy")
                        .then(Commands.literal("turret")
                                .executes(context -> {
                                    ServerPlayer player = context.getSource().getPlayerOrException();
                                    EndlessWorldData data = EndlessWorldData.get(player.serverLevel());
                                    if (player.serverLevel() != player.serverLevel().getServer().overworld()
                                            || !data.hasCore()
                                            || player.blockPosition().distToCenterSqr(data.getCorePos().getCenter()) > 64.0D) {
                                        context.getSource().sendFailure(Component.literal("Use the Defense Shop beside your Base Core."));
                                        return 0;
                                    }
                                    double price = ENConfig.MACHINE_GUN_TURRET_PRICE.get();
                                    if (data.getCoins(player.getUUID()) < price) {
                                        context.getSource().sendFailure(Component.literal("Not enough coins."));
                                        return 0;
                                    }
                                    if (!data.spendCoins(player.getUUID(), price)) {
                                        return 0;
                                    }
                                    ItemStack turret = new ItemStack(dev.endlessnightmare.registry.ModItems.MACHINE_GUN_TURRET.get());
                                    if (!player.getInventory().add(turret)) {
                                        player.drop(turret, false);
                                    }
                                    context.getSource().sendSuccess(() -> Component.literal("Machine Gun Turret purchased."), false);
                                    return Command.SINGLE_SUCCESS;
                                }))));

        event.getDispatcher().register(Commands.literal("coins")
                .executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    double balance = EndlessWorldData.get(player.serverLevel()).getCoins(player.getUUID());
                    context.getSource().sendSuccess(() -> Component.literal(String.format("Coins: %.2f", balance)), false);
                    return Command.SINGLE_SUCCESS;
                }));
    }
}
