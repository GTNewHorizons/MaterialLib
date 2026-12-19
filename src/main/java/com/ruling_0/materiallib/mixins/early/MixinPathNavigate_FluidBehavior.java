package com.ruling_0.materiallib.mixins.early;

import net.minecraft.block.Block;
import net.minecraft.entity.EntityLiving;
import net.minecraft.pathfinding.PathNavigate;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.ruling_0.materiallib.FluidHooks;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/// Keeps mobs off placed fluids by their behavior's path type; see
/// [com.ruling_0.materiallib.api.FluidBehavior#getPathType].
@Mixin(PathNavigate.class)
public abstract class MixinPathNavigate_FluidBehavior {

    @Shadow
    private EntityLiving theEntity;

    @ModifyExpressionValue(method = "isSafeToStandAt",
                           at = @At(value = "INVOKE",
                                    target = "Lnet/minecraft/world/World;getBlock(III)Lnet/minecraft/block/Block;"))
    private Block materiallib$standOnPlacedFluid(Block block) {
        return FluidHooks.pathBlock(block, theEntity);
    }
}
