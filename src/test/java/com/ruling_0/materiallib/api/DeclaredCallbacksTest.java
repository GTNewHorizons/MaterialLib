package com.ruling_0.materiallib.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Random;

import net.minecraft.item.ItemStack;

import org.junit.jupiter.api.Test;

/// Pins how unification combines the callbacks declared on every candidate of a shape name: the owner's run first,
/// then each merged-away declaration's in modid order.
class DeclaredCallbacksTest {

    private final ShapeUnification unification = new ShapeUnification();
    private final Material iron = TestMaterials.resolved("amod", "Iron");

    @Test
    void aLosingFluidDeclarationsCallbacksRunAfterTheOwnersInModidOrder() {
        List<String> ran = new ArrayList<>();
        ShapeFluid owner = fluid("amod", ran);
        fluid("cmod", ran);
        fluid("bmod", ran);
        resolve();

        assertFalse(owner.runTickCallbacks(iron, null, 0, 64, 0, new Random()));
        assertEquals(List.of("amod", "bmod", "cmod"), ran);
    }

    @Test
    void aLosingItemDeclarationsTooltipLinesFollowTheOwners() {
        ShapeItem owner = item("amod");
        item("bmod");
        resolve();
        List<String> lines = new ArrayList<>();

        owner.appendCallbackLines(new ItemStack(owner, 1, 0), iron, lines);

        assertEquals(List.of("amod", "bmod"), lines);
    }

    private ShapeFluid fluid(String modid, List<String> ran) {
        ShapeFluid fluid = new ShapeFluid(modid, "molten");
        fluid.addTickCallback((material, world, x, y, z, random) -> ran.add(modid) && false);
        unification.register(fluid);
        return fluid;
    }

    private ShapeItem item(String modid) {
        ShapeItem item = new ShapeItem(modid, "gear", "gear");
        item.addTooltipCallback((stack, material, lines) -> lines.add(modid));
        unification.register(item);
        return item;
    }

    private void resolve() {
        unification.resolve(new LinkedHashMap<>());
        unification.mergeDeclarations();
    }
}
