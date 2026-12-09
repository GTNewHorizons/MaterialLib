package com.ruling_0.materiallib.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import org.junit.jupiter.api.Test;

class ItemShapeBuilderTest {

    private final Item containerItem = new Item();

    @Test
    void callbacksAppendAfterExistingLinesInAttachOrder() {
        ShapeItem item = new ShapeItem("amod", "nanite", "nanite");
        item.addTooltipCallback((stack, material, lines) -> lines.add("first " + material.getName()));
        item.addTooltipCallback((stack, material, lines) -> lines.add("second"));
        List<String> lines = new ArrayList<>(List.of("Iron Nanites"));

        item.appendCallbackLines(new ItemStack(item, 1, 0), testMaterial("Iron"), lines);

        assertEquals(List.of("Iron Nanites", "first Iron", "second"), lines);
    }

    @Test
    void callbacksSkipAStackWithNoLiveMaterial() {
        ShapeItem item = new ShapeItem("amod", "nanite", "nanite");
        item.addTooltipCallback((stack, material, lines) -> fail("ran without a material"));
        List<String> lines = new ArrayList<>();

        item.appendCallbackLines(new ItemStack(item, 1, 0), null, lines);

        assertTrue(lines.isEmpty());
    }

    @Test
    void maxStackSizeLimitsStacksAndRejectsOutOfRangeSizes() {
        ShapeItem item = (ShapeItem) newItemShape("electrode").maxStackSize(1).create();

        assertEquals(1, item.getItemStackLimit(new ItemStack(item)));
        assertThrows(IllegalArgumentException.class, () -> newItemShape("x").maxStackSize(0));
        assertThrows(IllegalArgumentException.class, () -> newItemShape("x").maxStackSize(65));
    }

    @Test
    void aContainerItemIsLeftBehindAndDrawsItsBaseUnderTheLayers() {
        ShapeItem item = (ShapeItem) newItemShape("cellSolid").containerItem(boundHandle(), "amod:materials/cell_base")
            .create();

        assertTrue(item.hasContainerItem(new ItemStack(item)));
        assertSame(containerItem, item.getContainerItem(new ItemStack(item)).getItem());
        assertEquals(new ShapeItem("amod", "plain", "plain").getRenderPasses(0) + 1, item.getRenderPasses(0));
    }

    private static ItemShapeBuilder newItemShape(String name) {
        return new ItemShapeBuilder("amod", name);
    }

    private EmptyContainerHandle boundHandle() {
        EmptyContainerHandle handle = new EmptyContainers().register("amod", "cellEmpty", null);
        handle.bind(containerItem);
        return handle;
    }

    private static Material testMaterial(String name) {
        MaterialRegistry registry = new MaterialRegistry();
        Material material = registry.newMaterial("amod", name, TextureSet.of("amod", "shiny")).build();
        registry.resolve();
        return material;
    }
}
