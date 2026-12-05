package dev.endlessnightmare.game;

import dev.endlessnightmare.EndlessNightmare;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = EndlessNightmare.MOD_ID)
public final class HudEvents {
    private HudEvents() {
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0) {
            return;
        }
        ServerLevel level = player.serverLevel().getServer().overworld();
        EndlessWorldData data = EndlessWorldData.get(level);
        if (data.isFailed()) {
            return;
        }

        String coins = String.format("%.2f", data.getCoins(player.getUUID()));
        String message;
        if (!data.hasCore()) {
            long seconds = data.getCoreDeadlineRemainingTicks(level.getGameTime()) / 20L;
            message = "Base Core deadline " + (seconds / 60L) + ":" + String.format("%02d", seconds % 60L)
                    + " | /base | Coins " + coins;
        } else if (data.getPhase() == EndlessWorldData.Phase.PREPARATION) {
            long seconds = data.getRemainingTicks(level.getGameTime()) / 20L;
            message = "Wave " + data.getWave() + " | Preparation " + (seconds / 60L) + ":"
                    + String.format("%02d", seconds % 60L) + " | Core " + data.getCoreHealth()
                    + "% | Coins " + coins;
        } else if (data.getPhase() == EndlessWorldData.Phase.INVASION) {
            message = "Wave " + data.getWave() + " | Enemies " + data.getWaveEnemiesRemaining()
                    + " | Core " + data.getCoreHealth() + "% | Coins " + coins;
        } else {
            return;
        }
        player.displayClientMessage(Component.literal(message), true);
    }
}
