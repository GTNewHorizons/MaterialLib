package com.ruling_0.materiallib.api;

import java.util.Collection;
import java.util.Objects;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;

import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;

/// The public entry point of MaterialLib, a static facade over the game's [MaterialRegistry] and [ShapeRegistry].
///
/// All registration happens inside a handler for [MaterialRegistrationEvent], which MaterialLib fires during
/// its preInit: declaring shapes through the shape builders and register methods, creating materials and
/// families through [#newMaterial] and [#newFamily], altering ones belonging to other mods through
/// [#editMaterial], [#editFamily], and [#editShape], and registering shape consumers through
/// [#registerShapeConsumer] and [#registerPostInitShapeConsumer]. The registries then resolve, still within
/// MaterialLib's preInit, so mods depending on materiallib read the contents from their own preInit onwards. The one
/// exception is [#registerShapeWithGame], which a mod calls from its own preInit for each of its owned shapes.
/// Every lookup apart from [#getMaterial] and [#getFamily] throws before the registries resolve. Consumers run
/// during MaterialLib's init and postInit; see [ShapeConsumer].
public final class MaterialLibAPI {

    private MaterialLibAPI() {}

    /// Starts building a material owned by `modid`, drawing its textures from `textureSet`. Register by calling
    /// [MaterialBuilder#build]. Materials declaring the same name from different mods unify into one material
    /// when the registry resolves; see [Material] for the ownership and merge rules.
    public static MaterialBuilder newMaterial(String modid, String name, TextureSet textureSet) {
        return MaterialRegistry.instance().newMaterial(modid, name, textureSet);
    }

    /// Starts building a family owned by `modid`. Register by calling [FamilyBuilder#build].
    public static FamilyBuilder newFamily(String modid, String name) {
        return MaterialRegistry.instance().newFamily(modid, name);
    }

    /// Starts building a simple item shape declared by `modid`. Finish with [ItemShapeBuilder#build]. For custom
    /// item behavior, subclass [ShapeItem] and use [#registerItemShape].
    public static ItemShapeBuilder newItemShape(String modid, String name) {
        return new ItemShapeBuilder(modid, name);
    }

    /// Registers a [ShapeItem] subclass owned by its mod and returns the shape to generate. The mod registers the
    /// shape with the game through [#registerShapeWithGame] in its preInit.
    public static Shape registerItemShape(ShapeItem item) {
        return ShapeRegistry.instance().registerOwned(item);
    }

    /// Starts building a simple block shape declared by `modid`. Finish with [BlockShapeBuilder#build]. For custom
    /// block behavior, subclass [ShapeBlock] and use [#registerBlockShape]. Block shapes rely on the EndlessIDs
    /// dependency, which widens block metadata once more than sixteen materials are registered.
    public static BlockShapeBuilder newBlockShape(String modid, String name) {
        return new BlockShapeBuilder(modid, name);
    }

    /// Registers a [ShapeBlock] subclass owned by its mod and returns the shape to generate. The mod registers the
    /// shape with the game through [#registerShapeWithGame] in its preInit.
    public static Shape registerBlockShape(ShapeBlock block) {
        return ShapeRegistry.instance().registerOwned(block);
    }

    /// Starts building a simple fluid shape declared by `modid`. Finish with [FluidShapeBuilder#build]. For custom
    /// fluid behavior, subclass [ShapeFluid] and use [#registerFluidShape].
    public static FluidShapeBuilder newFluidShape(String modid, String name) {
        return new FluidShapeBuilder(modid, name);
    }

    /// Registers a [ShapeFluid] subclass owned by its mod and returns the shape to generate.
    public static Shape registerFluidShape(ShapeFluid fluid) {
        return ShapeRegistry.instance().registerOwned(fluid);
    }

    /// Starts building a simple fluid-in-container shape declared by `modid`, e.g. a filled bucket or cell. Finish
    /// with [FluidInContainerShapeBuilder#build]. For custom behavior, subclass [ShapeFluidInContainer] and use
    /// [#registerFluidInContainerShape].
    public static FluidInContainerShapeBuilder newFluidInContainerShape(String modid, String name) {
        return new FluidInContainerShapeBuilder(modid, name);
    }

    /// Registers a [ShapeFluidInContainer] subclass owned by its mod and returns the shape to generate. The mod
    /// registers the shape with the game through [#registerShapeWithGame] in its preInit.
    public static Shape registerFluidInContainerShape(ShapeFluidInContainer container) {
        return ShapeRegistry.instance().registerOwned(container);
    }

