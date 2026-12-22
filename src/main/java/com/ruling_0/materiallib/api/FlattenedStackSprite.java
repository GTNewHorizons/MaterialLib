package com.ruling_0.materiallib.api;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.IIcon;
import net.minecraft.util.ResourceLocation;

import com.ruling_0.materiallib.MaterialLib;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/// A block atlas sprite holding a tinted icon stack flattened into one texture: each part multiplied by its tint, then
/// drawn over the parts below it. It gives renderers that draw a single icon the look of the whole stack; see
/// [ShapeBlock#getIcon].
///
/// Baking runs in Forge's custom-loader hook, like [PaletteAtlasSprite], and reads textures through
/// [PaletteSprites#art]. Animation follows the base texture's `.mcmeta`.
@SideOnly(Side.CLIENT)
final class FlattenedStackSprite extends TextureAtlasSprite {

    private final List<String> paths;
    private final int[] tints;

    private FlattenedStackSprite(String name, List<String> paths, int[] tints) {
        super(name);
        this.paths = paths;
        this.tints = tints;
    }

    /// The flattened sprite of `stack` with one RGB tint per part in draw order, or null when `register` is not a
    /// texture atlas or the stack cannot flatten ([PaletteArt#layout]). A sprite already on the atlas for the same
    /// parts and tints is reused.
    static IIcon register(IIconRegister register, ShapeIcons.StackPaths stack, int[] tints) {
        if (!(register instanceof TextureMap map)) return null;
        PaletteArt.Layout layout = PaletteSprites.art()
            .layout(Minecraft.getMinecraft().getResourceManager(), false, stack);
        if (!layout.flattened() || !layout.layers().equals(stack.paletteLayers()) ||
            !Objects.equals(layout.overlay(), stack.overlay())) return null;
        List<String> paths = new ArrayList<>();
        paths.add(stack.base());
        paths.addAll(stack.paletteLayers());
        if (stack.overlay() != null) paths.add(stack.overlay());
        if (paths.size() != tints.length) return null;
        String name = MaterialLib.MODID + ":flattened/" +
            Integer.toHexString(31 * paths.hashCode() + Arrays.hashCode(tints));
        TextureAtlasSprite bound = map.getTextureExtry(name);
        if (bound != null) return bound;
        FlattenedStackSprite sprite = new FlattenedStackSprite(name, List.copyOf(paths), tints.clone());
        map.setTextureEntry(name, sprite);
        return sprite;
    }

    @Override
    public boolean hasCustomLoader(IResourceManager manager, ResourceLocation location) {
        return true;
    }

    @Override
    public boolean load(IResourceManager manager, ResourceLocation location) {
        try {
            PaletteArt art = PaletteSprites.art();
            List<int[]> parts = new ArrayList<>(paths.size());
            for (String path : paths) {
                parts.add(art.get(manager, PaletteArt.location(false, path)).argb());
            }
            PaletteArt.Texture base = art.get(manager, PaletteArt.location(false, paths.get(0)));
            loadSprite(PaletteAtlasSprite.frameLadder(PaletteArt.image(flatten(parts, tints), base.width(),
                base.height()), Minecraft.getMinecraft().gameSettings.mipmapLevels), base.animation(),
                Minecraft.getMinecraft().gameSettings.anisotropicFiltering > 1);
            return false;
        }
        catch (IOException | RuntimeException e) {
            MaterialLib.LOG.error("Could not bake {}", getIconName(), e);
            return true;
        }
    }

    /// `parts`, in draw order and of equal size, each multiplied by the RGB tint at the same position in `tints` and
    /// drawn over the ones before it.
    static int[] flatten(List<int[]> parts, int[] tints) {
        int[] pixels = new int[parts.get(0).length];
        for (int part = 0; part < parts.size(); part++) {
            PaletteBaker.compositeOver(pixels, tint(parts.get(part), tints[part]));
        }
        return pixels;
    }

    private static int[] tint(int[] art, int rgb) {
        if ((rgb & 0xFFFFFF) == 0xFFFFFF) return art;
        int red = rgb >> 16 & 0xFF;
        int green = rgb >> 8 & 0xFF;
        int blue = rgb & 0xFF;
        int[] tinted = new int[art.length];
        for (int i = 0; i < art.length; i++) {
            int pixel = art[i];
            tinted[i] = pixel & 0xFF000000 | ((pixel >> 16 & 0xFF) * red + 127) / 255 << 16 |
                ((pixel >> 8 & 0xFF) * green + 127) / 255 << 8 | ((pixel & 0xFF) * blue + 127) / 255;
        }
        return tinted;
    }
}
