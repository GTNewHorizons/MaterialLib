package com.ruling_0.materiallib.mixins.early;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFarmland;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.ruling_0.materiallib.api.ShapeFluidBlock;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/// Hydrates farmland by placed fluids whose behavior hydrates; see
/// [com.ruling_0.materiallib.api.FluidBehavior#canHydrate].
///
/// Applies after other mods' mixins, since BugTorch overwrites the hydration check.
@Mixin(value = BlockFarmland.class, priority = 1500)
public abstract class MixinBlockFarmland_FluidBehavior {

    @ModifyExpressionValue(method = "func_149821_m",
                           at = @At(value = "INVOKE",
                                    target = "Lnet/minecraft/world/World;getBlock(III)Lnet/minecraft/block/Block;"))
    private Block materiallib$hydratingFluid(Block block, @Local(argsOnly = true) World world,
                                             @Local(argsOnly = true, ordinal = 0) int x,
                                             @Local(argsOnly = true, ordinal = 1) int y,
                                             @Local(argsOnly = true, ordinal = 2) int z) {
        if (block instanceof ShapeFluidBlock fluid && fluid.getBehavior().canHydrate(world, x, y, z)) {
            return Blocks.water;
        }
        return block;
    }
}
