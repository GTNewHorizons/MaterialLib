package com.ruling_0.materiallib.mixins.early.client;

import net.minecraft.client.renderer.EntityRenderer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/// Reads the light level vanilla darkens fog by, for [com.ruling_0.materiallib.PlacedFluidView].
@Mixin(EntityRenderer.class)
public interface AccessorEntityRenderer {

    @Accessor("fogColor1")
    float materiallib$getFogColor1();

    @Accessor("fogColor2")
    float materiallib$getFogColor2();
}
