package com.ruling_0.materiallib.mixins.early;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.ruling_0.materiallib.FluidHooks;
import com.ruling_0.materiallib.api.ShapeFluidBlock;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/// Tallies the placed fluids around an entity during vanilla's water scan; see [FluidHooks].
@Mixin(World.class)
public abstract class MixinWorld_FluidBehavior {

    @ModifyExpressionValue(method = "handleMaterialAcceleration",
                           at = @At(value = "INVOKE",
                                    target = "Lnet/minecraft/block/Block;getMaterial()Lnet/minecraft/block/material/Material;"))
    private Material materiallib$tallyFluid(Material material, @Local Block block,
                                            @Local(argsOnly = true) AxisAlignedBB box,
                                            @Local(argsOnly = true) Material scanned,
                                            @Local(argsOnly = true) Entity entity, @Local(ordinal = 6) int x,
                                            @Local(ordinal = 7) int y, @Local(ordinal = 8) int z) {
        if (block instanceof ShapeFluidBlock fluid && scanned == Material.water && entity != null) {
            FluidHooks.tally((World) (Object) this, fluid, x, y, z, box, entity);
        }
        return material;
    }

    @ModifyReturnValue(method = "handleMaterialAcceleration", at = @At("RETURN"))
    private boolean materiallib$finishTally(boolean vanillaWater, @Local(argsOnly = true) Material scanned,
                                            @Local(argsOnly = true) Entity entity) {
        if (scanned == Material.water && entity != null) FluidHooks.finishTally(entity, vanillaWater);
        return vanillaWater;
    }
}
