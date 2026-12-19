package com.ruling_0.materiallib;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.MaterialLiquid;

/// The block material shared by every placed material fluid.
public final class FluidBlockMaterial extends MaterialLiquid {

    public static final FluidBlockMaterial INSTANCE = new FluidBlockMaterial();

    private FluidBlockMaterial() {
        super(MapColor.waterColor);
    }
}
