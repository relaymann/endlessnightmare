package dev.endlessnightmare.item;

import dev.endlessnightmare.entity.ModEntities;
import dev.endlessnightmare.game.EnemyTactics;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;

public final class ManualCannonItem extends Item {
    private static final double RANGE = 36.0D;
    private static final double BLAST_RADIUS = 4.0D;
    private static final float DAMAGE = 18.0F;
    private static final int COOLDOWN = 60;

    public ManualCannonItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }
        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            Vec3 start = player.getEyePosition();
            Vec3 end = start.add(player.getLookAngle().scale(RANGE));
            BlockHitResult blockHit = level.clip(new ClipContext(start, end,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            Vec3 impact = blockHit.getLocation();
            AABB search = new AABB(start, impact).inflate(1.25D);
            Monster hit = level.getEntitiesOfClass(Monster.class, search,
                            entity -> entity.isAlive()
                                    && entity.getType() != ModEntities.WATCHER.get()
                                    && entity.getBoundingBox().clip(start, end).isPresent())
                    .stream()
                    .min(Comparator.comparingDouble(entity -> entity.getBoundingBox().clip(start, end)
                            .map(start::distanceToSqr).orElse(Double.MAX_VALUE)))
                    .orElse(null);
            Vec3 entityImpact = hit == null ? null : hit.getBoundingBox().clip(start, end).orElse(null);
            if (entityImpact != null && (blockHit.getType() == HitResult.Type.MISS
                    || entityImpact.distanceToSqr(start) < blockHit.getLocation().distanceToSqr(start))) {
                impact = entityImpact;
            }
            AABB blast = AABB.ofSize(impact, BLAST_RADIUS * 2.0D, BLAST_RADIUS * 2.0D, BLAST_RADIUS * 2.0D);
            for (Monster target : level.getEntitiesOfClass(Monster.class, blast, entity -> entity.isAlive()
                    && entity.getType() != ModEntities.WATCHER.get())) {
                double distance = target.position().distanceTo(impact);
                if (distance > BLAST_RADIUS) {
                    continue;
                }
                float scaledDamage = DAMAGE * (float) (1.0D - 0.45D * distance / BLAST_RADIUS);
                target.hurt(level.damageSources().playerAttack(player), scaledDamage);
                Vec3 knockback = target.position().subtract(impact).normalize().scale(1.1D);
                target.push(knockback.x, 0.45D, knockback.z);
            }
            serverLevel.sendParticles(ParticleTypes.EXPLOSION, impact.x, impact.y, impact.z, 1, 0, 0, 0, 0);
            serverLevel.sendParticles(ParticleTypes.SMOKE, impact.x, impact.y, impact.z, 18, 0.7D, 0.7D, 0.7D, 0.04D);
            level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.2F, 0.85F);
            EnemyTactics.reportNoise(serverLevel, player.blockPosition(), 56.0D);
            player.getCooldowns().addCooldown(this, COOLDOWN);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
