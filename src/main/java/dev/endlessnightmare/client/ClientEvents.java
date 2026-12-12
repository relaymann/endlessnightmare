package dev.endlessnightmare.client;

import dev.endlessnightmare.EndlessNightmare;
import dev.endlessnightmare.entity.ModEntities;
import dev.endlessnightmare.registry.ModBlockEntities;
import dev.endlessnightmare.registry.ModMenus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = EndlessNightmare.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientEvents {
    private ClientEvents() {
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.RESEARCH_MENU.get(), ResearchScreen::new);
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.HEROBRINE.get(), HerobrineRenderer::new);\n        event.registerEntityRenderer(ModEntities.WATCHER.get(), WatcherRenderer::new);
        event.registerEntityRenderer(ModEntities.HOLLOW.get(), HollowRenderer::new);
        event.registerEntityRenderer(ModEntities.SIEGEBREAKER.get(), SiegebreakerRenderer::new);
        event.registerEntityRenderer(ModEntities.CLIMBER.get(), HollowRenderer::new);
        event.registerEntityRenderer(ModEntities.DISRUPTOR.get(), HollowRenderer::new);
        event.registerEntityRenderer(ModEntities.INFILTRATOR.get(), HollowRenderer::new);
        event.registerEntityRenderer(ModEntities.SIEGE_TITAN.get(), HollowRenderer::new);
        event.registerEntityRenderer(ModEntities.MIMIC.get(), HollowRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.DEFENSE_BLOCK_ENTITY.get(), context -> new DefenseBlockRenderer());
    }
}
