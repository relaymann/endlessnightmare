package dev.endlessnightmare.entity;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import dev.endlessnightmare.game.EndlessWorldData;
import dev.endlessnightmare.game.EnemyTactics;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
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
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public HollowEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 0;
    }

    @Override
    protected Brain.Provider<?> brainProvider() {
        return new SmartBrainProvider<>(this);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        tickBrain(this);
        LivingEntity target = getTarget();
        if (tickCount % 10 != 0) {
            return;
        }
        if (target != null && target.isAlive()) {
            getNavigation().moveTo(target, 0.9D);
            return;
        }
        if (level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            if (EnemyTactics.investigateNoise(this, serverLevel)) {
                return;
            }
            EndlessWorldData data = EndlessWorldData.get(serverLevel);
            if (data.hasCore() && serverLevel.hasChunkAt(data.getCorePos())) {
                net.minecraft.core.BlockPos core = data.getCorePos();
                double distance = distanceToSqr(core.getCenter());
                if (distance <= 4.0D) {
                    getNavigation().stop();
                    if (tickCount % 60 == 0) {
                        swing(InteractionHand.MAIN_HAND);
                        data.damageCore(serverLevel, 1);
                    }
                } else if (tickCount % 10 == 0) {
                    getNavigation().moveTo(core.getX() + 0.5D, core.getY(), core.getZ() + 0.5D, 0.75D);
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
                new TargetOrRetaliate<HollowEntity>().attackablePredicate(entity -> entity instanceof Player),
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
        controllers.add(new AnimationController<>(this, "hollow", 4, state -> state.setAndContinue(IDLE))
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
