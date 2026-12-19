package com.ruling_0.materiallib.api;

import java.util.Objects;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;

import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidContainerRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.ruling_0.materiallib.MaterialLib;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/// The item backing a fluid-in-container [Shape]: a [ShapeItem] whose damage is a material's global index and that
/// maps, per material, from its filled stack to the material's fluid through the [FluidContainerRegistry].
///
/// The container holds one fluid shape. A material that generates this shape must also generate that fluid shape;
/// the registry enforces that at resolve.
///
/// Draws the untinted container base first, under the fluid fill. The fill is the texture set's texture for this
/// shape. Its first layer and its `_TOP` layer take [StandardProperties#CELL_TINT] when the material sets it, or the
/// fluid's fill tint (see [ShapeFluid#tintOf]) otherwise. Every other fill layer takes the color [ShapeItem] gives it.
/// The container looks the same for every material, so the empty texture belongs to the shape, not to a texture set. It
/// defaults to `<modid>:materials/<name>_empty` in the shape's own domain, or the path
/// [FluidInContainerShapeBuilder#emptyIcon] sets. A path naming no texture file draws a transparent placeholder.
///
/// A container setting [StandardProperties#PLACES_FLUID] and holding one bucket places the fluid of a material marked
/// placeable (see [MaterialBuilder#setPlaceable]). Its empty container picks a source block back up when it is a
/// vanilla bucket or an empty container item from [MaterialLibAPI#registerEmptyContainer]. Dispensers place and pick up
/// as a player does.
public class ShapeFluidInContainer extends ShapeItem {

    private final Shape fluidShape;
    private final EmptyContainer emptyContainer;
    private final int volume;
    private final String emptyIconOverride;

    /// Creates a fluid-in-container shape holding `fluidShape`, `volume` millibuckets per item. `emptyContainer` is
    /// the item returned when the fluid is drained (e.g. an empty bucket), or null for a container consumed on
    /// drain. `oreDicts` and the display name behave as for a [ShapeItem].
    public ShapeFluidInContainer(String modid, String name, ShapeFluid fluidShape, ItemStack emptyContainer,
                                 int volume, String... oreDicts) {
        this(modid, name, fluidShape,
            emptyContainer == null ? null : new EmptyContainer.Eager(emptyContainer), volume, null, oreDicts);
    }

    /// As [#ShapeFluidInContainer(String, String, ShapeFluid, ItemStack, int, String...)], but draining to an empty
    /// container item registered through [MaterialLibAPI#registerEmptyContainer(String, String, String)].
    protected ShapeFluidInContainer(String modid, String name, Shape fluidShape, EmptyContainerHandle emptyContainer,
                                    int volume, String... oreDicts) {
        this(modid, name, fluidShape,
            new EmptyContainer.Registered(Objects.requireNonNull(emptyContainer, "emptyContainer must not be null")),
            volume, null, oreDicts);
    }

    /// As [#ShapeFluidInContainer(String, String, ShapeFluid, ItemStack, int, String...)], accepting any form of
    /// [EmptyContainer] and an optional base icon path override (see [FluidInContainerShapeBuilder#emptyIcon]); null
    /// uses [#emptyIconPath]'s default.
    ShapeFluidInContainer(String modid, String name, Shape fluidShape, EmptyContainer emptyContainer, int volume,
                          String emptyIconOverride, String... oreDicts) {
        super(modid, name, oreDicts);
        Objects.requireNonNull(fluidShape, "fluidShape must not be null");
        if (!(fluidShape instanceof ShapeFluid)) {
            throw new IllegalArgumentException(fluidShape + " is not a fluid shape");
        }
        this.fluidShape = fluidShape;
        this.emptyContainer = emptyContainer;
        if (volume <= 0) {
            throw new IllegalArgumentException("container volume must be positive, was " + volume);
        }
        this.volume = volume;
        this.emptyIconOverride = emptyIconOverride;
        setBaseIcon(emptyIconPath());
    }

    /// The icon path registered for this container's untinted base texture: the
    /// [FluidInContainerShapeBuilder#emptyIcon] override when set, otherwise `<modid>:materials/<name>_empty`.
    String emptyIconPath() {
        return emptyIconOverride != null ? emptyIconOverride : getModId() + ":materials/" + getName() + "_empty";
    }

    /// The fluid shape this container was built with.
    Shape getFluidShape() { return fluidShape; }

    /// Whether this container places and picks up its fluid.
    boolean placesFluid() {
        return getProperty(StandardProperties.PLACES_FLUID) && volume == FluidContainerRegistry.BUCKET_VOLUME;
    }

    /// Registers this shape's container mapping for every served material whose `fluid` is bound. A material served
    /// by a fluid override registers once the override binds; see [#registerContainer]. A placing container also gets
    /// the fluid container dispenser behavior.
    void registerContainers(ShapeFluid fluid) {
        if (getProperty(StandardProperties.PLACES_FLUID) && !placesFluid()) {
            MaterialLib.LOG.warn("Fluid container {} holds {} mB, not one bucket; it will not place its fluid", this,
                volume);
        }
        if (placesFluid()) FluidContainerDispenseBehavior.registerFor(this);
        for (Material material : getServedMaterials()) {
            if (fluid.fluid(material) != null) registerContainer(fluid, material);
        }
    }

    /// Places the container's fluid against the block the player looks at, as a filled vanilla bucket does.
    @Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        if (!placesFluid()) return stack;
        MovingObjectPosition hit = getMovingObjectPositionFromPlayer(world, player, false);
        if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) return stack;
        if (!world.canMineBlock(player, hit.blockX, hit.blockY, hit.blockZ)) return stack;
        ForgeDirection side = ForgeDirection.getOrientation(hit.sideHit);
        int x = hit.blockX + side.offsetX;
        int y = hit.blockY + side.offsetY;
        int z = hit.blockZ + side.offsetZ;
        if (!FluidPlacement.placeFrom(player, world, x, y, z, hit.sideHit, stack)) return stack;
        return FluidPlacement.exchange(stack, emptyStack(), player);
    }

    /// A fresh stack of the item left after draining, or null for a container consumed on drain.
    ItemStack emptyStack() {
        return emptyContainer != null ? emptyContainer.resolve() : null;
    }

    /// Registers the container mapping of `material` in `fluid`.
    void registerContainer(ShapeFluid fluid, Material material) {
        ItemStack empty = emptyStack();
        FluidStack fluidStack = fluid.fluidStack(material, volume);
        ItemStack filled = getStack(material, 1);
        boolean registered = empty != null ?
            FluidContainerRegistry.registerFluidContainer(fluidStack, filled, empty.copy()) :
            FluidContainerRegistry.registerFluidContainer(fluidStack, filled);
        if (!registered) {
            MaterialLib.LOG.warn(
                "Fluid container mapping for {} of {} was rejected; the container will not fill or drain",
                this,
                material.getKey());
        }
    }

    /// The fill tint (see the class doc) for the fill layers that [#takesBaseTint], and the color
    /// [ShapeItem#getColorFromItemStack] gives every other pass.
    @Override
    @SideOnly(Side.CLIENT)
    public int getColorFromItemStack(ItemStack stack, int renderPass) {
        Material material = ShapeText.materialFor(stack);
        if (renderPass == 0 || material == null || drawsUntinted(material) ||
            !takesBaseTint(material, renderPass - 1)) {
            return super.getColorFromItemStack(stack, renderPass);
        }
        if (material.getProperty(StandardProperties.CELL_TINT) == null) return ShapeFluid.tintOf(material);
        return MaterialTints.color(material, StandardProperties.CELL_TINT);
    }
}
