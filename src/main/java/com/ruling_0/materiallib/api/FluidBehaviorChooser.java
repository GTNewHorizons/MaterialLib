package com.ruling_0.materiallib.api;

import net.minecraftforge.fluids.Fluid;

/// Chooses the [FluidBehavior] of the block placed for one material's fluid.
///
/// Set through [FluidShapeBuilder#behavior(FluidBehaviorChooser)] or [StandardProperties#FLUID_BEHAVIOR], and invoked
/// once per placeable material, before its block exists.
@FunctionalInterface
public interface FluidBehaviorChooser {

    /// The rule used when no chooser is set: gaseous fluids are [FluidBehavior#GAS], fluids at least as hot as lava
    /// are [FluidBehavior#MOLTEN], and the rest are [FluidBehavior#LIQUID].
    FluidBehaviorChooser DEFAULT = (material, fluid) -> {
        if (fluid.isGaseous()) return FluidBehavior.GAS;
        return fluid.getTemperature() >= 1300 ? FluidBehavior.MOLTEN : FluidBehavior.LIQUID;
    };

    FluidBehavior choose(Material material, Fluid fluid);
}
