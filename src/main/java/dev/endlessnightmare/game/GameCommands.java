package dev.endlessnightmare.game;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import dev.endlessnightmare.EndlessNightmare;
import dev.endlessnightmare.config.ENConfig;
import dev.endlessnightmare.registry.ModItems;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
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
                    ItemStack core = ModItems.BASE_CORE.get().getDefaultInstance();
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
                    if (level != level.getServer().overworld()) {
                        context.getSource().sendFailure(Component.literal("Use /skip in the Overworld."));
                        return 0;
                    }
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
                        long seconds = data.getCoreDeadlineRemainingTicks(level.getServer().overworld().getGameTime()) / 20L;
                        context.getSource().sendSuccess(() -> Component.literal(state + " | " + (seconds / 60L)
                                + "m " + (seconds % 60L) + "s to place the Base Core"), false);
                        return Command.SINGLE_SUCCESS;
                    }
                    if (data.getPhase() == EndlessWorldData.Phase.INVASION) {
                        context.getSource().sendSuccess(() -> Component.literal(
                                state + " | Wave " + data.getWave() + " | " + data.getWaveEnemiesRemaining()
                                        + " enemies remaining | Core " + data.getCoreHealth() + "%"), false);
                        return Command.SINGLE_SUCCESS;
                    }
                    long seconds = data.getRemainingTicks(level.getServer().overworld().getGameTime()) / 20L;
                    context.getSource().sendSuccess(() -> Component.literal(
                            state + " | Wave " + data.getWave() + " | " + (seconds / 60L) + "m "
                                    + (seconds % 60L) + "s remaining | Core " + data.getCoreHealth() + "%"), false);
                    return Command.SINGLE_SUCCESS;
                }));

        event.getDispatcher().register(Commands.literal("shop")
                .executes(context -> {
                    context.getSource().sendSuccess(() -> Component.literal(
                            "Turret " + ENConfig.MACHINE_GUN_TURRET_PRICE.get()
                                    + " | Reinforced Wall " + ENConfig.REINFORCED_WALL_PRICE.get()
                                    + " | Spike Trap " + ENConfig.SPIKE_TRAP_PRICE.get()
                                    + " | Sniper Turret " + ENConfig.SNIPER_TURRET_PRICE.get()
                                    + " | Cannon Turret " + ENConfig.CANNON_TURRET_PRICE.get()
                                    + " | Repair " + ENConfig.CORE_REPAIR_PRICE.get() + " per 10 health"), false);
                    return Command.SINGLE_SUCCESS;
                })
                .then(Commands.literal("repair")
                        .executes(context -> repairCore(context)))
                .then(Commands.literal("buy")
                        .then(Commands.literal("turret")
                                .executes(context -> purchase(context, ModItems.MACHINE_GUN_TURRET.get(),
                                        ENConfig.MACHINE_GUN_TURRET_PRICE.get(), "Machine Gun Turret")))
                        .then(Commands.literal("wall")
                                .executes(context -> purchase(context, ModItems.REINFORCED_WALL.get(),
                                        ENConfig.REINFORCED_WALL_PRICE.get(), "Reinforced Wall")))
                        .then(Commands.literal("spikes")
                                .executes(context -> purchase(context, ModItems.SPIKE_TRAP.get(),
                                        ENConfig.SPIKE_TRAP_PRICE.get(), "Spike Trap")))
                        .then(Commands.literal("sniper")
                                .executes(context -> purchase(context, ModItems.SNIPER_TURRET.get(),
                                        ENConfig.SNIPER_TURRET_PRICE.get(), "Sniper Turret")))
                        .then(Commands.literal("cannon")
                                .executes(context -> purchase(context, ModItems.CANNON_TURRET.get(),
                                        ENConfig.CANNON_TURRET_PRICE.get(), "Cannon Turret")))));

        event.getDispatcher().register(Commands.literal("coins")
                .executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    double balance = EndlessWorldData.get(player.serverLevel()).getCoins(player.getUUID());
                    context.getSource().sendSuccess(() -> Component.literal(String.format("Coins: %.2f", balance)), false);
                    return Command.SINGLE_SUCCESS;
                }));
    }

    private static int repairCore(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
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
        if (!data.spendCoins(player.getUUID(), ENConfig.CORE_REPAIR_PRICE.get())) {
            context.getSource().sendFailure(Component.literal("Not enough coins."));
            return 0;
        }
        int repaired = data.repairCore(10);
        context.getSource().sendSuccess(() -> Component.literal("Base Core repaired by " + repaired + " health."), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int purchase(CommandContext<CommandSourceStack> context, Item item, double price, String name)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        ServerLevel level = player.serverLevel();
        EndlessWorldData data = EndlessWorldData.get(level);
        if (level != level.getServer().overworld() || !data.hasCore()
                || player.blockPosition().distToCenterSqr(data.getCorePos().getCenter()) > 64.0D) {
            context.getSource().sendFailure(Component.literal("Use the Defense Shop beside your Base Core."));
            return 0;
        }
        if (!data.spendCoins(player.getUUID(), price)) {
            context.getSource().sendFailure(Component.literal("Not enough coins."));
            return 0;
        }
        ItemStack stack = new ItemStack(item);
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
        context.getSource().sendSuccess(() -> Component.literal(name + " purchased."), false);
        return Command.SINGLE_SUCCESS;
    }
}
