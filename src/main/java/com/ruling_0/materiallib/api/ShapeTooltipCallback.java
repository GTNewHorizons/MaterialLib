package com.ruling_0.materiallib.api;

import java.util.List;

import net.minecraft.item.ItemStack;

/// A callback that adds tooltip lines to an item [Shape]'s stacks, attached through [ItemShapeBuilder#tooltip] or
/// [FluidInContainerShapeBuilder#tooltip].
@FunctionalInterface
public interface ShapeTooltipCallback {

    /// Appends lines for `stack`, an item of `material`, to `lines`. `material` is never null: callbacks run only for
    /// a stack whose material is live.
    void addLines(ItemStack stack, Material material, List<String> lines);
}
