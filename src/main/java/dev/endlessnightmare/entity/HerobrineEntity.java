package dev.endlessnightmare.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class HerobrineEntity extends Monster {
    private int watchedTicks;

    public HerobrineEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 0;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 40.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive()) return;

        Player observer = level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(48.0D),
                        player -> player.isAlive() && !player.isCreative() && !player.isSpectator())
                .stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (observer == null) {
            watchedTicks = 0;
            if (tickCount >= 800) discard();
            return;
        }

        double distance = distanceToSqr(observer);
        net.minecraft.world.phys.Vec3 towardHerobrine = position().subtract(observer.getEyePosition()).normalize();
        boolean directlySeen = observer.getLookAngle().dot(towardHerobrine) > 0.94D
                && observer.hasLineOfSight(this);
        if (directlySeen) {
            watchedTicks++;
            getNavigation().stop();
            if (watchedTicks >= 8) discard();
            return;
        }

        watchedTicks = Math.max(0, watchedTicks - 2);
        getLookControl().setLookAt(observer, 20.0F, 20.0F);
        if (tickCount % 50 == 0 && distance > 24.0D * 24.0D) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double radius = 18.0D + random.nextDouble() * 5.0D;
            getNavigation().moveTo(observer.getX() + Math.cos(angle) * radius,
                    observer.getY(), observer.getZ() + Math.sin(angle) * radius, 0.62D);
        } else if (distance < 15.0D * 15.0D) {
            getNavigation().stop();
        }
        if (tickCount >= 800) discard();
    }

    @Override
    public boolean isPersistenceRequired() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return distanceToClosestPlayer > 64.0D;
    }

    @Override
    protected void dropAllDeathLoot(net.minecraft.server.level.ServerLevel level,
                                    net.minecraft.world.damagesource.DamageSource source) {
    }
}
