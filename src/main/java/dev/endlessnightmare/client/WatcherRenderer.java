package dev.endlessnightmare.client;

import dev.endlessnightmare.entity.WatcherEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class WatcherRenderer extends GeoEntityRenderer<WatcherEntity> {
    public WatcherRenderer(EntityRendererProvider.Context context) {
        super(context, new WatcherModel());
        this.shadowRadius = 0.35F;
    }
}
