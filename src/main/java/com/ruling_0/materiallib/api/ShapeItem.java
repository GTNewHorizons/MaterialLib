package com.ruling_0.materiallib.api;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;

import com.gtnewhorizon.gtnhlib.util.ResourceUtil;
import com.ruling_0.materiallib.MaterialLib;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/// The item backing an item [Shape]: one [Item] whose damage value is a material's global index
/// ([Material#getIndex]).
///
/// Simple shapes are created through [MaterialLibAPI#newItemShape]. A mod that wants custom item behavior (right click
/// logic, NBT) subclasses this and registers the instance through [MaterialLibAPI#registerItemShape]. The base handles
/// subtypes, textures from each material's [TextureSet], the [StandardProperties#TINT] and
/// [StandardProperties#LAYER_TINTS] colors, display names, and oredict. Create and register the item inside the
/// owning mod's [MaterialRegistrationEvent] handler. A subclass registered through [MaterialLibAPI#registerItemShape]
/// is registered with the game by its own mod, through [MaterialLibAPI#registerShapeWithGame]. The elected owner's
/// item of every other shape is registered under MaterialLib's domain; see [ShapeOwnerStore].
public class ShapeItem extends Item implements BackedShape {

    private final String modid;
    private final String name;
    private final List<String> oreDicts;

    private final ServedMaterials served = new ServedMaterials();
    private final ShapeProperties props = new ShapeProperties();
    private final ShapeIcons icons = new ShapeIcons(true, true);
    private String iconNameOverride;
    private final List<ItemUseCallback> useCallbacks = new ArrayList<>();
    private final List<EntityItemCallback> entityItemCallbacks = new ArrayList<>();
    private final List<ShapeTooltipCallback> tooltipCallbacks = new ArrayList<>();
    private EmptyContainerHandle containerItem;
    private String baseIconPath;
    private IIcon baseIcon;
    private boolean warnedMissingBaseIcon;

    /// Creates an item shape. `oreDicts` are the oredict prefixes, at least one, each with the material name
    /// appended (e.g. `gear` -> `gearIron`). Identifiers must be non-empty and free of ':' and whitespace. The
    /// display name comes from the shape's [StandardProperties#LOCALIZATION_FORMAT_KEY].
    public ShapeItem(String modid, String name, String... oreDicts) {
        this.modid = Names.validate("item shape modid", modid);
        this.name = Names.validate("item shape name", name);
        this.oreDicts = Names.validateOreDicts(oreDicts);
        setHasSubtypes(true);
        setMaxDamage(0);
        setCreativeTab(CreativeTabs.tabMaterials);
        setUnlocalizedName(modid + "." + name);
    }

    @Override
    public String getModId() { return modid; }

    @Override
    public String getName() { return name; }

    @Override
    public List<String> getOreDicts() { return oreDicts; }

    @Override
    public String toString() {
        return "ShapeItem[" + Names.key(modid, name) + "]";
    }

    @Override
    public void registerWithGame() {
        GameRegistry.registerItem(this, name);
    }

    @Override
    public void bindServedMaterials(Material[] materials) {
        served.bind(this, materials);
    }

    @Override
    public Material[] getServedMaterials() { return served.get(); }

    @Override
    public boolean serves(Material material) {
        return served.contains(material);
    }

    @Override
    public ShapeProperties properties() {
        return props;
    }

    @Override
    public ItemStack getStack(Material material, int amount) {
        return new ItemStack(this, amount, material.getIndex());
    }

    @Override
    public String getItemStackDisplayName(ItemStack stack) {
        return ShapeText.displayName(this, stack);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, EntityPlayer player, List<String> lines, boolean advanced) {
        super.addInformation(stack, player, lines, advanced);
        ShapeText.appendTooltip(lines, modid, stack, advanced);
        appendCallbackLines(stack, ShapeText.materialFor(stack), lines);
    }

    void addTooltipCallback(ShapeTooltipCallback callback) {
        tooltipCallbacks.add(callback);
    }

