package dev.endlessnightmare.block;

import dev.endlessnightmare.EndlessNightmare;
import dev.endlessnightmare.entity.ModEntities;
import dev.endlessnightmare.game.RewardEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import dev.endlessnightmare.game.PowerNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class SpikeTrapBlock extends GeoDefenseBlock {
    public SpikeTrapBlock() {
        super(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK)
                .strength(3.0F, 5.0F).noOcclusion());
    }

    @Override
    public void playerDestroy(Level level, Player player, BlockPos pos, BlockState state,
                              net.minecraft.world.level.block.entity.BlockEntity blockEntity, ItemStack tool) {
        super.playerDestroy(level, player, pos, state, blockEntity, tool);
        if (!level.isClientSide && !player.isCreative()) {
            popResource(level, pos, new ItemStack(dev.endlessnightmare.registry.ModItems.SPIKE_TRAP.get()));
        }
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        trigger(level, pos, entity);
        super.stepOn(level, pos, state, entity);
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        trigger(level, pos, entity);
    }

    private void trigger(Level level, BlockPos pos, Entity entity) {
        if (level.isClientSide || !(entity instanceof Monster monster)
                || !monster.isAlive() || monster.getType() == ModEntities.WATCHER.get()
                || !BuiltInRegistries.ENTITY_TYPE.getKey(monster.getType()).getNamespace().equals(EndlessNightmare.MOD_ID)
                || !(level instanceof ServerLevel serverLevel)) return;

        long lastHit = entity.getPersistentData().getLong("EndlessSpikeHit");
        if (level.getGameTime() - lastHit < 20L) return;
        entity.getPersistentData().putLong("EndlessSpikeHit", level.getGameTime());
        if (!PowerNetwork.consume(serverLevel, pos, 1)) return;

        java.util.List<ServerPlayer> contributors = serverLevel.players().stream()
                .filter(player -> player.isAlive() && !player.isCreative() && !player.isSpectator())
                .filter(player -> player.distanceToSqr(Vec3.atCenterOf(pos)) <= 64.0D * 64.0D)
                .toList();
        double powerMultiplier = PowerNetwork.getMachineSpeedMultiplier(serverLevel, pos);
        RewardEvents.applyDefenseDamage(monster, level.damageSources().magic(),
                (float) (2.0D * powerMultiplier), contributors);
    }
}
