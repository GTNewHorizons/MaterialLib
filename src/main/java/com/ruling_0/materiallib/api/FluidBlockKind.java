package com.ruling_0.materiallib.api;

/// How a placed fluid acts on entities.
///
/// Only entities see the vanilla liquid a kind mimics; see [com.ruling_0.materiallib.FluidKindMaterial].
public enum FluidBlockKind {

    /// Entities swim, are pushed by the current, and drown. Burning entities are put out.
    WATER,
    /// Entities swim slowly and catch fire.
    LAVA,
    /// Entities neither swim nor burn.
    GAS;

    static final int LAVA_TEMPERATURE = 1300;

    static FluidBlockKind of(boolean gaseous, int temperature) {
        if (gaseous) return GAS;
        return temperature >= LAVA_TEMPERATURE ? LAVA : WATER;
    }
}
