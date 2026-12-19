package com.ruling_0.materiallib.mixins.early;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.ruling_0.materiallib.EntityFluidState;
import com.ruling_0.materiallib.FluidHooks;
import com.ruling_0.materiallib.FluidTally;
import com.ruling_0.materiallib.api.FluidBehavior;
import com.ruling_0.materiallib.api.ShapeFluidBlock;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

/// Applies the [FluidBehavior] of the placed fluid around an entity: swimming, putting out fire, sounds, and what its
/// eyes are in.
@Mixin(Entity.class)
public abstract class MixinEntity_FluidBehavior implements EntityFluidState {

    @Shadow
    protected boolean inWater;
    @Shadow
    protected boolean firstUpdate;

    @Unique
    private FluidTally materiallib$tally;
    @Unique
    private boolean materiallib$wasInWater;

    @Shadow
    protected abstract String getSplashSound();

    @Shadow
    protected abstract void setOnFireFromLava();

    @Override
    public FluidTally materiallib$tally() {
        return materiallib$tally;
    }

    @Override
    public FluidTally materiallib$tallyForWrite() {
        if (materiallib$tally == null) materiallib$tally = new FluidTally();
        return materiallib$tally;
    }

    @Override
    public void materiallib$burnAsInLava() {
        setOnFireFromLava();
    }

    @Unique
    private FluidBehavior materiallib$body() {
        return materiallib$tally == null ? null : materiallib$tally.body();
    }

    /// Vanilla clears `inWater` before returning, so the value from before the check is kept for the entry splash.
    @ModifyExpressionValue(method = "handleWaterMovement",
                           at = @At(value = "INVOKE",
                                    target = "Lnet/minecraft/world/World;handleMaterialAcceleration(Lnet/minecraft/util/AxisAlignedBB;Lnet/minecraft/block/material/Material;Lnet/minecraft/entity/Entity;)Z"))
    private boolean materiallib$rememberInWater(boolean inVanillaWater) {
        materiallib$wasInWater = inWater;
        return inVanillaWater;
    }

    @ModifyReturnValue(method = "handleWaterMovement", at = @At("RETURN"))
    private boolean materiallib$enterPlacedFluid(boolean inVanillaWater) {
        FluidBehavior body = materiallib$body();
        if (inVanillaWater || body == null) return inVanillaWater;
        Entity self = (Entity) (Object) this;
        if (body.canExtinguish(self)) self.extinguish();
        if (!body.canSwim(self)) return false;
        if (!materiallib$wasInWater && !firstUpdate && body.hasSwimSounds(self)) {
            FluidHooks.splash(self, getSplashSound());
        }
        inWater = true;
        return true;
    }

    @ModifyExpressionValue(method = "isInsideOfMaterial",
                           at = @At(value = "INVOKE",
                                    target = "Lnet/minecraft/block/Block;getMaterial()Lnet/minecraft/block/material/Material;"))
    private Material materiallib$eyesInPlacedFluid(Material material, @Local Block block,
                                                   @Local(argsOnly = true) Material asked) {
        if (asked != Material.water || !(block instanceof ShapeFluidBlock fluid)) return material;
        return fluid.getBehavior().canSwim((Entity) (Object) this) ? Material.water : material;
    }

    @ModifyExpressionValue(method = "isWet",
                           at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;inWater:Z"))
    private boolean materiallib$wetOnlyInWater(boolean inWater) {
        FluidBehavior body = materiallib$body();
        return inWater && (body == null || body.isWater());
    }

    @WrapOperation(method = "moveEntity",
                   at = @At(value = "INVOKE",
                            target = "Lnet/minecraft/entity/Entity;playSound(Ljava/lang/String;FF)V",
                            ordinal = 0),
                   slice = @Slice(from = @At(value = "INVOKE",
                                             target = "Lnet/minecraft/entity/Entity;getSwimSound()Ljava/lang/String;")))
    private void materiallib$swimSound(Entity self, String sound, float volume, float pitch,
                                       Operation<Void> original) {
        FluidBehavior body = materiallib$body();
        if (body == null || body.hasSwimSounds(self)) original.call(self, sound, volume, pitch);
    }
}
