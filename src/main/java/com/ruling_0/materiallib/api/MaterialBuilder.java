package com.ruling_0.materiallib.api;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import com.ruling_0.materiallib.api.ShapeOverride.ItemOverride;
import com.ruling_0.materiallib.api.ShapeOverride.NamedFluid;

import it.unimi.dsi.fastutil.objects.Reference2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;

/// Builds and registers a [Material]. Obtained from [MaterialLibAPI#newMaterial] and finished with [#build],
/// which registers the material and must be called inside the mod's [MaterialRegistrationEvent] handler.
public final class MaterialBuilder {

    private final MaterialRegistry registry;
    private final String modid;
    private final String name;
    private final TextureSet textureSet;
    private final Map<Property<?>, Object> properties = new Reference2ObjectLinkedOpenHashMap<>();
    private final Set<Shape> shapes = new ReferenceLinkedOpenHashSet<>();
    private final Set<Shape> removedShapes = new ReferenceLinkedOpenHashSet<>();
    private final List<String[]> familyKeys = new ArrayList<>();
    private final List<String> tooltipLines = new ArrayList<>(2);
    private final Map<Shape, ShapeOverride> shapeOverrides = new Reference2ObjectLinkedOpenHashMap<>();
    private boolean lowPrio;
    private boolean built;

    MaterialBuilder(MaterialRegistry registry, String modid, String name, TextureSet textureSet) {
        this.registry = registry;
        this.modid = Names.validate("material modid", modid);
        this.name = Names.validate("material name", name);
        this.textureSet = Objects.requireNonNull(textureSet, "textureSet must not be null");
    }

    /// Sets [StandardProperties#TINT], the ARGB tint applied to the material's textures.
    public MaterialBuilder setTint(int tint) {
        return setProperty(StandardProperties.TINT, tint);
    }

    /// Sets [StandardProperties#LAYER_TINTS], the ARGB tints of the shape textures' numbered icon layers, the
    /// first tinting `_LAYER1`.
    public MaterialBuilder setLayerTints(int... tints) {
        Integer[] boxed = new Integer[tints.length];
        for (int i = 0; i < tints.length; i++) {
            boxed[i] = tints[i];
        }
        return setProperty(StandardProperties.LAYER_TINTS, List.of(boxed));
    }

    /// Sets [StandardProperties#FLUID_TINT], the ARGB tint applied to a fluid shape's fill icon in place of
    /// [StandardProperties#TINT].
    public MaterialBuilder setFluidTint(int fluidTint) {
        return setProperty(StandardProperties.FLUID_TINT, fluidTint);
    }

    /// Sets [StandardProperties#FALLBACK_TEXTURE_SETS], the texture sets tried in order when a shape's texture is
    /// missing from the material's own set.
    public MaterialBuilder setFallbackTextureSets(TextureSet... sets) {
        return setProperty(StandardProperties.FALLBACK_TEXTURE_SETS, List.of(sets));
    }

    /// Sets [StandardProperties#LOCALIZATION_KEY], the translation key of the material's display name.
    public MaterialBuilder setLocalizationKey(String key) {
        return setProperty(StandardProperties.LOCALIZATION_KEY, key);
    }

    /// Marks whether the material's fluid in `fluid` can be placed in the world from a container shape that places
    /// fluid (see [ShapeFluidInContainer]). The default is false.
    ///
    /// Has no effect unless the material generates `fluid` with its own fluid, not one from a fluid override. Rejects a
    /// non-fluid shape.
    ///
    /// Turning a pair off removes its block, and worlds holding that block report it missing on load.
    public MaterialBuilder setPlaceable(Shape fluid, boolean placeable) {
        FluidPlacement.requireFluidShape(fluid);
        return setProperty(FluidPlacement.placeableProperty(fluid.getName()), placeable);
    }

    /// Sets a property value. Rejects [StandardProperties#TEXTURE_SET].
    public <T> MaterialBuilder setProperty(Property<T> property, T value) {
        StandardProperties.requireSettable(property, value);
        properties.put(property, value);
        return this;
    }

    public MaterialBuilder generateShape(Shape shape) {
        Names.validate(shape);
        shapes.add(shape);
        removedShapes.remove(shape);
        return this;
    }

    public MaterialBuilder generateShapes(Shape... shapes) {
        for (Shape shape : shapes) {
            generateShape(shape);
        }
        return this;
    }

    /// Removes a shape from the material, masking it when a family the material joins contributes it. Queued at
    /// [#build] and otherwise identical to [MaterialEdit#removeShape] called straight after it; a [#generateShape]
    /// later in this builder cancels the removal.
    public MaterialBuilder removeShape(Shape shape) {
        Names.validate(shape);
        shapes.remove(shape);
        removedShapes.add(shape);
        return this;
    }

    public MaterialBuilder removeShapes(Shape... shapes) {
        for (Shape shape : shapes) {
            removeShape(shape);
        }
        return this;
    }

