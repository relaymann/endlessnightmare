package dev.endlessnightmare.block;

import com.mojang.serialization.MapCodec;
import dev.endlessnightmare.game.PowerGridData;
import dev.endlessnightmare.game.PowerNetwork;
import dev.endlessnightmare.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
    public ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (kind == Kind.DIESEL_BACKUP && stack.is(ModItems.DIESEL_FUEL.get()) && level instanceof ServerLevel serverLevel) {
            int inserted = PowerGridData.get(serverLevel).addDieselFuel(serverLevel, pos.asLong(), stack.getCount());
            if (inserted > 0) {
                if (!player.getAbilities().instabuild) stack.shrink(inserted);
                player.displayClientMessage(Component.literal("Diesel Fuel loaded · "
                        + PowerGridData.get(serverLevel).getDieselFuel(serverLevel, pos.asLong()) + " stored"), true);
                return ItemInteractionResult.SUCCESS;
            }
            player.displayClientMessage(Component.literal("Diesel fuel tank is full."), true);
            return ItemInteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                Player player, BlockHitResult hit) {
        if (kind == Kind.SWITCH) {
            if (!level.isClientSide) {
                BlockState updated = state.cycle(ENABLED);
                level.setBlock(pos, updated, 3);
                if (level instanceof ServerLevel serverLevel) PowerNetwork.invalidate(serverLevel);
                player.displayClientMessage(Component.literal("Power Switch "
                        + (updated.getValue(ENABLED) ? "ON" : "OFF")), true);
            }
        } else if (!level.isClientSide) {
            String message = switch (kind) {
                case JUNCTION -> "Junction Box · branches connected cable runs.";
                case TRANSFORMER -> "Transformer · facing marks the output side; the opposite side is the input.";
                case BATTERY, LARGE_BATTERY, CAPACITOR, ELECTRIC_BACKUP -> {
                    int stored = level instanceof ServerLevel serverLevel
                            ? PowerGridData.get(serverLevel).getCharge(serverLevel, pos.asLong()) : 0;
                    yield "Stored energy · " + stored + " W·s";
                }
                case DIESEL_BACKUP -> {
                    int fuel = level instanceof ServerLevel serverLevel
                            ? PowerGridData.get(serverLevel).getDieselFuel(serverLevel, pos.asLong()) : 0;
                    yield "Diesel Backup Generator · fuel: " + fuel;
                }
                default -> "Power component.";
            };
            player.displayClientMessage(Component.literal(message), true);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide && !state.is(oldState.getBlock()) && level instanceof ServerLevel serverLevel) {
            PowerNetwork.invalidate(serverLevel);
            level.scheduleTick(pos, this, 20);
        }
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.is(this)) return;
        PowerNetwork.tickGrid(level, pos);
        level.scheduleTick(pos, this, 20);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide && !state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel)
            PowerNetwork.onComponentRemoved(serverLevel, pos);
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
