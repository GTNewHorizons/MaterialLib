package com.ruling_0.materiallib.api;

import java.util.BitSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.util.IIcon;

import com.gtnewhorizon.gtnhlib.util.ResourceUtil;
import com.ruling_0.materiallib.MaterialLib;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;

/// The per-material icon layer stacks of an item or block shape, keyed by material index. Once [#bind] has run, [#get]
/// and [#layer] never return null: an index that bound no icon resolves to the transparent [#EMPTY_ICON] placeholder.
/// See [TextureSet] for the files a stack is built from and the tints its layers take. A resource-pack file at
/// [#overridePath] reskins a single material, outranks every other source, and draws untinted ([#isOverride]).
/// [#resolvePath] gives the full source order. Without an override base, the base, the numbered layers as one group,
/// the `_TOP`, and the `_OVERLAY` each come from the first source carrying them, the override location first. Override
/// parts over other art draw untinted ([#isOverrideLayer]). Every path is tried in [#PREFERRED_DOMAIN] before its own
/// domain.
///
/// On a palette-enabled instance, a material with a palette png ([PaletteRef]) whose art resolved from a texture set
/// binds the sprites from [PaletteSprites#bake] in place of the stack. Every layer then reports white from
/// [#layerColor] ([#isPaletteBaked]). Override parts are composited as drawn. A stack with an override base or any part
/// from the per-material path is never baked.
final class ShapeIcons {

    /// The transparent placeholder icon path, present on both the item and block atlases.
    static final String EMPTY_ICON = MaterialLib.MODID + ":empty";

    /// The suffix marking a shape texture's companion overlay layer, appended to the base icon path.
    static final String OVERLAY_SUFFIX = "_OVERLAY";

    /// The suffix marking a shape texture's companion top layer, appended to the base icon path. The top layer draws
    /// over the numbered layers and under the overlay.
    static final String TOP_SUFFIX = "_TOP";

    /// The suffix marking one numbered layer of a shape texture, appended to the base icon path together with the
    /// layer's 1-based number.
    static final String LAYER_SUFFIX = "_LAYER";

    /// The directory holding resource-pack override art inside a resource domain; see [#overridePath].
    static final String OVERRIDE_DIR = "mloverrides/";

    /// The domain used to override normal domains in paths.
    static final String PREFERRED_DOMAIN = MaterialLib.MODID;

    private static final Set<String> UNBOUND_WARNINGS = new ObjectOpenHashSet<>();

    /// The texture paths of one material's stack, in draw order: the resolved base, the numbered layers above it, the
    /// `_TOP`, and the `_OVERLAY`. `top` and `overlay` are null when the stack lacks that layer.
    record StackPaths(String base, List<String> layers, String top, String overlay) {

        /// The layers above the base that a palette recolors, in draw order: the numbered layers, then the `_TOP`.
        List<String> paletteLayers() {
            if (top == null) return layers;
            List<String> paletteLayers = new ObjectArrayList<>(layers);
            paletteLayers.add(top);
            return paletteLayers;
        }
    }

    /// The icons baked for one stack, in draw order, and whether the last of them is the uncolored `_OVERLAY`. More
    /// than one icon means the stack draws in passes.
    record PaletteIcons(IIcon[] icons, boolean endsWithOverlay) {}

    /// Bakes one stack of art through `material`'s palette, or returns null to leave the material on the tint path.
    interface PaletteBinder {

        PaletteIcons bake(IIconRegister register, boolean isItem, StackPaths stack, Material material);
    }

    private final Int2ObjectMap<IIcon[]> layersByIndex = new Int2ObjectOpenHashMap<>();
    private final Int2ObjectMap<StackPaths> tintedStacks = new Int2ObjectOpenHashMap<>();
    private final IntOpenHashSet topIndices = new IntOpenHashSet();
    private final IntOpenHashSet overlayIndices = new IntOpenHashSet();
    private final IntOpenHashSet overrideIndices = new IntOpenHashSet();
    private final Int2ObjectMap<BitSet> overrideLayers = new Int2ObjectOpenHashMap<>();
    private final IntOpenHashSet paletteIndices = new IntOpenHashSet();
    private final boolean isItem;
    private final Predicate<String> exists;
    private final boolean paletteEnabled;
    private PaletteBinder paletteBinder;
    private IIcon emptyIcon;

