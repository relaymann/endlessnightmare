package dev.endlessnightmare.game;

import dev.endlessnightmare.EndlessNightmare;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import java.util.UUID;

@EventBusSubscriber(modid = EndlessNightmare.MOD_ID)
public final class RewardEvents {
    private RewardEvents() {
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel level)) {
            return;
        }

        EndlessWorldData data = EndlessWorldData.get(level);
        if (entity.getPersistentData().getBoolean("EndlessWaveEnemy")
                && !entity.getPersistentData().getBoolean("EndlessWaveCountedDown")) {
            entity.getPersistentData().putBoolean("EndlessWaveCountedDown", true);
            data.waveEnemyDied();
        }

        if (entity instanceof ServerPlayer player) {
            boolean anotherAlive = level.getServer().getPlayerList().getPlayers().stream()
                    .anyMatch(other -> other != player && other.isAlive());
            if (!anotherAlive) {
                data.failWorld(level, "All players have fallen.");
            }
            return;
        }

        if (!BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace().equals(EndlessNightmare.MOD_ID)
                || entity.getPersistentData().getBoolean("EndlessRewarded")) {
            return;
        }

        UUID rewardPlayerId = event.getSource().getEntity() instanceof ServerPlayer killer
                ? killer.getUUID()
                : entity.getPersistentData().hasUUID("EndlessDefenseRewardPlayer")
                        ? entity.getPersistentData().getUUID("EndlessDefenseRewardPlayer")
                        : null;
        if (rewardPlayerId == null) {
            return;
        }

        entity.getPersistentData().putBoolean("EndlessRewarded", true);
        EnemyRank rank = EnemyRank.fromId(entity.getPersistentData().getString("EndlessRank"));
        data.addCoins(rewardPlayerId, rank.reward());
        ServerPlayer recipient = level.getServer().getPlayerList().getPlayer(rewardPlayerId);
        if (recipient != null) {
            String rewardType = entity.getPersistentData().getBoolean("EndlessBoss") ? " boss reward"
                    : entity.getPersistentData().getBoolean("EndlessMiniBoss") ? " mini-boss reward" : " reward";
            recipient.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    String.format("+%.2f coins ·%s", rank.reward(), rewardType)));
        }
    }
}
