package com.ruling_0.materiallib.examples;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;

import com.ruling_0.materiallib.MaterialLib;
import com.ruling_0.materiallib.api.EmptyContainerHandle;
import com.ruling_0.materiallib.api.Family;
import com.ruling_0.materiallib.api.FluidBehavior;
import com.ruling_0.materiallib.api.FluidBehaviorChooser;
import com.ruling_0.materiallib.api.MaterialLibAPI;
import com.ruling_0.materiallib.api.MaterialRegistrationEvent;
import com.ruling_0.materiallib.api.Shape;
import com.ruling_0.materiallib.api.StandardProperties;
import com.ruling_0.materiallib.api.TextureSet;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.registry.GameRegistry;

/// A demonstration of the MaterialLib API, registered when the `registerExamples` config option is enabled. It
/// registers three materials, each of the four shape types, a family, and a shape consumer through a
/// [MaterialRegistrationEvent] handler. A dependent mod registers the same way, except it subscribes its handler
/// during construction as described in the event doc. This handler subscribes in preInit, once the config is read.
///
/// The materials are TestIron and TestGold, which both tint a base texture, and TestPalette, which bakes the same art
/// through its palette png instead. The testFrame block shape reaches all three materials through the Test family; the
/// testGear item shape, ingot and block shapes, test fluid shape, testBucket fluid-in-container shape, and testOre
/// block shape are generated on the materials directly. testOre demonstrates block shape variants: a stone and a
/// cobblestone variant, each with its own untinted vanilla base texture under the tinted material icon. testOre and the
/// fluid shapes override their icon paths, and testBucket its untinted base icon. A consumer on testGear adds a
/// shapeless recipe per material crafting its ingot into its gear, and lang overrides on TestGold show per-pair display
/// names. TestGold is emissive and testOre sets emissive layers, so TestGold's testOre icon glows. TestIron and
/// TestGold also generate the testGas fluid shape and its testCanister container, and their fluids are placeable.
/// TestGold's fluids show the fluid callbacks and chosen behaviors: its test fluid is molten, and its testGas is water.
///
/// The materials and their art use the `matlibexamples` domain, keeping the `materiallib` domain free for resource
/// packs (see [TextureSet]). TestPalette colors the test art through `palettes/TestPalette.png`. Its ingot2, whose
/// `_OVERLAY` animates on its own timeline, shows a stack drawn in passes. Every other TestPalette shape is flattened
/// into one sprite, and its fluid still tints from TINT.
public final class ExampleContent {

    /// The modid of the example materials and the domain of their art.
    static final String DOMAIN = "matlibexamples";

    /// The base texture testOre's `stone` variant draws under its tinted material icon. Must name a texture the
    /// 1.7.10 vanilla jar ships, with no `blocks/` segment (that folder is implicit in block icon identifiers).
    static final String TEST_ORE_STONE_BASE_TEXTURE = "minecraft:stone";

    /// As [#TEST_ORE_STONE_BASE_TEXTURE], for testOre's `cobblestone` variant.
    static final String TEST_ORE_COBBLESTONE_BASE_TEXTURE = "minecraft:cobblestone";

    @SubscribeEvent
    public void onMaterialRegistration(MaterialRegistrationEvent event) {
        register();
    }

