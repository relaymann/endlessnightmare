package dev.endlessnightmare.game;

import com.mojang.brigadier.Command;
import dev.endlessnightmare.EndlessNightmare;
import dev.endlessnightmare.registry.ModItems;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
                    if (data.isFailed() || data.hasCore()) {
                        context.getSource().sendFailure(Component.literal("A Base Core cannot be issued in this world."));
                        return 0;
                    }
                    player.getInventory().add(ModItems.BASE_CORE.get().getDefaultInstance());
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

        event.getDispatcher().register(Commands.literal("coins")
                .executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    double balance = EndlessWorldData.get(player.serverLevel()).getCoins(player.getUUID());
                    context.getSource().sendSuccess(() -> Component.literal(String.format("Coins: %.2f", balance)), false);
                    return Command.SINGLE_SUCCESS;
                }));
    }
}
