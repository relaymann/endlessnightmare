package dev.endlessnightmare.client;

import dev.endlessnightmare.EndlessNightmare;
import dev.endlessnightmare.game.NightmareWorldSelection;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

@EventBusSubscriber(modid = EndlessNightmare.MOD_ID, value = Dist.CLIENT)
public final class NightmareModeButton {
    private NightmareModeButton() {
    }

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof CreateWorldScreen screen)) {
            return;
        }

        Button modeButton = Button.builder(label(), button -> {
            boolean enabled = NightmareWorldSelection.toggle();
            button.setMessage(label());
        }).bounds(screen.width - 164, 8, 156, 20).build();
        event.addListener(modeButton);
    }

    private static Component label() {
        return Component.literal("Nightmare: " + (NightmareWorldSelection.isSelected() ? "ON" : "OFF"));
    }
}