package dev.endlessnightmare.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class MimicEntity extends HollowEntity {
    public MimicEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    protected void customServerAiStep() {
        if (getPersistentData().getBoolean("EndlessMimicRevealed")) {
            super.customServerAiStep();
            return;
        }
        setInvisible(true);
        if (tickCount % 10 != 0) return;
        Player victim = level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(getPersistentData().getBoolean("EndlessNightmareVariant") ? 5.5D : 3.5D),
                player -> player.isAlive() && !player.isCreative() && !player.isSpectator())
                .stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (victim == null) return;
        getPersistentData().putBoolean("EndlessMimicRevealed", true);
        setInvisible(false);
        setTarget(victim);
        triggerAbilityAnimation();
        swing(net.minecraft.world.InteractionHand.MAIN_HAND);
    }

    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
        if (!getPersistentData().getBoolean("EndlessMimicRevealed")) {
            getPersistentData().putBoolean("EndlessMimicRevealed", true);
            setInvisible(false);
            LivingEntity attacker = source.getEntity() instanceof LivingEntity living ? living : null;
            if (attacker != null) setTarget(attacker);
        }
        return super.hurt(source, amount);
    }
}
