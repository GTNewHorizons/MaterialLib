package com.ruling_0.materiallib.api;

import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;

import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;

import com.ruling_0.materiallib.MaterialLib;
import com.ruling_0.materiallib.api.ShapeOverride.ItemOverride;
import com.ruling_0.materiallib.api.ShapeOverride.NamedFluid;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ModContainer;
import cpw.mods.fml.common.registry.GameRegistry;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import it.unimi.dsi.fastutil.objects.Reference2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;

/// Holds the item, block, or fluid backing every [Shape] and finishes their setup once the material registry has
/// resolved.
///
/// A pair served by an item or block override (see [Material]) keeps the shape in [Material#getShapes] but is not among
/// the shape's served materials. [#getStack] returns the overriding item, and shape consumers still receive the pair. A
/// pair served by a fluid override stays among the served materials, and [#getFluid] returns the other mod's fluid.
public final class ShapeRegistry {

    private static final ShapeRegistry INSTANCE = new ShapeRegistry();

    private final ShapeUnification unification = new ShapeUnification();
    private final OwnedShapes owned = new OwnedShapes();
    private final EmptyContainers emptyContainers = new EmptyContainers();
    private final List<ServedShape> servedShapes = new ObjectArrayList<>();
    private final List<BackedShape> backedShapes = new ObjectArrayList<>();
    private final List<ShapeItem> itemShapes = new ObjectArrayList<>();
    private final List<ShapeItem> itemShapesView = Collections.unmodifiableList(itemShapes);
    private final List<ShapeBlock> blockShapes = new ObjectArrayList<>();
    private final List<ShapeBlock> blockShapesView = Collections.unmodifiableList(blockShapes);
    private final List<ShapeFluid> fluidShapes = new ObjectArrayList<>();
    private final List<ShapeFluid> fluidShapesView = Collections.unmodifiableList(fluidShapes);
    private final List<ShapeFluidInContainer> containerShapes = new ObjectArrayList<>();
    private final Object2ObjectOpenHashMap<String, ShapeType> typeByName = new Object2ObjectOpenHashMap<>();
    private final Object2ObjectOpenHashMap<String, String> blockNameClaims = new Object2ObjectOpenHashMap<>();
    private final ShapeConsumers consumers = new ShapeConsumers();
    private final Object2ObjectOpenHashMap<String, ServedShape> servedByName = new Object2ObjectOpenHashMap<>();
    private final Map<Block, Shape> shapeByBlock = new Reference2ObjectOpenHashMap<>();
    private final Map<Block, String> variantByBlock = new Reference2ObjectOpenHashMap<>();
    private Map<String, String> persistedOwners = new LinkedHashMap<>();
    private Map<String, String> assignedOwners = new LinkedHashMap<>();
    private final PendingOps pendingOps = new PendingOps();
    private final Map<BackedShape, Map<Material, ItemOverride>> overrides = new Reference2ObjectLinkedOpenHashMap<>();
    private final Map<ShapeFluid, Map<Material, NamedFluid>> fluidOverrides = new Reference2ObjectLinkedOpenHashMap<>();
    private volatile OverrideSubstitutions overrideSubstitutions;
    private final Map<Fluid, FluidMaterialInfo> fluidMaterials = new Reference2ObjectOpenHashMap<>();
    private volatile Map<Item, Int2ObjectMap<StackMaterialInfo>> overrideItems;
    private volatile boolean namedOverridesBound;
    private boolean resolved;

    ShapeRegistry() {}

    public static ShapeRegistry instance() {
        return INSTANCE;
    }

    /// The backing item of every item shape, in the order their names were first registered. Only populated once
    /// shapes resolve.
    public List<ShapeItem> getItemShapes() { return itemShapesView; }

    /// The backing block of every block shape, in the order their names were first registered. Only populated
    /// once shapes resolve.
    public List<ShapeBlock> getBlockShapes() { return blockShapesView; }

    /// Every fluid shape, in the order their names were first registered. Only populated once shapes resolve.
    public List<ShapeFluid> getFluidShapes() { return fluidShapesView; }

    ShapeEdit editShape(String modid, String name) {
        return new ShapeEdit(this, modid, name);
    }

    /// Queues a change to the shape owning `name`, looked up and applied when shapes resolve. The shape need not be
    /// registered yet. A name nothing registered by then is skipped with a warning.
    void enqueueShapeOp(String modid, String name, String description, Consumer<ServedShape> op) {
        String edit = description + " " + name + " (from " + modid + ")";
        requireRegistration(edit);
        pendingOps.add(edit, () -> {
            ServedShape target = unification.ownerOf(name);
            if (target == null) {
                MaterialLib.LOG.warn("Skipping edit \"{}\" from {}: no shape named {} is registered", description,
                    modid, name);
                return;
            }
            op.accept(target);
        });
    }

