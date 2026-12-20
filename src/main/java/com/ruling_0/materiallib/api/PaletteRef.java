package com.ruling_0.materiallib.api;

import java.util.List;
import java.util.function.Predicate;

import net.minecraft.util.ResourceLocation;

import com.ruling_0.materiallib.MaterialLib;

/// A material's palette png, `assets/<modid>/textures/palettes/<name>.png`, under the modid of one of the material's
/// declarations ([#find]). The README describes the palette format.
record PaletteRef(String modid, String name) {

    /// The palette of `material`: the first png accepted by `exists`, looked up under [ShapeIcons#PREFERRED_DOMAIN],
    /// the owner's modid, and then each other declaration's modid in [ShapeIcons#resolvePath]'s order. Null when no
    /// png exists.
    static PaletteRef find(Material material, Predicate<ResourceLocation> exists) {
        PaletteRef preferred = new PaletteRef(ShapeIcons.PREFERRED_DOMAIN, material.getName());
        if (exists.test(preferred.png())) return preferred;
        PaletteRef owner = new PaletteRef(material.getModId(), material.getName());
        if (exists.test(owner.png())) return owner;
        for (MaterialDeclaration other : material.otherDeclarations()) {
            PaletteRef palette = new PaletteRef(other.modid(), material.getName());
            if (exists.test(palette.png())) return palette;
        }
        return null;
    }

    /// The location of the palette png.
    ResourceLocation png() {
        return new ResourceLocation(modid, "textures/palettes/" + name + ".png");
    }

    /// The atlas name of the sprite baked through this palette from the textures at `paths`, flattened in order.
    /// `mlbaked/` should not match a file on disk, so the name always reaches the baking loader.
    String bakedIconName(List<String> paths) {
        return MaterialLib.MODID + ":mlbaked/" + String.join("+", paths).replace(':', '/') + "/" + modid + "/" + name;
    }
}