    ShapeIcons(boolean isItem) {
        this(isItem, path -> textureExists(path, isItem), null, false);
    }

    /// As [#ShapeIcons(boolean)], with `exists` deciding whether an icon path names a file on this atlas.
    ShapeIcons(boolean isItem, Predicate<String> exists) {
        this(isItem, exists, null, false);
    }

    /// As [#ShapeIcons(boolean)], baking the art of a material with a palette png when `paletteEnabled`.
    ShapeIcons(boolean isItem, boolean paletteEnabled) {
        this(isItem, path -> textureExists(path, isItem), null, paletteEnabled);
    }

    /// As [#ShapeIcons(boolean, Predicate)], baking through `binder` rather than through the client's atlas.
    ShapeIcons(boolean isItem, Predicate<String> exists, PaletteBinder binder) {
        this(isItem, exists, binder, true);
    }

    private ShapeIcons(boolean isItem, Predicate<String> exists, PaletteBinder binder, boolean paletteEnabled) {
        this.isItem = isItem;
        this.exists = exists;
        this.paletteBinder = binder;
        this.paletteEnabled = paletteEnabled;
    }

    /// As [#bind(IIconRegister, Material[], List)], for a single shape name.
    void bind(IIconRegister register, Material[] materials, String shapeName) {
        bind(register, materials, List.of(shapeName));
    }

    /// Registers the icon stack of each served material, from the highest-priority source that resolves a name in
    /// `shapeNameCandidates` (see [#resolvePath]). A variant block shape passes
    /// `<shapeName>_<variant>` before `<shapeName>`, so a variant needs no texture of its own unless it looks
    /// different from the plain shape.
    void bind(IIconRegister register, Material[] materials, List<String> shapeNameCandidates) {
        bind(register, materials, shapeNameCandidates, null);
    }

    /// As [#bind(IIconRegister, Material[], List)], additionally trying `perMaterialIconPath` for each material
    /// ahead of the texture-set candidates; see [#resolvePath]. A null `perMaterialIconPath` skips that source.
    void bind(IIconRegister register, Material[] materials, List<String> shapeNameCandidates,
              Function<Material, String> perMaterialIconPath) {
        if (paletteBinder == null && paletteEnabled) paletteBinder = PaletteSprites::bake;
        bindPlaceholder(register);
        List<String> unbound = null;
        int generating = 0;
        for (Material material : materials) {
            boolean marker = isMarker(material);
            if (!marker) generating++;
            String perMaterial = perMaterialIconPath != null ? perMaterialIconPath.apply(material) : null;
            String path = resolvePath(material, shapeNameCandidates, ignored -> perMaterial, this::checkResLoc);
            if (path == null) {
                if (!marker) {
                    if (unbound == null) unbound = new ObjectArrayList<>();
                    unbound.add(material.getKey());
                }
                continue;
            }
            int index = material.getIndex();
            List<String> roots = isOverridePath(path) ?
                preferredFirst(overridePath(material, path.substring(path.lastIndexOf('/') + 1))) :
                roots(material, shapeNameCandidates, perMaterial);
            StackPaths stack = discoverStack(path, roots);
            if (isOverridePath(path)) {
                overrideIndices.add(index);
            }
            else if (paletteBinder != null && !hasPartFrom(stack, perMaterial)) {
                PaletteIcons baked = paletteBinder.bake(register, isItem, stack, material);
                if (baked != null) {
                    layersByIndex.put(index, baked.icons());
                    paletteIndices.add(index);
                    if (baked.endsWithOverlay()) overlayIndices.add(index);
                    continue;
                }
            }
            IIcon[] icons = registerStack(register, index, stack);
            layersByIndex.put(index, icons);
            if (icons.length > 1) tintedStacks.put(index, stack);
        }
        warnUnbound(unbound, generating, shapeNameCandidates);
    }

