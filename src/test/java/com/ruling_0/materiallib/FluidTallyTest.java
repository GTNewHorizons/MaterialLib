package com.ruling_0.materiallib;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ruling_0.materiallib.api.FluidBehavior;

import org.junit.jupiter.api.Test;

class FluidTallyTest {

    @Test
    void theBehaviorFillingTheMostOfTheBodyWinsAndAnyBurningFluidBurns() {
        FluidTally tally = new FluidTally();
        tally.add(FluidBehavior.MOLTEN, 0.3, true);
        tally.add(FluidBehavior.LIQUID, 0.25, false);
        tally.add(FluidBehavior.LIQUID, 0.25, false);
        tally.finish(false);
        assertSame(FluidBehavior.LIQUID, tally.body());
        assertTrue(tally.burns());
    }

    @Test
    void vanillaWaterLeavesNoBodyBehaviorAndTheNextCheckStartsClean() {
        FluidTally tally = new FluidTally();
        tally.add(FluidBehavior.MOLTEN, 1, true);
        tally.finish(true);
        assertNull(tally.body());
        tally.finish(false);
        assertNull(tally.body());
        assertFalse(tally.burns());
    }

    @Test
    void effectsRunOncePerTick() {
        FluidTally tally = new FluidTally();
        assertTrue(tally.claimEffects(5));
        assertFalse(tally.claimEffects(5));
        assertTrue(tally.claimEffects(6));
    }
}
