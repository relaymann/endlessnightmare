package dev.endlessnightmare.entity;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.LivingEntity;
import dev.endlessnightmare.game.EndlessWorldData;
import dev.endlessnightmare.game.EnemyTactics;
import dev.endlessnightmare.registry.ModBlocks;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.tslat.smartbrainlib.api.SmartBrainOwner;
import net.tslat.smartbrainlib.api.core.BrainActivityGroup;
import net.tslat.smartbrainlib.api.core.SmartBrainProvider;
import net.tslat.smartbrainlib.api.core.behaviour.custom.attack.AnimatableMeleeAttack;
import net.tslat.smartbrainlib.api.core.behaviour.custom.look.LookAtTarget;
import net.tslat.smartbrainlib.api.core.behaviour.custom.target.InvalidateAttackTarget;
import net.tslat.smartbrainlib.api.core.behaviour.custom.target.SetPlayerLookTarget;
import net.tslat.smartbrainlib.api.core.behaviour.custom.target.SetRandomLookTarget;
import net.tslat.smartbrainlib.api.core.behaviour.custom.target.TargetOrRetaliate;
import net.tslat.smartbrainlib.api.core.sensor.ExtendedSensor;
import net.tslat.smartbrainlib.api.core.sensor.vanilla.HurtBySensor;
import net.tslat.smartbrainlib.api.core.sensor.vanilla.NearbyLivingEntitySensor;
import net.tslat.smartbrainlib.api.core.sensor.vanilla.NearbyPlayersSensor;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;

