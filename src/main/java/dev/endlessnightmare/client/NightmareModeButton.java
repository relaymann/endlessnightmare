package dev.endlessnightmare.client;

import dev.endlessnightmare.EndlessNightmare;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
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
        if (!(event.getScreen() instanceof PauseScreen)) {
            return;
        }
        int x = event.getScreen().width - 112;
        event.addListener(Button.builder(Component.literal("Nightmare Mode"), button -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != null && minecraft.player.connection != null) {
                minecraft.player.connection.sendCommand("nightmare");
            }
        }).bounds(x, 8, 104, 20).build());
    }
}
