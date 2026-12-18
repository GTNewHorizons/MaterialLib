package com.ruling_0.materiallib.mixins.early;

import net.minecraft.block.material.Material;
import net.minecraft.world.World;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.ruling_0.materiallib.FluidKindMaterial;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/// Lets water currents and lava movement see placed material fluids as the vanilla liquid they mimic; see
/// [FluidKindMaterial].
@Mixin(World.class)
public abstract class MixinWorld_FluidKinds {

    @ModifyExpressionValue(method = { "handleMaterialAcceleration", "isMaterialInBB" },
                           at = @At(value = "INVOKE",
                                    target = "Lnet/minecraft/block/Block;getMaterial()Lnet/minecraft/block/material/Material;"))
    private Material materiallib$materialForEntities(Material material) {
        return FluidKindMaterial.forEntities(material);
    }
}
