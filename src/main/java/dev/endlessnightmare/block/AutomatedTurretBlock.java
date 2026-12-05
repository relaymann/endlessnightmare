package dev.endlessnightmare.block;

import dev.endlessnightmare.entity.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;

public abstract class AutomatedTurretBlock extends Block {
    protected AutomatedTurretBlock(Properties properties) {
        super(properties);
    }

    protected abstract double range();

    protected abstract float damage();

    protected abstract int cooldown();

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && !state.is(oldState.getBlock())) {
            level.scheduleTick(pos, this, cooldown());
        }
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
        Monster target = level.getEntitiesOfClass(Monster.class, new AABB(pos).inflate(range()),
                        entity -> entity.isAlive() && entity.getType() != ModEntities.WATCHER.get())
                .stream()
                .filter(entity -> hasClearShot(level, pos, entity))
                .min(java.util.Comparator.comparingDouble(entity -> entity.distanceToSqr(Vec3.atCenterOf(pos))))
                .orElse(null);

        if (target != null) {
            target.hurt(level.damageSources().magic(), damage());
        }
        level.scheduleTick(pos, this, cooldown());
    }

    private boolean hasClearShot(ServerLevel level, BlockPos pos, Monster target) {
        return level.clip(new ClipContext(
                Vec3.atCenterOf(pos),
                target.getEyePosition(),
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                CollisionContext.empty()
        )).getType() == HitResult.Type.MISS;
    }
}
