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

public final class ResearchStationBlock extends GeoDefenseBlock {
    public ResearchStationBlock() {
        super(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).strength(5.0F, 8.0F).lightLevel(s -> 4));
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
