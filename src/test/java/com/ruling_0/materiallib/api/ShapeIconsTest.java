package com.ruling_0.materiallib.api;

import static com.ruling_0.materiallib.api.TestIconPaths.NO_LAYERS;
import static com.ruling_0.materiallib.api.TestIconPaths.NO_OVERRIDE;
import static com.ruling_0.materiallib.api.TestIconPaths.OWN_DOMAINS;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import net.minecraft.util.IIcon;

import org.junit.jupiter.api.Test;

/// Pins [ShapeIcons]' placeholder fallbacks, the precedence of its texture sources, the shape of the layer stack it
/// binds, and the color each layer takes. [ShapeIcons#resolvePath] and [ShapeIcons#ShapeIcons(boolean, Predicate)]
/// take an existence predicate, so both run headless.
class ShapeIconsTest {

    private final MaterialRegistry registry = new MaterialRegistry();
    private final RecordingRegister register = new RecordingRegister();
    private final TextureSet setA = TextureSet.of("testmod", "setA");
    private final TextureSet setB = TextureSet.of("testmod", "setB");
    private final TextureSet setC = TextureSet.of("testmod", "setC");

    /// Pins that a material with no [StandardProperties#TEXTURE_SET] binds the placeholder instead of crashing. The
    /// [Material] is declared directly because [MaterialBuilder] rejects a missing texture set.
    @Test
    void materialWithoutTextureSetBindsPlaceholderInsteadOfCrashing() {
        Map<Property<?>, Object> properties = Map.of();
        Material material = TestMaterials.declare(registry, "testmod", "Broken", properties);
        registry.resolve();

        ShapeIcons icons = new ShapeIcons(true, path -> false);
        assertDoesNotThrow(() -> icons.bind(register, new Material[] { material }, List.of("gear"), ignored -> null));

        IIcon placeholder = register.registered.get(ShapeIcons.EMPTY_ICON);
        assertNotNull(placeholder);
        assertSame(placeholder, icons.get(material.getIndex()));
        assertEquals(1, icons.layerCount(material.getIndex()));
        assertSame(placeholder, icons.layer(material.getIndex(), 1));
    }

    /// An empty fallback list is equivalent to no fallback at all: the chain runs out and the material binds the
    /// placeholder.
    @Test
    void anEmptyFallbackListBindsThePlaceholderWithoutCrashing() {
        Map<Property<?>, Object> properties = Map.of(StandardProperties.FALLBACK_TEXTURE_SETS, List.of());
        Material material = TestMaterials.declare(registry, "testmod", "Broken", properties);
        registry.resolve();

        ShapeIcons icons = new ShapeIcons(true, path -> false);
        assertDoesNotThrow(() -> icons.bind(register, new Material[] { material }, "gear"));

        IIcon placeholder = register.registered.get(ShapeIcons.EMPTY_ICON);
        assertNotNull(placeholder);
        assertSame(placeholder, icons.get(material.getIndex()));
    }

    /// An index no material bound reports one layer and resolves to the empty placeholder inside and outside the
    /// stack's bounds.
    @Test
    void unboundIndexFallsBackToPlaceholder() {
        ShapeIcons icons = new ShapeIcons(false, path -> false);
        icons.bind(register, new Material[0], "gear");

        IIcon placeholder = register.registered.get(ShapeIcons.EMPTY_ICON);
        assertNotNull(placeholder);
        assertSame(placeholder, icons.get(7));
        assertEquals(1, icons.layerCount(7));
        assertSame(placeholder, icons.layer(7, 1));
    }

    /// A material's own texture set outranks its fallback sets.
    @Test
    void textureSetBeatsTheFirstFallback() {
        Material material = declareMaterial("testmod", "Testiron", setA, List.of(setB));
        registry.resolve();

        assertEquals(setA.iconPath("gear"), ShapeIcons.resolvePath(material, List.of("gear"), null, NO_OVERRIDE));
    }

