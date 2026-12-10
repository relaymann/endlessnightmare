package dev.endlessnightmare.registry;

import dev.endlessnightmare.EndlessNightmare;
import dev.endlessnightmare.block.entity.DefenseBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, EndlessNightmare.MOD_ID);

    public static final Supplier<BlockEntityType<DefenseBlockEntity>> DEFENSE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("defense_block", () -> BlockEntityType.Builder.of(
                    DefenseBlockEntity::new,
                    ModBlocks.BASE_CORE.get(),
                    ModBlocks.SHOP_TERMINAL.get(),
                    ModBlocks.MACHINE_GUN_TURRET.get(),
                    ModBlocks.SNIPER_TURRET.get(),
                    ModBlocks.CANNON_TURRET.get(),
                    ModBlocks.REINFORCED_WALL.get(),
                    ModBlocks.SPIKE_TRAP.get(),
                    ModBlocks.POWER_GENERATOR.get(),
                    ModBlocks.ELECTRIC_FENCE.get(),
                    ModBlocks.RESEARCH_STATION.get(),
                    ModBlocks.RESEARCH_TABLE.get(),
                    ModBlocks.ADVANCED_GENERATOR.get(),
                    ModBlocks.HEAVY_TURRET.get()
            ).build(null));

    private ModBlockEntities() {
    }
}
