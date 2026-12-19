package com.ruling_0.materiallib.mixins.early;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.ruling_0.materiallib.FluidHooks;
import com.ruling_0.materiallib.api.ShapeFluidBlock;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/// Floats boats on placed fluids whose behavior supports boating; see
/// [com.ruling_0.materiallib.api.FluidBehavior#supportsBoating].
@Mixin(EntityBoat.class)
public abstract class MixinEntityBoat_FluidBehavior {

    @WrapOperation(method = "onUpdate",
                   at = @At(value = "INVOKE",
                            target = "Lnet/minecraft/world/World;isAABBInMaterial(Lnet/minecraft/util/AxisAlignedBB;Lnet/minecraft/block/material/Material;)Z"))
    private boolean materiallib$floatOnPlacedFluid(World world, AxisAlignedBB box, Material material,
                                                   Operation<Boolean> original) {
        if (original.call(world, box, material)) return true;
        EntityBoat self = (EntityBoat) (Object) this;
        return material == Material.water &&
            FluidHooks.anyInBox(world, box, behavior -> behavior.supportsBoating(self));
    }

    @ModifyExpressionValue(method = "updateFallState",
                           at = @At(value = "INVOKE",
                                    target = "Lnet/minecraft/world/World;getBlock(III)Lnet/minecraft/block/Block;"))
    private Block materiallib$landOnPlacedFluid(Block block) {
        if (block instanceof ShapeFluidBlock fluid && fluid.getBehavior().supportsBoating((EntityBoat) (Object) this)) {
            return Blocks.water;
        }
        return block;
    }
}