    /// Fallback texture sets are tried in list order.
    @Test
    void fallbackSetsAreTriedInOrder() {
        Material material = declareMaterial("testmod", "Testiron", setA, List.of(setB, setC));
        registry.resolve();
        Predicate<String> exceptSetA = NO_OVERRIDE.and(path -> !path.equals(setA.iconPath("gear")));
        Predicate<String> onlySetC = path -> path.equals(setC.iconPath("gear"));

        assertEquals(setB.iconPath("gear"), ShapeIcons.resolvePath(material, List.of("gear"), null, exceptSetA));
        assertEquals(setC.iconPath("gear"), ShapeIcons.resolvePath(material, List.of("gear"), null, onlySetC));
    }

    /// Within one texture source, an earlier candidate name wins.
    @Test
    void earlierCandidateNameWinsWithinASource() {
        Material material = declareMaterial("testmod", "Testiron", setA, List.of());
        registry.resolve();

        assertEquals(setA.iconPath("gear_x"),
            ShapeIcons.resolvePath(material, List.of("gear_x", "gear"), null, NO_OVERRIDE));
    }

    /// Every source of a material outranks every source of another mod's declaration of it.
    @Test
    void ownSourcesBeatAnotherDeclarations() {
        Material owner = declareMaterial("amod", "Testiron", setA, List.of(setB));
        declareMaterial("bmod", "Testiron", setC, List.of());
        registry.resolve();
        Predicate<String> exceptSetA = NO_OVERRIDE.and(path -> !path.equals(setA.iconPath("gear")));

        assertEquals(setB.iconPath("gear"), ShapeIcons.resolvePath(owner, List.of("gear"), null, exceptSetA));
    }

    /// Another declaration that sets no fallback texture sets still offers its own texture set.
    @Test
    void anotherDeclarationWithoutFallbacksStillOffersItsTextureSet() {
        Material owner = declareMaterial("amod", "Testiron", setA, List.of(setB));
        TestMaterials.declare(registry, "bmod", "Testiron", Map.of(StandardProperties.TEXTURE_SET, setC));
        registry.resolve();
        Predicate<String> onlySetC = NO_OVERRIDE.and(path -> path.equals(setC.iconPath("gear")));

        assertEquals(setC.iconPath("gear"), ShapeIcons.resolvePath(owner, List.of("gear"), null, onlySetC));
    }

    /// A per-material icon path outranks the texture-set chain; returning null from it falls through to the chain.
    @Test
    void aPerMaterialPathBeatsTheTextureSetChain() {
        Material material = declareMaterial("testmod", "Testiron", setA, List.of());
        registry.resolve();

        assertEquals("testmod:custom/iron_gear", ShapeIcons.resolvePath(material, List.of("gear"),
            ignored -> "testmod:custom/iron_gear", NO_OVERRIDE));
        assertEquals(setA.iconPath("gear"),
            ShapeIcons.resolvePath(material, List.of("gear"), ignored -> null, NO_OVERRIDE));
    }

    /// Pins the pack-facing override path -- the `materiallib` domain, the override directory, the material's
    /// registry name in its exact case, and the first candidate name -- ahead of a texture set carrying the same
    /// candidates.
    @Test
    void anOverrideBeatsTheTextureSetAtItsPackFacingPath() {
        Material material = declareMaterial("testmod", "Testiron", setA, List.of());
        registry.resolve();

        assertEquals("materiallib:mloverrides/Testiron/gear_x",
            ShapeIcons.resolvePath(material, List.of("gear_x", "gear"), null, path -> true));
    }

    /// A `materiallib` file outranks the file at the same path in its own domain, but not the file of a higher source
    /// in that source's own domain.
    @Test
    void aPreferredDomainFileOutranksOnlyItsOwnSource() {
        Material material = declareMaterial("testmod", "Testiron", setA, List.of(setB));
        registry.resolve();
        String own = setA.iconPath("gear");

        assertEquals("materiallib:materials/setA/gear", ShapeIcons.resolvePath(material, List.of("gear"), null,
            Set.of(own, "materiallib:materials/setA/gear")::contains));
        assertEquals(own, ShapeIcons.resolvePath(material, List.of("gear"), null,
            Set.of(own, "materiallib:materials/setB/gear")::contains));
    }

