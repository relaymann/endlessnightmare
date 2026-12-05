package dev.endlessnightmare.registry;

import dev.endlessnightmare.EndlessNightmare;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, EndlessNightmare.MOD_ID);
    public static final Supplier<Block> BASE_CORE = BLOCKS.register("base_core", () ->
            new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.REINFORCED_DEEPSLATE)
                    .strength(8.0F, 12.0F).sound(SoundType.NETHERITE_BLOCK).lightLevel(state -> 5)));

    private ModBlocks() {
    }
}
