package com.ruling_0.materiallib.api;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

/// Pins how [FlattenedStackSprite] flattens a tinted stack: each part is multiplied by its own tint before it is drawn
/// over the parts below, and a white tint leaves a part as drawn.
class FlattenedStackSpriteTest {

    @Test
    void eachPartTakesItsOwnTintBeforeCompositing() {
        int[] base = { 0xFFFFFFFF, 0xFF808080 };
        int[] layer = { 0x00000000, 0xFFFFFFFF };
        int[] overlay = { 0xFF102030, 0x00000000 };

        int[] flat = FlattenedStackSprite.flatten(List.of(base, layer, overlay),
            new int[] { 0xFF0000, 0x00FF00, 0xFFFFFF });

        assertArrayEquals(new int[] { 0xFF102030, 0xFF00FF00 }, flat);
        assertArrayEquals(new int[] { 0xFFFF0000, 0xFF800000 },
            FlattenedStackSprite.flatten(List.of(base), new int[] { 0xFF0000 }));
    }
}