    /// A pack override in the `materiallib` domain binds as an override and takes its parts from that location.
    @Test
    void aPackOverrideBindsWithItsOwnParts() {
        Material material = declareMaterial("testmod", "Testiron", setA, List.of());
        registry.resolve();
        String override = "materiallib:mloverrides/Testiron/gear";
        Set<String> art = Set.of(override, override + ShapeIcons.OVERLAY_SUFFIX, setA.iconPath("gear"));
        int index = material.getIndex();

        ShapeIcons icons = new ShapeIcons(true, art::contains);
        icons.bind(register, new Material[] { material }, "gear");

        assertTrue(icons.isOverride(index));
        assertEquals(2, icons.layerCount(index));
        assertSame(register.registered.get(override + ShapeIcons.OVERLAY_SUFFIX), icons.layer(index, 1));
    }

    /// A resource-pack override outranks a per-material icon path.
    @Test
    void anOverrideBeatsThePerMaterialPath() {
        Material material = declareMaterial("testmod", "Testiron", setA, List.of());
        registry.resolve();

        assertEquals(ShapeIcons.overridePath(material, "gear"), ShapeIcons.resolvePath(material, List.of("gear"),
            ignored -> "testmod:custom/iron_gear", OWN_DOMAINS));
    }

    /// An override supplies its own `_OVERLAY` layer or none: a missing sibling binds no overlay even when the
    /// texture set the override outranks carries one.
    @Test
    void anOverrideSuppliesItsOwnOverlayOrNone() {
        Material material = declareMaterial("testmod", "Testiron", setA, List.of());
        registry.resolve();
        Material[] materials = { material };
        String override = ShapeIcons.overridePath(material, "gear");
        int index = material.getIndex();

        ShapeIcons withOverlay = new ShapeIcons(true, NO_LAYERS);
        withOverlay.bind(register, materials, "gear");
        int last = withOverlay.layerCount(index) - 1;
        assertTrue(withOverlay.isOverlayLayer(index, last));
        assertSame(register.registered.get(override + ShapeIcons.OVERLAY_SUFFIX), withOverlay.layer(index, last));

        ShapeIcons withoutOverlay = new ShapeIcons(true,
            NO_LAYERS.and(path -> !path.equals(override + ShapeIcons.OVERLAY_SUFFIX)));
        withoutOverlay.bind(register, materials, "gear");
        assertSame(register.registered.get(override), withoutOverlay.get(index));
        assertFalse(withoutOverlay.isOverlayLayer(index, withoutOverlay.layerCount(index) - 1));
    }

    /// Only the override tier marks a material untinted, and re-binding without the pack clears that mark.
    @Test
    void onlyAnOverrideBoundIconIsFlaggedUntinted() {
        Material material = declareMaterial("testmod", "Testiron", setA, List.of());
        registry.resolve();
        Material[] materials = { material };
        boolean[] packLoaded = { true };
        ShapeIcons icons = new ShapeIcons(true, NO_LAYERS.and(path -> packLoaded[0] || NO_OVERRIDE.test(path)));

        icons.bind(register, materials, "gear");
        assertTrue(icons.isOverride(material.getIndex()));

        packLoaded[0] = false;
        icons.bind(register, materials, List.of("gear"), ignored -> "testmod:custom/iron_gear");
        assertFalse(icons.isOverride(material.getIndex()));

        icons.bind(register, materials, "gear");
        assertFalse(icons.isOverride(material.getIndex()));
    }

    /// The numbered layers are probed upward from 1 and stop at the first absent number, so art skipping a number
    /// leaves everything above it out of the stack.
    @Test
    void aGapInTheLayerNumbersEndsTheStack() {
        Material material = declareMaterial("testmod", "Testiron", setA, List.of());
        registry.resolve();
        String base = setA.iconPath("gear");
        Set<String> art = Set.of(base, base + ShapeIcons.LAYER_SUFFIX + 1, base + ShapeIcons.LAYER_SUFFIX + 3);
        int index = material.getIndex();

        ShapeIcons icons = new ShapeIcons(true, art::contains);
        icons.bind(register, new Material[] { material }, "gear");

        assertEquals(2, icons.layerCount(index));
        assertSame(register.registered.get(base), icons.layer(index, 0));
        assertSame(register.registered.get(base + ShapeIcons.LAYER_SUFFIX + 1), icons.layer(index, 1));
        assertFalse(icons.isOverlayLayer(index, 1));
        assertSame(register.registered.get(ShapeIcons.EMPTY_ICON), icons.layer(index, 2));
    }