    /// Freezes every candidate's property map, the owners' and the merged-away declarations' alike, so a stale
    /// reference cannot mutate what a consumer has already read.
    private void freezeProperties() {
        for (ServedShape shape : unification.allCandidates()) {
            shape.properties().freeze();
        }
    }

    /// Records a shape as a candidate to own its name and returns the shape to generate. The owner is chosen at
    /// [#resolve], so the returned shape is unified onto the owner's backing object or fluid then.
    Shape register(ServedShape shape) {
        recordRegistration(shape);
        return unification.register(shape);
    }

    /// As [#register], for a shape that loses the election to any candidate not marked low priority.
    Shape registerLowPrio(ServedShape shape) {
        recordRegistration(shape);
        return unification.registerLowPrio(shape);
    }

    /// Records a shape as the sole owner of its name and returns the shape to generate. Resolve fails when any
    /// other shape declares the name.
    Shape registerOwned(ServedShape shape) {
        recordRegistration(shape);
        return unification.register(shape, true);
    }

    private void recordRegistration(ServedShape shape) {
        requireRegistration("register shape " + Names.key(shape.getModId(), shape.getName()));
        recordType(shape.getName(), typeOf(shape));
        claimBlockNames(shape);
    }

    /// Reserves the FML registry names a block shape's backing blocks will register under: the shape name for a
    /// variant-less block shape, or each derived `<shapeName>_<variant>` name (see
    /// [ShapeNaming#variantBlockName]). Shapes sharing a declared name unify onto one backing block, so a name is
    /// only rejected when a different declared name claims the same registry name.
    private void claimBlockNames(Shape shape) {
        if (typeOf(shape) != ShapeType.BLOCK) return;
        if (shape.getVariants().isEmpty()) {
            claimBlockName(shape.getName(), shape.getName());
            return;
        }
        for (String variant : shape.getVariants()) {
            claimBlockName(ShapeNaming.variantBlockName(shape.getName(), variant), shape.getName());
        }
    }

    private void claimBlockName(String registryName, String shapeName) {
        String existing = blockNameClaims.putIfAbsent(registryName, shapeName);
        if (existing != null && !existing.equals(shapeName)) {
            throw new IllegalStateException(
                "Shapes " + existing + " and " + shapeName + " both register a block named " + registryName);
        }
    }

    /// Records a mod's claim on an empty container name and returns its handle. The owner is chosen and the item
    /// registered at [#resolve]; see [MaterialLibAPI#registerEmptyContainer(String, String, String)].
    EmptyContainerHandle registerEmptyContainer(String modid, String name, String iconPath) {
        requireRegistration("register empty container " + Names.key(modid, name));
        EmptyContainerHandle handle = emptyContainers.register(modid, name, iconPath);
        recordType(name, ShapeType.EMPTY_CONTAINER);
        return handle;
    }

    /// Records the type a name backs and rejects a name already declared as a different type. Empty containers
    /// share the shape name namespace because both register their items as `materiallib:<name>`.
    private void recordType(String name, ShapeType type) {
        ShapeType existing = typeByName.get(name);
        if (existing != null && existing != type) {
            throw new IllegalStateException(
                "Shape name " + name + " is declared as both " + existing.label + " and " + type.label +
                    "; a name backs one type only");
        }
        typeByName.put(name, type);
    }

    private static ShapeType typeOf(Shape shape) {
        if (shape instanceof ShapeFluid) return ShapeType.FLUID;
        if (shape instanceof ShapeBlock) return ShapeType.BLOCK;
        if (shape instanceof ShapeBlockVariants) return ShapeType.BLOCK;
        if (shape instanceof ShapeFluidInContainer) return ShapeType.CONTAINER;
        if (shape instanceof ShapeItem) return ShapeType.ITEM;
        throw new IllegalArgumentException(shape + " is not a registerable shape type");
    }

    private enum ShapeType {

        ITEM("an item shape"),
        BLOCK("a block shape"),
        FLUID("a fluid shape"),
        CONTAINER("a fluid container shape"),
        EMPTY_CONTAINER("an empty container item");

        private final String label;

        ShapeType(String label) {
            this.label = label;
        }
    }

    /// Records a consumer to invoke during `phase` for every material generating the shape named `shapeName`.
    void registerConsumer(ShapeConsumers.Phase phase, String modid, String shapeName, ShapeConsumer consumer) {
        requireRegistration("register a shape consumer targeting " + shapeName);
        consumers.register(phase, modid, shapeName, consumer);
    }

