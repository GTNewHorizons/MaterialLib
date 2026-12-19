package com.ruling_0.materiallib.api;

/// Defines a set of textures corresponding to shapes, one per shape. Each must be named `<shape>.png`.
///
/// The `name` of this corresponds to the folder name holding the textures, either `textures/items/materials/<name>/`
/// for items or `textures/blocks/materials/<name>/` for blocks and fluids.
///
/// A shape's art may be a stack of layers drawn back to front: `<shape>.png`, then `<shape>_LAYER1.png`,
/// `<shape>_LAYER2.png`, and upward until a number is absent, then `<shape>_TOP.png` and `<shape>_OVERLAY.png` last
/// where they exist. The first layer and `_TOP` take the material's tint for the shape being drawn.
/// `<shape>_LAYER<n>.png` takes element `n - 1` of [StandardProperties#LAYER_TINTS], or no tint where the list codes
/// none. `_OVERLAY` art carries its own colors and always draws untinted.
///
/// Each part of the stack comes from the first texture set in the material's chain that carries it: the base, the
/// numbered layers as one group, `_TOP`, and `_OVERLAY`. For example, a set carrying only `<shape>_OVERLAY.png` draws
/// its overlay over the base of a fallback set, and a set with a base but no overlay draws the overlay of a fallback
/// set that has one.
///
/// A resource pack reskins one material alone, outranking every texture set, with a file at
/// `assets/materiallib/textures/<items|blocks>/mloverrides/<materialName>/<shape>.png`. `<materialName>` is the
/// material's registry name in its exact case, and `<shape>` is the name the art is filed under inside a texture set. A
/// mod ships override art at the same path under its own domain, which applies while that mod owns the material. With
/// an override base, its `_LAYER<n>`, `_TOP`, and `_OVERLAY` siblings are read from the override location only, and the
/// whole stack draws untinted. Without one, override `_LAYER<n>`, `_TOP`, and `_OVERLAY` files are the first source for
/// those parts, drawn as they are over the texture-set art and never tinted or palette-colored. For example,
/// `mloverrides/Iron/gear_TOP.png` draws over the base and layers of Iron's `gear`. A pack recolors art it does not
/// replace through the tint lang keys instead; see [StandardProperties].
///
/// Every texture MaterialLib looks up, in any domain, is first looked up at the same path in the `materiallib` domain.
/// A file there outranks the file in the path's own domain and draws like that file: tinted or palette-colored as
/// texture-set art, untinted as override art. For example,
/// `assets/materiallib/textures/items/materials/METALLIC/gear.png` replaces the `gear` of every `METALLIC` set, in any
/// mod's domain. The `materiallib` domain is reserved for resource packs. MaterialLib ships only its `empty`
/// placeholder there, and other mods ship nothing.
public final class TextureSet {

    private final String modid;
    private final String name;

    private TextureSet(String modid, String name) {
        this.modid = Names.validate("texture set modid", modid);
        this.name = Names.validate("texture set name", name);
    }

    public static TextureSet of(String modid, String name) {
        return new TextureSet(modid, name);
    }

    public String getModId() { return modid; }

    public String getName() { return name; }

    /// The icon identifier for a shape's texture in this set, e.g. `examplemod:materials/shiny/gear`.
    public String iconPath(String shapeName) {
        return modid + ":materials/" + name + "/" + shapeName;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof TextureSet other && modid.equals(other.modid) && name.equals(other.name);
    }

    @Override
    public int hashCode() {
        return 31 * modid.hashCode() + name.hashCode();
    }

    @Override
    public String toString() {
        return "TextureSet[" + Names.key(modid, name) + "]";
    }
}