    /// Registers an owned item or block shape with the game, along with its oredict entries and, for a
    /// fluid-in-container shape, its container mappings. Call it from the owning mod's preInit, once for each shape
    /// that mod registered through [#registerItemShape], [#registerBlockShape], or [#registerFluidInContainerShape].
    /// Throws [IllegalStateException] for a shape that is not owned or is already registered, when called from a
    /// mod other than the shape's, or when passed a [ShapeFluid].
    public static void registerShapeWithGame(Shape shape) {
        ShapeRegistry.instance().registerShapeWithGame(shape);
    }

    /// Registers a standalone empty container item declared by `modid`, e.g. the empty cell a filled cell drains to.
    /// The item carries no material; the name backs exactly one item, registered with FML under MaterialLib's
    /// domain (`materiallib:<name>`) when shapes resolve. Mods registering the same name unify onto the
    /// alphabetically first modid, which supplies the item's lang key (`item.<ownerModid>.<name>.name`).
    /// `iconPath` names the item's texture (e.g. `gregtech:materials/cell_base`); null takes the owner's default,
    /// `<ownerModid>:materials/<name>`. The returned handle names the drained item of a container shape (see
    /// [FluidInContainerShapeBuilder#emptyContainer(EmptyContainerHandle)]) and builds stacks once shapes have
    /// resolved.
    public static EmptyContainerHandle registerEmptyContainer(String modid, String name, String iconPath) {
        return ShapeRegistry.instance().registerEmptyContainer(modid, name, iconPath);
    }

    /// Registers a consumer invoked during MaterialLib's init once per material generating the shape named
    /// `shapeName`; see [ShapeConsumer] for the dispatch and error contract. Targeting is by name so the target
    /// may come from another, possibly absent mod; a name no mod registered is skipped with a warning.
    public static void registerShapeConsumer(String modid, String shapeName, ShapeConsumer consumer) {
        ShapeRegistry.instance().registerConsumer(ShapeConsumers.Phase.INIT, modid, shapeName, consumer);
    }

    /// Registers a consumer for `shape`, targeted by its name; see
    /// [#registerShapeConsumer(String, String, ShapeConsumer)].
    public static void registerShapeConsumer(String modid, Shape shape, ShapeConsumer consumer) {
        ShapeRegistry.instance().registerConsumer(ShapeConsumers.Phase.INIT, modid, shape.getName(), consumer);
    }

    /// Registers a consumer invoked during MaterialLib's postInit, after every mod's init; otherwise identical
    /// to [#registerShapeConsumer(String, String, ShapeConsumer)].
    public static void registerPostInitShapeConsumer(String modid, String shapeName, ShapeConsumer consumer) {
        ShapeRegistry.instance().registerConsumer(ShapeConsumers.Phase.POST_INIT, modid, shapeName, consumer);
    }

    /// Registers a postInit consumer for `shape`, targeted by its name; see
    /// [#registerPostInitShapeConsumer(String, String, ShapeConsumer)].
    public static void registerPostInitShapeConsumer(String modid, Shape shape, ShapeConsumer consumer) {
        ShapeRegistry.instance().registerConsumer(ShapeConsumers.Phase.POST_INIT, modid, shape.getName(), consumer);
    }

    /// The itemstack of `material` in `shape`, with the given stack size. The shape must be a backed (item or
    /// block) shape that the material generates.
    public static @Nonnull ItemStack getStack(Material material, Shape shape, int amount) {
        return ShapeRegistry.instance().getStack(material, shape, amount);
    }

    /// Same as [#getStack(Material, Shape, int)], but null when `material` is null or does not generate `shape`.
    public static @Nullable ItemStack findStack(Material material, Shape shape, int amount) {
        return material == null ? null : ShapeRegistry.instance().findStack(material, shape, amount);
    }

    /// The itemstack of `material` in the given variant of `shape`, with the given stack size. The shape must be
    /// a block shape declared with [BlockShapeBuilder#variants] that the material generates.
    public static @Nonnull ItemStack getStack(Material material, Shape shape, String variant, int amount) {
        return ShapeRegistry.instance().getStack(material, shape, variant, amount);
    }

    /// The backing block of a variant-less block shape, for a consumer (e.g. worldgen) to place directly at a
    /// material's index (see [Material#getIndex]) as the block metadata. The shape must be a block shape declared
    /// with no variants.
    public static @Nonnull Block getBlock(Shape shape) {
        return ShapeRegistry.instance().getBlock(shape);
    }

    /// As [#getBlock(Shape)], but for one variant of a block shape declared with [BlockShapeBuilder#variants].
    /// Fails when `variant` was not declared.
    public static @Nonnull Block getBlock(Shape shape, String variant) {
        return ShapeRegistry.instance().getBlock(shape, variant);
    }

