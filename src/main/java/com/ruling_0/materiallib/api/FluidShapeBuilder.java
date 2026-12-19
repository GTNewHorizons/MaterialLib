package com.ruling_0.materiallib.api;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/// Builds and registers a simple fluid [Shape] backed by a [ShapeFluid]. Obtained from [MaterialLibAPI#newFluidShape]
/// and finished with [#build]. Mods needing custom fluid behavior subclass [ShapeFluid] instead and register through
/// [MaterialLibAPI#registerFluidShape].
///
/// Callbacks added here join those of every other declaration of the name; see [ShapeUnification] for their order.
public final class FluidShapeBuilder extends ShapeBuilder<FluidShapeBuilder> {

    private FluidNamer namer;
    private FluidConfigurer configurer;
    private IconPather iconPather;
    private FluidBlockConfigurer blockConfigurer;
    private final List<FluidContactCallback> contactCallbacks = new ArrayList<>();
    private final List<FluidTickCallback> tickCallbacks = new ArrayList<>();
    private final List<FluidNeighborCallback> neighborCallbacks = new ArrayList<>();

    FluidShapeBuilder(String modid, String name) {
        super(modid, name, "Fluid shape");
    }

    /// Sets the function computing each served material's Forge fluid name, in place of the default
    /// `<shapeName>.<materialName>` lowercased; see [FluidNamer].
    public FluidShapeBuilder fluidName(FluidNamer namer) {
        this.namer = Objects.requireNonNull(namer, "namer must not be null");
        return this;
    }

    /// Sets the callback configuring each newly registered material fluid (temperature, gaseous, luminosity,
    /// density, viscosity, ...); see [FluidConfigurer].
    public FluidShapeBuilder configureFluid(FluidConfigurer configurer) {
        this.configurer = Objects.requireNonNull(configurer, "configurer must not be null");
        return this;
    }

    /// Sets the per-material icon path override, tried ahead of the material's texture set; see [IconPather].
    public FluidShapeBuilder iconPath(IconPather pather) {
        this.iconPather = Objects.requireNonNull(pather, "pather must not be null");
        return this;
    }

    /// As [#iconPath(IconPather)], for a single icon path shared by every served material.
    public FluidShapeBuilder iconPath(String path) {
        Objects.requireNonNull(path, "path must not be null");
        return iconPath((shape, material) -> path);
    }

    /// Sets the [FluidBehavior] of every placeable material's block.
    public FluidShapeBuilder behavior(FluidBehavior behavior) {
        Objects.requireNonNull(behavior, "behavior must not be null");
        return behavior((material, fluid) -> behavior);
    }

    /// Sets the rule choosing the [FluidBehavior] of each placeable material's block, in place of
    /// [FluidBehaviorChooser#DEFAULT].
    public FluidShapeBuilder behavior(FluidBehaviorChooser chooser) {
        return property(StandardProperties.FLUID_BEHAVIOR, Objects.requireNonNull(chooser, "chooser must not be null"));
    }

    /// Sets the callback configuring each created fluid block; see [FluidBlockConfigurer].
    public FluidShapeBuilder configureBlock(FluidBlockConfigurer configurer) {
        this.blockConfigurer = Objects.requireNonNull(configurer, "configurer must not be null");
        return this;
    }

    /// Sets how the shape's placed fluids flow; see [FluidFlow].
    public FluidShapeBuilder flow(FluidFlow flow) {
        return property(StandardProperties.FLUID_FLOW, flow);
    }

    /// Adds a callback that runs while an entity touches the placed block of one of the shape's fluids; see
    /// [ShapeEdit#onFluidContact].
    public FluidShapeBuilder onFluidContact(FluidContactCallback callback) {
        contactCallbacks.add(Objects.requireNonNull(callback, "callback must not be null"));
        return this;
    }

    /// Adds a callback that runs when the placed block of one of the shape's fluids ticks, before the fluid flows; see
    /// [ShapeEdit#onFluidTick].
    public FluidShapeBuilder onFluidTick(FluidTickCallback callback) {
        tickCallbacks.add(Objects.requireNonNull(callback, "callback must not be null"));
        return this;
    }

    /// Adds a callback that runs when a block next to the placed block of one of the shape's fluids changes; see
    /// [ShapeEdit#onFluidNeighborChange].
    public FluidShapeBuilder onFluidNeighborChange(FluidNeighborCallback callback) {
        neighborCallbacks.add(Objects.requireNonNull(callback, "callback must not be null"));
        return this;
    }

    @Override
    ServedShape create() {
        ShapeFluid shape = new ShapeFluid(modid, name, namer, configurer, iconPather, blockConfigurer);
        contactCallbacks.forEach(shape::addContactCallback);
        tickCallbacks.forEach(shape::addTickCallback);
        neighborCallbacks.forEach(shape::addNeighborCallback);
        return shape;
    }
}
