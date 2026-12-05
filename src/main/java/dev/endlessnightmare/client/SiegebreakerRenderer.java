package dev.endlessnightmare.client;

import dev.endlessnightmare.entity.SiegebreakerEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class SiegebreakerRenderer extends GeoEntityRenderer<SiegebreakerEntity> {
    public SiegebreakerRenderer(EntityRendererProvider.Context context) {
        super(context, new SiegebreakerModel());
        this.shadowRadius = 0.55F;
    }
}
