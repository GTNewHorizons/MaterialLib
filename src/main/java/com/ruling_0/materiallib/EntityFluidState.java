package com.ruling_0.materiallib;

/// The placed-fluid state MaterialLib's mixins keep on every entity.
public interface EntityFluidState {

    /// The entity's tally, or null before it first touches a placed material fluid.
    FluidTally materiallib$tally();

    /// The entity's tally, created on first use.
    FluidTally materiallib$tallyForWrite();

    /// Sets the entity on fire and hurts it as vanilla lava does.
    void materiallib$burnAsInLava();
}