    /// Sets the persisted shape owners to honor at resolve, loaded from the instance-global store. Must be set
    /// before resolve.
    void setPersistedOwners(Map<String, String> owners) {
        requireRegistration("set persisted shape owners");
        this.persistedOwners = new LinkedHashMap<>(owners);
    }

    /// The full owner assignment after resolve: every persisted entry (including names whose owning mod is absent
    /// this session) plus the owners chosen this session.
    Map<String, String> getAssignedOwners() {
        requireResolved("read assigned shape owners");
        return Collections.unmodifiableMap(assignedOwners);
    }

    /// The itemstack of `material` in `shape`, with the given stack size, routed to the shape's canonical backing
    /// object. The shape must be a backed shape that `material` generates.
    ItemStack getStack(Material material, Shape shape, int amount) {
        ItemStack stack = findStack(material, shape, amount);
        if (stack == null) {
            throw new IllegalArgumentException(
                "Material " + material.getKey() + " does not generate shape " +
                    unification.canonical(shape));
        }
        return stack;
    }

    /// Same as [#getStack(Material, Shape, int)], but null when `material` does not generate `shape`.
    ItemStack findStack(Material material, Shape shape, int amount) {
        requireResolved("build an itemstack");
        Shape canonical = unification.canonical(shape);
        if (!(canonical instanceof BackedShape backed)) {
            throw new IllegalArgumentException(canonical + " is not a backed item or block shape");
        }
        ItemStack overridden = overrideStack(material, backed, amount);
        if (overridden != null) return overridden;
        return backed.serves(material) ? backed.getStack(material, amount) : null;
    }

    /// The overriding stack of `material` in the canonical `shape` with size `amount`, or null when MaterialLib mints
    /// the pair.
    ItemStack overrideStack(Material material, BackedShape shape, int amount) {
        Map<Material, ItemOverride> byMaterial = overrides.get(shape);
        ItemOverride override = byMaterial == null ? null : byMaterial.get(material);
        if (override == null) return null;
        ItemStack stack = override.itemStack();
        stack.stackSize = amount;
        return stack;
    }

    /// Binds every fluid override not yet bound by a lookup. Throws [IllegalStateException] for a name matching no
    /// fluid. Invoked once by MaterialLib's init handler; other mods must not call this.
    public void bindFluidOverrides() {
        requireResolved("bind fluid overrides");
        for (Map.Entry<ShapeFluid, Map<Material, NamedFluid>> shapeEntry : fluidOverrides.entrySet()) {
            ShapeFluid shape = shapeEntry.getKey();
            for (Map.Entry<Material, NamedFluid> entry : shapeEntry.getValue().entrySet()) {
                if (shape.fluid(entry.getKey()) == null) bindFluidOverride(shape, entry.getKey(), entry.getValue());
            }
        }
    }

    /// Serves `material` in `shape` with the fluid `override` names, and registers it in the containers of `shape`.
    private void bindFluidOverride(ShapeFluid shape, Material material, NamedFluid override) {
        Fluid fluid = override.fluid();
        shape.bindOverride(material, fluid);
        fluidMaterials.putIfAbsent(fluid, new FluidMaterialInfo(shape, material));
        for (ShapeFluidInContainer container : containerShapes) {
            if (unification.canonical(container.getFluidShape()) == shape && container.serves(material)) {
                container.registerContainer(shape, material);
            }
        }
    }

    /// Binds every override naming another mod's item and registers it in the oredict. Throws [IllegalStateException]
    /// for a name matching no item or block. Invoked once by MaterialLib's init handler; other mods must not call this.
    public void bindNamedOverrides() {
        requireResolved("bind shape overrides");
        forEachOverride((shape, material, override) -> {
            if (override instanceof ItemOverride.Named) registerOreDictionary(shape, material, override.itemStack());
        });
        namedOverridesBound = true;
        overrideItems = null;
    }

    /// The saved-data rewrite for overridden pairs, rebuilt on first use after [#invalidateOverrideSubstitutions].
    public OverrideSubstitutions overrideSubstitutions() {
        requireResolved("read shape override substitutions");
        OverrideSubstitutions substitutions = overrideSubstitutions;
        if (substitutions == null) {
            substitutions = new OverrideSubstitutions(overrides);
            overrideSubstitutions = substitutions;
        }
        return substitutions;
    }

    /// Drops the substitutions built from the previous numeric id mapping.
    public void invalidateOverrideSubstitutions() {
        overrideSubstitutions = null;
    }

    /// The content hash of every applied override, or empty when nothing is overridden.
    String getOverrideDigest() {
        requireResolved("fingerprint shape overrides");
        List<String> lines = new ObjectArrayList<>();
        forEachOverride(
            (shape, material, override) -> lines
                .add(material.getName() + "\t" + shape.getName() + "\t" + override.describe()));
        if (lines.isEmpty()) return "";
        Collections.sort(lines);
        return MaterialRegistry.contentHash(lines);
    }

