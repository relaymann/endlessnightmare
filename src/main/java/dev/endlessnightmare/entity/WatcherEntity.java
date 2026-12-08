package dev.endlessnightmare.entity;

import dev.endlessnightmare.EndlessNightmare;
import net.minecraft.world.entity.EntityType;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.sounds.SoundEvent;
import dev.endlessnightmare.registry.ModSounds;
import net.minecraft.core.BlockPos;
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
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.watcher.walk");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlay("animation.watcher.death");
    private static final RawAnimation DETECT = RawAnimation.begin().thenPlay("animation.watcher.detect");
    private static final RawAnimation ATTACK = RawAnimation.begin().thenPlay("animation.watcher.attack");
    private static final RawAnimation HURT = RawAnimation.begin().thenPlay("animation.watcher.hurt");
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

    @Override protected SoundEvent getAmbientSound() { return ModSounds.WATCHER_AMBIENT.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.WATCHER_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return ModSounds.WATCHER_DEATH.get(); }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(ModSounds.WATCHER_STEP.get(), 0.4F, 0.65F + random.nextFloat() * 0.15F); }
    @Override protected int getAmbientSoundInterval() { return 160 + random.nextInt(120); }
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
        controllers.add(new AnimationController<>(this, "watcher", 4, state -> {
            if (deathTime > 0) return state.setAndContinue(RawAnimation.begin().thenPlay("animation.watcher.death"));
            if (state.isMoving()) return state.setAndContinue(RawAnimation.begin().thenLoop("animation.watcher.walk"));
            return state.setAndContinue(getEntityData().get(STALKING) ? STALK : IDLE);
        }).triggerableAnim("detect", RawAnimation.begin().thenPlay("animation.watcher.detect"))
          .triggerableAnim("attack", RawAnimation.begin().thenPlay("animation.watcher.attack"))
          .triggerableAnim("hurt", RawAnimation.begin().thenPlay("animation.watcher.hurt"))
          .triggerableAnim("death", RawAnimation.begin().thenPlay("animation.watcher.death")));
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
        if (distance <= 25.0D) { triggerAnim("watcher", "attack"); playSound(ModSounds.WATCHER_ATTACK.get(), 1.0F, 0.7F);
            getEntityData().set(STALKING, false);
            discard();
            return;
        }

        net.minecraft.world.phys.Vec3 towardWatcher = position().subtract(observer.getEyePosition()).normalize();
        boolean watched = observer.getLookAngle().dot(towardWatcher) > 0.94D && observer.hasLineOfSight(this);
        getEntityData().set(STALKING, watched);
        if (watched && observedTicks == 0) { triggerAnim("watcher", "detect"); playSound(ModSounds.WATCHER_DETECT.get(), 0.65F, 0.8F); }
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

    @Override public boolean hurt(DamageSource source, float amount) {
        boolean result = super.hurt(source, amount);
        if (result && isAlive()) triggerAnim("watcher", "hurt");
        return result;
    }
    @Override public void die(DamageSource source) { triggerAnim("watcher", "death"); super.die(source); }

    @Override
    public boolean isPersistenceRequired() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return distanceToClosestPlayer > 64.0D;
    }
}
