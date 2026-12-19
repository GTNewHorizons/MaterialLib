package com.ruling_0.materiallib.qa;

import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;

import com.gtnewhorizons.horizonqa.api.SchemeBlockNames;
import com.ruling_0.materiallib.api.BlockMaterialInfo;
import com.ruling_0.materiallib.api.MaterialLibAPI;
import com.ruling_0.materiallib.api.ShapeBlock;
import com.ruling_0.materiallib.api.StackResolver;

/// Names MaterialLib blocks in HorizonQA structure templates as `ml:<Material>:<shapeToken>`, the form [StackResolver]
/// reads, since a block's metadata is its material's index and differs between installs.
public final class MaterialSchemeBlockNames {

    private static final String PREFIX = "ml:";

    private MaterialSchemeBlockNames() {}

    public static void register() {
        SchemeBlockNames.register(PREFIX, MaterialSchemeBlockNames::resolve, MaterialSchemeBlockNames::name);
    }

    private static SchemeBlockNames.BlockRef resolve(String name) {
        String[] parts = name.substring(PREFIX.length())
            .split(":", 2);
        if (parts.length != 2) return null;
        ItemStack stack = StackResolver.getStack(parts[0], parts[1], 1);
        Block block = stack == null ? null : Block.getBlockFromItem(stack.getItem());
        if (!(block instanceof ShapeBlock)) return null;
        return new SchemeBlockNames.BlockRef(Block.blockRegistry.getNameForObject(block), stack.getItemDamage());
    }

    private static String name(Block block, int meta) {
        if (!(block instanceof ShapeBlock shapeBlock)) return null;
        BlockMaterialInfo info = MaterialLibAPI.lookupBlock(block, meta);
        return info == null ? null : PREFIX + info.material()
            .getName() + ":" + shapeBlock.getName();
    }
}