    private void forEachOverride(OverrideVisitor visitor) {
        for (Map.Entry<BackedShape, Map<Material, ItemOverride>> shapeEntry : overrides.entrySet()) {
            for (Map.Entry<Material, ItemOverride> entry : shapeEntry.getValue().entrySet()) {
                visitor.visit(shapeEntry.getKey(), entry.getKey(), entry.getValue());
            }
        }
    }

    private interface OverrideVisitor {

        void visit(BackedShape shape, Material material, ItemOverride override);
    }

    /// The itemstack of `material` in the given variant of `shape`, with the given stack size. The shape must be
    /// a block shape declared with [BlockShapeBuilder#variants] that `material` generates.
    ItemStack getStack(Material material, Shape shape, String variant, int amount) {
        requireResolved("build an itemstack");
        Shape canonical = unification.canonical(shape);
        if (!(canonical instanceof ShapeBlockVariants variants)) {
            throw new IllegalArgumentException(canonical + " is not a variant block shape");
        }
        requireServes(variants, material);
        return variants.getStack(material, variant, amount);
    }

    /// The backing block of a variant-less block shape. The shape must be a block shape declared with no
    /// variants.
    Block getBlock(Shape shape) {
        requireResolved("look up a block");
        Shape canonical = unification.canonical(shape);
        if (!(canonical instanceof ShapeBlock block)) {
            throw new IllegalArgumentException(canonical + " is not a variant-less block shape");
        }
        return block;
    }

    /// The backing block of one variant of a block shape declared with [BlockShapeBuilder#variants]. Fails when
    /// `variant` was not declared.
    Block getBlock(Shape shape, String variant) {
        requireResolved("look up a block");
        Shape canonical = unification.canonical(shape);
        if (!(canonical instanceof ShapeBlockVariants variants)) {
            throw new IllegalArgumentException(canonical + " is not a variant block shape");
        }
        return variants.blockFor(variant);
    }

    /// The backing item of the item shape owning `name`, or null when no shape owns that name; a fluid-container
    /// shape (see [ShapeFluidInContainer]) is an item shape and is returned. Fails when the name is owned by a
    /// block or fluid shape. See [ShapeItem#getMaterialIcon].
    public ShapeItem getItemShape(String name) {
        requireResolved("look up a shape by name");
        ServedShape shape = servedByName.get(name);
        if (shape == null) return null;
        if (!(shape instanceof ShapeItem item)) {
            throw new IllegalArgumentException(shape + " is not an item shape");
        }
        return item;
    }

    /// The backing block of the variant-less block shape owning `name`, or null when no shape owns that name.
    /// Fails when the name is owned by an item or fluid shape, or by a block shape declared with
    /// [BlockShapeBuilder#variants] -- address those through [#getBlockShape(String, String)].
    public ShapeBlock getBlockShape(String name) {
        requireResolved("look up a shape by name");
        ServedShape shape = servedByName.get(name);
        if (shape == null) return null;
        if (!(shape instanceof ShapeBlock block)) {
            throw new IllegalArgumentException(shape + " is not a variant-less block shape");
        }
        return block;
    }

    /// The backing block of one variant of the block shape owning `name`, or null when no shape owns that name.
    /// Fails when the name is owned by an item or fluid shape, by a variant-less block shape, or when `variant`
    /// was not declared.
    public ShapeBlock getBlockShape(String name, String variant) {
        requireResolved("look up a shape by name");
        ServedShape shape = servedByName.get(name);
        if (shape == null) return null;
        if (!(shape instanceof ShapeBlockVariants variants)) {
            throw new IllegalArgumentException(shape + " is not a variant block shape");
        }
        return variants.blockFor(variant);
    }

    /// The shape, variant, and material a MaterialLib block encodes at the given metadata, or null when `block`
    /// was not registered by MaterialLib; see [BlockMaterialInfo] for the result's null fields.
    BlockMaterialInfo lookupBlock(Block block, int metadata) {
        requireResolved("look up a block");
        Shape shape = shapeByBlock.get(block);
        if (shape == null) return null;
        Material material = MaterialRegistry.instance().getMaterialByIndex(metadata);
        return new BlockMaterialInfo(shape, variantByBlock.get(block), material);
    }