    /// Serves this material's `shape` with `item` at metadata 0 instead of an item MaterialLib mints.
    /// [MaterialLibAPI#getStack] returns it and it is registered under the shape's oredict names. The shape's own
    /// item or block does not carry this material. The material must still generate the shape. [Material] documents
    /// which override survives when several mods declare the material. Only block shapes without variants and item
    /// shapes other than fluid containers can be overridden. Any other override is ignored with a warning.
    ///
    /// During the registration event only vanilla items are guaranteed to exist. Another mod's item is named through
    /// [#addShapeOverride(Shape, String, String, int)].
    public MaterialBuilder addShapeOverride(Shape shape, Item item) {
        return addShapeOverride(shape, item, 0);
    }

    /// [#addShapeOverride(Shape, Item)] with an explicit item metadata.
    public MaterialBuilder addShapeOverride(Shape shape, Item item, int meta) {
        Objects.requireNonNull(item, "item must not be null");
        return addShapeOverride(shape, new ItemOverride.Eager(new ItemStack(item, 1, meta)));
    }

    /// [#addShapeOverride(Shape, Item)] for a block's item form, at metadata 0.
    public MaterialBuilder addShapeOverride(Shape shape, Block block) {
        return addShapeOverride(shape, block, 0);
    }

    /// [#addShapeOverride(Shape, Item)] for a block's item form with an explicit metadata.
    public MaterialBuilder addShapeOverride(Shape shape, Block block, int meta) {
        Objects.requireNonNull(block, "block must not be null");
        return addShapeOverride(shape, new ItemOverride.Eager(new ItemStack(block, 1, meta)));
    }

    /// [#addShapeOverride(Shape, Item)] for another mod's item or block, named by registry name. The override is
    /// ignored when `itemModid` is not loaded. The name binds at MaterialLib's init, which throws
    /// [IllegalStateException] when the name matches no item or block registered during preInit.
    /// [MaterialLibAPI#getStack] serves the pair from MaterialLib's init on.
    public MaterialBuilder addShapeOverride(Shape shape, String itemModid, String itemName, int meta) {
        Names.validate("override item modid", itemModid);
        Objects.requireNonNull(itemName, "itemName must not be null");
        return addShapeOverride(shape, new ItemOverride.Named(itemModid, itemName, meta));
    }

    /// Serves this material's `fluidShape` with another mod's fluid registered under `fluidName`, instead of a fluid
    /// MaterialLib registers. MaterialLib leaves the name free for that mod and binds the fluid at the pair's first
    /// lookup after that mod registers it, or at MaterialLib's init, whichever comes first. A lookup made before that
    /// mod registers the fluid throws [IllegalStateException], and so does MaterialLib's init when no fluid is
    /// registered under `fluidName`. The override is ignored when `fluidModid` is not loaded. [Material] documents
    /// which override survives when several mods declare the material.
    public MaterialBuilder addFluidOverride(Shape fluidShape, String fluidModid, String fluidName) {
        Names.validate("override fluid modid", fluidModid);
        if (fluidName == null || fluidName.isEmpty()) throw new IllegalArgumentException("fluidName must not be empty");
        return addShapeOverride(fluidShape, new NamedFluid(fluidModid, fluidName));
    }

    private MaterialBuilder addShapeOverride(Shape shape, ShapeOverride override) {
        Names.validate(shape);
        shapeOverrides.put(shape, override);
        return this;
    }

    /// Adds the material to a family.
    public MaterialBuilder addToFamily(Family family) {
        Objects.requireNonNull(family, "family must not be null");
        return addToFamily(family.getModId(), family.getName());
    }

    /// Adds the material to a family by key, deferring the lookup until the registry resolves. The family may
    /// be registered by any mod at any point during the registration event.
    public MaterialBuilder addToFamily(String familyModid, String familyName) {
        familyKeys.add(
            new String[] { Names.validate("family modid", familyModid),
                Names.validate("family name", familyName) });
        return this;
    }

    /// Adds tooltip lines shown on every [Shape] of this material.
    public MaterialBuilder addTooltip(String... lines) {
        tooltipLines.addAll(Arrays.asList(lines));
        return this;
    }

    /// Marks this declaration as low priority. It loses its name's owner election to any declaration not marked low
    /// priority; see [Material].
    public MaterialBuilder withLowPrio() {
        lowPrio = true;
        return this;
    }

    /// Registers this declaration and returns the material every mod building this name receives. Fails if this modid
    /// already declared the name or the registry has already resolved.
    public Material build() {
        if (built) {
            throw new IllegalStateException("Material " + Names.key(modid, name) + " was already built");
        }
        properties.put(StandardProperties.TEXTURE_SET, textureSet);
        MaterialDeclaration declaration = new MaterialDeclaration(modid, properties, shapes, removedShapes, familyKeys,
            tooltipLines, shapeOverrides, lowPrio);
        Material material = registry.declare(name, declaration);
        for (String[] familyKey : familyKeys) {
            registry.enqueueAddToFamily(modid, name, familyKey[0], familyKey[1]);
        }
        for (Shape shape : removedShapes) {
            registry
                .enqueueMaterialOp(modid, name, "remove shape " + shape + " from material", m -> m.removeShape(shape));
        }
        built = true;
        return material;
    }
}
