package com.ruling_0.materiallib.mixins.early;

import net.minecraft.block.material.Material;
import net.minecraft.entity.projectile.EntityFishHook;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.ruling_0.materiallib.FluidHooks;
import com.ruling_0.materiallib.api.FluidBehavior;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/// Floats the bobber and catches fish in placed fluids that are water; see [FluidBehavior#isWater].
@Mixin(EntityFishHook.class)
public abstract class MixinEntityFishHook_FluidBehavior {

    @WrapOperation(method = "onUpdate",
                   at = @At(value = "INVOKE",
                            target = "Lnet/minecraft/world/World;isAABBInMaterial(Lnet/minecraft/util/AxisAlignedBB;Lnet/minecraft/block/material/Material;)Z"))
    private boolean materiallib$fishInPlacedWater(World world, AxisAlignedBB box, Material material,
                                                  Operation<Boolean> original) {
        if (original.call(world, box, material)) return true;
        return material == Material.water && FluidHooks.anyInBox(world, box, FluidBehavior::isWater);
    }
}