    /// Binds only the transparent placeholder, dropping any per-material stacks. Every lookup then resolves it.
    /// See [MaterialLibClient#deferIconBinding].
    void bindPlaceholder(IIconRegister register) {
        layersByIndex.clear();
        tintedStacks.clear();
        topIndices.clear();
        overlayIndices.clear();
        overrideIndices.clear();
        overrideLayers.clear();
        paletteIndices.clear();
        emptyIcon = register.registerIcon(EMPTY_ICON);
    }

    /// Whether `material` generates no shape, as an oredict marker material that never draws.
    private static boolean isMarker(Material material) {
        return material.getShapes().isEmpty();
    }

    /// Warns once per distinct message, since shapes can share art names and every resource reload binds again.
    private void warnUnbound(List<String> unbound, int total, List<String> shapeNameCandidates) {
        if (unbound == null) return;
        int examples = Math.min(unbound.size(), 5);
        String warning = "No " + (isItem ? "item" : "block") + " icon resolved under " + shapeNameCandidates + " for " +
            unbound.size() + "/" + total + " materials (e.g. " + String.join(", ", unbound.subList(0, examples)) + ")";
        if (UNBOUND_WARNINGS.add(warning)) MaterialLib.LOG.warn(warning);
    }

    /// The first layer's icon for a material index, or the empty placeholder if none resolved.
    IIcon get(int index) {
        return layer(index, 0);
    }

    /// The icon at `layer` of a material index's stack, or the empty placeholder outside the stack's bounds.
    IIcon layer(int index, int layer) {
        IIcon[] layers = layersByIndex.get(index);
        return layers != null && layer >= 0 && layer < layers.length ? layers[layer] : emptyIcon;
    }

    /// The number of layers bound for a material index, at least one: an index that bound no icon reports the
    /// single placeholder layer [#get] resolves.
    int layerCount(int index) {
        IIcon[] layers = layersByIndex.get(index);
        return layers != null ? layers.length : 1;
    }

    /// The paths of a material index's stack when it binds more than one layer through the tint path, else null.
    StackPaths tintedStack(int index) {
        return tintedStacks.get(index);
    }

    /// Whether `layer` is the trailing `_OVERLAY` layer of a material index's stack.
    boolean isOverlayLayer(int index, int layer) {
        return overlayIndices.contains(index) && layer == layerCount(index) - 1;
    }

    /// Whether `layer` of a material index's stack takes the base's tint: the base itself and the `_TOP` layer, unless
    /// drawn from the override location ([#isOverrideLayer]).
    boolean takesBaseTint(int index, int layer) {
        if (isOverrideLayer(index, layer)) return false;
        if (layer == 0) return true;
        int top = layerCount(index) - (overlayIndices.contains(index) ? 2 : 1);
        return topIndices.contains(index) && layer == top;
    }

    /// Whether a material index's stack is built on a resource-pack override base, taking every part from the override
    /// location.
    boolean isOverride(int index) {
        return overrideIndices.contains(index);
    }

    /// Whether `layer` of a material index's stack came from the resource-pack override location.
    boolean isOverrideLayer(int index, int layer) {
        if (isOverride(index)) return true;
        BitSet layers = overrideLayers.get(index);
        return layers != null && layers.get(layer);
    }

    /// Whether the icon bound for a material index was baked through the material's palette ([PaletteRef]).
    boolean isPaletteBaked(int index) {
        return paletteIndices.contains(index);
    }

    /// Whether the stack bound for a material index carries its own colors; see [ShapeItem#drawsUntinted].
    boolean drawsUntinted(int index) {
        return isOverride(index) || isPaletteBaked(index);
    }

