package com.ruling_0.materiallib.api;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/// Builds and registers a simple block [Shape] backed by a [ShapeBlock]. Obtained from [MaterialLibAPI#newBlockShape]
/// and finished with [#build]. Mods needing custom block behavior subclass [ShapeBlock] instead and register through
/// [MaterialLibAPI#registerBlockShape]. Building fails if a [#variantBase] is declared without [#variants].
public final class BlockShapeBuilder extends ShapeBuilder<BlockShapeBuilder> {

    private String[] oreDicts;
    private String iconName;
    private String[] variants;
    private final Map<String, String> variantBases = new LinkedHashMap<>();
    private BlockDropFunction dropsFn;
    private BlockFloatFunction hardnessFn;
    private BlockFloatFunction resistanceFn;
    private BlockHarvestLevelFunction harvestLevelFn;
    private String harvestTool;
    private BlockPositionCallback onPlace;
    private BlockPositionCallback onBreak;
    private boolean beaconBase;
    private boolean creatureSpawns = true;
    private IconPather iconPather;

    BlockShapeBuilder(String modid, String name) {
        super(modid, name, "Block shape");
    }

    /// Sets the oredict prefixes; the material name is appended to each (e.g. `block` -> `blockIron`). Pass several
    /// to register the block under each. Defaults to the shape name. At least one prefix is required.
    public BlockShapeBuilder oreDict(String... prefixes) {
        this.oreDicts = prefixes;
        return this;
    }

    /// Sets the name this shape's textures are filed under inside each texture set, defaulting to the shape name,
    /// so several shapes can share one art file (e.g. every item-pipe size drawing the matching fluid-pipe art).
    /// A shape with [#variants] extends the alias per variant the same way it extends the shape name, trying
    /// `<alias>_<variant>` before `<alias>`. Under shape unification the owning declaration's alias wins; see
    /// [ShapeUnification].
    public BlockShapeBuilder iconName(String iconName) {
        this.iconName = Objects.requireNonNull(iconName, "iconName must not be null");
        return this;
    }

    /// Declares the shape's variants, e.g. the stone types an ore shape generates against. Each variant registers
    /// its own backing block, named `<shapeName>_<variant>` (see [ShapeNaming#variantBlockName]), sharing the
    /// materials the shape generates but able to differ in texture (see [ShapeIcons]) and behavior (see
    /// [#drops], [#hardness], [#resistance], [#harvestLevel]). Omit this call for a shape with no variants, the
    /// common case. At least one name is required, and names must be unique, valid identifiers.
    /// Shapes sharing this shape's name must declare the identical variant list, or unification fails loudly; see
    /// [ShapeUnification]. [MaterialLibAPI#getStack(Material, Shape, int)] and oredict registration use the first
    /// declared variant; [MaterialLibAPI#getStack(Material, Shape, String, int)] and
    /// [MaterialLibAPI#getBlock(Shape, String)] address a specific one.
    public BlockShapeBuilder variants(String... variants) {
        this.variants = variants;
        return this;
    }

    /// Declares the untinted background texture drawn under `variant`'s tinted material icon (e.g. the stone
    /// background of an ore), as a `domain:path` icon identifier (`"minecraft:stone"`) independent of any
    /// material's texture set; the `blocks/` folder is implicit (see
    /// [com.gtnewhorizon.gtnhlib.util.ResourceUtil#getCompleteBlockTextureResourceLocation]).
    /// [ShapeBlockRenderingHandler] composites the two layers. Optional -- a variant with no base texture renders
    /// as a single tinted layer. `variant` must be one of the names passed to [#variants].
    public BlockShapeBuilder variantBase(String variant, String texture) {
        Objects.requireNonNull(variant, "variant must not be null");
        if (texture == null || texture.isEmpty()) {
            throw new IllegalArgumentException("variant base texture must not be null or empty");
        }
        variantBases.put(variant, texture);
        return this;
    }

