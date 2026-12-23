package com.ruling_0.materiallib.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/// Headless coverage for when [ShapeBlock] builds stacks, and how it reports a composite to the world and item
/// renderers: its render passes and block-level colors. The tinted branch a plain block takes resolves a material
/// through the process-wide [MaterialRegistry#instance], which throws on lookup before the registry resolves. The
/// compositing itself needs a live client.
class ShapeBlockTest {

    private final ShapeBlock withBaseTexture = new ShapeBlock(
        "testmod",
        "ore_stone",
        new String[] { "ore" },
        "ore",
        "stone",
        "minecraft:stone",
        BlockBehavior.NONE,
        null);

    @Test
    void aCompositeRendersInBothPassesAndItsBaseTextureReportsWhite() {
        withBaseTexture.setRenderType(ShapeBlockRenderingHandler.RENDER_ID);

        assertEquals(1, withBaseTexture.getRenderBlockPass());
        assertTrue(withBaseTexture.canRenderInPass(0));
        assertTrue(withBaseTexture.canRenderInPass(1));
        assertEquals(0xFFFFFF, withBaseTexture.getRenderColor(0));
        assertEquals(0xFFFFFF, withBaseTexture.getRenderColor(999));
    }

    @Test
    void aBlockOnAnotherRendererIsNotAComposite() {
        withBaseTexture.setRenderType(ShapeBlockRenderingHandler.RENDER_ID + 1);

        assertEquals(0, withBaseTexture.getRenderBlockPass());
        assertTrue(withBaseTexture.canRenderInPass(0));
        assertFalse(withBaseTexture.canRenderInPass(1));
    }

    @Test
    void anUnregisteredBlockBuildsNoStack() {
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> withBaseTexture.getStack(null, 1));

        assertTrue(e.getMessage().contains("testmod:ore_stone"));
        assertTrue(e.getMessage().contains("registerShapeWithGame"));
    }
}
