package dev.endlessnightmare.block;

import com.mojang.serialization.MapCodec;
import dev.endlessnightmare.game.PowerNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;

public final class PowerGridComponentBlock extends Block {
    public enum Kind { JUNCTION, TRANSFORMER, SWITCH, BATTERY, LARGE_BATTERY, CAPACITOR, DIESEL_BACKUP, ELECTRIC_BACKUP }
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty ENABLED = BooleanProperty.create("enabled");
    private final Kind kind;

    public PowerGridComponentBlock(Kind kind) {
        this(kind, BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).strength(3.0F, 5.0F));
    }

    private PowerGridComponentBlock(Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ENABLED, true));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return simpleCodec(properties -> new PowerGridComponentBlock(kind, properties));
    }

    public Kind kind() { return kind; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ENABLED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                Player player, BlockHitResult hit) {
        if (kind == Kind.SWITCH) {
            if (!level.isClientSide) {
                BlockState updated = state.cycle(ENABLED);
                level.setBlock(pos, updated, 3);
                if (level instanceof ServerLevel serverLevel) PowerNetwork.invalidate(serverLevel);
                player.displayClientMessage(Component.literal("Power Switch " +
                        (updated.getValue(ENABLED) ? "ON" : "OFF")), true);
            }
        } else if (!level.isClientSide) {
            String message = switch (kind) {
                case JUNCTION -> "Junction Box · branches connected cable runs.";
                case TRANSFORMER -> "Transformer · facing marks the output side; the opposite side is the input.";
                case BATTERY -> "Battery Bank · stores surplus grid power.";
                case LARGE_BATTERY -> "Large Battery Bank · expanded energy storage.";
                case CAPACITOR -> "Capacitor · fast-response stored power.";
                case DIESEL_BACKUP -> "Diesel Backup Generator · requires Diesel Fuel.";
                case ELECTRIC_BACKUP -> "Electrical Backup Generator · charges from the main grid.";
                default -> "Power component.";
            };
            player.displayClientMessage(Component.literal(message), true);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && !state.is(oldState.getBlock()) && level instanceof ServerLevel serverLevel)
            PowerNetwork.invalidate(serverLevel);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide && !state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel)
            PowerNetwork.invalidate(serverLevel);
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
