package dev.endlessnightmare.client;

import dev.endlessnightmare.entity.HollowEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class HollowRenderer extends GeoEntityRenderer<HollowEntity> {
    public HollowRenderer(EntityRendererProvider.Context context) {
        super(context, new HollowModel());
        this.shadowRadius = 0.4F;
    }
}
