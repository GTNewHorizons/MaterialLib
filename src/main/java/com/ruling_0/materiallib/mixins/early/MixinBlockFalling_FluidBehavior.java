package com.ruling_0.materiallib.mixins.early;

import net.minecraft.block.BlockFalling;
import net.minecraft.block.material.Material;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.ruling_0.materiallib.FluidBlockMaterial;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/// Lets sand and gravel fall through placed material fluids, as through vanilla liquids.
@Mixin(BlockFalling.class)
public abstract class MixinBlockFalling_FluidBehavior {

    @ModifyExpressionValue(method = "func_149831_e",
                           at = @At(value = "FIELD",
                                    target = "Lnet/minecraft/block/Block;blockMaterial:Lnet/minecraft/block/material/Material;"))
    private static Material materiallib$fallThroughPlacedFluid(Material material) {
        return material == FluidBlockMaterial.INSTANCE ? Material.water : material;
    }
}
