package dev.endlessnightmare.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;

public final class MachineGunTurretBlock extends Block {
    public MachineGunTurretBlock() {
        super(BlockBehaviour.Properties.ofFullCopy(Blocks.DISPENSER).strength(4.0F, 6.0F));
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && !state.is(oldState.getBlock())) {
            level.scheduleTick(pos, this, 10);
        }
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
        Monster target = level.getEntitiesOfClass(Monster.class, new AABB(pos).inflate(14.0D),
                        entity -> entity.isAlive() && entity.getType() != dev.endlessnightmare.entity.ModEntities.WATCHER.get())
                .stream()
                .filter(entity -> hasClearShot(level, pos, entity))
                .min(java.util.Comparator.comparingDouble(entity -> entity.distanceToSqr(Vec3.atCenterOf(pos))))
                .orElse(null);

        if (target != null) {
            target.hurt(level.damageSources().magic(), 2.0F);
        }
        level.scheduleTick(pos, this, target == null ? 10 : 8);
    }

    private boolean hasClearShot(ServerLevel level, BlockPos pos, Monster target) {
        return level.clip(new ClipContext(
                Vec3.atCenterOf(pos),
                target.getEyePosition(),
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                CollisionContext.empty()
        )).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
    }
}
