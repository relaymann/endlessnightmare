package dev.endlessnightmare.item;

import dev.endlessnightmare.game.EndlessWorldData;
import dev.endlessnightmare.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public final class BaseCoreItem extends Item {
    public BaseCoreItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(level instanceof ServerLevel serverLevel) || serverLevel != serverLevel.getServer().overworld()) {
            return InteractionResult.FAIL;
        }

        EndlessWorldData data = EndlessWorldData.get(serverLevel);
        if (data.isFailed() || (!data.hasCore() && data.isCorePlacementExpired(serverLevel.getGameTime()))) {
            if (context.getPlayer() != null) {
                context.getPlayer().displayClientMessage(Component.literal("A Base Core cannot be placed in this world."), true);
            }
            return InteractionResult.FAIL;
        }

        boolean relocating = data.hasCore();
        BlockPos previousCore = relocating ? data.getCorePos() : null;
        if (relocating && data.getPhase() != EndlessWorldData.Phase.PREPARATION) {
            if (context.getPlayer() != null) {
                context.getPlayer().displayClientMessage(Component.literal("The Base Core can only be relocated during preparation."), true);
            }
            return InteractionResult.FAIL;
        }
        if (relocating && !level.hasChunkAt(previousCore)) {
            if (context.getPlayer() != null) {
                context.getPlayer().displayClientMessage(Component.literal("Load the current Base Core's area before relocating it."), true);
            }
            return InteractionResult.FAIL;
        }

        BlockPos target = context.getClickedPos().relative(context.getClickedFace());
        BlockState support = level.getBlockState(context.getClickedPos());
        if (!level.getBlockState(target).canBeReplaced() || !level.getFluidState(target).isEmpty()
                || !support.isFaceSturdy(level, context.getClickedPos(), context.getClickedFace())
                || !level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new AABB(target), entity -> entity != context.getPlayer()).isEmpty()) {
            return InteractionResult.FAIL;
        }

        if (!level.setBlock(target, ModBlocks.BASE_CORE.get().defaultBlockState(), 3)) {
            return InteractionResult.FAIL;
        }

        if (relocating) {
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                BlockPos oldShop = previousCore.relative(direction);
                if (level.getBlockState(oldShop).is(ModBlocks.SHOP_TERMINAL.get())) {
                    level.setBlock(oldShop, Blocks.AIR.defaultBlockState(), 3);
                }
            }
            if (level.getBlockState(previousCore).is(ModBlocks.BASE_CORE.get())) {
                level.setBlock(previousCore, Blocks.AIR.defaultBlockState(), 3);
            }
            data.moveCore(target);
        } else {
            data.setCore(serverLevel, target);
        }

        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos shopPos = target.relative(direction);
            BlockPos shopFloor = shopPos.below();
            if (level.getBlockState(shopPos).canBeReplaced() && level.getFluidState(shopPos).isEmpty()
                    && level.getBlockState(shopFloor).isFaceSturdy(level, shopFloor, Direction.UP)) {
                level.setBlock(shopPos, ModBlocks.SHOP_TERMINAL.get().defaultBlockState(), 3);
                break;
            }
        }
        if (context.getPlayer() != null && !context.getPlayer().getAbilities().instabuild) {
            context.getItemInHand().shrink(1);
        }
        String message = relocating
                ? "Base Core relocated. Its health and wave progress were preserved."
                : "Base Core established. First invasion begins after preparation.";
        level.players().forEach(player -> player.displayClientMessage(Component.literal(message), false));
        return InteractionResult.SUCCESS;
    }
}
