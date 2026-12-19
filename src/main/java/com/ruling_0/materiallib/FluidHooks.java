package com.ruling_0.materiallib;

import java.util.Random;
import java.util.function.Predicate;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import net.minecraftforge.fluids.FluidRegistry;

import com.ruling_0.materiallib.api.FluidBehavior;
import com.ruling_0.materiallib.api.ShapeFluidBlock;

/// The logic behind MaterialLib's fluid behavior mixins, which ask a placed fluid's [FluidBehavior] wherever vanilla
/// asks whether a block is water or lava.
///
/// An entity's body behavior is tallied into a [FluidTally] during vanilla's water scan
/// (`World.handleMaterialAcceleration`). The scan can run twice in one tick, so the body's push, fall, and burning
/// effects apply once per tick.
public final class FluidHooks {

    private FluidHooks() {}

    /// Tallies `block` at (`x`, `y`, `z`) into `entity`'s water check of `box`.
    public static void tally(World world, ShapeFluidBlock block, int x, int y, int z, AxisAlignedBB box,
                             Entity entity) {
        float filled = block.filledFraction(world.getBlockMetadata(x, y, z));
        double volume = overlap(box.minX, box.maxX, x, x + 1) *
            overlap(box.minY, box.maxY, bottom(y, filled), top(y, filled)) * overlap(box.minZ, box.maxZ, z, z + 1);
        if (volume <= 0) return;
        FluidBehavior behavior = block.getBehavior();
        FluidTally tally = ((EntityFluidState) entity).materiallib$tallyForWrite();
        tally.add(behavior, volume, behavior.burnsEntities(entity));
        if (behavior.canPushEntity(entity) && entity.isPushedByWater()) {
            block.velocityToAddToEntity(world, x, y, z, entity, tally.flow());
        }
    }

    /// Ends `entity`'s water check and elects its body behavior. Applies the body's push and fall modifier, and burns
    /// the entity when a tallied fluid burns.
    public static void finishTally(Entity entity, boolean vanillaWater) {
        FluidTally tally = ((EntityFluidState) entity).materiallib$tally();
        if (tally == null) return;
        tally.finish(vanillaWater);
        FluidBehavior body = tally.body();
        if ((body != null || tally.burns()) && tally.claimEffects(entity.ticksExisted)) {
            if (body != null) applyBody(entity, body, tally.flow());
            if (tally.burns()) ((EntityFluidState) entity).materiallib$burnAsInLava();
        }
        tally.clearFlow();
    }

    private static void applyBody(Entity entity, FluidBehavior body, Vec3 flow) {
        entity.fallDistance *= body.getFallDistanceModifier(entity);
        if (flow.lengthVector() <= 0) return;
        Vec3 push = flow.normalize();
        double scale = body.motionScale(entity);
        entity.motionX += push.xCoord * scale;
        entity.motionY += push.yCoord * scale;
        entity.motionZ += push.zCoord * scale;
    }

    /// Plays vanilla's entry splash for `entity`, with `sound`.
    public static void splash(Entity entity, String sound) {
        Random random = entity.worldObj.rand;
        double speed = Math.sqrt(entity.motionX * entity.motionX * 0.2 + entity.motionY * entity.motionY +
            entity.motionZ * entity.motionZ * 0.2) * 0.2;
        entity.playSound(sound, (float) Math.min(1, speed), 1 + (random.nextFloat() - random.nextFloat()) * 0.4F);
        double surface = Math.floor(entity.boundingBox.minY) + 1;
        for (int i = 0; i < 1 + entity.width * 20; i++) {
            double dx = (random.nextFloat() * 2 - 1) * entity.width;
            double dz = (random.nextFloat() * 2 - 1) * entity.width;
            entity.worldObj.spawnParticle("splash", entity.posX + dx, surface, entity.posZ + dz, entity.motionX,
                entity.motionY, entity.motionZ);
        }
    }

    private static double bottom(int y, float filled) {
        return filled >= 0 ? y : y + 1 + filled;
    }

    private static double top(int y, float filled) {
        return filled >= 0 ? y + filled : y + 1;
    }

    private static double overlap(double min, double max, double blockMin, double blockMax) {
        return Math.max(0, Math.min(max, blockMax) - Math.max(min, blockMin));
    }

    public static boolean isWater(Block block) {
        return block instanceof ShapeFluidBlock fluid && fluid.getBehavior().isWater();
    }

    /// The block pathfinding sees in place of `block`: vanilla water, lava, or air for a placed fluid, by its path
    /// type, and `block` itself otherwise.
    public static Block pathBlock(Block block, Entity entity) {
        if (!(block instanceof ShapeFluidBlock fluid)) return block;
        return switch (fluid.getBehavior().getPathType(entity)) {
            case WATER -> Blocks.water;
            case LAVA -> Blocks.lava;
            case OPEN -> Blocks.air;
        };
    }

    /// The density of vanilla liquid `block` in Forge's fluid registry: lava's for lava, and water's otherwise.
    public static int vanillaDensity(Block block) {
        return block.getMaterial() == Material.lava ? FluidRegistry.LAVA.getDensity() :
            FluidRegistry.WATER.getDensity();
    }

    /// Whether a placed fluid whose behavior passes `test` fills any part of `box`.
    public static boolean anyInBox(World world, AxisAlignedBB box, Predicate<FluidBehavior> test) {
        int minX = MathHelper.floor_double(box.minX), maxX = MathHelper.floor_double(box.maxX + 1);
        int minY = MathHelper.floor_double(box.minY), maxY = MathHelper.floor_double(box.maxY + 1);
        int minZ = MathHelper.floor_double(box.minZ), maxZ = MathHelper.floor_double(box.maxZ + 1);
        for (int x = minX; x < maxX; x++) {
            for (int y = minY; y < maxY; y++) {
                for (int z = minZ; z < maxZ; z++) {
                    if (!(world.getBlock(x, y, z) instanceof ShapeFluidBlock fluid) ||
                        !test.test(fluid.getBehavior())) {
                        continue;
                    }
                    float filled = fluid.filledFraction(world.getBlockMetadata(x, y, z));
                    if (top(y, filled) > box.minY && bottom(y, filled) < box.maxY) return true;
                }
            }
        }
        return false;
    }
}
