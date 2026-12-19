package com.ruling_0.materiallib.mixins.early;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemGlassBottle;
import net.minecraft.item.ItemLilyPad;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.ruling_0.materiallib.FluidHooks;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/// Fills glass bottles from, and places lily pads on, placed fluids that are water; see
/// [com.ruling_0.materiallib.api.FluidBehavior#isWater].
///
/// Applies after other mods' mixins, which puts it nearest the block read. Hodgepodge's glass bottle fix turns every
/// block but vanilla water into cobblestone, so it has to see the placed fluid as vanilla water.
@Mixin(value = { ItemGlassBottle.class, ItemLilyPad.class }, priority = 1100)
public abstract class MixinItems_FluidBehavior {

    @ModifyExpressionValue(method = "onItemRightClick",
                           at = @At(value = "INVOKE",
                                    target = "Lnet/minecraft/world/World;getBlock(III)Lnet/minecraft/block/Block;"))
    private Block materiallib$placedWater(Block block) {
        return FluidHooks.isWater(block) ? Blocks.water : block;
    }
}
