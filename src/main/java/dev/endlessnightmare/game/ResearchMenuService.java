package dev.endlessnightmare.game;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class ResearchMenuService {
    private ResearchMenuService() {}

    public static void open(ServerPlayer player) {
        EndlessWorldData data = EndlessWorldData.get(player.serverLevel());
        player.sendSystemMessage(Component.literal("RESEARCH TABLE · " + String.format(java.util.Locale.ROOT,
                "%.1f RP available", data.getResearchPoints(player.getUUID()))));
        player.sendSystemMessage(Component.literal("Categories: Weaponry | Turrets | Power/Machines"));
        player.sendSystemMessage(Component.literal("Use /research to view technologies and /research buy <technology> to unlock one."));
    }
}
