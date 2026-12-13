package dev.endlessnightmare.game;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import dev.endlessnightmare.EndlessNightmare;
import dev.endlessnightmare.config.ENConfig;
import dev.endlessnightmare.registry.ModItems;
import dev.endlessnightmare.registry.ModBlocks;
import net.minecraft.core.BlockPos;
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
                    if (data.isFailed() || (!data.hasCore() && data.isCorePlacementExpired(level.getGameTime()))) {
                        context.getSource().sendFailure(Component.literal("A Base Core cannot be issued in this world."));
                        return 0;
                    }
                    ItemStack core = ModItems.BASE_CORE.get().getDefaultInstance();
                    if (!player.getInventory().add(core)) {
                        player.drop(core, false);
                    }
                    String message = data.hasCore()
                            ? "Base Core received. Place it during preparation to relocate the active Base Core."
                            : "Base Core received. Place it on a solid surface.";
                    context.getSource().sendSuccess(() -> Component.literal(message), false);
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
                        context.getSource().sendFailure(Component.literal("There is no preparation period to vote through."));
                        return 0;
                    }
                    int remaining = data.voteSkipPreparation(level, player);
                    if (remaining < 0) {
                        context.getSource().sendFailure(Component.literal("Only survival and adventure players can vote to skip preparation."));
                        return 0;
                    }
                    if (remaining == 0) {
                        context.getSource().getServer().getPlayerList().broadcastSystemMessage(
                                Component.literal("Preparation vote passed. Invasion " + data.getWave() + " begins."), false);
                    } else {
                        context.getSource().getServer().getPlayerList().broadcastSystemMessage(
                                Component.literal(player.getGameProfile().getName() + " voted to skip preparation. "
                                        + remaining + " more vote" + (remaining == 1 ? "" : "s") + " needed."), false);
                    }
                    return Command.SINGLE_SUCCESS;
                }));

        event.getDispatcher().register(Commands.literal("nightmare")
                .executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    ServerLevel level = player.serverLevel();
                    if (level != level.getServer().overworld()) {
                        context.getSource().sendFailure(Component.literal("Set Nightmare in the Overworld before placing the Base Core."));
                        return 0;
                    }
                    EndlessWorldData data = EndlessWorldData.get(level);
                    boolean enabled = !data.isNightmareMode();
                    if (!data.setNightmareMode(enabled)) {
                        context.getSource().sendFailure(Component.literal("Nightmare can only be changed before the Base Core is placed."));
                        return 0;
                    }
                    context.getSource().sendSuccess(() -> Component.literal("Nightmare " + (enabled ? "enabled." : "disabled.")), false);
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
                    if (data.isFailed()) {
                        context.getSource().sendSuccess(() -> Component.literal("World locked | " + data.getWave()
                                + " waves survived"), false);
                        return Command.SINGLE_SUCCESS;
                    }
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
                    ServerPlayer shopPlayer = context.getSource().getPlayerOrException();
                    EndlessWorldData shopData = EndlessWorldData.get(shopPlayer.serverLevel());
                    context.getSource().sendSuccess(() -> Component.literal(
                            "Turret " + price(shopData, ENConfig.MACHINE_GUN_TURRET_PRICE.get())
                                    + " | Reinforced Wall " + price(shopData, ENConfig.REINFORCED_WALL_PRICE.get())
                                    + " | Spike Trap " + price(shopData, ENConfig.SPIKE_TRAP_PRICE.get())
                                    + " | Sniper Turret " + price(shopData, ENConfig.SNIPER_TURRET_PRICE.get())
                                    + " | Cannon Turret " + price(shopData, ENConfig.CANNON_TURRET_PRICE.get())
                                    + " | Manual Cannon " + price(shopData, ENConfig.MANUAL_CANNON_PRICE.get())
                                    + " | Repair " + price(shopData, ENConfig.CORE_REPAIR_PRICE.get()) + " per 10 health"
                                    + " | Turret upgrade " + price(shopData, ENConfig.TURRET_UPGRADE_PRICE.get()) + " per level"
                                    + " | Generator " + price(shopData, ENConfig.POWER_GENERATOR_PRICE.get())
                                    + " | Cable " + price(shopData, ENConfig.POWER_CABLE_PRICE.get())
                                    + " | Electric Fence " + price(shopData, ENConfig.ELECTRIC_FENCE_PRICE.get())
                                    + " | Ammo Depot 45 | Standard Ammo Pack 2"
                                    + (shopData.hasResearch(shopPlayer.getUUID(), "armor_piercing_ammo") ? " | Armor-Piercing Pack 5" : "")
                                    + (shopData.hasResearch(shopPlayer.getUUID(), "explosive_ammo") ? " | Explosive Pack 7" : "")
                                    + " | Research Station 32 | Research Table 5"
                                    + (shopData.hasResearch(shopPlayer.getUUID(), "advanced_generators") ? " | Advanced Generator " + price(shopData, 1500.0D) : "")
                                    + (shopData.hasResearch(shopPlayer.getUUID(), "heavy_turrets") ? " | Heavy Turret " + price(shopData, 1200.0D) : "")
                                    + (shopData.hasResearch(shopPlayer.getUUID(), "advanced_turrets") ? " | Arc Emitter " + price(shopData, 900.0D) : "")
                                    + (shopData.hasResearch(shopPlayer.getUUID(), "power_distribution") ? " | Junction Box " + price(shopData, 15.0D) + " | Transformer " + price(shopData, 25.0D) + " | Power Switch " + price(shopData, 10.0D) : "")
                                    + (shopData.hasResearch(shopPlayer.getUUID(), "battery_storage") ? " | Battery Bank " + price(shopData, 35.0D) + " | Capacitor " + price(shopData, 30.0D) : "")
                                    + (shopData.hasResearch(shopPlayer.getUUID(), "large_battery_storage") ? " | Large Battery Bank " + price(shopData, 55.0D) : "")
                                    + (shopData.hasResearch(shopPlayer.getUUID(), "diesel_backup") ? " | Diesel Backup Generator " + price(shopData, 75.0D) + " | Diesel Fuel " + price(shopData, 5.0D) : "")
                                    + (shopData.hasResearch(shopPlayer.getUUID(), "electrical_backup") ? " | Electrical Backup Generator " + price(shopData, 100.0D) : "")
                                    + (shopData.hasResearch(shopPlayer.getUUID(), "heavy_manned_weaponry") ? " | Heavy Manual Cannon " + price(shopData, 90.0D) + " (research unlocked)" : "")), false);
                    return Command.SINGLE_SUCCESS;
                })
                .then(Commands.literal("repair")
                        .executes(context -> repairCore(context)))
                .then(Commands.literal("upgrade")
                        .executes(context -> upgradeTurret(context)))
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
                                        ENConfig.CANNON_TURRET_PRICE.get(), "Cannon Turret")))
                        .then(Commands.literal("manual_cannon")
                                .executes(context -> purchase(context, ModItems.MANUAL_CANNON.get(),
                                        ENConfig.MANUAL_CANNON_PRICE.get(), "Manual Cannon")))
                        .then(Commands.literal("ammo_depot")
                                .executes(context -> purchase(context, ModItems.AMMO_DEPOT.get(), 45.0D, "Ammo Depot")))
                        .then(Commands.literal("ammo_standard")
                                .executes(context -> purchaseStack(context, ModItems.STANDARD_AMMO.get(), 16, 2.0D, "Standard Ammo Pack")))
                        .then(Commands.literal("ammo_ap")
                                .executes(context -> purchaseResearchedStack(context, ModItems.ARMOR_PIERCING_AMMO.get(), 16, 5.0D, "Armor-Piercing Ammo Pack", "armor_piercing_ammo")))
                        .then(Commands.literal("ammo_explosive")
                                .executes(context -> purchaseResearchedStack(context, ModItems.EXPLOSIVE_AMMO.get(), 8, 7.0D, "Explosive Ammo Pack", "explosive_ammo")))
                        .then(Commands.literal("generator")
                                .executes(context -> purchase(context, ModItems.POWER_GENERATOR.get(),
                                        ENConfig.POWER_GENERATOR_PRICE.get(), "Power Generator")))
                        .then(Commands.literal("cable")
                                .executes(context -> purchase(context, ModItems.POWER_CABLE.get(),
                                        ENConfig.POWER_CABLE_PRICE.get(), "Power Cable")))
                        .then(Commands.literal("fence")
                                .executes(context -> purchase(context, ModItems.ELECTRIC_FENCE.get(),
                                        ENConfig.ELECTRIC_FENCE_PRICE.get(), "Electric Fence")))
                        .then(Commands.literal("research_station")
                                .executes(context -> purchase(context, ModItems.RESEARCH_STATION.get(), 32.0D, "Research Station")))
                        .then(Commands.literal("research_table")
                                .executes(context -> purchase(context, ModItems.RESEARCH_TABLE.get(), 5.0D, "Research Table")))
                        .then(Commands.literal("advanced_generator")
                                .executes(context -> purchaseResearched(context, ModItems.ADVANCED_GENERATOR.get(), 1500.0D, "Advanced Generator", "advanced_generators")))
                        .then(Commands.literal("heavy_turret")
                                .executes(context -> purchaseResearched(context, ModItems.HEAVY_TURRET.get(), 1200.0D, "Heavy Turret", "heavy_turrets")))
                        .then(Commands.literal("arc_emitter")
                                .executes(context -> purchaseResearched(context, ModItems.ARC_EMITTER.get(), 900.0D, "Arc Emitter", "advanced_turrets")))
                        .then(Commands.literal("heavy_manual_cannon")
                                .executes(context -> purchaseResearched(context, ModItems.HEAVY_MANUAL_CANNON.get(), 90.0D, "Heavy Manual Cannon", "heavy_manned_weaponry")))
                        .then(Commands.literal("junction_box").executes(context -> purchaseResearched(context, ModItems.JUNCTION_BOX.get(), 15.0D, "Junction Box", "power_distribution")))
                        .then(Commands.literal("transformer").executes(context -> purchaseResearched(context, ModItems.TRANSFORMER.get(), 25.0D, "Transformer", "power_distribution")))
                        .then(Commands.literal("power_switch").executes(context -> purchaseResearched(context, ModItems.POWER_SWITCH.get(), 10.0D, "Power Switch", "power_distribution")))
                        .then(Commands.literal("battery_bank").executes(context -> purchaseResearched(context, ModItems.BATTERY_BANK.get(), 35.0D, "Battery Bank", "battery_storage")))
                        .then(Commands.literal("large_battery_bank").executes(context -> purchaseResearched(context, ModItems.LARGE_BATTERY_BANK.get(), 55.0D, "Large Battery Bank", "large_battery_storage")))
                        .then(Commands.literal("capacitor").executes(context -> purchaseResearched(context, ModItems.CAPACITOR.get(), 30.0D, "Capacitor", "battery_storage")))
                        .then(Commands.literal("diesel_backup_generator").executes(context -> purchaseResearched(context, ModItems.DIESEL_BACKUP_GENERATOR.get(), 75.0D, "Diesel Backup Generator", "diesel_backup")))
                        .then(Commands.literal("electrical_backup_generator").executes(context -> purchaseResearched(context, ModItems.ELECTRICAL_BACKUP_GENERATOR.get(), 100.0D, "Electrical Backup Generator", "electrical_backup")))
                        .then(Commands.literal("diesel_fuel").executes(context -> purchaseResearched(context, ModItems.DIESEL_FUEL.get(), 5.0D, "Diesel Fuel", "diesel_backup")))));

        event.getDispatcher().register(Commands.literal("research")
                .executes(context -> ResearchMenuService.open(context.getSource().getPlayerOrException()))
                .then(Commands.literal("weaponry").executes(context -> ResearchMenuService.showCategory(context.getSource().getPlayerOrException(), "weaponry")))
                .then(Commands.literal("turrets").executes(context -> ResearchMenuService.showCategory(context.getSource().getPlayerOrException(), "turrets")))
                .then(Commands.literal("machines").executes(context -> ResearchMenuService.showCategory(context.getSource().getPlayerOrException(), "machines")))
                .then(Commands.literal("buy").then(Commands.argument("technology", com.mojang.brigadier.arguments.StringArgumentType.word())
                        .executes(context -> ResearchMenuService.purchase(context.getSource().getPlayerOrException(),
                                com.mojang.brigadier.arguments.StringArgumentType.getString(context, "technology"))))));

        event.getDispatcher().register(Commands.literal("power")
                .executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    ServerLevel level = player.serverLevel();
                    BlockPos readoutPos = player.blockPosition();
                    if (!level.getBlockState(readoutPos).is(ModBlocks.POWER_CABLE.get())) {
                        for (net.minecraft.core.Direction direction : net.minecraft.core.Direction.values()) {
                            BlockPos adjacent = readoutPos.relative(direction);
                            if (level.hasChunkAt(adjacent)
                                    && level.getBlockState(adjacent).is(ModBlocks.POWER_CABLE.get())) {
                                readoutPos = adjacent;
                                break;
                            }
                        }
                    }
                    if (!level.getBlockState(readoutPos).is(ModBlocks.POWER_CABLE.get())) {
                        context.getSource().sendFailure(Component.literal(
                                "Stand next to a connected power cable to inspect its grid."));
                        return 0;
                    }
                    int demand = PowerNetwork.getGeneratorDemandWatts(level, readoutPos);
                    int supplied = PowerNetwork.getGeneratorSuppliedWatts(level, readoutPos);
                    int available = PowerNetwork.getAvailableWatts(level, readoutPos);
                    context.getSource().sendSuccess(() -> Component.literal(
                            "Connected grid · " + supplied + " W supplied / " + demand
                                    + " W demand · " + available + " W spare"), false);
                    return Command.SINGLE_SUCCESS;
                }));

        event.getDispatcher().register(Commands.literal("coins")
                .executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    double balance = EndlessWorldData.get(player.serverLevel()).getCoins(player.getUUID());
                    context.getSource().sendSuccess(() -> Component.literal(String.format("Coins: %.2f", balance)), false);
                    return Command.SINGLE_SUCCESS;
                }));
    }

    private static double price(EndlessWorldData data, double basePrice) { return basePrice * (data.isNightmareMode() ? 1.25D : 1.0D); }

    private static int upgradeTurret(CommandContext<CommandSourceStack> context) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        ServerLevel level = player.serverLevel();
        EndlessWorldData data = EndlessWorldData.get(level);
        if (level != level.getServer().overworld() || !data.hasCore()
                || player.blockPosition().distToCenterSqr(data.getCorePos().getCenter()) > 64.0D) {
            context.getSource().sendFailure(Component.literal("Use the Defense Shop beside your Base Core."));
            return 0;
        }

        BlockPos nearest = null;
        double nearestDistance = 64.0D;
        BlockPos playerPos = player.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(playerPos.offset(-4, -4, -4), playerPos.offset(4, 4, 4))) {
            var state = level.getBlockState(pos);
            if (!state.is(ModBlocks.MACHINE_GUN_TURRET.get())
                    && !state.is(ModBlocks.SNIPER_TURRET.get())
                    && !state.is(ModBlocks.CANNON_TURRET.get())
                    && !state.is(ModBlocks.HEAVY_TURRET.get())) {
                continue;
            }
            double distance = player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = pos.immutable();
            }
        }
        if (nearest == null) {
            context.getSource().sendFailure(Component.literal("No turret found nearby."));
            return 0;
        }

        int currentLevel = data.getTurretUpgrade(level, nearest);
        if (currentLevel >= 3) {
            context.getSource().sendFailure(Component.literal("This turret is fully upgraded."));
            return 0;
        }
        double price = price(data, ENConfig.TURRET_UPGRADE_PRICE.get()) * (currentLevel + 1);
        if (!level.hasChunkAt(data.getCorePos())
                || !level.getBlockState(data.getCorePos()).is(ModBlocks.BASE_CORE.get())) {
            context.getSource().sendFailure(Component.literal("The Base Core is no longer present."));
            return 0;
        }
        if (!data.spendCoins(player.getUUID(), price)) {
            context.getSource().sendFailure(Component.literal("Not enough coins."));
            return 0;
        }
        data.setTurretUpgrade(level, nearest, currentLevel + 1);
        int nextLevel = currentLevel + 1;
        context.getSource().sendSuccess(() -> Component.literal("Turret upgraded to level " + nextLevel + "."), false);
        return Command.SINGLE_SUCCESS;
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
        if (!level.hasChunkAt(data.getCorePos())
                || !level.getBlockState(data.getCorePos()).is(ModBlocks.BASE_CORE.get())) {
            context.getSource().sendFailure(Component.literal("The Base Core is no longer present."));
            return 0;
        }
        if (data.getCoreHealth() >= 100) {
            context.getSource().sendFailure(Component.literal("The Base Core is already fully repaired."));
            return 0;
        }
        if (!data.spendCoins(player.getUUID(), price(data, ENConfig.CORE_REPAIR_PRICE.get()))) {
            context.getSource().sendFailure(Component.literal("Not enough coins."));
            return 0;
        }
        int repaired = data.repairCore(10);
        context.getSource().sendSuccess(() -> Component.literal("Base Core repaired by " + repaired + " health."), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int purchaseResearched(CommandContext<CommandSourceStack> context, Item item, double price, String name, String researchKey)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return purchaseResearchedStack(context, item, 1, price, name, researchKey);
    }

    private static int purchaseResearchedStack(CommandContext<CommandSourceStack> context, Item item, int count,
                                                double price, String name, String researchKey)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        if (!EndlessWorldData.get(player.serverLevel()).hasResearch(player.getUUID(), researchKey)) {
            context.getSource().sendFailure(Component.literal("Research required: " + researchKey + ". Use the Research Table first."));
            return 0;
        }
        return purchaseStack(context, item, count, price, name);
    }

    private static int purchase(CommandContext<CommandSourceStack> context, Item item, double price, String name)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return purchaseStack(context, item, 1, price, name);
    }

    private static int purchaseStack(CommandContext<CommandSourceStack> context, Item item, int count,
                                      double price, String name)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        ServerLevel level = player.serverLevel();
        EndlessWorldData data = EndlessWorldData.get(level);
        if (level != level.getServer().overworld() || !data.hasCore()
                || player.blockPosition().distToCenterSqr(data.getCorePos().getCenter()) > 64.0D) {
            context.getSource().sendFailure(Component.literal("Use the Defense Shop beside your Base Core."));
            return 0;
        }
        if (!level.hasChunkAt(data.getCorePos())
                || !level.getBlockState(data.getCorePos()).is(ModBlocks.BASE_CORE.get())) {
            context.getSource().sendFailure(Component.literal("The Base Core is no longer present."));
            return 0;
        }
        double chargedPrice = item == ModItems.RESEARCH_STATION.get() || item == ModItems.RESEARCH_TABLE.get()
                ? price : price(data, price);
        if (!data.spendCoins(player.getUUID(), chargedPrice)) {
            context.getSource().sendFailure(Component.literal("Not enough coins."));
            return 0;
        }
        ItemStack stack = new ItemStack(item, Math.max(1, Math.min(item.getDefaultMaxStackSize(), count)));
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
        context.getSource().sendSuccess(() -> Component.literal(name + " purchased."), false);
        return Command.SINGLE_SUCCESS;
    }
}
