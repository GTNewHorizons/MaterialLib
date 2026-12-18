package com.ruling_0.materiallib.api;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/// Item callbacks collected by a shape builder and attached to the built [ShapeItem].
final class ItemCallbacks {

    private final List<ShapeTooltipCallback> tooltipCallbacks = new ArrayList<>();
    private final List<ItemUseCallback> useCallbacks = new ArrayList<>();
    private final List<EntityItemCallback> entityItemCallbacks = new ArrayList<>();

    void addTooltip(ShapeTooltipCallback callback) {
        tooltipCallbacks.add(Objects.requireNonNull(callback, "callback must not be null"));
    }

    void addUse(ItemUseCallback callback) {
        useCallbacks.add(Objects.requireNonNull(callback, "callback must not be null"));
    }

    void addEntityItem(EntityItemCallback callback) {
        entityItemCallbacks.add(Objects.requireNonNull(callback, "callback must not be null"));
    }

    /// Attaches every collected callback to `shape`, in the order added.
    void attachTo(ShapeItem shape) {
        tooltipCallbacks.forEach(shape::addTooltipCallback);
        useCallbacks.forEach(shape::addUseCallback);
        entityItemCallbacks.forEach(shape::addEntityItemCallback);
    }
}
