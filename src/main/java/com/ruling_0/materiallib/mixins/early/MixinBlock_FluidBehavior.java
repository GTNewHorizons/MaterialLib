package com.ruling_0.materiallib.mixins.early;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.ruling_0.materiallib.FluidHooks;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/// Lets water plants and sugar cane grow by placed fluids that are water; see
/// [com.ruling_0.materiallib.api.FluidBehavior#isWater].
@Mixin(Block.class)
public abstract class MixinBlock_FluidBehavior {

    @ModifyExpressionValue(method = "canSustainPlant",
                           at = @At(value = "INVOKE",
                                    target = "Lnet/minecraft/world/IBlockAccess;getBlock(III)Lnet/minecraft/block/Block;",
                                    remap = true),
                           remap = false)
    private Block materiallib$placedWater(Block block) {
        return FluidHooks.isWater(block) ? Blocks.water : block;
    }
}
