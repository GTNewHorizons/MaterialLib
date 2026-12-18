package com.ruling_0.materiallib;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.material.MaterialLiquid;

/// The block material of a placed material fluid, one per [com.ruling_0.materiallib.api.FluidBlockKind].
///
/// Each kind is a liquid material of its own, so vanilla never treats a placed fluid as water or lava. Only entity
/// physics sees the vanilla liquid a kind mimics, for swimming, currents, drowning, and lava movement and burning,
/// through MaterialLib's early mixins on `World` and `Entity`.
public final class FluidKindMaterial extends MaterialLiquid {

    public static final FluidKindMaterial WATER = new FluidKindMaterial(MapColor.waterColor, Material.water);
    public static final FluidKindMaterial LAVA = new FluidKindMaterial(MapColor.tntColor, Material.lava);
    public static final FluidKindMaterial GAS = new FluidKindMaterial(MapColor.airColor, null);

    private final Material mimics;

    private FluidKindMaterial(MapColor color, Material mimics) {
        super(color);
        this.mimics = mimics;
    }

    /// The material entity physics sees for `material`: the vanilla liquid a kind mimics, or `material` itself.
    public static Material forEntities(Material material) {
        return material instanceof FluidKindMaterial kind && kind.mimics != null ? kind.mimics : material;
    }
}
