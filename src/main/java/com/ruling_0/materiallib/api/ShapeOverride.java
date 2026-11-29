package com.ruling_0.materiallib.api;

import java.util.function.Predicate;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;

import cpw.mods.fml.common.registry.GameRegistry;

/// The foreign item serving a (material, shape) pair in place of one MaterialLib mints, declared through
/// [MaterialBuilder#addShapeOverride(Shape, Item)] and its overloads, or the foreign fluid serving a fluid shape,
/// declared through [MaterialBuilder#addFluidOverride].
///
/// An item or block passed as an object is held as an [Eager] stack. One named by registry name is held as [Named] and
/// binds at MaterialLib's init. A [NamedFluid] binds on the pair's first lookup once its fluid is registered, or at
/// MaterialLib's init.
sealed interface ShapeOverride {

    /// Whether the override's mod is present this session.
    boolean isAvailable(Predicate<String> modLoaded);

    /// The item stack with size 1, a fresh copy each call. Throws [IllegalStateException] for a [Named] override whose
    /// name matches no registered item or block.
    ItemStack resolve();

    /// The stable identity of the override: `modid:name:meta` for an item, `modid:fluidName` for a fluid.
    String describe();

    /// An item stack already known.
    record Eager(ItemStack stack) implements ShapeOverride {

        public Eager {
            stack = stack.copy();
            stack.stackSize = 1;
        }

        @Override
        public boolean isAvailable(Predicate<String> modLoaded) {
            return true;
        }

        @Override
        public ItemStack resolve() {
            return stack.copy();
        }

        @Override
        public String describe() {
            return Item.itemRegistry.getNameForObject(stack.getItem()) + ":" + stack.getItemDamage();
        }
    }

    /// An item or block named by its registry name, looked up on first use and then kept.
    final class Named implements ShapeOverride {

        private final String modid;
        private final String itemName;
        private final int meta;
        private ItemStack stack;

        Named(String modid, String itemName, int meta) {
            this.modid = modid;
            this.itemName = itemName;
            this.meta = meta;
        }

        @Override
        public boolean isAvailable(Predicate<String> modLoaded) {
            return modLoaded.test(modid);
        }

        @Override
        public ItemStack resolve() {
            if (stack == null) {
                Item item = GameRegistry.findItem(modid, itemName);
                if (item == null) {
                    Block block = GameRegistry.findBlock(modid, itemName);
                    item = block == null ? null : Item.getItemFromBlock(block);
                }
                if (item == null) {
                    throw new IllegalStateException(
                        "Shape override " + describe() + " names no item or block registered during preInit.");
                }
                stack = new ItemStack(item, 1, meta);
            }
            return stack.copy();
        }

        @Override
        public String describe() {
            return modid + ":" + itemName + ":" + meta;
        }
    }

    /// Another mod's fluid, named by its Forge fluid name.
    record NamedFluid(String modid, String fluidName) implements ShapeOverride {

        @Override
        public boolean isAvailable(Predicate<String> modLoaded) {
            return modLoaded.test(modid);
        }

        /// Throws [UnsupportedOperationException]: a fluid override serves no item.
        @Override
        public ItemStack resolve() {
            throw new UnsupportedOperationException("Fluid override " + describe() + " serves no item");
        }

        @Override
        public String describe() {
            return modid + ":" + fluidName;
        }

        /// The fluid registered under [#fluidName]. Throws [IllegalStateException] when none is.
        Fluid fluid() {
            Fluid fluid = FluidRegistry.getFluid(fluidName);
            if (fluid == null)
                throw new IllegalStateException("Fluid override " + describe() + " names no registered fluid");
            return fluid;
        }
    }
}
