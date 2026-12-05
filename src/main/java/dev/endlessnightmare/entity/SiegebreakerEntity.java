package dev.endlessnightmare.entity;

import dev.endlessnightmare.game.EndlessWorldData;
import dev.endlessnightmare.game.EnemyTactics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class SiegebreakerEntity extends HollowEntity {
    public SiegebreakerEntity(EntityType<? extends net.minecraft.world.entity.monster.Monster> type, Level level) {
        super(type, level);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel serverLevel)) return;

        String type = getPersistentData().getString("EndlessBossType");
        boolean boss = getPersistentData().getBoolean("EndlessBoss");
        boolean miniBoss = getPersistentData().getBoolean("EndlessMiniBoss");
        if (boss || miniBoss) runSpecialAttack(serverLevel, type, boss);

        if (getTarget() != null || tickCount % 20 != 0) return;
        EndlessWorldData data = EndlessWorldData.get(serverLevel);
        if (!data.hasCore() || !serverLevel.hasChunkAt(data.getCorePos())) return;
        BlockPos core = data.getCorePos();
        if (distanceToSqr(core.getCenter()) <= 9.0D) {
            if (tickCount % 40 == 0) data.damageCore(serverLevel, boss ? 12 : miniBoss ? 8 : 5);
            return;
        }
        BlockPos weakPoint = EnemyTactics.coordinateSiege(this, serverLevel, core);
        if (weakPoint == null) {
            getNavigation().moveTo(core.getX() + 0.5D, core.getY(), core.getZ() + 0.5D, 0.9D);
        } else if (distanceToSqr(weakPoint.getCenter()) <= 4.0D) {
            serverLevel.destroyBlock(weakPoint, true, this);
        } else {
            getNavigation().moveTo(weakPoint.getX() + 0.5D, weakPoint.getY(), weakPoint.getZ() + 0.5D, boss ? 1.0D : 0.85D);
        }
    }

    private void runSpecialAttack(ServerLevel level, String type, boolean boss) {
        long time = level.getGameTime();
        if ("BASTION".equals(type) || "WARDEN".equals(type)) {
            long cycle = boss ? 180L : 145L;
            long phase = time % cycle;
            getPersistentData().putLong("EndlessShieldUntil", phase < cycle - 45L ? time + 2L : 0L);
            if (phase == 0L) {
                slam(level, boss ? 5.5D : 4.5D, boss ? 7.0F : 5.0F, boss ? 1.5D : 1.0D);
                getPersistentData().putLong("EndlessExposedUntil", time + 45L);
            }
            return;
        }
        long interval = boss ? ("RAVAGER".equals(type) ? 125L : 100L)
                : ("HUNTER".equals(type) ? 105L : 135L);
        if (time % interval != 0L) return;
        Player target = level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(20.0D),
                        player -> player.isAlive() && !player.isCreative() && !player.isSpectator()
                                && player.distanceToSqr(this) <= 400.0D)
                .stream().min(java.util.Comparator.comparingDouble(player -> distanceToSqr(player))).orElse(null);
        if (target != null) {
            Vec3 direction = target.position().subtract(position()).normalize();
            push(direction.x * (boss ? 1.7D : 1.3D), 0.25D, direction.z * (boss ? 1.7D : 1.3D));
            getNavigation().moveTo(target, boss ? 1.65D : 1.4D);
            slam(level, boss ? 5.0D : 3.8D, boss ? 6.0F : 4.0F, boss ? 1.4D : 0.9D);
            getPersistentData().putLong("EndlessExposedUntil", time + (boss ? 55L : 40L));
        }
    }

    private void slam(ServerLevel level, double radius, float damage, double knockback) {
        level.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.25D, getZ(), 28,
                radius * 0.35D, 0.15D, radius * 0.35D, 0.04D);
        level.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE.value(),
                SoundSource.HOSTILE, 0.9F, 0.6F);
        for (Player player : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(radius))) {
            if (!player.isAlive() || player.isCreative() || player.isSpectator()
                    || player.distanceToSqr(this) > radius * radius) continue;
            player.hurt(damageSources().mobAttack(this), damage);
            Vec3 push = player.position().subtract(position()).normalize();
            player.push(push.x * knockback, 0.4D, push.z * knockback);
            player.hurtMarked = true;
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (getPersistentData().getBoolean("EndlessBoss")
                || getPersistentData().getBoolean("EndlessMiniBoss")) {
            long time = level().getGameTime();
            String type = getPersistentData().getString("EndlessBossType");
            boolean shocked = getPersistentData().getLong("EndlessElectricShockUntil") >= time;
            if (shocked) {
                getPersistentData().putLong("EndlessExposedUntil", time + 30L);
                amount *= 2.0F;
            }
            boolean exposed = getPersistentData().getLong("EndlessExposedUntil") >= time;
            if (exposed && !shocked) {
                amount *= 1.6F;
            } else if (!shocked && ("BASTION".equals(type) || "WARDEN".equals(type))
                    && getPersistentData().getLong("EndlessShieldUntil") >= time) {
                amount *= 0.45F;
            } else if (!shocked && source.getEntity() instanceof Player) {
                amount *= 1.2F;
            }
        }
        return super.hurt(source, amount);
    }
}
