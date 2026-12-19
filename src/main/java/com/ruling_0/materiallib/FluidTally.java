package com.ruling_0.materiallib;

import net.minecraft.util.Vec3;

import com.ruling_0.materiallib.api.FluidBehavior;

/// The placed material fluids that touched an entity's body in its last water check. It records the volume of the body
/// each [FluidBehavior] fills, whether any of them burns the entity, and the summed flow of those that push it.
///
/// The behavior filling the most volume is the body behavior. On a tie, the first tallied wins. Up to [#CAPACITY]
/// different behaviors are told apart, and later ones count toward burning and flow only.
public final class FluidTally {

    private static final int CAPACITY = 4;

    private final FluidBehavior[] behaviors = new FluidBehavior[CAPACITY];
    private final double[] volumes = new double[CAPACITY];
    private final Vec3 flow = Vec3.createVectorHelper(0, 0, 0);
    private int count;
    private boolean burning;
    private FluidBehavior body;
    private boolean burns;
    private int effectTick = Integer.MIN_VALUE;

    /// Credits `volume` of the body to `behavior`.
    public void add(FluidBehavior behavior, double volume, boolean burns) {
        burning |= burns;
        for (int i = 0; i < count; i++) {
            if (behaviors[i] == behavior) {
                volumes[i] += volume;
                return;
            }
        }
        if (count == CAPACITY) return;
        behaviors[count] = behavior;
        volumes[count++] = volume;
    }

    /// The vector a pushing block adds its flow to, until [#clearFlow].
    public Vec3 flow() {
        return flow;
    }

    public void clearFlow() {
        flow.xCoord = flow.yCoord = flow.zCoord = 0;
    }

    /// Ends the water check, electing the body behavior unless vanilla water was found, and clears the volumes and
    /// burning for the next check. As vanilla water is handled before this can, it overrides.
    public void finish(boolean vanillaWater) {
        body = null;
        burns = burning;
        if (!vanillaWater) {
            double most = 0;
            for (int i = 0; i < count; i++) {
                if (volumes[i] > most) {
                    most = volumes[i];
                    body = behaviors[i];
                }
            }
        }
        count = 0;
        burning = false;
    }

    /// The behavior filling the most of the body, or null.
    public FluidBehavior body() {
        return body;
    }

    /// Whether any fluid in the last check burns the entity.
    public boolean burns() {
        return burns;
    }

    /// Whether the effects applied once per tick have yet to run in `tick`. Marks them run.
    public boolean claimEffects(int tick) {
        if (effectTick == tick) return false;
        effectTick = tick;
        return true;
    }
}
