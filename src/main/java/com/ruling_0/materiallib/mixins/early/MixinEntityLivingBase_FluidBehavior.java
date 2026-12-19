package com.ruling_0.materiallib.mixins.early;

import net.minecraft.entity.EntityLivingBase;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.ruling_0.materiallib.api.FluidBehavior;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// Applies a placed fluid's drag, custom movement, and drowning to living entities; see [FluidBehavior].
@Mixin(EntityLivingBase.class)
public abstract class MixinEntityLivingBase_FluidBehavior {

    @Inject(method = "moveEntityWithHeading", at = @At("HEAD"), cancellable = true)
    private void materiallib$moveInPlacedFluid(float strafe, float forward, CallbackInfo ci) {
        EntityLivingBase self = (EntityLivingBase) (Object) this;
        FluidBehavior body = FluidBehavior.around(self);
        if (body != null && self.isInWater() && body.move(self, strafe, forward)) ci.cancel();
    }

    @ModifyExpressionValue(method = "moveEntityWithHeading",
                           at = @At(value = "CONSTANT", args = "doubleValue=0.800000011920929D"))
    private double materiallib$placedFluidDrag(double drag) {
        EntityLivingBase self = (EntityLivingBase) (Object) this;
        FluidBehavior body = FluidBehavior.around(self);
        return body != null ? body.drag(self) : drag;
    }

    /// Vanilla's only `isInsideOfMaterial` check here asks about water.
    @ModifyExpressionValue(method = "onEntityUpdate",
                           at = @At(value = "INVOKE",
                                    target = "Lnet/minecraft/entity/EntityLivingBase;isInsideOfMaterial(Lnet/minecraft/block/material/Material;)Z"))
    private boolean materiallib$drownOnlyWhereAllowed(boolean underwater) {
        if (!underwater) return false;
        EntityLivingBase self = (EntityLivingBase) (Object) this;
        FluidBehavior eyes = FluidBehavior.atEyes(self);
        return eyes == null || eyes.canDrown(self);
    }
}