    /// The shape, variant, and material a MaterialLib block encodes at the given metadata, or null when `block`
    /// was not registered by MaterialLib.
    public static @Nullable BlockMaterialInfo lookupBlock(Block block, int metadata) {
        return ShapeRegistry.instance().lookupBlock(block, metadata);
    }

    /// The shape, variant, and material `stack` stands for: a MaterialLib item, a MaterialLib block's item, or the
    /// item a shape override declares. Null for any other stack. A named override's item is recognized from
    /// MaterialLib's init on.
    public static StackMaterialInfo lookupStack(ItemStack stack) {
        return ShapeRegistry.instance().lookupStack(stack);
    }

    /// The fluid shape and material `fluid` serves, or null when it is no material's fluid. A fluid another mod
    /// registered first under a material fluid's name counts as that material's.
    public static FluidMaterialInfo lookupFluid(Fluid fluid) {
        return ShapeRegistry.instance().lookupFluid(fluid);
    }

    /// The ARGB [StandardProperties#TINT] of `material`, with a resource pack's override applied on the client.
    public static int getTint(Material material) {
        return MaterialTints.color(material, StandardProperties.TINT);
    }

    /// The localized display name of `material` in `shape`, as shown on its stack or fluid.
    public static String getLocalizedName(Material material, Shape shape) {
        return ShapeText.displayName(shape, material);
    }

    /// The Forge fluid serving `material` in `shape`. The shape must be a fluid shape that the material generates.
    /// For a pair served by a fluid override, returns the other mod's fluid and throws [IllegalStateException] before
    /// that fluid is registered.
    public static @Nonnull Fluid getFluid(@Nonnull Material material, @Nonnull Shape shape) {
        return ShapeRegistry.instance().getFluid(Objects.requireNonNull(material, "material must not be null"), shape);
    }

    /// Same as [#getFluid(Material, Shape)], but null when `material` is null or does not generate `shape`.
    public static @Nullable Fluid findFluid(@Nullable Material material, @Nonnull Shape shape) {
        return material == null ? null : ShapeRegistry.instance().findFluid(material, shape);
    }

    /// The fluid stack of `material` in `shape`, with the given volume in millibuckets. The shape must be a fluid shape
    /// that the material generates. A fluid override applies as for [#getFluid].
    public static @Nonnull FluidStack getFluidStack(@Nonnull Material material, @Nonnull Shape shape, int amount) {
        return ShapeRegistry.instance()
            .getFluidStack(Objects.requireNonNull(material, "material must not be null"), shape, amount);
    }

    /// Same as [#getFluidStack(Material, Shape, int)], but null when `material` is null or does not generate `shape`.
    public static @Nullable FluidStack findFluidStack(@Nullable Material material, @Nonnull Shape shape, int amount) {
        return material == null ? null : ShapeRegistry.instance().findFluidStack(material, shape, amount);
    }

    /// Queues changes to a material registered by any mod; see [MaterialEdit].
    public static MaterialEdit editMaterial(String modid, String name) {
        return MaterialRegistry.instance().editMaterial(modid, name);
    }

    /// Queues changes to a family registered by any mod; see [FamilyEdit].
    public static FamilyEdit editFamily(String modid, String name) {
        return MaterialRegistry.instance().editFamily(modid, name);
    }

    /// Queues changes to a shape registered by any mod; see [ShapeEdit]. `modid` identifies the editor, not the
    /// target.
    public static ShapeEdit editShape(String modid, String name) {
        return ShapeRegistry.instance().editShape(modid, name);
    }

    /// The material named `name`, or null unless `modid` declared it. Every declaring mod's key returns the same
    /// material.
    public static Material getMaterial(String modid, String name) {
        return MaterialRegistry.instance().getMaterial(modid, name);
    }

    /// The material named `name`, whichever mods declared it, or null if none did. To change it, see [#editMaterial].
    public static Material getMaterial(String name) {
        return MaterialRegistry.instance().getMaterial(name);
    }

    /// The family with the given key, or null if none exists.
    public static Family getFamily(String modid, String name) {
        return MaterialRegistry.instance().getFamily(modid, name);
    }

    /// The material assigned the given global metadata index (see [Material#getIndex]), or null if none has it.
    /// Lets worldgen and other consumers map an item damage value back to its material.
    public static Material getMaterialByIndex(int index) {
        return MaterialRegistry.instance().getMaterialByIndex(index);
    }

    /// An unmodifiable view of all registered materials.
    public static Collection<Material> getMaterials() { return MaterialRegistry.instance().getMaterials(); }

    /// An unmodifiable view of all registered families.
    public static Collection<Family> getFamilies() { return MaterialRegistry.instance().getFamilies(); }
}
