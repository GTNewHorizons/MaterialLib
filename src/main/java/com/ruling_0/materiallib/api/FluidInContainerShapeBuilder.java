package com.ruling_0.materiallib.api;

import java.util.Objects;

import net.minecraft.item.ItemStack;

import net.minecraftforge.fluids.FluidContainerRegistry;

/// Builds and registers a simple fluid-in-container [Shape] backed by a [ShapeFluidInContainer]. Obtained from
/// [MaterialLibAPI#newFluidInContainerShape] and finished with [#build]. Mods needing custom behavior subclass
/// [ShapeFluidInContainer] instead and register through [MaterialLibAPI#registerFluidInContainerShape].
///
/// Callbacks added here join those of every other declaration of the name; see [ShapeUnification] for their order.
public final class FluidInContainerShapeBuilder extends ShapeBuilder<FluidInContainerShapeBuilder> {

    private Shape fluidShape;
    private EmptyContainer emptyContainer;
    private int volume = FluidContainerRegistry.BUCKET_VOLUME;
    private String[] oreDicts;
    private String emptyIconPath;
    private final ItemCallbacks callbacks = new ItemCallbacks();

    FluidInContainerShapeBuilder(String modid, String name) {
        super(modid, name, "Fluid container shape");
    }

    /// Sets the fluid this container holds; required. Pass the shape returned by [MaterialLibAPI#newFluidShape].
    public FluidInContainerShapeBuilder fluid(Shape fluidShape) {
        this.fluidShape = Objects.requireNonNull(fluidShape, "fluidShape must not be null");
        return this;
    }

    /// Sets the item returned when the fluid is drained from the container, e.g. an empty bucket. Omit for a
    /// container consumed on drain.
    public FluidInContainerShapeBuilder emptyContainer(ItemStack emptyContainer) {
        this.emptyContainer = new EmptyContainer.Eager(
            Objects.requireNonNull(emptyContainer, "emptyContainer must not be null"));
        return this;
    }

    /// As [#emptyContainer(ItemStack)], but draining to an empty container item registered through
    /// [MaterialLibAPI#registerEmptyContainer(String, String, String)], for an item that does not exist yet during
    /// registration.
    public FluidInContainerShapeBuilder emptyContainer(EmptyContainerHandle emptyContainer) {
        this.emptyContainer = new EmptyContainer.Registered(
            Objects.requireNonNull(emptyContainer, "emptyContainer must not be null"));
        return this;
    }

    /// Sets the fluid volume one container holds, in millibuckets. Defaults to one bucket
    /// ([FluidContainerRegistry#BUCKET_VOLUME]).
    public FluidInContainerShapeBuilder volume(int millibuckets) {
        this.volume = millibuckets;
        return this;
    }

    /// Sets the oredict prefixes; the material name is appended to each. Defaults to the shape name. At least one.
    public FluidInContainerShapeBuilder oreDict(String... prefixes) {
        this.oreDicts = prefixes;
        return this;
    }

    /// Sets the untinted base icon path drawn under the fluid fill (e.g. `"gregtech:items/cell_base"`), in place of
    /// this shape's default; see [ShapeFluidInContainer].
    public FluidInContainerShapeBuilder emptyIcon(String path) {
        this.emptyIconPath = Objects.requireNonNull(path, "path must not be null");
        return this;
    }

    /// Makes the container place and pick up its fluid; see [ShapeFluidInContainer].
    public FluidInContainerShapeBuilder placesFluid() {
        return property(StandardProperties.PLACES_FLUID, true);
    }

    /// As [ItemShapeBuilder#tooltip].
    public FluidInContainerShapeBuilder tooltip(ShapeTooltipCallback callback) {
        callbacks.addTooltip(callback);
        return this;
    }

    /// Adds a callback that runs when a player uses one of the shape's containers on a block; see
    /// [ShapeEdit#onItemUse].
    public FluidInContainerShapeBuilder onItemUse(ItemUseCallback callback) {
        callbacks.addUse(callback);
        return this;
    }

    /// Adds a callback that runs every tick while one of the shape's containers lies dropped in the world; see
    /// [ShapeEdit#onEntityItemUpdate].
    public FluidInContainerShapeBuilder onEntityItemUpdate(EntityItemCallback callback) {
        callbacks.addEntityItem(callback);
        return this;
    }

    @Override
    void validate() {
        if (fluidShape == null) {
            throw new IllegalStateException(label() + " needs a fluid; call fluid(...) before build()");
        }
    }

    @Override
    ServedShape create() {
        ShapeFluidInContainer shape = new ShapeFluidInContainer(modid, name, fluidShape, emptyContainer, volume,
            emptyIconPath, prefixesOrName(oreDicts));
        callbacks.attachTo(shape);
        return shape;
    }
}