    /// The shape, variant, and material `stack` stands for, or null when it is neither a MaterialLib item or block
    /// nor an override's item. See [StackMaterialInfo] for the result's null fields.
    StackMaterialInfo lookupStack(ItemStack stack) {
        requireResolved("look up an item stack");
        if (stack == null || stack.getItem() == null) return null;
        Item item = stack.getItem();
        if (item instanceof ShapeItem shape) {
            return new StackMaterialInfo(shape, null,
                MaterialRegistry.instance().getMaterialByIndex(stack.getItemDamage()));
        }
        if (item instanceof ItemBlock itemBlock) {
            BlockMaterialInfo block = lookupBlock(itemBlock.field_150939_a, stack.getItemDamage());
            if (block != null) return new StackMaterialInfo(block.shape(), block.variant(), block.material());
        }
        Int2ObjectMap<StackMaterialInfo> byMeta = overrideItems().get(item);
        return byMeta == null ? null : byMeta.get(stack.getItemDamage());
    }

    /// The pair each override's item stands for, keyed by item and metadata. Named overrides join once
    /// [#bindNamedOverrides] has run.
    private Map<Item, Int2ObjectMap<StackMaterialInfo>> overrideItems() {
        Map<Item, Int2ObjectMap<StackMaterialInfo>> items = overrideItems;
        if (items == null) {
            Map<Item, Int2ObjectMap<StackMaterialInfo>> built = new Reference2ObjectOpenHashMap<>();
            boolean includeNamed = namedOverridesBound;
            forEachOverride((shape, material, override) -> {
                if (override instanceof ItemOverride.Named && !includeNamed) return;
                ItemStack stack = override.itemStack();
                built.computeIfAbsent(stack.getItem(), item -> new Int2ObjectOpenHashMap<>())
                    .putIfAbsent(stack.getItemDamage(), new StackMaterialInfo(shape, null, material));
            });
            items = built;
            overrideItems = items;
        }
        return items;
    }

    /// The item, block and fluid overrides serving `material`'s shapes as sorted ';'-joined `shape=override` pairs, or
    /// empty before shapes resolve.
    String describeOverrides(Material material) {
        if (!resolved) return "";
        List<String> pairs = new ObjectArrayList<>();
        forEachOverride((shape, overridden, override) -> {
            if (overridden == material) pairs.add(describePair(shape, override));
        });
        fluidOverrides.forEach((shape, byMaterial) -> {
            ShapeOverride override = byMaterial.get(material);
            if (override != null) pairs.add(describePair(shape, override));
        });
        pairs.sort(null);
        return String.join(";", pairs);
    }

    private static String describePair(Shape shape, ShapeOverride override) {
        return Names.key(shape.getModId(), shape.getName()) + "=" + override.describe();
    }

    /// The fluid shape and material `fluid` serves, or null when it serves none.
    FluidMaterialInfo lookupFluid(Fluid fluid) {
        requireResolved("look up a fluid");
        return fluid == null ? null : fluidMaterials.get(fluid);
    }

    /// The fluid registered for `material` in `shape`, or null when the material does not generate it. The shape
    /// must be a fluid shape.
    Fluid getFluid(Material material, Shape shape) {
        requireResolved("look up a fluid");
        Shape canonical = unification.canonical(shape);
        if (!(canonical instanceof ShapeFluid fluid)) {
            throw new IllegalArgumentException(canonical + " is not a fluid shape");
        }
        requireBound(fluid, material);
        return fluid.fluid(material);
    }

    /// The fluid stack of `material` in `shape`, with the given volume in millibuckets, routed to the shape's
    /// canonical fluid. The shape must be a fluid shape that `material` generates.
    FluidStack getFluidStack(Material material, Shape shape, int amount) {
        FluidStack stack = findFluidStack(material, shape, amount);
        if (stack == null) {
            throw new IllegalArgumentException(
                "Material " + material.getKey() + " does not generate fluid shape " + unification.canonical(shape));
        }
        return stack;
    }

    /// Same as [#getFluidStack(Material, Shape, int)], but null when `material` does not generate `shape`.
    FluidStack findFluidStack(Material material, Shape shape, int amount) {
        requireResolved("build a fluid stack");
        Shape canonical = unification.canonical(shape);
        if (!(canonical instanceof ShapeFluid fluid)) {
            throw new IllegalArgumentException(canonical + " is not a fluid shape");
        }
        if (!fluid.serves(material)) return null;
        requireBound(fluid, material);
        return fluid.fluidStack(material, amount);
    }

    /// Binds a pair's fluid override at the first lookup after its mod registers the fluid. Rejects a lookup made
    /// before the fluid is registered.
    private void requireBound(ShapeFluid fluid, Material material) {
        NamedFluid override = fluidOverrides.getOrDefault(fluid, Map.of()).get(material);
        if (override == null || fluid.fluid(material) != null) return;
        if (FluidRegistry.getFluid(override.fluidName()) == null) {
            throw new IllegalStateException(
                material.getKey() + " in " + fluid + " is served by fluid override " + override.describe() +
                    ", whose fluid is not registered yet");
        }
        bindFluidOverride(fluid, material, override);
    }

