package com.ruling_0.materiallib.mixins.early;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.pathfinding.PathFinder;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.ruling_0.materiallib.FluidHooks;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/// Lets mobs path through placed fluids by their behavior's path type; see
/// [com.ruling_0.materiallib.api.FluidBehavior#getPathType].
@Mixin(PathFinder.class)
public abstract class MixinPathFinder_FluidBehavior {

    @ModifyExpressionValue(method = "func_82565_a",
                           at = @At(value = "INVOKE",
                                    target = "Lnet/minecraft/world/World;getBlock(III)Lnet/minecraft/block/Block;",
                                    ordinal = 0))
    private static Block materiallib$pathBlock(Block block, @Local(argsOnly = true) Entity entity) {
        return FluidHooks.pathBlock(block, entity);
    }
}
