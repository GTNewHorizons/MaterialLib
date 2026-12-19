package com.ruling_0.materiallib.api;

import static org.junit.jupiter.api.Assertions.assertSame;

import net.minecraftforge.fluids.Fluid;

import org.junit.jupiter.api.Test;

class FluidBehaviorChooserTest {

    @Test
    void theDefaultRuleGoesByGasFlagThenLavaTemperature() {
        FluidBehaviorChooser rule = FluidBehaviorChooser.DEFAULT;
        assertSame(FluidBehavior.GAS, rule.choose(null, new Fluid("hotgas").setGaseous(true).setTemperature(5000)));
        assertSame(FluidBehavior.MOLTEN, rule.choose(null, new Fluid("molten").setTemperature(1300)));
        assertSame(FluidBehavior.LIQUID, rule.choose(null, new Fluid("warm").setTemperature(1299)));
    }
}
