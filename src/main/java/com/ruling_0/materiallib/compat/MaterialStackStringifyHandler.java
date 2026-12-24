package com.ruling_0.materiallib.compat;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import com.ruling_0.materiallib.api.StackResolver;

import codechicken.nei.api.API;
import codechicken.nei.api.IStackStringifyHandler;
import cpw.mods.fml.common.FMLCommonHandler;

/// Lets NEI config entries such as subsets name a MaterialLib item as `ml:<Material>:<shape>` in place of an id and
/// metadata, resolved through [StackResolver]. The resolved stack takes the metadata MaterialLib currently assigns,
/// ignoring any `Damage` on the entry.
///
/// On the server the entries come from players' chat links, so an entry that resolves to nothing is not logged there.
///
/// Holds NEI types: register it only when NEI is loaded.
public final class MaterialStackStringifyHandler implements IStackStringifyHandler {

    private static final String PREFIX = "ml:";

    private MaterialStackStringifyHandler() {}

    public static void register() {
        API.registerStackStringifyHandler(new MaterialStackStringifyHandler());
    }

    @Override
    public ItemStack convertNBTToItemStack(NBTTagCompound nbtTag) {
        String strId = nbtTag.getString("strId");
        if (!strId.startsWith(PREFIX)) return null;

        String[] parts = strId.split(":");
        if (parts.length != 3) return null;

        int amount = nbtTag.getInteger("Count");
        ItemStack stack = FMLCommonHandler.instance().getEffectiveSide().isServer() ?
            StackResolver.findStack(parts[1], parts[2], amount) : StackResolver.getStack(parts[1], parts[2], amount);
        if (stack != null && nbtTag.hasKey("tag")) {
            stack.setTagCompound((NBTTagCompound) nbtTag.getCompoundTag("tag").copy());
        }
        return stack;
    }
}
