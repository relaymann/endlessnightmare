package dev.endlessnightmare.game;

import dev.endlessnightmare.EndlessNightmare;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.UUID;

@EventBusSubscriber(modid = EndlessNightmare.MOD_ID)
public final class RewardEvents {
    private static final String CONTRIBUTIONS = "EndlessDamageContributions";

    private RewardEvents() {
    }

    @SubscribeEvent
    public static void onLivingHurt(LivingIncomingDamageEvent event) {
        LivingEntity entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel)
                || !BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace().equals(EndlessNightmare.MOD_ID)
                || !(event.getSource().getEntity() instanceof ServerPlayer player)
                || event.getAmount() <= 0.0F || !Float.isFinite(event.getAmount())) return;

        double creditedDamage = Math.min(event.getAmount(), Math.max(0.0F, entity.getHealth()));
        if (creditedDamage <= 0.0D) return;
        CompoundTag contributions = entity.getPersistentData().getCompound(CONTRIBUTIONS);
        String key = player.getUUID().toString();
        double total = contributions.getDouble(key) + creditedDamage;
        if (Double.isFinite(total)) {
            contributions.putDouble(key, total);
            entity.getPersistentData().put(CONTRIBUTIONS, contributions);
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel level)) return;
        EndlessWorldData data = EndlessWorldData.get(level);

        if (entity.getPersistentData().getBoolean("EndlessWaveEnemy")
                && !entity.getPersistentData().getBoolean("EndlessWaveCountedDown")) {
            entity.getPersistentData().putBoolean("EndlessWaveCountedDown", true);
            data.waveEnemyDied();
        }
        if (entity instanceof ServerPlayer player) {
            boolean anotherAlive = level.getServer().getPlayerList().getPlayers().stream()
                    .anyMatch(other -> other != player && other.isAlive());
            if (!anotherAlive) data.failWorld(level, "All players have fallen.");
            return;
        }
        if (!BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace().equals(EndlessNightmare.MOD_ID)
                || entity.getPersistentData().getBoolean("EndlessRewarded")) return;

        entity.getPersistentData().putBoolean("EndlessRewarded", true);
        double reward = EnemyRank.fromId(entity.getPersistentData().getString("EndlessRank")).reward();
        CompoundTag contributions = entity.getPersistentData().getCompound(CONTRIBUTIONS);
        double totalDamage = 0.0D;
        for (String key : contributions.getAllKeys()) {
            double damage = contributions.getDouble(key);
            if (Double.isFinite(damage) && damage > 0.0D) totalDamage += damage;
        }
        if (totalDamage > 0.0D && Double.isFinite(totalDamage)) {
            for (String key : contributions.getAllKeys()) {
                double damage = contributions.getDouble(key);
                if (!Double.isFinite(damage) || damage <= 0.0D) continue;
                try {
                    UUID playerId = UUID.fromString(key);
                    double share = reward * damage / totalDamage;
                    data.addCoins(playerId, share);
                    notifyReward(level, playerId, share, entity);
                } catch (IllegalArgumentException ignored) {
                }
            }
            return;
        }
        UUID rewardPlayerId = entity.getPersistentData().hasUUID("EndlessDefenseRewardPlayer")
                ? entity.getPersistentData().getUUID("EndlessDefenseRewardPlayer")
                : event.getSource().getEntity() instanceof ServerPlayer killer ? killer.getUUID() : null;
        if (rewardPlayerId != null) {
            data.addCoins(rewardPlayerId, reward);
            notifyReward(level, rewardPlayerId, reward, entity);
        }
    }

    private static void notifyReward(ServerLevel level, UUID playerId, double amount, LivingEntity entity) {
        ServerPlayer recipient = level.getServer().getPlayerList().getPlayer(playerId);
        if (recipient == null) return;
        String rewardType = entity.getPersistentData().getBoolean("EndlessBoss") ? " boss reward"
                : entity.getPersistentData().getBoolean("EndlessMiniBoss") ? " mini-boss reward" : " reward";
        recipient.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                String.format("+%.2f coins ·%s", amount, rewardType)));
    }
}
