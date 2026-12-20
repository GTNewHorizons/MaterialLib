package com.ruling_0.materiallib.qa;

import net.minecraftforge.fluids.FluidStack;

import com.gtnewhorizons.horizonqa.api.GameTestHelper;
import com.gtnewhorizons.horizonqa.api.annotation.GameTest;
import com.gtnewhorizons.horizonqa.api.annotation.GameTestHolder;
import com.ruling_0.materiallib.Config;
import com.ruling_0.materiallib.MaterialLib;
import com.ruling_0.materiallib.api.Material;
import com.ruling_0.materiallib.api.MaterialLibAPI;
import com.ruling_0.materiallib.api.Shape;
import com.ruling_0.materiallib.api.ShapeRegistry;

/// Fluid lookups on the materials registered by [com.ruling_0.materiallib.examples.ExampleContent]. Skipped unless
/// `registerExamples` is on.
@GameTestHolder(MaterialLib.MODID)
public class FluidLookupGameTests {

    @GameTest(timeoutTicks = 20, batch = "materiallib.fluids")
    public static void findLookupsAreNullForAMissingFluid(GameTestHelper helper) {
        helper.assumeTrue(Config.registerExamples, "registerExamples is off");
        Shape gas = ShapeRegistry.instance()
            .getFluidShapes()
            .stream()
            .filter(shape -> shape.getName().equals("testGas"))
            .findFirst()
            .orElseThrow(IllegalStateException::new);
        Material iron = MaterialLibAPI.getMaterial("TestIron");
        FluidStack found = MaterialLibAPI.findFluidStack(iron, gas, 144);
        helper.assertTrue(
            found != null && found.amount == 144 && found.getFluid() == MaterialLibAPI.getFluid(iron, gas),
            "TestIron's gas resolves");
        helper.assertTrue(
            MaterialLibAPI.findFluidStack(MaterialLibAPI.getMaterial("TestPalette"), gas, 144) == null,
            "TestPalette has no gas");
        helper.assertTrue(MaterialLibAPI.findFluidStack(null, gas, 144) == null, "a null material has no fluid stack");
        helper.assertTrue(MaterialLibAPI.findFluid(iron, gas) == found.getFluid(), "findFluid resolves TestIron's gas");
        helper.assertTrue(
            MaterialLibAPI.findFluid(MaterialLibAPI.getMaterial("TestPalette"), gas) == null,
            "findFluid has no gas for TestPalette");
        helper.assertTrue(MaterialLibAPI.findFluid(null, gas) == null, "a null material has no fluid");
        try {
            MaterialLibAPI.getFluid(MaterialLibAPI.getMaterial("TestPalette"), gas);
            helper.fail("getFluid returned a fluid TestPalette does not generate");
        }
        catch (IllegalArgumentException expected) {}
        helper.succeed();
    }
}