public class HollowEntity extends Monster implements SmartBrainOwner<HollowEntity>, GeoEntity {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.hollow.idle");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("animation.hollow.attack");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.hollow.walk");
    private static final EntityDataAccessor<Boolean> RUNNER =
            SynchedEntityData.defineId(HollowEntity.class, EntityDataSerializers.BOOLEAN);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public HollowEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 0;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(RUNNER, false);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putBoolean("EndlessRunnerVariant", getEntityData().get(RUNNER));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        getEntityData().set(RUNNER, compound.getBoolean("EndlessRunnerVariant")
                || getPersistentData().getBoolean("EndlessRunner"));
    }

    public void setRunner(boolean runner) {
        getPersistentData().putBoolean("EndlessRunner", runner);
        getEntityData().set(RUNNER, runner);
    }

    public boolean isRunner() {
        return getEntityData().get(RUNNER);
    }

    @Override
    protected Brain.Provider<?> brainProvider() {
        return new SmartBrainProvider<>(this);
    }

    @Override
    protected void customServerAiStep() {
        if (level() instanceof net.minecraft.server.level.ServerLevel serverLevel
                && EnemyTactics.shouldThrottleDistantAI(this, serverLevel)) return;
        super.customServerAiStep();
        tickBrain(this);
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive()
                || target instanceof Player player && (player.isCreative() || player.isSpectator()))) {
            setTarget(null);
            target = null;
        }
        if (tickCount % 10 != 0) {
            return;
        }
        if (target != null && target.isAlive()) {
            if (level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                if (EnemyTactics.retreatOrReengage(this, serverLevel, target)) return;
                if (EnemyTactics.avoidNearbyDefenses(this, serverLevel, target.blockPosition())) return;
                if (hasLineOfSight(target)) {
                    EnemyTactics.rememberTarget(this, target, serverLevel);
                } else {
                    var memory = getPersistentData();
                    memory.putInt("EndlessLostSightTicks", memory.getInt("EndlessLostSightTicks") + 10);
                    if (memory.getInt("EndlessLostSightTicks") >= 20) {
                        memory.putInt("EndlessHideX", net.minecraft.util.Mth.floor(target.getX()));
                        memory.putInt("EndlessHideY", net.minecraft.util.Mth.floor(target.getY()));
                        memory.putInt("EndlessHideZ", net.minecraft.util.Mth.floor(target.getZ()));
                        memory.putLong("EndlessHideUntil", serverLevel.getGameTime() + 300L);
                    }
                    EndlessWorldData data = EndlessWorldData.get(serverLevel);
                    if (data.hasCore() && serverLevel.hasChunkAt(data.getCorePos())
                            && EnemyTactics.mineCorePath(this, serverLevel, data.getCorePos())) return;
                }
                if (EnemyTactics.avoidBoatTrap(this, serverLevel)) return;
            }
            if (level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                EnemyTactics.moveToEntity(this, target, isRunner() ? 1.18D : 0.9D, serverLevel);
            }
            return;
        }
        if (level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            EnemyTactics.rememberHidingPlayers(this, serverLevel);
            if (EnemyTactics.searchLastKnown(this, serverLevel)
                    || EnemyTactics.investigateNoise(this, serverLevel)) {
                return;
            }
            EndlessWorldData data = EndlessWorldData.get(serverLevel);
            if (EnemyTactics.avoidBoatTrap(this, serverLevel)) return;
            if (EnemyTactics.followBreach(this, serverLevel)) return;
            if (data.getPhase() == EndlessWorldData.Phase.PREPARATION
                    && Math.floorMod(tickCount + getId(), 80) == 0) testNearbyDefenses(serverLevel);
            if (data.hasCore() && serverLevel.hasChunkAt(data.getCorePos())) {
                BlockPos core = data.getCorePos();
                if (EnemyTactics.stalkBase(this, serverLevel, core)) return;
                if (EnemyTactics.avoidNearbyDefenses(this, serverLevel, core)) return;
                if (EnemyTactics.mineCorePath(this, serverLevel, core)) return;
                double distance = distanceToSqr(core.getCenter());
                if (distance <= 4.0D) {
                    getNavigation().stop();
                    if (tickCount % 60 == 0) {
                        swing(InteractionHand.MAIN_HAND);
                        data.damageCore(serverLevel, 1);
                    }
                } else {
                    BlockPos approach = EnemyTactics.siegeApproach(this, core);
                    EnemyTactics.moveToPosition(this, approach, 0.75D, serverLevel);
                }
            }
        }
    }

    private void testNearbyDefenses(net.minecraft.server.level.ServerLevel level) {
        var memory = getPersistentData();
        if (memory.getLong("EndlessDoorCloseAt") > 0L && level.getGameTime() >= memory.getLong("EndlessDoorCloseAt")) {
            BlockPos doorPos = new BlockPos(memory.getInt("EndlessDoorX"), memory.getInt("EndlessDoorY"), memory.getInt("EndlessDoorZ"));
            var doorState = level.getBlockState(doorPos);
            if (doorState.is(BlockTags.WOODEN_DOORS) && doorState.hasProperty(DoorBlock.OPEN) && doorState.getValue(DoorBlock.OPEN)) {
                level.setBlock(doorPos, doorState.setValue(DoorBlock.OPEN, false), 3);
                level.playSound(null, doorPos, SoundEvents.WOODEN_DOOR_CLOSE, SoundSource.BLOCKS, 0.65F, 0.7F);
            }
            memory.putLong("EndlessDoorCloseAt", 0L);
        }
        for (BlockPos pos : BlockPos.betweenClosed(blockPosition().offset(-2, -1, -2), blockPosition().offset(2, 2, 2))) {
            var state = level.getBlockState(pos);
            if (state.is(BlockTags.WOODEN_DOORS) && state.hasProperty(DoorBlock.OPEN) && !state.getValue(DoorBlock.OPEN)) {
                level.setBlock(pos, state.setValue(DoorBlock.OPEN, true), 3);
                level.playSound(null, pos, SoundEvents.WOODEN_DOOR_OPEN, SoundSource.BLOCKS, 0.7F, 0.65F);
                memory.putInt("EndlessDoorX", pos.getX());
                memory.putInt("EndlessDoorY", pos.getY());
                memory.putInt("EndlessDoorZ", pos.getZ());
                memory.putLong("EndlessDoorCloseAt", level.getGameTime() + 30L);
                return;
            }
        }
        if (tickCount % 120 == 0) {
            for (BlockPos pos : BlockPos.betweenClosed(blockPosition().offset(-2, -1, -2), blockPosition().offset(2, 2, 2))) {
                var state = level.getBlockState(pos);
                if (pos.getY() >= blockPosition().getY() && state.is(ModBlocks.REINFORCED_WALL.get())
                        && state.isSolidRender(level, pos)
                        && state.getDestroySpeed(level, pos) >= 0.0F && state.getDestroySpeed(level, pos) <= 30.0F) {
                    level.playSound(null, pos, SoundEvents.STONE_HIT, SoundSource.BLOCKS, 0.55F, 0.55F);
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5D,
                            pos.getY() + 0.5D, pos.getZ() + 0.5D, 5, 0.2D, 0.2D, 0.2D, 0.04D);
                    return;
                }
            }
        }
    }
    @Override
    public List<ExtendedSensor<HollowEntity>> getSensors() {
        return List.of(new NearbyLivingEntitySensor<>(), new NearbyPlayersSensor<>(), new HurtBySensor<>());
    }

    @Override
    public BrainActivityGroup<HollowEntity> getCoreTasks() {
        return BrainActivityGroup.coreTasks(new LookAtTarget<>());
    }

    @Override
    public BrainActivityGroup<HollowEntity> getIdleTasks() {
        return BrainActivityGroup.idleTasks(
                new TargetOrRetaliate<HollowEntity>().attackablePredicate(entity -> entity instanceof Player player
                        && player.isAlive() && !player.isCreative() && !player.isSpectator()),
                new SetPlayerLookTarget<>(),
                new SetRandomLookTarget<>()
        );
    }

    @Override
    public BrainActivityGroup<HollowEntity> getFightTasks() {
        return BrainActivityGroup.fightTasks(new InvalidateAttackTarget<>(), new AnimatableMeleeAttack<>(0));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "hollow", 4, state -> state.setAndContinue(state.isMoving() ? WALK : IDLE))
                .triggerableAnim("attack", ATTACK));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public void swing(InteractionHand hand) {
        super.swing(hand);
        triggerAnim("hollow", "attack");
    }

    @Override
    public boolean isPersistenceRequired() {
        return true;
    }
}
