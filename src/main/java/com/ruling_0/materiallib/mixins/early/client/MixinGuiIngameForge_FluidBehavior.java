package com.ruling_0.materiallib.mixins.early.client;

import net.minecraft.client.Minecraft;

import net.minecraftforge.client.GuiIngameForge;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.ruling_0.materiallib.api.FluidBehavior;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/// Hides the air bar in placed fluids that do not drown; see [FluidBehavior#canDrown].
@Mixin(GuiIngameForge.class)
public abstract class MixinGuiIngameForge_FluidBehavior {

    @ModifyExpressionValue(method = "renderAir",
                           at = @At(value = "INVOKE",
                                    target = "Lnet/minecraft/client/entity/EntityClientPlayerMP;isInsideOfMaterial(Lnet/minecraft/block/material/Material;)Z",
                                    remap = true),
                           remap = false)
    private boolean materiallib$airOnlyWhereDrowning(boolean underwater) {
        if (!underwater) return false;
        var player = Minecraft.getMinecraft().thePlayer;
        FluidBehavior eyes = FluidBehavior.atEyes(player);
        return eyes == null || eyes.canDrown(player);
    }
}
