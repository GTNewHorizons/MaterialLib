package com.ruling_0.materiallib.mixins.early;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDynamicLiquid;
import net.minecraft.world.World;

import net.minecraftforge.fluids.BlockFluidBase;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.ruling_0.materiallib.FluidHooks;
import com.ruling_0.materiallib.api.ShapeFluidBlock;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/// Lets vanilla water and lava flow into a placed material fluid only when denser; see
/// [com.ruling_0.materiallib.api.ShapeFluidBlock].
@Mixin(BlockDynamicLiquid.class)
public abstract class MixinBlockDynamicLiquid_FluidBehavior {

    @ModifyExpressionValue(method = "func_149807_p",
                           at = @At(value = "INVOKE",
                                    target = "Lnet/minecraft/block/material/Material;blocksMovement()Z"))
    private boolean materiallib$placedFluidBlocksFlow(boolean blocks, @Local Block block,
                                                      @Local(argsOnly = true) World world,
                                                      @Local(argsOnly = true, ordinal = 0) int x,
                                                      @Local(argsOnly = true, ordinal = 1) int y,
                                                      @Local(argsOnly = true, ordinal = 2) int z) {
        return blocks || block instanceof ShapeFluidBlock &&
            FluidHooks.vanillaDensity((Block) (Object) this) <= BlockFluidBase.getDensity(world, x, y, z);
    }
}
