package dev.endlessnightmare.block;

import dev.endlessnightmare.entity.ModEntities;
import dev.endlessnightmare.game.EndlessWorldData;
import dev.endlessnightmare.game.PowerNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;

public abstract class AutomatedTurretBlock extends GeoDefenseBlock {
    protected AutomatedTurretBlock(Properties properties) {
        super(properties);
    }

    protected abstract double range();

    protected abstract float damage();

    protected abstract int cooldown();

    protected abstract int energyUse();

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && !state.is(oldState.getBlock())) {
            level.scheduleTick(pos, this, cooldown());
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide && !state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel
                && serverLevel == serverLevel.getServer().overworld()) {
            EndlessWorldData.get(serverLevel).clearTurretUpgrade(serverLevel, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
        int upgrade = EndlessWorldData.get(level).getTurretUpgrade(level, pos);
        double effectiveRange = range() + upgrade * 3.0D;
        float effectiveDamage = damage() + upgrade * 1.5F;
        int effectiveCooldown = Math.max(4, cooldown() - upgrade * 2);
        Monster target = level.getEntitiesOfClass(Monster.class, new AABB(pos).inflate(effectiveRange),
                        entity -> entity.isAlive()
                                && entity.getType() != ModEntities.WATCHER.get()
                                && BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType())
                                        .getNamespace().equals("endlessnightmare"))
                .stream()
                .filter(entity -> entity.distanceToSqr(Vec3.atCenterOf(pos)) <= effectiveRange * effectiveRange)
                .filter(entity -> hasClearShot(level, pos, entity))
                .min(java.util.Comparator.comparingDouble(entity -> entity.distanceToSqr(Vec3.atCenterOf(pos))))
                .orElse(null);

        if (target != null && PowerNetwork.consume(level, pos, energyUse())
                && target.hurt(level.damageSources().magic(), effectiveDamage)) {
            ServerPlayer defender = level.players().stream()
                    .filter(ServerPlayer::isAlive)
                    .filter(player -> player.distanceToSqr(Vec3.atCenterOf(pos)) <= 64.0D * 64.0D)
                    .min(java.util.Comparator.comparingDouble(player -> player.distanceToSqr(Vec3.atCenterOf(pos))))
                    .orElse(null);
            if (defender != null) {
                target.getPersistentData().putUUID("EndlessDefenseRewardPlayer", defender.getUUID());
            }
        }
        level.scheduleTick(pos, this, effectiveCooldown);
    }

    private boolean hasClearShot(ServerLevel level, BlockPos pos, Monster target) {
        return level.clip(new ClipContext(
                new Vec3(pos.getX() + 0.5D, pos.getY() + 1.01D, pos.getZ() + 0.5D),
                target.getEyePosition(),
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                CollisionContext.empty()
        )).getType() == HitResult.Type.MISS;
    }
}
