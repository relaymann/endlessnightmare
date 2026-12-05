package dev.endlessnightmare;

import dev.endlessnightmare.config.ENConfig;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;

@Mod(EndlessNightmare.MOD_ID)
public final class EndlessNightmare {
    public static final String MOD_ID = "endlessnightmare";

    public EndlessNightmare(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(
                net.neoforged.fml.config.ModConfig.Type.COMMON,
                ENConfig.SPEC
        );
    }
}
