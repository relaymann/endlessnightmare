package dev.endlessnightmare.block;

import com.mojang.serialization.MapCodec;
import dev.endlessnightmare.game.AmmoSupplyData;
import dev.endlessnightmare.game.EndlessWorldData;
import dev.endlessnightmare.game.PowerNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class AmmoDepotBlock extends Block {
    public AmmoDepotBlock() {
        super(BlockBehaviour.Properties.of().strength(4.0F, 6.0F).sound(SoundType.METAL));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return simpleCodec(properties -> new AmmoDepotBlock());
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                               Player player, net.minecraft.world.InteractionHand hand,
                                               BlockHitResult hit) {
        int type = AmmoSupplyData.typeFor(stack);
        if (type < AmmoSupplyData.STANDARD || type > AmmoSupplyData.EXPLOSIVE) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (!(level instanceof ServerLevel serverLevel)) return ItemInteractionResult.SUCCESS;

        EndlessWorldData research = EndlessWorldData.get(serverLevel);
        if (type == AmmoSupplyData.ARMOR_PIERCING && !research.hasResearch(player.getUUID(), "armor_piercing_ammo")) {
            player.displayClientMessage(Component.literal("Research Armor-Piercing Ammunition before storing these rounds."), true);
            return ItemInteractionResult.SUCCESS;
        }
        if (type == AmmoSupplyData.EXPLOSIVE && !research.hasResearch(player.getUUID(), "explosive_ammo")) {
            player.displayClientMessage(Component.literal("Research Explosive Ammunition before storing these rounds."), true);
            return ItemInteractionResult.SUCCESS;
        }
        AmmoSupplyData data = AmmoSupplyData.get(serverLevel);
        int inserted = data.addAmmo(serverLevel, pos, type, stack.getCount());
        if (inserted > 0 && !player.getAbilities().instabuild) stack.shrink(inserted);
        player.displayClientMessage(Component.literal(inserted > 0
                ? "Stored " + inserted + " " + AmmoSupplyData.typeName(type) + " rounds."
                : "The Supply Depot is full."), true);
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel serverLevel)) return InteractionResult.SUCCESS;
        AmmoSupplyData data = AmmoSupplyData.get(serverLevel);
        if (player.isCrouching()) {
            int selected = data.cyclePreferredAmmo(serverLevel, pos);
            player.displayClientMessage(Component.literal("Supply preference: "
                    + AmmoSupplyData.typeName(selected)), true);
        } else {
            double power = PowerNetwork.getMachineSpeedMultiplier(serverLevel, pos);
            player.displayClientMessage(Component.literal(data.getDepotStatus(serverLevel, pos)
                    + " · distribution " + (power > 0.0D ? "online" : "offline")), true);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && !state.is(oldState.getBlock()) && level instanceof ServerLevel serverLevel) {
            PowerNetwork.invalidate(serverLevel);
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide && !state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel) {
            int[] stock = AmmoSupplyData.get(serverLevel).removeDepot(serverLevel, pos);
            for (int type = AmmoSupplyData.STANDARD; type <= AmmoSupplyData.EXPLOSIVE; type++) {
                int remaining = stock[type];
                while (remaining > 0) {
                    int dropped = Math.min(64, remaining);
                    popResource(level, pos, AmmoSupplyData.createAmmoStack(type, dropped));
                    remaining -= dropped;
                }
            }
            PowerNetwork.invalidate(serverLevel);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
