package dev.endlessnightmare.block;

import dev.endlessnightmare.game.ResearchMenuService;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class ResearchTableBlock extends GeoDefenseBlock {
    public ResearchTableBlock() {
        super(BlockBehaviour.Properties.ofFullCopy(Blocks.SMITHING_TABLE).strength(4.0F, 6.0F));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
            ResearchMenuService.open(serverPlayer);
        }
        return InteractionResult.SUCCESS;
    }
}
