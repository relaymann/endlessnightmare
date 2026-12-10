package dev.endlessnightmare.block;

import dev.endlessnightmare.EndlessNightmare;
import dev.endlessnightmare.entity.ModEntities;
import dev.endlessnightmare.game.RewardEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import dev.endlessnightmare.game.PowerNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class ElectricFenceBlock extends GeoDefenseBlock {
    private static final VoxelShape FENCE_SHAPE = Shapes.or(
            Block.box(1, 0, 1, 4, 16, 4),
            Block.box(12, 0, 1, 15, 16, 4),
            Block.box(1, 0, 12, 4, 16, 15),
            Block.box(12, 0, 12, 15, 16, 15),
            Block.box(2, 5, 2, 14, 7, 4),
            Block.box(2, 5, 12, 14, 7, 14),
            Block.box(2, 5, 4, 4, 7, 12),
            Block.box(12, 5, 4, 14, 7, 12),
            Block.box(2, 11, 2, 14, 13, 4),
            Block.box(2, 11, 12, 14, 13, 14),
            Block.box(2, 11, 4, 4, 13, 12),
            Block.box(12, 11, 4, 14, 13, 12));

    public ElectricFenceBlock() {
        super(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BARS)
                .strength(4.0F, 6.0F).lightLevel(state -> 5).noOcclusion());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return FENCE_SHAPE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return FENCE_SHAPE;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && !state.is(oldState.getBlock())) {
            level.scheduleTick(pos, this, 20);
        }
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        double powerMultiplier = PowerNetwork.getMachineSpeedMultiplier(level, pos);
        if (powerMultiplier > 0.0D) {
            for (Monster monster : level.getEntitiesOfClass(Monster.class, new AABB(pos).inflate(0.35D, 0.9D, 0.35D))) {
                if (!monster.isAlive() || monster.getType() == ModEntities.WATCHER.get()
                        || !BuiltInRegistries.ENTITY_TYPE.getKey(monster.getType()).getNamespace().equals(EndlessNightmare.MOD_ID)) continue;
                monster.getPersistentData().putLong("EndlessElectricShockUntil", level.getGameTime() + 2L);
                java.util.List<ServerPlayer> contributors = level.players().stream()
                        .filter(player -> player.isAlive() && !player.isCreative() && !player.isSpectator())
                        .filter(player -> player.distanceToSqr(Vec3.atCenterOf(pos)) <= 64.0D * 64.0D)
                        .toList();
                RewardEvents.applyDefenseDamage(monster, level.damageSources().magic(),
                        (float) (4.0D * powerMultiplier), contributors);
            }
        }
        int nextTick = powerMultiplier <= 0.0D ? 40 : Math.max(10, (int) Math.ceil(20.0D / powerMultiplier));
        level.scheduleTick(pos, this, nextTick);
    }
}