    /// Overrides what a block of this shape drops when broken, replacing the default of dropping the placed
    /// block itself (e.g. a small ore dropping an item, never the block).
    public BlockShapeBuilder drops(BlockDropFunction drops) {
        this.dropsFn = Objects.requireNonNull(drops, "drops must not be null");
        return this;
    }

    /// Overrides a block of this shape's hardness (mining speed), replacing the default of `5.0`.
    public BlockShapeBuilder hardness(BlockFloatFunction hardness) {
        this.hardnessFn = Objects.requireNonNull(hardness, "hardness must not be null");
        return this;
    }

    /// Overrides a block of this shape's explosion resistance, replacing the default of `10.0`. Values are in
    /// [net.minecraft.block.Block#setResistance] units, so `10.0F` matches the unhooked default.
    public BlockShapeBuilder resistance(BlockFloatFunction resistance) {
        this.resistanceFn = Objects.requireNonNull(resistance, "resistance must not be null");
        return this;
    }

    /// Overrides a block of this shape's required harvest level, replacing the vanilla default of none required.
    /// Setting a hook declares the block's harvest tool class as `pickaxe` unless [#harvestTool] overrides it.
    public BlockShapeBuilder harvestLevel(BlockHarvestLevelFunction harvestLevel) {
        this.harvestLevelFn = Objects.requireNonNull(harvestLevel, "harvestLevel must not be null");
        return this;
    }

    /// Sets the tool class whose tools harvest a block of this shape (e.g. `wrench`), replacing the `pickaxe`
    /// class a [#harvestLevel] hook declares by default. The class is matched verbatim against tool items'
    /// declared classes. Without a [#harvestLevel] hook, any tool of the class harvests the block.
    public BlockShapeBuilder harvestTool(String tool) {
        Objects.requireNonNull(tool, "tool must not be null");
        if (tool.isEmpty()) {
            throw new IllegalArgumentException("harvest tool class must not be empty");
        }
        this.harvestTool = tool;
        return this;
    }

    /// Runs `callback` on the server after a block of this shape is placed in the world. A second call replaces the
    /// first.
    public BlockShapeBuilder onPlace(BlockPositionCallback callback) {
        this.onPlace = Objects.requireNonNull(callback, "callback must not be null");
        return this;
    }

    /// Runs `callback` on the server when a block of this shape is broken or replaced, once the world holds the
    /// replacing block. A second call replaces the first.
    public BlockShapeBuilder onBreak(BlockPositionCallback callback) {
        this.onBreak = Objects.requireNonNull(callback, "callback must not be null");
        return this;
    }

    /// Lets a pyramid of this shape's blocks power a beacon. Blocks are not beacon bases by default.
    public BlockShapeBuilder beaconBase() {
        this.beaconBase = true;
        return this;
    }

    /// Stops creatures spawning on top of this shape's blocks. Creatures spawn as vanilla allows by default.
    public BlockShapeBuilder disableCreatureSpawns() {
        this.creatureSpawns = false;
        return this;
    }

    /// Sets the per-material icon path override, tried ahead of the material's texture set; see [IconPather].
    public BlockShapeBuilder iconPath(IconPather pather) {
        this.iconPather = Objects.requireNonNull(pather, "pather must not be null");
        return this;
    }

    @Override
    void validate() {
        if (variants == null && !variantBases.isEmpty()) {
            throw new IllegalStateException(
                label() + " declares a variant base texture but no variants; call variants(...) before build()");
        }
    }

    @Override
    ServedShape create() {
        String[] prefixes = prefixesOrName(oreDicts);
        BlockBehavior behavior = new BlockBehavior(
            dropsFn,
            hardnessFn,
            resistanceFn,
            harvestLevelFn,
            harvestTool,
            onPlace,
            onBreak,
            beaconBase,
            creatureSpawns);
        if (variants != null) {
            return ShapeBlockVariants
                .create(modid, name, prefixes, List.of(variants), variantBases, behavior, iconPather, iconName);
        }
        ShapeBlock shape = new ShapeBlock(modid, name, prefixes, null, null, null, behavior, iconPather);
        if (iconName != null) {
            shape.setIconName(iconName);
        }
        return shape;
    }
}
