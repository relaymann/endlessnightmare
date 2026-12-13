package dev.endlessnightmare.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class ClimberEntity extends HollowEntity {
    public boolean isClimbing() { return !onGround() && isNoGravity(); }

    public ClimberEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) {
            setNoGravity(false);
            return;
        }
        if (tickCount % 4 != 0) {
            if (onGround()) setNoGravity(false);
            return;
        }
        Vec3 toward = target.position().subtract(position());
        if (toward.horizontalDistanceSqr() < 0.01D) {
            setNoGravity(false);
            return;
        }
        Vec3 horizontal = new Vec3(toward.x, 0.0D, toward.z).normalize();
        net.minecraft.core.BlockPos wall = blockPosition().offset(
                net.minecraft.util.Mth.floor(horizontal.x * 0.8D), 0,
                net.minecraft.util.Mth.floor(horizontal.z * 0.8D));
        boolean blocked = level().getBlockState(wall).blocksMotion()
                && level().getBlockState(wall.above()).blocksMotion();
        if (blocked && target.getY() > getY() + 1.0D) {
            setNoGravity(true);
            boolean nightmareVariant = getPersistentData().getBoolean("EndlessNightmareVariant");
            setDeltaMovement(horizontal.scale(nightmareVariant ? 0.11D : 0.08D)
                    .add(0.0D, nightmareVariant ? 0.34D : 0.28D, 0.0D));
            hasImpulse = true;
        } else if (onGround() || !blocked) {
            setNoGravity(false);
        }
    }
}
