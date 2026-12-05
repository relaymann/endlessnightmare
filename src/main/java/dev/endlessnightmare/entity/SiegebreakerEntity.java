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
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class SiegebreakerEntity extends HollowEntity {
    private static final EntityDataAccessor<String> ENCOUNTER_TYPE =
            SynchedEntityData.defineId(SiegebreakerEntity.class, EntityDataSerializers.STRING);
    public SiegebreakerEntity(EntityType<? extends net.minecraft.world.entity.monster.Monster> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ENCOUNTER_TYPE, "");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putString("EndlessEncounterType", getEntityData().get(ENCOUNTER_TYPE));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        String type = compound.getString("EndlessEncounterType");
        if (type.isEmpty()) type = getPersistentData().getString("EndlessBossType");
        getEntityData().set(ENCOUNTER_TYPE, type);
    }

    public void setEncounterType(String type) {
        String value = type == null ? "" : type.toUpperCase(java.util.Locale.ROOT);
        getPersistentData().putString("EndlessBossType", value);
        getEntityData().set(ENCOUNTER_TYPE, value);
    }

    public String getEncounterType() {
        String synchronizedType = getEntityData().get(ENCOUNTER_TYPE);
        return synchronizedType.isEmpty()
                ? getPersistentData().getString("EndlessBossType") : synchronizedType;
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
        var memory = getPersistentData();
        if ("BASTION".equals(type) || "WARDEN".equals(type)) {
            long cycle = boss ? 180L : 145L;
            if (!memory.contains("EndlessBossCycleOffset")) {
                memory.putInt("EndlessBossCycleOffset", random.nextInt((int) cycle));
            }
            long phase = Math.floorMod(time + memory.getInt("EndlessBossCycleOffset"), cycle);
            memory.putLong("EndlessShieldUntil", phase < cycle - 45L ? time + 2L : 0L);
            if (phase == 0L) {
                swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                slam(level, boss ? 5.5D : 4.5D, boss ? 7.0F : 5.0F, boss ? 1.5D : 1.0D);
                memory.putLong("EndlessExposedUntil", time + 45L);
            }
            return;
        }

        long windupUntil = memory.getLong("EndlessAttackWindupUntil");
        if (windupUntil > 0L) {
            Vec3 impact = new Vec3(memory.getDouble("EndlessAttackX"),
                    memory.getDouble("EndlessAttackY"), memory.getDouble("EndlessAttackZ"));
            if (time >= windupUntil) {
                swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                slamAt(level, impact, boss ? 5.0D : 3.8D, boss ? 6.0F : 4.0F, boss ? 1.4D : 0.9D);
                memory.putLong("EndlessExposedUntil", time + (boss ? 55L : 40L));
                memory.putLong("EndlessAttackWindupUntil", 0L);
            } else if (time % 3L == 0L) {
                level.sendParticles(ParticleTypes.CRIT, impact.x, impact.y + 0.15D, impact.z,
                        3, 0.45D, 0.1D, 0.45D, 0.02D);
            }
            return;
        }

        long interval = boss ? ("RAVAGER".equals(type) ? 125L : 100L)
                : ("HUNTER".equals(type) ? 105L : 135L);
        long nextAttack = memory.getLong("EndlessNextSpecialAttack");
        if (nextAttack == 0L) {
            memory.putLong("EndlessNextSpecialAttack", time + 20L + random.nextInt(30));
            return;
        }
        if (time < nextAttack) return;

        Player target = level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(20.0D),
                        player -> player.isAlive() && !player.isCreative() && !player.isSpectator()
                                && player.distanceToSqr(this) <= 400.0D)
                .stream().min(java.util.Comparator.comparingDouble(player -> distanceToSqr(player))).orElse(null);
        if (target == null) {
            memory.putLong("EndlessNextSpecialAttack", time + 20L);
            return;
        }

        Vec3 impact = target.position();
        memory.putDouble("EndlessAttackX", impact.x);
        memory.putDouble("EndlessAttackY", impact.y);
        memory.putDouble("EndlessAttackZ", impact.z);
        memory.putLong("EndlessAttackWindupUntil", time + 12L);
        memory.putLong("EndlessNextSpecialAttack", time + interval);
        level.sendParticles(ParticleTypes.SMOKE, impact.x, impact.y + 0.1D, impact.z,
                7, 0.65D, 0.08D, 0.65D, 0.01D);
    }

    private void slam(ServerLevel level, double radius, float damage, double knockback) {
        slamAt(level, position(), radius, damage, knockback);
    }

    private void slamAt(ServerLevel level, Vec3 center, double radius, float damage, double knockback) {
        level.sendParticles(ParticleTypes.POOF, center.x, center.y + 0.25D, center.z, 28,
                radius * 0.35D, 0.15D, radius * 0.35D, 0.04D);
        level.playSound(null, BlockPos.containing(center), SoundEvents.GENERIC_EXPLODE.value(),
                SoundSource.HOSTILE, 0.9F, 0.6F);
        net.minecraft.world.phys.AABB area = net.minecraft.world.phys.AABB.ofSize(center,
                radius * 2.0D, radius * 2.0D, radius * 2.0D);
        for (Player player : level.getEntitiesOfClass(Player.class, area)) {
            if (!player.isAlive() || player.isCreative() || player.isSpectator()
                    || player.distanceToSqr(center) > radius * radius) continue;
            player.hurt(damageSources().mobAttack(this), damage);
            Vec3 push = player.position().subtract(center).normalize();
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