    /// The ARGB tint `material`'s stack takes at `layer`; see [ShapeItem#getMaterialLayerColor].
    int layerColor(Material material, int layer) {
        int index = material.getIndex();
        if (drawsUntinted(index) || isOverrideLayer(index, layer)) return 0xFFFFFFFF;
        if (takesBaseTint(index, layer)) return MaterialTints.color(material, StandardProperties.TINT);
        if (isOverlayLayer(index, layer)) return 0xFFFFFFFF;
        return MaterialTints.layerColor(material, layer);
    }

    /// The resource-pack override icon path for `material`'s art filed under `shapeName`, in the domain of the
    /// material's mod.
    static String overridePath(Material material, String shapeName) {
        return material.getModId() + ":" + OVERRIDE_DIR + material.getName() + "/" + shapeName;
    }

    /// Whether icon `path` lies in its domain's override directory.
    static boolean isOverridePath(String path) {
        return path.startsWith(OVERRIDE_DIR, path.indexOf(':') + 1);
    }

    /// `path` in [#PREFERRED_DOMAIN], then `path` itself. Only `path` when it already lies in that domain. A path
    /// without a domain lies in `minecraft`.
    static List<String> preferredFirst(String path) {
        int colon = path.indexOf(':');
        String preferred = PREFERRED_DOMAIN + ":" + path.substring(colon + 1);
        return preferred.equals(path) ? List.of(path) : List.of(preferred, path);
    }

    /// The first of [#preferredFirst]`(path)` whose texture file exists on the item atlas, or the block atlas when
    /// `isItem` is false. Null when neither exists.
    static String preferredExisting(String path, boolean isItem) {
        for (String candidate : preferredFirst(path)) {
            if (textureExists(candidate, isItem)) return candidate;
        }
        return null;
    }

    /// The icon path of the highest-priority source that carries a name in `shapeNameCandidates` whose texture
    /// file `exists` accepts, or null when every source misses. Sources run in order: the resource-pack override
    /// ([#overridePath]), `perMaterialIconPath` when non-null, [StandardProperties#TEXTURE_SET],
    /// [StandardProperties#FALLBACK_TEXTURE_SETS] in list order, then the texture set and fallbacks of each
    /// other declaration of the material. Each source is tried in [#PREFERRED_DOMAIN] before its own domain. Within
    /// one source, earlier candidate names win. Source-major order keeps a material's own plain-shape texture ahead of
    /// a lower source's variant texture.
    static String resolvePath(Material material, List<String> shapeNameCandidates,
                              Function<Material, String> perMaterialIconPath, Predicate<String> exists) {
        String perMaterial = perMaterialIconPath != null ? perMaterialIconPath.apply(material) : null;
        for (String root : roots(material, shapeNameCandidates, perMaterial)) {
            if (exists.test(root)) return root;
        }
        return null;
    }

    /// Whether any part of `stack` sits at `root` or at its [#PREFERRED_DOMAIN] counterpart. `root` may be null.
    private static boolean hasPartFrom(StackPaths stack, String root) {
        if (root == null) return false;
        for (String path : preferredFirst(root)) {
            if (stack.base().equals(path) || stack.layers().contains(path + LAYER_SUFFIX + 1) ||
                Objects.equals(stack.top(), path + TOP_SUFFIX) ||
                Objects.equals(stack.overlay(), path + OVERLAY_SUFFIX)) return true;
        }
        return false;
    }

    /// The icon paths that `material`'s art and the parts of its stack may sit at, in [#resolvePath]'s source order,
    /// each preceded by its [#PREFERRED_DOMAIN] counterpart.
    private static List<String> roots(Material material, List<String> shapeNameCandidates, String perMaterial) {
        List<String> sources = new ObjectArrayList<>();
        for (String shapeName : shapeNameCandidates) {
            sources.add(overridePath(material, shapeName));
        }
        if (perMaterial != null) sources.add(perMaterial);
        addSetRoots(sources, material.getProperty(StandardProperties.TEXTURE_SET),
            material.getProperty(StandardProperties.FALLBACK_TEXTURE_SETS), shapeNameCandidates);
        for (MaterialDeclaration other : material.otherDeclarations()) {
            addSetRoots(sources, other.property(StandardProperties.TEXTURE_SET),
                other.property(StandardProperties.FALLBACK_TEXTURE_SETS), shapeNameCandidates);
        }
        List<String> roots = new ObjectArrayList<>(sources.size() * 2);
        for (String source : sources) {
            roots.addAll(preferredFirst(source));
        }
        return roots;
    }