    /// Runs the attached [ShapeTooltipCallback]s in attachment order. Runs none for a null `material`.
    void appendCallbackLines(ItemStack stack, Material material, List<String> lines) {
        if (material == null) return;
        for (ShapeTooltipCallback callback : tooltipCallbacks) {
            callback.addLines(stack, material, lines);
        }
    }

    void setContainerItem(EmptyContainerHandle containerItem) { this.containerItem = containerItem; }

    @Override
    public boolean hasContainerItem(ItemStack stack) {
        return containerItem != null;
    }

    @Override
    public ItemStack getContainerItem(ItemStack stack) {
        return containerItem != null ? containerItem.getStack(1) : null;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void getSubItems(Item item, CreativeTabs tab, List<ItemStack> list) {
        for (Material material : served.get()) {
            list.add(getStack(material, 1));
        }
    }

    void addUseCallback(ItemUseCallback callback) {
        useCallbacks.add(callback);
    }

    void addEntityItemCallback(EntityItemCallback callback) {
        entityItemCallbacks.add(callback);
    }

    boolean hasCallbacks() {
        return !useCallbacks.isEmpty() || !entityItemCallbacks.isEmpty() || !tooltipCallbacks.isEmpty();
    }

    /// Appends every callback of `declaration` after this shape's own.
    void addCallbacksFrom(ShapeItem declaration) {
        useCallbacks.addAll(declaration.useCallbacks);
        entityItemCallbacks.addAll(declaration.entityItemCallbacks);
        tooltipCallbacks.addAll(declaration.tooltipCallbacks);
    }

    /// Runs the attached [ItemUseCallback]s in attachment order until one acts. A subclass overriding this calls
    /// `super` to keep them.
    @Override
    public boolean onItemUse(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side,
                             float hitX, float hitY, float hitZ) {
        if (useCallbacks.isEmpty()) return false;
        Material material = ShapeText.materialFor(stack);
        if (material == null) return false;
        for (ItemUseCallback callback : useCallbacks) {
            if (callback.onItemUse(material, stack, player, world, x, y, z, side, hitX, hitY, hitZ)) return true;
        }
        return false;
    }

    /// Runs the attached [EntityItemCallback]s in attachment order until one acts. A subclass overriding this
    /// calls `super` to keep them.
    @Override
    public boolean onEntityItemUpdate(EntityItem entity) {
        if (entityItemCallbacks.isEmpty()) return false;
        Material material = ShapeText.materialFor(entity.getEntityItem());
        if (material == null) return false;
        for (EntityItemCallback callback : entityItemCallbacks) {
            if (callback.onEntityItemUpdate(material, entity)) return true;
        }
        return false;
    }

    /// The name this shape's textures are filed under inside each texture set, defaulting to the shape name. A
    /// subclass registered through [MaterialLibAPI#registerItemShape] may override this to share another shape's
    /// art; shapes built through [ItemShapeBuilder] use [ItemShapeBuilder#iconName] instead.
    protected String iconName() {
        return iconNameOverride != null ? iconNameOverride : name;
    }

    void setIconName(String iconName) { this.iconNameOverride = Names.validate("item shape icon name", iconName); }

    /// Draws the untinted icon at `path` as render pass 0, under the material's layers, which each draw one pass later.
    void setBaseIcon(String path) { this.baseIconPath = path; }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerIcons(IIconRegister register) {
        if (MaterialLibClient.deferIconBinding()) icons.bindPlaceholder(register);
        else icons.bind(register, served.get(), iconName());
        if (baseIconPath != null) baseIcon = registerBaseIcon(register);
    }

    @SideOnly(Side.CLIENT)
    private IIcon registerBaseIcon(IIconRegister register) {
        if (ResourceUtil.resourceExists(ResourceUtil.getCompleteItemTextureResourceLocation(baseIconPath))) {
            return register.registerIcon(baseIconPath);
        }
        if (!warnedMissingBaseIcon) {
            warnedMissingBaseIcon = true;
            MaterialLib.LOG.warn(
                "Item shape {} has no base icon at {} and renders the empty placeholder",
                this,
                baseIconPath);
        }
        return register.registerIcon(ShapeIcons.EMPTY_ICON);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getRenderPasses(int meta) {
        return icons.layerCount(meta) + (baseIconPath != null ? 1 : 0);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIconFromDamageForRenderPass(int damage, int renderPass) {
        if (baseIconPath == null) return icons.layer(damage, renderPass);
        return renderPass == 0 ? baseIcon : icons.layer(damage, renderPass - 1);
    }

    /// The base icon when one is set, otherwise the material's icon. Vanilla's implementation returns the `itemIcon`
    /// field, which shape items never assign.
    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIconFromDamage(int damage) {
        return baseIconPath != null ? baseIcon : icons.get(damage);
    }

    /// The first layer of `material`'s icon stack on this shape, or the transparent placeholder when none resolved.
    /// Valid only after the item atlas has stitched. Icons re-bind on every resource reload, so a caller compositing
    /// this icon itself must hold the shape and read the icon per use, never caching the returned [IIcon].
    @SideOnly(Side.CLIENT)
    public IIcon getMaterialIcon(Material material) {
        return icons.get(material.getIndex());
    }

    /// The number of icon layers bound for `material` on this shape; see [TextureSet].
    @SideOnly(Side.CLIENT)
    public int getMaterialLayerCount(Material material) {
        return icons.layerCount(material.getIndex());
    }

    /// The icon at `layer` of `material`'s stack on this shape, or the transparent placeholder outside the stack's
    /// bounds; see [#getMaterialIcon] for the caching contract.
    @SideOnly(Side.CLIENT)
    public IIcon getMaterialLayerIcon(Material material, int layer) {
        return icons.layer(material.getIndex(), layer);
    }

    /// The ARGB tint `material`'s layer `layer` takes on this shape: [StandardProperties#TINT] for layer 0 and the
    /// `_TOP` layer, and the [StandardProperties#LAYER_TINTS] element for a numbered layer. White for the trailing
    /// `_OVERLAY` layer, for a layer from the resource-pack override location, for a layer the list codes no element
    /// for, and for every layer of a stack that [#drawsUntinted]. A caller compositing the icon itself applies this per
    /// layer.
    @SideOnly(Side.CLIENT)
    public int getMaterialLayerColor(Material material, int layer) {
        return icons.layerColor(material, layer);
    }

    /// Whether `material`'s layer `layer` takes the base's tint on this shape: layer 0 and the `_TOP` layer, unless
    /// drawn from the resource-pack override location.
    @SideOnly(Side.CLIENT)
    boolean takesBaseTint(Material material, int layer) {
        return icons.takesBaseTint(material.getIndex(), layer);
    }

    /// Whether `material`'s icon stack carries its own colors, so MaterialLib draws every layer untinted. This holds
    /// for a stack over a resource-pack override base (see [TextureSet]) and for art baked through the material's
    /// palette ([PaletteRef]). A caller compositing the icon itself skips its own tint the same way.
    @SideOnly(Side.CLIENT)
    public boolean drawsUntinted(Material material) {
        return icons.drawsUntinted(material.getIndex());
    }

    /// The color of the stack's material at the layer drawn in `renderPass`; see [#getMaterialLayerColor]. White for
    /// the base pass and for a damage value carrying no live material.
    @Override
    @SideOnly(Side.CLIENT)
    public int getColorFromItemStack(ItemStack stack, int renderPass) {
        if (baseIconPath == null) return layerColor(stack, renderPass);
        return renderPass == 0 ? 0xFFFFFFFF : layerColor(stack, renderPass - 1);
    }

    @SideOnly(Side.CLIENT)
    private int layerColor(ItemStack stack, int layer) {
        Material material = ShapeText.materialFor(stack);
        return material != null ? icons.layerColor(material, layer) : 0xFFFFFFFF;
    }
}
