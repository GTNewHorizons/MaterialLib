package com.ruling_0.materiallib.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

import net.minecraftforge.fluids.Fluid;

import org.junit.jupiter.api.Test;

class ShapeFluidTest {

    private final MaterialRegistry registry = new MaterialRegistry();
    private final TextureSet texture = TextureSet.of("examplemod", "shiny");

    @Test
    void aFluidBlockIsNamedAfterItsFluidName() {
        Material iron = registry.newMaterial("examplemod", "TestIron", texture).build();
        ShapeFluid molten = new ShapeFluid("examplemod", "molten",
            (shape, material) -> "legacy." + material.getName().toLowerCase(Locale.ENGLISH), null);

        assertEquals("fluid.legacy.testiron", molten.blockName(iron));
    }

    @Test
    void aBlockKindChooserReplacesTheDefaultRule() {
        Material iron = registry.newMaterial("examplemod", "TestIron", texture).build();
        registry.resolve();
        Fluid hot = new Fluid("molten.testiron").setTemperature(1800);
        Fluid gas = new Fluid("vapor.testiron").setGaseous(true);
        ShapeFluid molten = new ShapeFluid("examplemod", "molten");
        ShapeFluid tame = new ShapeFluid("examplemod", "molten", null, null, null,
            (material, fluid) -> FluidBlockKind.WATER, null);

        assertEquals(FluidBlockKind.LAVA, molten.blockKind(iron, hot));
        assertEquals(FluidBlockKind.GAS, molten.blockKind(iron, gas));
        assertEquals(FluidBlockKind.WATER, tame.blockKind(iron, hot));
    }

    @Test
    void fluidNameIsShapeAndMaterialLowercasedByDefault() {
        Material iron = registry.newMaterial("examplemod", "TestIron", texture).build();
        ShapeFluid molten = new ShapeFluid("examplemod", "molten");

        assertEquals("molten.testiron", molten.fluidName(iron));
    }

    @Test
    void aCustomNamerOverridesTheDefaultName() {
        Material iron = registry.newMaterial("examplemod", "TestIron", texture).build();
        FluidNamer namer = (shape, material) -> "legacy." + material.getName().toLowerCase(Locale.ENGLISH);
        ShapeFluid molten = new ShapeFluid("examplemod", "molten", namer, null);

        assertEquals("legacy.testiron", molten.fluidName(iron));
    }

    /// Declares the [Material] directly -- [MaterialBuilder] rejects a missing [StandardProperties#TEXTURE_SET] --
    /// to pin that a fluid resolving no icon registers the placeholder.
    @Test
    void aMaterialWithNoTextureSetResolvesThePlaceholderIconPath() {
        Map<Property<?>, Object> properties = Map.of();
        Material broken = TestMaterials.declare(registry, "examplemod", "Broken", properties);
        registry.resolve();
        ShapeFluid molten = new ShapeFluid("examplemod", "molten");

        assertEquals(ShapeIcons.EMPTY_ICON, molten.resolveIconPath(broken, path -> false));
    }

    /// Only an override-bound fluid icon is marked untinted, and a re-resolve without the pack clears that mark.
    @Test
    void onlyAnOverrideBoundFluidIconIsFlaggedUntinted() {
        Material iron = registry.newMaterial("examplemod", "TestIron", texture)
            .build();
        registry.resolve();
        ShapeFluid molten = new ShapeFluid("examplemod", "molten");

        molten.resolveIconPath(iron, path -> true);
        assertTrue(molten.hasOverrideIcon(iron));

        molten.resolveIconPath(iron, path -> false);
        assertFalse(molten.hasOverrideIcon(iron));
    }

    @Test
    void aShippedOverrideIsFlaggedUntintedWithoutResolvingIcons() {
        Material iron = registry.newMaterial("examplemod", "TestIron", texture)
            .build();
        registry.resolve();
        ShapeFluid molten = new ShapeFluid("examplemod", "molten");

        molten.noteShippedOverride(iron, path -> path.equals("examplemod:mloverrides/TestIron/molten"));
        assertTrue(molten.hasOverrideIcon(iron));
    }

    @Test
    void namerDivergenceIsDetectedPerServedMaterial() {
        Material iron = registry.newMaterial("examplemod", "TestIron", texture).build();
        ShapeFluid canonical = new ShapeFluid("examplemod", "molten");
        canonical.bindServedMaterials(new Material[] { iron });
        ShapeFluid candidate = new ShapeFluid("othermod", "molten",
            (shape, material) -> "legacy." + material.getName()
                .toLowerCase(Locale.ENGLISH),
            null);

        assertSame(iron, canonical.firstNameDivergence(candidate));
    }

    @Test
    void agreeingNamersReportNoDivergence() {
        Material iron = registry.newMaterial("examplemod", "TestIron", texture).build();
        ShapeFluid canonical = new ShapeFluid("examplemod", "molten");
        canonical.bindServedMaterials(new Material[] { iron });
        ShapeFluid candidate = new ShapeFluid("othermod", "molten");

        assertNull(canonical.firstNameDivergence(candidate));
    }

    @Test
    void fluidCallbacksRunInAttachOrderUntilOneActs() {
        Material iron = registry.newMaterial("examplemod", "TestIron", texture).build();
        ShapeFluid molten = new ShapeFluid("examplemod", "molten");
        List<String> ran = new ArrayList<>();
        molten.addTickCallback((material, world, x, y, z, random) -> ran.add("first") && false);
        molten.addTickCallback((material, world, x, y, z, random) -> ran.add("second"));
        molten.addTickCallback((material, world, x, y, z, random) -> ran.add("third"));

        assertTrue(molten.runTickCallbacks(iron, null, 0, 64, 0, new Random()));
        assertEquals(List.of("first", "second"), ran);
    }
}
