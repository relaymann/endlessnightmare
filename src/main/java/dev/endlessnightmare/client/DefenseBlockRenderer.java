package dev.endlessnightmare.client;

import dev.endlessnightmare.block.entity.DefenseBlockEntity;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

public final class DefenseBlockRenderer extends GeoBlockRenderer<DefenseBlockEntity> {
    public DefenseBlockRenderer() {
        super(new DefenseBlockModel());
    }
}