package com.ruling_0.materiallib.mixins.early;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDynamicLiquid;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.ruling_0.materiallib.api.ShapeFluidBlock;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/// Stops vanilla water and lava from flowing into placed material fluids.
@Mixin(BlockDynamicLiquid.class)
public abstract class MixinBlockDynamicLiquid_FluidBehavior {

    @ModifyExpressionValue(method = "func_149807_p",
                           at = @At(value = "INVOKE",
                                    target = "Lnet/minecraft/block/material/Material;blocksMovement()Z"))
    private boolean materiallib$placedFluidBlocksFlow(boolean blocks, @Local Block block) {
        return blocks || block instanceof ShapeFluidBlock;
    }
}