    /// Rejects a material that does not generate a shape.
    private static void requireServes(ServedShape shape, Material material) {
        if (!shape.serves(material)) {
            throw new IllegalArgumentException("Material " + material.getKey() + " does not generate shape " + shape);
        }
    }

    /// Picks each name's owner, folds the merged-away declarations' properties and callbacks into it, applies the
    /// queued [ShapeEdit]s, registers the owner's backing object and the item behind each empty container, binds each
    /// shape to the materials that generate it, registers fluids, the blocks of placeable fluids, and the fluid
    /// container mappings, and registers the oredict entries. An owned item or block shape is excepted: its mod
    /// registers its backing object, oredict entries, and container mappings through [#registerShapeWithGame].
    ///
    /// Properties merge before the edits drain, as in [MaterialRegistry#resolve], so an edit overrides what any
    /// declaration set. Invoked by MaterialLib's preInit handler after [MaterialRegistry#resolve]; other mods must
    /// not call this.
    public void resolve() {
        requireRegistration("resolve shapes");
        MaterialRegistry.instance().requireResolved("resolve shapes", "");
        assignedOwners = unification.resolve(persistedOwners);
        unification.mergeDeclarations();
        pendingOps.drain();
        freezeProperties();
        collectCanonicalShapes();
        for (Material material : MaterialRegistry.instance().getMaterials()) {
            material.unifyShapes(unification::canonical);
        }
        registerEmptyContainers();
        bindServedMaterials();
        registerFluids();
        registerFluidBlocks();
        registerFluidContainers();
        registerOreDictionary();
        resolved = true;
        MaterialLib.LOG.info("Resolved {} item shapes, {} block shapes, and {} fluid shapes", itemShapes.size(),
            blockShapes.size(), fluidShapes.size());
    }

    /// Registers an owned item or block shape with the game, followed by its oredict entries and, for a
    /// fluid-in-container shape, its container mappings. Throws [IllegalStateException] unless shapes have resolved,
    /// `shape` is owned and not yet registered, the active mod is the shape's mod, and `shape` is not a [ShapeFluid].
    /// Invoked through [MaterialLibAPI#registerShapeWithGame].
    void registerShapeWithGame(Shape shape) {
        if (!(shape instanceof BackedShape backed)) {
            throw new IllegalStateException(
                "Cannot register fluid shape " + shape.getModId() + ":" + shape.getName() +
                    " through registerShapeWithGame.");
        }
        if (!resolved) {
            throw new IllegalStateException(
                "Cannot register " + shape.getModId() + ":" + shape.getName() +
                    " with the game before shapes resolve. Call registerShapeWithGame from " + shape.getModId() +
                    "'s preInit, and declare required-after:materiallib in its dependencies.");
        }
        ModContainer active = Loader.instance().activeModContainer();
        owned.markRegistered(shape, active == null ? null : active.getModId());
        backed.registerWithGame();
        registerOreDictionary(backed);
        if (backed instanceof ShapeFluidInContainer container) registerFluidContainers(container);
    }

    /// Throws [IllegalStateException] naming each owned shape whose mod has not registered it with the game.
    /// Invoked by MaterialLib's init handler; other mods must not call this.
    public void requireOwnedShapesRegistered() {
        owned.requireAllRegistered();
    }

    /// Runs every init-phase shape consumer once per (shape, material) pair for the shape it targets.
    /// Invoked once by MaterialLib's init handler; other mods must not call this.
    public void runInitConsumers() {
        requireResolved("run shape consumers");
        consumers.run(ShapeConsumers.Phase.INIT, servedByName, this::generatingMaterials);
    }

    /// Runs every postInit-phase shape consumer once per (shape, material) pair for the shape it targets.
    /// Invoked once by MaterialLib's postInit handler; other mods must not call this.
    public void runPostInitConsumers() {
        requireResolved("run shape consumers");
        consumers.run(ShapeConsumers.Phase.POST_INIT, servedByName, this::generatingMaterials);
    }

