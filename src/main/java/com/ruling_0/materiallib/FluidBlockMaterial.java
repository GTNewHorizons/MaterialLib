package com.ruling_0.materiallib;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.MaterialLiquid;

/// The block material shared by every placed material fluid.
///
/// It is a liquid of its own, so vanilla never takes a placed fluid for water or lava. What a placed fluid does comes
/// from its [com.ruling_0.materiallib.api.FluidBehavior].
public final class FluidBlockMaterial extends MaterialLiquid {

    public static final FluidBlockMaterial INSTANCE = new FluidBlockMaterial();

    private FluidBlockMaterial() {
        super(MapColor.waterColor);
    }
}