    private static void register() {
        TextureSet test = TextureSet.of(DOMAIN, "test");

        Shape testGear = MaterialLibAPI.newItemShape(MaterialLib.MODID, "testGear")
            .localizationFormatKey("format.materiallib.testGear")
            .oreDict("gear", "cog")
            .build();

        Shape ingot = MaterialLibAPI.newItemShape(MaterialLib.MODID, "ingot").build();
        Shape ingot2 = MaterialLibAPI.newItemShape(MaterialLib.MODID, "ingot2")
            .localizationFormatKey("format.materiallib.ingot2")
            .build();

        Shape block = MaterialLibAPI.newBlockShape(MaterialLib.MODID, "block").build();

        Shape testFrame = MaterialLibAPI.newBlockShape(MaterialLib.MODID, "testFrame")
            .localizationFormatKey("format.materiallib.testFrame")
            .oreDict("frameGt")
            .harvestTool("wrench")
            .build();

        Shape testOre = MaterialLibAPI.newBlockShape(MaterialLib.MODID, "testOre")
            .localizationFormatKey("format.materiallib.testOre")
            .oreDict("ore")
            .variants("stone", "cobblestone").variantBase("stone", TEST_ORE_STONE_BASE_TEXTURE)
            .variantBase("cobblestone", TEST_ORE_COBBLESTONE_BASE_TEXTURE)
            .iconPath((shape, material) -> "TestGold".equals(material.getName()) ? "minecraft:gold_block" : null)
            .property(StandardProperties.EMISSIVE_LAYERS, true)
            .build();

        Shape testFluid = MaterialLibAPI.newFluidShape(MaterialLib.MODID, "test")
            .localizationFormatKey("format.materiallib.test")
            .configureFluid((material, fluid) -> fluid.setDensity(2000))
            .behavior((material, fluid) -> "TestGold".equals(material.getName()) ? FluidBehavior.MOLTEN :
                FluidBehaviorChooser.DEFAULT.choose(material, fluid))
            .onFluidContact((material, world, x, y, z, entity) -> {
                if (!"TestGold".equals(material.getName())) return false;
                entity.attackEntityFrom(DamageSource.inFire, 1.0F);
                return true;
            })
            .iconPath("minecraft:water_still").build();

        Shape testBucket = MaterialLibAPI.newFluidInContainerShape(MaterialLib.MODID, "testBucket")
            .localizationFormatKey("format.materiallib.testBucket")
            .oreDict("bucket")
            .fluid(testFluid)
            .emptyContainer(new ItemStack(Items.bucket)).emptyIcon("minecraft:bucket_empty")
            .placesFluid()
            .build();

        Shape testGas = MaterialLibAPI.newFluidShape(MaterialLib.MODID, "testGas")
            .localizationFormatKey("format.materiallib.testGas")
            .configureFluid((material, fluid) -> fluid.setGaseous(true).setDensity(-1000))
            .behavior((material, fluid) -> "TestGold".equals(material.getName()) ? FluidBehavior.WATER :
                FluidBehaviorChooser.DEFAULT.choose(material, fluid))
            .onFluidTick((material, world, x, y, z, random) -> {
                boolean gilds = "TestGold".equals(material.getName()) &&
                    world.getBlock(x, y - 1, z) == Blocks.iron_block;
                if (gilds) world.setBlock(x, y - 1, z, Blocks.gold_block);
                return gilds;
            })
            .iconPath("minecraft:water_still").build();

        EmptyContainerHandle testCanisterEmpty = MaterialLibAPI
            .registerEmptyContainer(MaterialLib.MODID, "testCanisterEmpty", "minecraft:bucket_empty");
        Shape testCanister = MaterialLibAPI.newFluidInContainerShape(MaterialLib.MODID, "testCanister")
            .localizationFormatKey("format.materiallib.testCanister")
            .fluid(testGas)
            .emptyContainer(testCanisterEmpty).emptyIcon("minecraft:bucket_empty")
            .placesFluid()
            .build();

        Family testFamily = MaterialLibAPI.newFamily(MaterialLib.MODID, "Test").generateShape(testFrame).build();

        MaterialLibAPI.newMaterial(DOMAIN, "TestIron", test)
            .addToFamily(testFamily)
            .generateShapes(testGear, ingot, block, testFluid, testBucket, testOre, ingot2, testGas, testCanister)
            .setPlaceable(testFluid, true).setPlaceable(testGas, true)
            .addTooltip("Iron strong")
            .build();

        MaterialLibAPI.newMaterial(DOMAIN, "TestGold", test)
            .addToFamily(testFamily)
            .setTint(0xFFFFD700).setLayerTints(0xFF00D0D3, 0xFF6F00D1)
            .setProperty(StandardProperties.EMISSIVE, true)
            .generateShapes(testGear, ingot, block, testFluid, testBucket, testOre, ingot2, testGas, testCanister)
            .setPlaceable(testFluid, true).setPlaceable(testGas, true)
            .addTooltip("Shiny gold", "so shiny")
            .build();

        MaterialLibAPI.newMaterial(DOMAIN, "TestPalette", test)
            .addToFamily(testFamily)
            .setTint(0xFF4488FF)
            .generateShapes(testGear, ingot, block, testFluid, testBucket, testOre, ingot2)
            .addTooltip("Palette baked")
            .build();

        MaterialLibAPI.registerShapeConsumer(MaterialLib.MODID, testGear, (shape, material) -> {
            ItemStack gear = MaterialLibAPI.getStack(material, shape, 1);
            ItemStack ingotStack = MaterialLibAPI.getStack(material, ingot, 1);
            GameRegistry.addShapelessRecipe(gear, ingotStack);
        });
    }
}
