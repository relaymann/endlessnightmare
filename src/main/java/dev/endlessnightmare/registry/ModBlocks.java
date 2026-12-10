package dev.endlessnightmare.registry;

import dev.endlessnightmare.EndlessNightmare;
import dev.endlessnightmare.block.MachineGunTurretBlock;
import dev.endlessnightmare.block.SniperTurretBlock;
import dev.endlessnightmare.block.CannonTurretBlock;
import dev.endlessnightmare.block.ShopTerminalBlock;
import dev.endlessnightmare.block.ReinforcedWallBlock;
import dev.endlessnightmare.block.SpikeTrapBlock;
import dev.endlessnightmare.block.GeoDefenseBlock;
import dev.endlessnightmare.block.PowerGeneratorBlock;
import dev.endlessnightmare.block.PowerCableBlock;
import dev.endlessnightmare.block.ElectricFenceBlock;
import dev.endlessnightmare.block.ResearchStationBlock;
import dev.endlessnightmare.block.ResearchTableBlock;
import dev.endlessnightmare.block.AdvancedGeneratorBlock;
import dev.endlessnightmare.block.HeavyTurretBlock;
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
            new GeoDefenseBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.REINFORCED_DEEPSLATE)
                    .strength(8.0F, 12.0F).sound(SoundType.NETHERITE_BLOCK).lightLevel(state -> 5)));
    public static final Supplier<Block> SHOP_TERMINAL = BLOCKS.register("shop_terminal", ShopTerminalBlock::new);
    public static final Supplier<Block> MACHINE_GUN_TURRET = BLOCKS.register("machine_gun_turret", MachineGunTurretBlock::new);
    public static final Supplier<Block> SNIPER_TURRET = BLOCKS.register("sniper_turret", SniperTurretBlock::new);
    public static final Supplier<Block> CANNON_TURRET = BLOCKS.register("cannon_turret", CannonTurretBlock::new);
    public static final Supplier<Block> REINFORCED_WALL = BLOCKS.register("reinforced_wall", ReinforcedWallBlock::new);
    public static final Supplier<Block> SPIKE_TRAP = BLOCKS.register("spike_trap", SpikeTrapBlock::new);
    public static final Supplier<Block> POWER_GENERATOR = BLOCKS.register("power_generator", PowerGeneratorBlock::new);
    public static final Supplier<Block> POWER_CABLE = BLOCKS.register("power_cable", PowerCableBlock::new);
    public static final Supplier<Block> ELECTRIC_FENCE = BLOCKS.register("electric_fence", ElectricFenceBlock::new);
    public static final Supplier<Block> RESEARCH_STATION = BLOCKS.register("research_station", ResearchStationBlock::new);
    public static final Supplier<Block> RESEARCH_TABLE = BLOCKS.register("research_table", ResearchTableBlock::new);
    public static final Supplier<Block> ADVANCED_GENERATOR = BLOCKS.register("advanced_generator", AdvancedGeneratorBlock::new);
    public static final Supplier<Block> HEAVY_TURRET = BLOCKS.register("heavy_turret", HeavyTurretBlock::new);

    private ModBlocks() {}
}