    /// Sorts every canonical shape into its type and registers each backing item or block with FML under
    /// MaterialLib's domain (`materiallib:<name>`), except owned shapes, which their mod registers through
    /// [#registerShapeWithGame]. The domain is MaterialLib's because this runs in MaterialLib's preInit handler (FML
    /// restriction). Fluid shapes register their Forge fluids, and fluid containers their container mappings, later --
    /// once served materials are known.
    private void collectCanonicalShapes() {
        for (ServedShape served : unification.canonicalShapes()) {
            servedShapes.add(served);
            servedByName.put(served.getName(), served);
            if (served instanceof ShapeFluid fluid) {
                fluidShapes.add(fluid);
            }
            else if (served instanceof BackedShape backed) {
                if (unification.isOwned(backed)) owned.add(backed);
                else backed.registerWithGame();
                backedShapes.add(backed);
                if (backed instanceof ShapeItem item) {
                    itemShapes.add(item);
                    if (item instanceof ShapeFluidInContainer container) {
                        containerShapes.add(container);
                    }
                }
                else if (backed instanceof ShapeBlock block) {
                    blockShapes.add(block);
                    shapeByBlock.put(block, block);
                }
                else if (backed instanceof ShapeBlockVariants variants) {
                    for (String variant : variants.getVariants()) {
                        ShapeBlock block = variants.blockFor(variant);
                        blockShapes.add(block);
                        shapeByBlock.put(block, variants);
                        variantByBlock.put(block, variant);
                    }
                }
                else {
                    throw new IllegalStateException(
                        backed + " is a backed shape but neither an item nor a block shape");
                }
            }
            else {
                throw new IllegalStateException(
                    served + " is a served shape but neither backed nor a fluid.");
            }
        }
    }

    /// Creates and registers the item behind each empty container name under MaterialLib's domain
    /// (`materiallib:<name>`), and binds every handle registered for that name to it.
    private void registerEmptyContainers() {
        Map<String, EmptyContainerHandle> owners = emptyContainers.chooseOwners();
        for (Map.Entry<String, EmptyContainerHandle> entry : owners.entrySet()) {
            String name = entry.getKey();
            EmptyContainerHandle canonical = entry.getValue();
            Item item = new EmptyContainerItem(canonical.getModId(), name, canonical.iconPathOrDefault());
            GameRegistry.registerItem(item, name);
            FluidContainerDispenseBehavior.registerFor(item);
            for (EmptyContainerHandle handle : emptyContainers.candidatesOf(name)) {
                handle.bind(item);
            }
        }
        MaterialLib.LOG.info("Registered {} empty container items", owners.size());
    }

    private void requireRegistration(String what) {
        if (resolved) {
            throw new IllegalStateException(
                "Cannot " + what + ": shapes have already resolved. Registration happens inside a " +
                    "MaterialRegistrationEvent handler subscribed during construction");
        }
    }

    void requireResolved(String what) {
        if (!resolved) {
            throw new IllegalStateException(
                "Cannot " + what + ": shapes have not resolved yet. They are available once MaterialLib's " +
                    "preInit has resolved them");
        }
    }

    private void bindServedMaterials() {
        Map<ServedShape, List<Material>> served = new Reference2ObjectLinkedOpenHashMap<>();
        for (ServedShape shape : servedShapes) {
            served.put(shape, new ObjectArrayList<>());
        }
        Predicate<String> modLoaded = modid -> "minecraft".equals(modid) || Loader.isModLoaded(modid);
        for (Material material : MaterialRegistry.instance().getMaterials()) {
            for (Shape shape : material.getShapes()) {
                Shape canonical = unification.canonical(shape);
                List<Material> materials = served.get(canonical);
                if (materials == null) {
                    throw new IllegalStateException(
                        "Material " + material.getKey() + " generates shape " + shape +
                            " which was never registered through MaterialLibAPI");
                }
                ShapeOverride override = material.chooseOverride(canonical, unification::canonical, modLoaded);
                if (override == null) {
                    materials.add(material);
                }
                else if (override instanceof NamedFluid fluidOverride) {
                    if (canonical instanceof ShapeFluid fluid) {
                        fluidOverrides.computeIfAbsent(fluid, key -> new Reference2ObjectLinkedOpenHashMap<>())
                            .put(material, fluidOverride);
                    }
                    else {
                        MaterialLib.LOG.warn(
                            "Ignoring the fluid override of {} in {}: only fluid shapes take a fluid override",
                            material.getKey(),
                            canonical);
                    }
                    materials.add(material);
                }
                else if (override instanceof ItemOverride itemOverride && isOverridable(canonical)) {
                    overrides.computeIfAbsent((BackedShape) canonical, key -> new Reference2ObjectLinkedOpenHashMap<>())
                        .put(material, itemOverride);
                }
                else {
                    MaterialLib.LOG.warn(
                        "Ignoring the override of {} in {}: only item shapes and variant-less block shapes can be " +
                            "overridden",
                        material.getKey(),
                        canonical);
                    materials.add(material);
                }
            }
            for (Shape declared : material.overriddenShapeDeclarations()) {
                if (!material.getShapes().contains(declared) &&
                    !material.getShapes().contains(unification.canonical(declared))) {
                    MaterialLib.LOG.info(
                        "Ignoring the override of {} in {}: the material does not generate that shape",
                        material.getKey(),
                        declared);
                }
            }
        }
        Comparator<Material> byIndex = Comparator.comparingInt(Material::getIndex);
        for (Map.Entry<ServedShape, List<Material>> entry : served.entrySet()) {
            Material[] materials = entry.getValue().toArray(new Material[0]);
            Arrays.sort(materials, byIndex);
            entry.getKey().bindServedMaterials(materials);
        }
    }

