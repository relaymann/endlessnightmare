package dev.endlessnightmare.block;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class ShopTerminalBlock extends GeoDefenseBlock {
    public ShopTerminalBlock() {
        super(BlockBehaviour.Properties.ofFullCopy(Blocks.SMITHING_TABLE).strength(4.0F, 6.0F));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            player.displayClientMessage(Component.literal(
                    "Defense Shop | /shop | /shop buy turret|sniper|cannon|manual_cannon|wall|spikes|generator|cable|fence|ammo_depot|ammo_standard|ammo_ap|ammo_explosive|arc_emitter | specialty ammo and Arc Emitter require research | /shop repair | /shop upgrade"), false);
        }
        return InteractionResult.SUCCESS;
    }
}
