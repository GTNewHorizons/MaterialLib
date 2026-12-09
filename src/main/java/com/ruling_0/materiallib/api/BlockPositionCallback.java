package com.ruling_0.materiallib.api;

import net.minecraft.world.World;

/// A hook run for a block at a world position; see [BlockShapeBuilder#onPlace] and [BlockShapeBuilder#onBreak].
@FunctionalInterface
public interface BlockPositionCallback {

    void run(World world, int x, int y, int z);
}