    /// The materials generating `shape` in index order, including pairs a shape override serves.
    private Material[] generatingMaterials(ServedShape shape) {
        Map<Material, ItemOverride> overridden = overrides.get(shape);
        if (overridden == null) return shape.getServedMaterials();
        List<Material> materials = new ObjectArrayList<>(shape.getServedMaterials());
        materials.addAll(overridden.keySet());
        materials.sort(Comparator.comparingInt(Material::getIndex));
        return materials.toArray(new Material[0]);
    }

    private static boolean isOverridable(Shape canonical) {
        return canonical instanceof ShapeBlock ||
            (canonical instanceof ShapeItem && !(canonical instanceof ShapeFluidInContainer));
    }

    private void registerFluids() {
        Set<String> usedFluidNames = new ObjectOpenHashSet<>();
        for (ShapeFluid fluid : fluidShapes) {
            logCandidateDivergence(fluid);
            fluid.registerFluids(usedFluidNames, fluidOverrides.getOrDefault(fluid, Map.of()));
            for (Material material : fluid.getServedMaterials()) {
                Fluid registered = fluid.fluid(material);
                if (registered != null) fluidMaterials.putIfAbsent(registered, new FluidMaterialInfo(fluid, material));
            }
        }
    }

    private void registerFluidBlocks() {
        int count = 0;
        for (ShapeFluid fluid : fluidShapes) {
            count += fluid.registerBlocks();
        }
        MaterialLib.LOG.info("Registered {} placeable fluid blocks", count);
    }

    /// Logs the divergence of each fluid shape that lost the election for `canonical`'s name; see
    /// [ShapeFluid#logCandidateDivergence]. Runs once served materials are bound.
    private void logCandidateDivergence(ShapeFluid canonical) {
        for (Shape candidate : unification.candidatesOf(canonical)) {
            if (candidate != canonical && candidate instanceof ShapeFluid candidateFluid) {
                canonical.logCandidateDivergence(candidateFluid);
            }
        }
    }

    /// Registers each fluid-in-container shape's container mappings, first enforcing that every material
    /// generating a container also generates the container's fluid shape.
    private void registerFluidContainers() {
        for (ShapeFluidInContainer container : containerShapes) {
            if (!owned.contains(container)) registerFluidContainers(container);
        }
        MaterialLib.LOG.info("Registered fluid containers for {} shapes", containerShapes.size());
    }

    private void registerFluidContainers(ShapeFluidInContainer container) {
        Shape canonical = unification.canonical(container.getFluidShape());
        if (!(canonical instanceof ShapeFluid fluid)) {
            throw new IllegalStateException(
                container + " names " + canonical + " as a fluid, which is not a fluid shape");
        }
        for (Material material : container.getServedMaterials()) {
            if (!fluid.serves(material)) {
                throw new IllegalStateException(
                    "Material " + material.getKey() + " generates fluid-in-container shape " + container +
                        " but not its fluid shape " + fluid);
            }
        }
        container.registerContainers(fluid);
    }

    private void registerOreDictionary() {
        for (BackedShape shape : backedShapes) {
            if (!owned.contains(shape)) registerOreDictionary(shape);
        }
        forEachOverride((shape, material, override) -> {
            if (override instanceof ItemOverride.Eager) registerOreDictionary(shape, material, override.itemStack());
        });
    }

    private static void registerOreDictionary(BackedShape shape) {
        for (Material material : shape.getServedMaterials()) {
            ItemStack stack = shape.getStack(material, 1);
            for (String prefix : shape.getOreDicts()) {
                OreDictionary.registerOre(prefix + material.getName(), stack);
            }
        }
    }

    /// Registers an overriding stack under the shape's oredict names, skipping a name it already carries.
    private static void registerOreDictionary(BackedShape shape, Material material, ItemStack stack) {
        for (String prefix : shape.getOreDicts()) {
            String name = prefix + material.getName();
            boolean present = false;
            for (ItemStack registered : OreDictionary.getOres(name)) {
                if (OreDictionary.itemMatches(registered, stack, false)) present = true;
            }
            if (!present) OreDictionary.registerOre(name, stack);
        }
    }
}
