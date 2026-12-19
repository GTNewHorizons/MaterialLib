package com.ruling_0.materiallib.mixins.early.client;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.init.Blocks;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.ruling_0.materiallib.api.ShapeFluidBlock;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/// Narrows the field of view, as in water, while the player's eyes are in a placed fluid that entities swim in; see
/// [com.ruling_0.materiallib.api.FluidBehavior#canSwim].
@Mixin(EntityRenderer.class)
public abstract class MixinEntityRenderer_FluidBehavior {

    @Shadow
    private Minecraft mc;

    @ModifyExpressionValue(method = "getFOVModifier",
                           at = @At(value = "INVOKE",
                                    target = "Lnet/minecraft/client/renderer/ActiveRenderInfo;getBlockAtEntityViewpoint(Lnet/minecraft/world/World;Lnet/minecraft/entity/EntityLivingBase;F)Lnet/minecraft/block/Block;"))
    private Block materiallib$swimmableView(Block block) {
        if (block instanceof ShapeFluidBlock fluid && fluid.getBehavior().canSwim(mc.renderViewEntity)) {
            return Blocks.water;
        }
        return block;
    }
}
