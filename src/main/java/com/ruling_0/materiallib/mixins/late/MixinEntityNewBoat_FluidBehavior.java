package com.ruling_0.materiallib.mixins.late;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.ruling_0.materiallib.api.ShapeFluidBlock;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/// Floats Et Futurum's boats on placed fluids whose behavior supports boating; see
/// [com.ruling_0.materiallib.api.FluidBehavior#supportsBoating].
@Pseudo
@Mixin(targets = "ganymedes01.etfuturum.entities.EntityNewBoat", remap = false)
public abstract class MixinEntityNewBoat_FluidBehavior {

    @ModifyExpressionValue(method = { "checkInWater", "getUnderwaterStatus", "getWaterLevelAbove", "func_70064_a" },
                           at = @At(value = "INVOKE",
                                    target = "Lnet/minecraft/world/World;getBlock(III)Lnet/minecraft/block/Block;",
                                    remap = true))
    private Block materiallib$boatOnPlacedFluid(Block block) {
        if (block instanceof ShapeFluidBlock fluid && fluid.getBehavior().supportsBoating((Entity) (Object) this)) {
            return Blocks.water;
        }
        return block;
    }

    /// Et Futurum reads a liquid block as full height when liquid lies above it.
    @ModifyExpressionValue(method = "getBlockLiquidHeight",
                           at = @At(value = "INVOKE",
                                    target = "Lnet/minecraft/world/World;getBlock(III)Lnet/minecraft/block/Block;",
                                    remap = true))
    private static Block materiallib$placedFluidAbove(Block block) {
        return block instanceof ShapeFluidBlock ? Blocks.water : block;
    }
}
