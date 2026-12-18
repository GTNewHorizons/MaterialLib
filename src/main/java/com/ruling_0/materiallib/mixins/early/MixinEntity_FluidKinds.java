package com.ruling_0.materiallib.mixins.early;

import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.ruling_0.materiallib.FluidKindMaterial;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/// Lets drowning and the other in-liquid checks see placed material fluids as the vanilla liquid they mimic; see
/// [FluidKindMaterial].
@Mixin(Entity.class)
public abstract class MixinEntity_FluidKinds {

    @ModifyExpressionValue(method = "isInsideOfMaterial",
                           at = @At(value = "INVOKE",
                                    target = "Lnet/minecraft/block/Block;getMaterial()Lnet/minecraft/block/material/Material;"))
    private Material materiallib$materialForEntities(Material material) {
        return FluidKindMaterial.forEntities(material);
    }
}
