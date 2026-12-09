package com.ruling_0.materiallib.api;

import java.util.List;

import net.minecraft.item.ItemStack;

/// A callback that adds tooltip lines to an item [Shape]'s stacks, attached through [ItemShapeBuilder#tooltip].
@FunctionalInterface
public interface ShapeTooltipCallback {

    /// Appends lines for `stack`, an item of `material`, to `lines`.
    void addLines(ItemStack stack, Material material, List<String> lines);
}
