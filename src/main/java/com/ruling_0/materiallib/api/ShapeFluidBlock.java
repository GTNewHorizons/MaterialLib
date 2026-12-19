package com.ruling_0.materiallib.api;

import java.util.Objects;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.Entity;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import net.minecraftforge.fluids.BlockFluidClassic;
import net.minecraftforge.fluids.Fluid;

import com.ruling_0.materiallib.FluidBlockMaterial;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/// The world block of one placeable material fluid.
///
/// The block acts as the shape's chosen [FluidBehavior] says, and draws the fluid's icons and tint. Its material is
/// [FluidBlockMaterial] for every placed fluid. A [ShapeFluid] subclass supplies its own subclass of this block from
/// [ShapeFluid#createBlock].
///
/// The shape's contact, tick, and neighbor callbacks run on the matching event. A subclass overriding one of these
/// events calls `super` to keep the callbacks.
public class ShapeFluidBlock extends BlockFluidClassic {

    private final ShapeFluid shape;
    private final Material material;
    private final FluidBehavior behavior;

    protected ShapeFluidBlock(ShapeFluid shape, Material material, Fluid fluid, FluidBehavior behavior) {
        super(fluid, FluidBlockMaterial.INSTANCE);
        this.shape = shape;
        this.material = material;
        this.behavior = Objects.requireNonNull(behavior, "behavior must not be null");
        setLightOpacity(behavior.getLightOpacity());
        setBlockName(fluid.getUnlocalizedName());
    }

    public FluidBehavior getBehavior() { return behavior; }

    /// The filled fraction of a block with metadata `meta`, as Forge's `getFilledPercentage` computes it: negative for
    /// a fluid filling from the top.
    public float filledFraction(int meta) {
        float filled = Math.min(1, (quantaPerBlock - meta + 1) / quantaPerBlockFloat);
        return densityDir > 0 ? -filled : filled;
    }

    @Override
    public void onEntityCollidedWithBlock(World world, int x, int y, int z, Entity entity) {
        shape.runContactCallbacks(material, world, x, y, z, entity);
    }

    @Override
    public void updateTick(World world, int x, int y, int z, Random random) {
        shape.runTickCallbacks(material, world, x, y, z, random);
        if (world.getBlock(x, y, z) != this) return;
        if (world.getBlockMetadata(x, y, z) != 0 && behavior.canConvertToSource(world, x, y, z) &&
            formsSource(world, x, y, z)) {
            world.setBlockMetadataWithNotify(x, y, z, 0, 3);
        }
        super.updateTick(world, x, y, z, random);
    }

    /// Vanilla water's rule for a new source: two adjacent sources, over a solid block or a source.
    private boolean formsSource(World world, int x, int y, int z) {
        int sources = 0;
        if (isSource(world, x - 1, y, z)) sources++;
        if (isSource(world, x + 1, y, z)) sources++;
        if (isSource(world, x, y, z - 1)) sources++;
        if (isSource(world, x, y, z + 1)) sources++;
        int below = y + densityDir;
        return sources >= 2 &&
            (world.getBlock(x, below, z).getMaterial().isSolid() || isSource(world, x, below, z));
    }

    private boolean isSource(World world, int x, int y, int z) {
        return world.getBlock(x, y, z) == this && world.getBlockMetadata(x, y, z) == 0;
    }

    @Override
    public void onNeighborBlockChange(World world, int x, int y, int z, Block neighbor) {
        if (shape.runNeighborCallbacks(material, world, x, y, z, neighbor)) return;
        super.onNeighborBlockChange(world, x, y, z, neighbor);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int meta) {
        return side <= 1 ? getFluid().getStillIcon() : getFluid().getFlowingIcon();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {}

    @Override
    @SideOnly(Side.CLIENT)
    public int colorMultiplier(IBlockAccess world, int x, int y, int z) {
        return getFluid().getColor();
    }

    @Override
    public String getLocalizedName() { return getFluid().getLocalizedName(); }
}
