package dev.endlessnightmare.entity;

import dev.endlessnightmare.EndlessNightmare;
import net.minecraft.world.entity.EntityType;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.tslat.smartbrainlib.api.SmartBrainOwner;
import net.tslat.smartbrainlib.api.core.BrainActivityGroup;
import net.tslat.smartbrainlib.api.core.SmartBrainProvider;
import net.tslat.smartbrainlib.api.core.behaviour.custom.look.LookAtTarget;
import net.tslat.smartbrainlib.api.core.behaviour.custom.misc.Idle;
import net.tslat.smartbrainlib.api.core.behaviour.custom.target.SetPlayerLookTarget;
import net.tslat.smartbrainlib.api.core.behaviour.custom.target.SetRandomLookTarget;
import net.tslat.smartbrainlib.api.core.sensor.ExtendedSensor;
import net.tslat.smartbrainlib.api.core.sensor.vanilla.HurtBySensor;
import net.tslat.smartbrainlib.api.core.sensor.vanilla.NearbyPlayersSensor;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;

public final class WatcherEntity extends Monster implements SmartBrainOwner<WatcherEntity>, GeoEntity {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.watcher.idle");
    private static final RawAnimation STALK = RawAnimation.begin().thenLoop("animation.watcher.stalk");
    private static final EntityDataAccessor<Boolean> STALKING =
            SynchedEntityData.defineId(WatcherEntity.class, EntityDataSerializers.BOOLEAN);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int observedTicks;

    public WatcherEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 0;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STALKING, false);
    }

    @Override
    protected Brain.Provider<?> brainProvider() {
        return new SmartBrainProvider<>(this);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        tickBrain(this);
    }

    @Override
    public List<ExtendedSensor<WatcherEntity>> getSensors() {
        return List.of(new NearbyPlayersSensor<>(), new HurtBySensor<>());
    }

    @Override
    public BrainActivityGroup<WatcherEntity> getCoreTasks() {
        return BrainActivityGroup.coreTasks(new LookAtTarget<>());
    }

    @Override
    public BrainActivityGroup<WatcherEntity> getIdleTasks() {
        return BrainActivityGroup.idleTasks(
                new SetPlayerLookTarget<>(),
                new SetRandomLookTarget<>(),
                new Idle<>().runFor(entity -> entity.getRandom().nextInt(30, 55))
        );
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "watcher", 5,
                state -> state.setAndContinue(getEntityData().get(STALKING) ? STALK : IDLE)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive()) {
            return;
        }
        Player observer = level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(28.0D),
                        player -> player.isAlive() && !player.isCreative() && !player.isSpectator())
                .stream().min(java.util.Comparator.comparingDouble(player -> distanceToSqr(player))).orElse(null);
        if (observer == null) {
            getEntityData().set(STALKING, false);
            observedTicks = Math.max(0, observedTicks - 1);
            return;
        }

        double distance = distanceToSqr(observer);
        if (distance <= 25.0D) {
            getEntityData().set(STALKING, false);
            discard();
            return;
        }

        net.minecraft.world.phys.Vec3 towardWatcher = position().subtract(observer.getEyePosition()).normalize();
        boolean watched = observer.getLookAngle().dot(towardWatcher) > 0.94D && observer.hasLineOfSight(this);
        getEntityData().set(STALKING, watched);
        if (watched) {
            observedTicks++;
            getNavigation().stop();
            if (observedTicks >= 50) discard();
        } else {
            observedTicks = Math.max(0, observedTicks - 2);
            if (tickCount % 60 == 0 && distance > 64.0D) {
                double angle = random.nextDouble() * Math.PI * 2.0D;
                double radius = 18.0D + random.nextDouble() * 7.0D;
                double x = observer.getX() + Math.cos(angle) * radius;
                double z = observer.getZ() + Math.sin(angle) * radius;
                getNavigation().moveTo(x, observer.getY(), z, 0.72D);
            }
        }
    }

    @Override
    public boolean isPersistenceRequired() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return distanceToClosestPlayer > 64.0D;
    }
}
