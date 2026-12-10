package dev.endlessnightmare.block;

import dev.endlessnightmare.game.EndlessWorldData;
import dev.endlessnightmare.game.PowerNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;

public final class ResearchStationBlock extends GeoDefenseBlock {
    public ResearchStationBlock() {
        super(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).strength(5.0F, 8.0F).lightLevel(s -> 4));
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moving) {
        super.onPlace(state, level, pos, oldState, moving);
        if (!level.isClientSide && !state.is(oldState.getBlock())) level.scheduleTick(pos, this, 20);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.is(this)) return;
        int watts = PowerNetwork.getResearchStationWatts(level, pos);
        if (watts > 0) {
            double pointsPerSecond = watts / 100.0D;
            for (Player player : level.players()) {
                if (player.isAlive() && !player.isSpectator() && player.distanceToSqr(pos.getX() + 0.5D,
                        pos.getY() + 0.5D, pos.getZ() + 0.5D) <= 256.0D) {
                    EndlessWorldData.get(level).addResearchPoints(player.getUUID(), pointsPerSecond);
                }
            }
        }
        level.scheduleTick(pos, this, 20);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel serverLevel) {
            int watts = PowerNetwork.getResearchStationWatts(serverLevel, pos);
            double rate = watts / 100.0D;
            double points = EndlessWorldData.get(serverLevel).getResearchPoints(player.getUUID());
            player.displayClientMessage(Component.literal(String.format(java.util.Locale.ROOT,
                    "Research Station · %,d W · %.1f RP/s · %.1f RP",
                    watts, rate, points)), true);
        }
        return InteractionResult.SUCCESS;
    }
}
