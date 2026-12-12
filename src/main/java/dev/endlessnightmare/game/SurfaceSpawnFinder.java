package dev.endlessnightmare.game;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;

public final class SurfaceSpawnFinder {
    private SurfaceSpawnFinder() {
    }

    public static BlockPos find(ServerLevel level, BlockPos column) {
        if (!level.hasChunkAt(column)) return null;

        BlockPos surface = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, column);
        if (!level.hasChunkAt(surface) || surface.getY() + 1 >= level.getMaxBuildHeight()) return null;
        if (!level.getBlockState(surface).isAir()
                || !level.getBlockState(surface.above()).isAir()
                || !level.getFluidState(surface).isEmpty()
                || !level.getBlockState(surface.below()).blocksMotion()) return null;

        return surface;
    }
}