    /// `_OVERLAY` binds as the stack's last layer.
    @Test
    void anOverlayBindsAsTheStacksLastLayer() {
        Material material = declareMaterial("testmod", "Testiron", setA, List.of());
        registry.resolve();
        String base = setA.iconPath("gear");
        Set<String> art = Set.of(base, base + ShapeIcons.OVERLAY_SUFFIX);
        int index = material.getIndex();

        ShapeIcons icons = new ShapeIcons(true, art::contains);
        icons.bind(register, new Material[] { material }, "gear");

        assertEquals(2, icons.layerCount(index));
        assertSame(register.registered.get(base), icons.get(index));
        assertSame(register.registered.get(base + ShapeIcons.OVERLAY_SUFFIX), icons.layer(index, 1));
        assertTrue(icons.isOverlayLayer(index, 1));
    }

    /// Each part comes from the first source and candidate name carrying it, whichever source won the base: here a
    /// variant base from the texture set takes the plain-named `_TOP` beside it and the layers and variant overlay of
    /// the fallback.
    @Test
    void partsMissingBesideTheBaseComeFromLaterSourcesAndCandidates() {
        Material material = declareMaterial("testmod", "Testiron", setA, List.of(setB));
        registry.resolve();
        String base = setA.iconPath("gear_x");
        String top = setA.iconPath("gear") + ShapeIcons.TOP_SUFFIX;
        String layer = setB.iconPath("gear") + ShapeIcons.LAYER_SUFFIX + 1;
        String overlay = setB.iconPath("gear_x") + ShapeIcons.OVERLAY_SUFFIX;
        Set<String> art = Set.of(base, top, setB.iconPath("gear"), layer, overlay);
        int index = material.getIndex();

        ShapeIcons icons = new ShapeIcons(true, art::contains);
        icons.bind(register, new Material[] { material }, List.of("gear_x", "gear"));

        assertEquals(4, icons.layerCount(index));
        assertSame(register.registered.get(base), icons.layer(index, 0));
        assertSame(register.registered.get(layer), icons.layer(index, 1));
        assertSame(register.registered.get(top), icons.layer(index, 2));
        assertSame(register.registered.get(overlay), icons.layer(index, 3));
        assertTrue(icons.isOverlayLayer(index, 3));
    }

    /// A set without the base still contributes its parts over a fallback's base. The numbered layers come as one
    /// group, so the fallback's `_LAYER2` never stacks on the set's `_LAYER1`, while a part the set lacks still comes
    /// from the fallback.
    @Test
    void aSetWithoutTheBaseDrawsItsPartsOverTheFallbacksBase() {
        Material material = declareMaterial("testmod", "Testiron", setA, List.of(setB));
        registry.resolve();
        String base = setB.iconPath("gear");
        String layer = setA.iconPath("gear") + ShapeIcons.LAYER_SUFFIX + 1;
        String overlay = setA.iconPath("gear") + ShapeIcons.OVERLAY_SUFFIX;
        Set<String> art = Set.of(layer, overlay, base, base + ShapeIcons.LAYER_SUFFIX + 1,
            base + ShapeIcons.LAYER_SUFFIX + 2, base + ShapeIcons.TOP_SUFFIX);
        int index = material.getIndex();

        ShapeIcons icons = new ShapeIcons(true, art::contains);
        icons.bind(register, new Material[] { material }, "gear");

        assertEquals(4, icons.layerCount(index));
        assertSame(register.registered.get(base), icons.layer(index, 0));
        assertSame(register.registered.get(layer), icons.layer(index, 1));
        assertSame(register.registered.get(base + ShapeIcons.TOP_SUFFIX), icons.layer(index, 2));
        assertSame(register.registered.get(overlay), icons.layer(index, 3));
    }

