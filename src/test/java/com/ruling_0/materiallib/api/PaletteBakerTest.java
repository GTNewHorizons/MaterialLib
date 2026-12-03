package com.ruling_0.materiallib.api;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/// Pins the recoloring [PaletteBaker] performs: art and key pixels matching by exact RGB, the last entry taking every
/// unlisted color, which alpha a baked pixel keeps, how palette rows are read, and the blend that flattens layers.
class PaletteBakerTest {

    private static final int RED = 0xFFAA0000;
    private static final int GREEN = 0xFF00BB00;
    private static final int BLUE = 0xFF0000CC;

    /// A two-column palette png's pixels, one {key, color} pair per row.
    private static PaletteBaker.Palette palette(int[]... rows) {
        int[] argb = new int[rows.length * 2];
        for (int row = 0; row < rows.length; row++) {
            argb[row * 2] = rows[row][0];
            argb[row * 2 + 1] = rows[row][1];
        }
        return PaletteBaker.palette(argb, 2, rows.length);
    }

    /// Each pixel takes the color of the row keying its color, and a color that no row keys takes the last entry.
    @Test
    void pixelsTakeTheColorOfTheirKeyRowAndUnlistedColorsTheLastEntry() {
        int[] art = { 0xFFFFFFFF, 0xFF808080, 0xFF202020, 0xFF7F7F7F };
        PaletteBaker.Palette palette = palette(new int[] { 0xFF202020, RED }, new int[] { 0xFFFFFFFF, GREEN },
            new int[] { 0xFF808080, BLUE });

        assertArrayEquals(new int[] { GREEN, BLUE, RED, BLUE }, PaletteBaker.bake(art, palette));
    }

    /// Art and key pixels match by exact RGB, so a channel off by a unit, or another hue of the same brightness, falls
    /// to the last entry.
    @Test
    void pixelsMatchByExactRgb() {
        int[] art = { 0xFF919191, 0xFF919190, 0xFF0000FF };
        PaletteBaker.Palette palette = palette(new int[] { 0xFF919191, RED }, new int[] { 0xFFFF0000, GREEN },
            new int[] { 0xFF000000, BLUE });

        assertArrayEquals(new int[] { RED, BLUE, BLUE }, PaletteBaker.bake(art, palette));
    }

    /// The palette decides color and the art decides alpha, so partially transparent art bakes just as transparent
    /// and a fully transparent pixel stays clear. A key pixel's alpha takes no part in matching.
    @Test
    void matchingIgnoresAlphaAndThePixelKeepsTheArtAlpha() {
        int[] art = { 0x80FFFFFF, 0x00FFFFFF };
        PaletteBaker.Palette palette = palette(new int[] { 0x40FFFFFF, 0x11AA0000 }, new int[] { 0xFF000000, GREEN });

        assertArrayEquals(new int[] { 0x80AA0000, 0 }, PaletteBaker.bake(art, palette));
    }

    /// The first row wins a repeated key, a transparent key pixel matches nothing but can still be the default, and
    /// trailing rows with a transparent color are not entries.
    @Test
    void paletteRowsReadTopToBottom() {
        PaletteBaker.Palette palette = palette(new int[] { 0xFFFFFFFF, RED }, new int[] { 0xFFFFFFFF, GREEN },
            new int[] { 0x00202020, BLUE }, new int[] { 0xFF808080, 0 });

        assertEquals(RED & 0xFFFFFF, palette.color(0xFFFFFF));
        assertFalse(palette.indexes(0x202020));
        assertEquals(BLUE & 0xFFFFFF, palette.color(0x808080));
    }

    /// A png without both columns, or whose color column is empty, has no palette and leaves its material tinted.
    @Test
    void aPngNarrowerThanTwoColumnsOrWithoutEntriesHasNoPalette() {
        assertNull(PaletteBaker.palette(new int[] { 0xFFFFFFFF, 0xFF000000 }, 1, 2));
        assertNull(PaletteBaker.palette(new int[] { 0xFFFFFFFF, 0, 0xFF000000, 0 }, 2, 2));
    }

    /// Layers flatten in the order they are drawn: a later opaque pixel replaces what is under it, a clear one
    /// leaves it alone.
    @Test
    void layersCompositeInDrawOrder() {
        int[] flattened = { BLUE, BLUE, BLUE };

        PaletteBaker.compositeOver(flattened, new int[] { GREEN, GREEN, 0 });
        PaletteBaker.compositeOver(flattened, new int[] { RED, 0, 0 });

        assertArrayEquals(new int[] { RED, GREEN, BLUE }, flattened);
    }

    /// A partially transparent layer mixes with what is under it, and over a partially transparent destination the
    /// flattened pixel ends up more opaque than either.
    @Test
    void aPartiallyTransparentLayerBlendsIntoWhatIsBeneathIt() {
        int[] flattened = { 0xFF0000FF, 0x80FF0000 };

        PaletteBaker.compositeOver(flattened, new int[] { 0x80FF0000, 0x800000FF });

        assertArrayEquals(new int[] { 0xFF80007F, 0xC05500AA }, flattened);
    }
}
