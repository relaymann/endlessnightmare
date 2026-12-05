package dev.endlessnightmare.game;

import dev.endlessnightmare.EndlessNightmare;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

@EventBusSubscriber(modid = EndlessNightmare.MOD_ID)
public final class RewardEvents {
    private RewardEvents() {
    }

    @SubscribeEvent
    public static void onEnemyDeath(LivingDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel level)
                || !(event.getSource().getEntity() instanceof ServerPlayer player)
                || !BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace().equals(EndlessNightmare.MOD_ID)
                || entity.getPersistentData().getBoolean("EndlessRewarded")) {
            return;
        }

        entity.getPersistentData().putBoolean("EndlessRewarded", true);
        EnemyRank rank = EnemyRank.fromId(entity.getPersistentData().getString("EndlessRank"));
        EndlessWorldData data = EndlessWorldData.get(level);
        data.addCoins(player.getUUID(), rank.reward());
        player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                String.format("+%.2f coins", rank.reward())));
    }
}