    private static void addSetRoots(List<String> roots, TextureSet textureSet, List<TextureSet> fallbacks,
                                    List<String> shapeNameCandidates) {
        addSetRoots(roots, textureSet, shapeNameCandidates);
        if (fallbacks == null) return;
        for (TextureSet fallback : fallbacks) {
            addSetRoots(roots, fallback, shapeNameCandidates);
        }
    }

    private static void addSetRoots(List<String> roots, TextureSet textureSet, List<String> shapeNameCandidates) {
        if (textureSet == null) return;
        for (String shapeName : shapeNameCandidates) {
            roots.add(textureSet.iconPath(shapeName));
        }
    }

    /// The stack over the resolved `base`. The numbered layers come as one group from the first of `roots` carrying
    /// `_LAYER1`, probed upward from 1 until a number is absent. The top layer and the overlay each come from the
    /// first of `roots` carrying them. See [TextureSet] for the files a stack is built from.
    private StackPaths discoverStack(String base, List<String> roots) {
        List<String> layers = new ObjectArrayList<>();
        String layerRoot = firstRootWith(roots, LAYER_SUFFIX + 1);
        if (layerRoot != null) {
            for (int number = 1;; number++) {
                String layerPath = layerRoot + LAYER_SUFFIX + number;
                if (!checkResLoc(layerPath)) break;
                layers.add(layerPath);
            }
        }
        String topRoot = firstRootWith(roots, TOP_SUFFIX);
        String overlayRoot = firstRootWith(roots, OVERLAY_SUFFIX);
        return new StackPaths(base, layers, topRoot != null ? topRoot + TOP_SUFFIX : null,
            overlayRoot != null ? overlayRoot + OVERLAY_SUFFIX : null);
    }

    private String firstRootWith(List<String> roots, String suffix) {
        for (String root : roots) {
            if (checkResLoc(root + suffix)) return root;
        }
        return null;
    }

    /// Registers `stack`'s art for a material index and returns its icons in draw order.
    private IIcon[] registerStack(IIconRegister register, int index, StackPaths stack) {
        List<String> paths = new ObjectArrayList<>();
        paths.add(stack.base());
        paths.addAll(stack.layers());
        if (stack.top() != null) {
            paths.add(stack.top());
            topIndices.add(index);
        }
        if (stack.overlay() != null) {
            paths.add(stack.overlay());
            overlayIndices.add(index);
        }
        IIcon[] icons = new IIcon[paths.size()];
        BitSet overrides = new BitSet();
        for (int layer = 0; layer < icons.length; layer++) {
            icons[layer] = register.registerIcon(paths.get(layer));
            if (isOverridePath(paths.get(layer))) overrides.set(layer);
        }
        if (!overrides.isEmpty()) overrideLayers.put(index, overrides);
        return icons;
    }

    private boolean checkResLoc(String path) {
        return exists.test(path);
    }

    /// Whether the texture file for icon `path` exists on the item atlas, or the block atlas when `isItem` is false.
    static boolean textureExists(String path, boolean isItem) {
        if (isOverridePath(path) && !OverrideTextures.mayExist(path, isItem)) return false;
        if (isItem) return ResourceUtil.resourceExists(ResourceUtil.getCompleteItemTextureResourceLocation(path));
        else return ResourceUtil.resourceExists(ResourceUtil.getCompleteBlockTextureResourceLocation(path));
    }
}
