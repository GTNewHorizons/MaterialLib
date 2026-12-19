package com.ruling_0.materiallib.api;

import java.util.Objects;

/// Builds and registers a simple item [Shape] backed by a [ShapeItem]. Obtained from [MaterialLibAPI#newItemShape] and
/// finished with [#build]. Mods needing custom item behavior subclass [ShapeItem] instead and register through
/// [MaterialLibAPI#registerItemShape].
///
/// Callbacks added here join those of every other declaration of the name; see [ShapeUnification] for their order.
public final class ItemShapeBuilder extends ShapeBuilder<ItemShapeBuilder> {

    private String[] oreDicts;
    private String iconName;
    private final ItemCallbacks callbacks = new ItemCallbacks();
    private int maxStackSize = 64;
    private EmptyContainerHandle containerItem;
    private String emptyIcon;

    ItemShapeBuilder(String modid, String name) {
        super(modid, name, "Item shape");
    }

    /// Sets the oredict prefixes; the material name is appended to each (e.g. `gear` -> `gearIron`). Pass several
    /// to register the item under each, e.g. `oreDict("gear", "cog")` gives both `gearIron` and `cogIron`.
    /// Defaults to the shape name. At least one prefix is required.
    public ItemShapeBuilder oreDict(String... prefixes) {
        this.oreDicts = prefixes;
        return this;
    }

    /// Sets the name this shape's textures are filed under inside each texture set, defaulting to the shape name,
    /// so several shapes can share one art file (e.g. every wire gauge drawing `wire.png`). Under shape
    /// unification the owning declaration's icon name wins; see [ShapeUnification].
    public ItemShapeBuilder iconName(String iconName) {
        this.iconName = Objects.requireNonNull(iconName, "iconName must not be null");
        return this;
    }

    /// Adds a callback appending tooltip lines to this shape's stacks. Callbacks run after MaterialLib's own lines, in
    /// attach order, and only for a stack whose damage maps to a live material. Defaults to none.
    public ItemShapeBuilder tooltip(ShapeTooltipCallback callback) {
        callbacks.addTooltip(callback);
        return this;
    }

    /// Adds a callback that runs when a player uses one of the shape's items on a block; see [ShapeEdit#onItemUse].
    public ItemShapeBuilder onItemUse(ItemUseCallback callback) {
        callbacks.addUse(callback);
        return this;
    }

    /// Adds a callback that runs every tick while one of the shape's items lies dropped in the world; see
    /// [ShapeEdit#onEntityItemUpdate].
    public ItemShapeBuilder onEntityItemUpdate(EntityItemCallback callback) {
        callbacks.addEntityItem(callback);
        return this;
    }

    /// Sets the largest stack this shape's items form, from 1 to 64. Defaults to 64.
    public ItemShapeBuilder maxStackSize(int size) {
        if (size < 1 || size > 64) {
            throw new IllegalArgumentException("maxStackSize must be between 1 and 64, was " + size);
        }
        this.maxStackSize = size;
        return this;
    }

    /// Sets the item left behind when a stack of this shape is used in crafting, and draws the untinted icon at
    /// `emptyIcon` as the first render pass, under the material's layers. A path naming no existing texture file draws
    /// a transparent placeholder. Defaults to no container item and no base pass.
    public ItemShapeBuilder containerItem(EmptyContainerHandle container, String emptyIcon) {
        this.containerItem = Objects.requireNonNull(container, "container must not be null");
        this.emptyIcon = Objects.requireNonNull(emptyIcon, "emptyIcon must not be null");
        return this;
    }

    @Override
    ServedShape create() {
        ShapeItem shape = new ShapeItem(modid, name, prefixesOrName(oreDicts));
        if (iconName != null) {
            shape.setIconName(iconName);
        }
        callbacks.attachTo(shape);
        shape.setMaxStackSize(maxStackSize);
        if (containerItem != null) {
            shape.setContainerItem(containerItem);
            shape.setBaseIcon(emptyIcon);
        }
        return shape;
    }
}
