package dev.endlessnightmare.block;

import dev.endlessnightmare.entity.ModEntities;
import dev.endlessnightmare.game.EndlessWorldData;
import dev.endlessnightmare.game.EnemyTactics;
import dev.endlessnightmare.game.PowerNetwork;
import dev.endlessnightmare.game.AmmoSupplyData;
import dev.endlessnightmare.game.PowerGridData;
import dev.endlessnightmare.game.RewardEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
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

    protected abstract int magazineCapacity();

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && !state.is(oldState.getBlock())) {
            level.scheduleTick(pos, this, cooldown());
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide && !state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel) {
            EndlessWorldData.get(serverLevel).clearTurretUpgrade(serverLevel, pos);
            AmmoSupplyData.get(serverLevel).removeTurret(serverLevel, pos);
            PowerNetwork.removeMachineEnergy(serverLevel, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
        AmmoSupplyData ammunition = AmmoSupplyData.get(level);
        ammunition.refillTurret(level, pos, magazineCapacity());
        int upgrade = EndlessWorldData.get(level).getTurretUpgrade(level, pos);
        boolean improvedTargeting = EndlessWorldData.get(level).hasAnyResearch("improved_targeting");
        final double effectiveRange = (range() + upgrade * 3.0D) * (improvedTargeting ? 1.20D : 1.0D);
        float effectiveDamage = (damage() + upgrade * 1.5F) * (improvedTargeting ? 1.10F : 1.0F);
        double powerMultiplier = PowerNetwork.getMachineSpeedMultiplier(level, pos);
        int effectiveCooldown = powerMultiplier <= 0.0D ? 20
                : Math.max(4, (int) Math.ceil(Math.max(4, cooldown() - upgrade * 2) / powerMultiplier));
        Vec3 turretCenter = Vec3.atCenterOf(pos);
        java.util.List<Monster> candidates = level.getEntitiesOfClass(Monster.class,
                        new AABB(pos).inflate(effectiveRange),
                        entity -> entity.isAlive()
                                && entity.getType() != ModEntities.WATCHER.get()
                                && BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType())
                                        .getNamespace().equals("endlessnightmare")
                                && entity.distanceToSqr(turretCenter) <= effectiveRange * effectiveRange)
                .stream()
                .sorted(java.util.Comparator.comparingDouble(entity -> entity.distanceToSqr(turretCenter)))
                .toList();
        Monster target = null;
        for (Monster candidate : candidates) {
            if (hasClearShot(level, pos, candidate)) {
                target = candidate;
                break;
            }
        }

        if (target != null && ammunition.hasTurretAmmo(level, pos, magazineCapacity())
                && PowerNetwork.consume(level, pos, energyUse())) {
            int ammunitionType = ammunition.consumeTurretRound(level, pos, magazineCapacity());
            if (ammunitionType >= AmmoSupplyData.STANDARD) {
                java.util.List<ServerPlayer> contributors = level.players().stream()
                        .filter(player -> player.isAlive() && !player.isCreative() && !player.isSpectator())
                        .filter(player -> player.distanceToSqr(Vec3.atCenterOf(pos)) <= 64.0D * 64.0D)
                        .toList();

                if (ammunitionType == AmmoSupplyData.ARMOR_PIERCING) {
                    RewardEvents.applyDefenseDamage(target, level.damageSources().magic(),
                            effectiveDamage * 1.45F, contributors);
                } else if (ammunitionType == AmmoSupplyData.EXPLOSIVE) {
                    RewardEvents.applyDefenseDamage(target, level.damageSources().magic(),
                            effectiveDamage * 0.70F, contributors);
                    double blastRadius = 3.0D;
                    Monster primaryTarget = target;
                    AABB blast = primaryTarget.getBoundingBox().inflate(blastRadius);
                    for (Monster nearby : level.getEntitiesOfClass(Monster.class, blast,
                            entity -> entity != primaryTarget && entity.isAlive()
                                    && entity.getType() != ModEntities.WATCHER.get()
                                    && BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType())
                                            .getNamespace().equals("endlessnightmare"))) {
                        double distance = Math.sqrt(nearby.distanceToSqr(primaryTarget));
                        if (distance >= blastRadius) continue;
                        float splashDamage = effectiveDamage * 0.45F
                                * (float) (1.0D - distance / blastRadius);
                        if (splashDamage >= 0.5F) {
                            RewardEvents.applyDefenseDamage(nearby, level.damageSources().magic(),
                                    splashDamage, contributors);
                        }
                    }
                    level.sendParticles(ParticleTypes.EXPLOSION,
                            target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(),
                            1, 0.0D, 0.0D, 0.0D, 0.0D);
                    level.playSound(null, target.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(),
                            SoundSource.BLOCKS, 0.45F, 1.35F);
                } else {
                    RewardEvents.applyDefenseDamage(target, level.damageSources().magic(),
                            effectiveDamage, contributors);
                }
                if (level.getGameTime() % 40L == 0L) EnemyTactics.reportNoise(level, pos, 28.0D);
            }
        }
        level.scheduleTick(pos, this, effectiveCooldown);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                Player player, net.minecraft.world.phys.BlockHitResult hit) {
        if (level instanceof ServerLevel serverLevel) {
            player.displayClientMessage(Component.literal(
                    AmmoSupplyData.get(serverLevel).getTurretStatus(serverLevel, pos)
                            + " · power reserve " + PowerGridData.get(serverLevel)
                                    .getMachineEnergy(serverLevel, pos.asLong()) + " J"), true);
        }
        return InteractionResult.SUCCESS;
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
