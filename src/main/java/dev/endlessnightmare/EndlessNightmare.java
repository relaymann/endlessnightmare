package dev.endlessnightmare;

import dev.endlessnightmare.config.ENConfig;
import dev.endlessnightmare.entity.ModEntities;
import dev.endlessnightmare.registry.ModBlocks;
import dev.endlessnightmare.registry.ModBlockEntities;
import dev.endlessnightmare.registry.ModItems;
import dev.endlessnightmare.registry.ModSounds;
import dev.endlessnightmare.registry.ModMenus;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;

@Mod(EndlessNightmare.MOD_ID)
public final class EndlessNightmare {
    public static final String MOD_ID = "endlessnightmare";

    public EndlessNightmare(IEventBus modEventBus, ModContainer modContainer) {
        ModBlocks.BLOCKS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModMenus.MENUS.register(modEventBus);
        ModSounds.SOUND_EVENTS.register(modEventBus);
        ModEntities.ENTITY_TYPES.register(modEventBus);
        modContainer.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON, ENConfig.SPEC);
    }
}