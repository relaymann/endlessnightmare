package dev.endlessnightmare.block;

import dev.endlessnightmare.entity.ModEntities;
import dev.endlessnightmare.game.PowerNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class ElectricFenceBlock extends Block {
    public ElectricFenceBlock() {
        super(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BARS).strength(4.0F, 6.0F).lightLevel(state -> 5));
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
        if (PowerNetwork.consume(level, pos, 3)) {
            for (Monster monster : level.getEntitiesOfClass(Monster.class, new AABB(pos).inflate(0.2D, 0.8D, 0.2D))) {
                if (!monster.isAlive() || monster.getType() == ModEntities.WATCHER.get()) {
                    continue;
                }
                monster.getPersistentData().putLong("EndlessElectricShockUntil", level.getGameTime() + 2L);
                if (monster.hurt(level.damageSources().magic(), 4.0F)) {
                    ServerPlayer defender = level.players().stream()
                            .filter(ServerPlayer::isAlive)
                            .filter(player -> player.distanceToSqr(Vec3.atCenterOf(pos)) <= 64.0D * 64.0D)
                            .min(java.util.Comparator.comparingDouble(player -> player.distanceToSqr(Vec3.atCenterOf(pos))))
                            .orElse(null);
                    if (defender != null) {
                        monster.getPersistentData().putUUID("EndlessDefenseRewardPlayer", defender.getUUID());
                    }
                }
            }
        }
        level.scheduleTick(pos, this, 20);
    }
}
