package dev.endlessnightmare.block;

import com.mojang.serialization.MapCodec;
import dev.endlessnightmare.EndlessNightmare;
import dev.endlessnightmare.entity.ModEntities;
import dev.endlessnightmare.game.EndlessWorldData;
import dev.endlessnightmare.game.PowerNetwork;
import dev.endlessnightmare.game.RewardEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

public final class ArcEmitterBlock extends Block {
    public ArcEmitterBlock() {
        super(BlockBehaviour.Properties.ofFullCopy(Blocks.REDSTONE_LAMP)
                .strength(6.0F, 8.0F).lightLevel(state -> 10));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return simpleCodec(properties -> new ArcEmitterBlock());
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && !state.is(oldState.getBlock())) {
            level.scheduleTick(pos, this, 20);
            if (level instanceof ServerLevel serverLevel) PowerNetwork.invalidate(serverLevel);
        }
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.is(this)) return;
        double powerMultiplier = PowerNetwork.getMachineSpeedMultiplier(level, pos);
        if (powerMultiplier > 0.0D) {
            boolean experimental = EndlessWorldData.get(level).hasAnyResearch("experimental_machinery");
            double radius = experimental ? 9.0D : 7.0D;
            Vec3 center = Vec3.atCenterOf(pos);
            Monster target = level.getEntitiesOfClass(Monster.class, new AABB(pos).inflate(radius),
                            entity -> entity.isAlive()
                                    && entity.getType() != ModEntities.WATCHER.get()
                                    && BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType())
                                            .getNamespace().equals(EndlessNightmare.MOD_ID)
                                    && entity.distanceToSqr(center) <= radius * radius)
                    .stream().min(Comparator.comparingDouble(entity -> entity.distanceToSqr(center)))
                    .orElse(null);
            if (target != null) {
                List<ServerPlayer> contributors = level.players().stream()
                        .filter(player -> player.isAlive() && !player.isCreative() && !player.isSpectator())
                        .filter(player -> player.distanceToSqr(center) <= 64.0D * 64.0D)
                        .toList();
                float damage = experimental ? 14.0F : 10.0F;
                damage *= (float) Math.min(1.5D, powerMultiplier);
                RewardEvents.applyDefenseDamage(target, level.damageSources().magic(), damage, contributors);
                Vec3 impact = target.position().add(0.0D, target.getBbHeight() * 0.55D, 0.0D);
                for (int step = 1; step <= 7; step++) {
                    double progress = step / 8.0D;
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                            center.x + (impact.x - center.x) * progress,
                            center.y + (impact.y - center.y) * progress,
                            center.z + (impact.z - center.z) * progress,
                            2, 0.04D, 0.04D, 0.04D, 0.0D);
                }
            }
        }
        level.scheduleTick(pos, this, powerMultiplier > 0.0D ? 20 : 40);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide && !state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel) {
            PowerNetwork.invalidate(serverLevel);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
