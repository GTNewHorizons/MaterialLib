package com.ruling_0.materiallib.mixins.early;

import net.minecraft.block.Block;
import net.minecraft.block.BlockLilyPad;
import net.minecraft.init.Blocks;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.ruling_0.materiallib.FluidHooks;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/// Keeps lily pads on placed fluids that are water; see [com.ruling_0.materiallib.api.FluidBehavior#isWater].
@Mixin(BlockLilyPad.class)
public abstract class MixinBlockLilyPad_FluidBehavior {

    @ModifyExpressionValue(method = "canBlockStay",
                           at = @At(value = "INVOKE",
                                    target = "Lnet/minecraft/world/World;getBlock(III)Lnet/minecraft/block/Block;"))
    private Block materiallib$placedWater(Block block) {
        return FluidHooks.isWater(block) ? Blocks.water : block;
    }
}