    /// A stack resolves at one location: an override's numbered layers come from the override root, not from the
    /// texture set the override outranks.
    @Test
    void anOverrideStacksLayersComeFromTheOverrideRoot() {
        Material material = declareMaterial("testmod", "Testiron", setA, List.of());
        registry.resolve();
        String override = ShapeIcons.overridePath(material, "gear");
        String base = setA.iconPath("gear");
        Set<String> art = Set.of(override, override + ShapeIcons.LAYER_SUFFIX + 1, base,
            base + ShapeIcons.LAYER_SUFFIX + 1, base + ShapeIcons.LAYER_SUFFIX + 2);
        int index = material.getIndex();

        ShapeIcons icons = new ShapeIcons(true, art::contains);
        icons.bind(register, new Material[] { material }, "gear");

        assertTrue(icons.isOverride(index));
        assertEquals(2, icons.layerCount(index));
        assertSame(register.registered.get(override), icons.layer(index, 0));
        assertSame(register.registered.get(override + ShapeIcons.LAYER_SUFFIX + 1), icons.layer(index, 1));
    }

    /// Without an override base, an override part outranks the texture set's and draws untinted over the set's
    /// tinted base and layers.
    @Test
    void anOverrideTopDrawsUntintedOverTheTextureSetsStack() {
        Map<Property<?>, Object> properties = Map.of(StandardProperties.TEXTURE_SET, setA,
            StandardProperties.TINT, 0xFFFFCC00, StandardProperties.LAYER_TINTS, List.of(0xFF00FF00, 0xFF0000FF));
        Material material = TestMaterials.declare(registry, "testmod", "Testlayered", properties);
        registry.resolve();
        String base = setA.iconPath("gear");
        String top = ShapeIcons.overridePath(material, "gear") + ShapeIcons.TOP_SUFFIX;
        Set<String> art = Set.of(base, base + ShapeIcons.LAYER_SUFFIX + 1, base + ShapeIcons.TOP_SUFFIX, top);
        int index = material.getIndex();

        ShapeIcons icons = new ShapeIcons(true, art::contains);
        icons.bind(register, new Material[] { material }, "gear");

        assertFalse(icons.isOverride(index));
        assertEquals(3, icons.layerCount(index));
        assertSame(register.registered.get(top), icons.layer(index, 2));
        assertFalse(icons.takesBaseTint(index, 2));
        assertEquals(0xFFFFCC00, icons.layerColor(material, 0));
        assertEquals(0xFF00FF00, icons.layerColor(material, 1));
        assertEquals(0xFFFFFFFF, icons.layerColor(material, 2));
    }

    /// The stack binds base, numbered layers, `_TOP`, then `_OVERLAY`. Layer 0 and `_TOP` take
    /// [StandardProperties#TINT], a numbered layer takes its coded [StandardProperties#LAYER_TINTS] element, and the
    /// trailing `_OVERLAY` draws untinted even where the list codes an element at its index.
    @Test
    void stackLayersBindInOrderAndReportTheirTints() {
        Map<Property<?>, Object> properties = Map.of(StandardProperties.TEXTURE_SET, setA,
            StandardProperties.TINT, 0xFFFFCC00, StandardProperties.LAYER_TINTS,
            List.of(0xFF00FF00, 0xFF0000FF, 0xFFFF0000));
        Material material = TestMaterials.declare(registry, "testmod", "Testlayered", properties);
        registry.resolve();
        String base = setA.iconPath("gear");
        String top = base + ShapeIcons.TOP_SUFFIX;
        Set<String> art = Set.of(base, base + ShapeIcons.LAYER_SUFFIX + 1, top, base + ShapeIcons.OVERLAY_SUFFIX);
        int index = material.getIndex();

        ShapeIcons icons = new ShapeIcons(true, art::contains);
        icons.bind(register, new Material[] { material }, "gear");

        assertEquals(4, icons.layerCount(index));
        assertSame(register.registered.get(top), icons.layer(index, 2));
        assertTrue(icons.isOverlayLayer(index, 3));
        assertEquals(0xFFFFCC00, icons.layerColor(material, 0));
        assertEquals(0xFF00FF00, icons.layerColor(material, 1));
        assertEquals(0xFFFFCC00, icons.layerColor(material, 2));
        assertEquals(0xFFFFFFFF, icons.layerColor(material, 3));
    }

    private Material declareMaterial(String modid, String name, TextureSet textureSet, List<TextureSet> fallbacks) {
        return TestMaterials.declare(registry, modid, name, Map.of(StandardProperties.TEXTURE_SET, textureSet,
            StandardProperties.FALLBACK_TEXTURE_SETS, fallbacks));
    }
}
