package com.ruling_0.materiallib.api;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.client.particle.EffectRenderer;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import com.ruling_0.materiallib.MaterialLib;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;

/// The block backing a block [Shape]: one [Block] whose metadata is a material's global index
/// ([Material#getIndex]), so a single block carries every material that generates the shape.
///
/// Simple shapes are created through [MaterialLibAPI#newBlockShape]. A mod wanting custom block behavior subclasses
/// this and registers the instance through [MaterialLibAPI#registerBlockShape]. The base handles per-material textures
/// from each material's [TextureSet], the [StandardProperties#TINT] color, a creative-tab entry per material, and
/// dropping the placed metadata. A per-material icon tried ahead of the texture set comes from [#iconPathFor] (a
/// subclass override) or a [BlockShapeBuilder#iconPath] pather. Create and register the block inside the owning mod's
/// [MaterialRegistrationEvent] handler. A subclass registered through [MaterialLibAPI#registerBlockShape] is registered
/// with the game by its own mod, through [MaterialLibAPI#registerShapeWithGame]. Until then it has no item, so an
/// override of [#bindServedMaterials] cannot build its stacks. The elected owner's block of every other shape is
/// registered under MaterialLib's domain; see [ShapeOwnerStore].
///
/// Variant blocks ([ShapeBlockVariants]) and the drop, hardness, resistance, harvest, place, break, beacon, and spawn
/// hooks are configured through [BlockShapeBuilder].
///
/// [#registerBlockIcons] switches a block on the vanilla render type to [ShapeBlockRenderingHandler]'s when a served
/// material binds more than one icon layer (see [TextureSet]) or glows (see [StandardProperties#EMISSIVE_LAYERS]),
/// and never switches it back.
public class ShapeBlock extends Block implements BackedShape {

    private final String modid;
    private final String name;
    private final List<String> oreDicts;
    private final String groupName;
    private final String variant;
    private final String baseTexture;
    private final BlockBehavior behavior;
    private final IconPather iconPather;

    private final ServedMaterials served = new ServedMaterials();
    private final ShapeProperties props = new ShapeProperties();
    private final ShapeIcons icons = new ShapeIcons(false, true);
    private String iconNameOverride;
    private IIcon baseIcon;
    private volatile BitSet emissive = new BitSet();
    private volatile Int2ObjectMap<IIcon> flattened = Int2ObjectMaps.emptyMap();
    private boolean warnedMissingBaseTexture;
    private int renderType = 0;

    /// Creates a block shape backed by a [net.minecraft.block.material.Material#iron] block. `oreDicts` are the
    /// oredict prefixes, at least one. Identifiers must be non-empty and free of ':' and whitespace. The display
    /// name comes from the shape's [StandardProperties#LOCALIZATION_FORMAT_KEY].
    public ShapeBlock(String modid, String name, String... oreDicts) {
        this(net.minecraft.block.material.Material.iron, modid, name, oreDicts);
    }

    /// Creates a block shape backed by a block of `blockMaterial`, for subclasses needing a non-metal block.
    public ShapeBlock(net.minecraft.block.material.Material blockMaterial, String modid, String name,
                      String... oreDicts) {
        this(blockMaterial, modid, name, oreDicts, null, null, null, BlockBehavior.NONE, null);
    }

    /// Creates one variant's backing block for [ShapeBlockVariants], or the sole block of a variant-less shape
    /// with behavior hooks (`groupName`, `variant`, and `baseTexture` all null). `groupName` is the plain shape
    /// name, tried as an icon fallback after this variant's own name (see [#registerBlockIcons]); `variant` is
    /// this block's variant name, passed to `behavior`'s hooks; `baseTexture` is this variant's optional untinted
    /// background icon path, independent of any material's texture set, or null for none; `iconPather` is this
    /// shape's optional [BlockShapeBuilder#iconPath] override, or null for none.
    ShapeBlock(String modid, String name, String[] oreDicts, String groupName, String variant, String baseTexture,
               BlockBehavior behavior, IconPather iconPather) {
        this(
            net.minecraft.block.material.Material.iron,
            modid,
            name,
            oreDicts,
            groupName,
            variant,
            baseTexture,
            behavior,
            iconPather);
    }

    private ShapeBlock(net.minecraft.block.material.Material blockMaterial, String modid, String name,
                       String[] oreDicts, String groupName, String variant, String baseTexture,
                       BlockBehavior behavior, IconPather iconPather) {
        super(blockMaterial);
        this.modid = Names.validate("block shape modid", modid);
        this.name = Names.validate("block shape name", name);
        this.oreDicts = Names.validateOreDicts(oreDicts);
        this.groupName = groupName;
        this.variant = variant;
        this.baseTexture = baseTexture;
        this.behavior = behavior;
        this.iconPather = iconPather;
        setHardness(5.0F);
        setResistance(10.0F);
        setStepSound(soundTypeMetal);
        setCreativeTab(CreativeTabs.tabBlock);
        setBlockName(modid + "." + name);
    }

    @Override
    public String getModId() { return modid; }

    @Override
    public String getName() { return name; }

    @Override
    public List<String> getOreDicts() { return oreDicts; }

    /// The declared shape name of the [ShapeBlockVariants] group this block backs, or null when this block is not
    /// a variant's backing block.
    String getGroupName() { return groupName; }

    @Override
    public String toString() {
        return "ShapeBlock[" + Names.key(modid, name) + "]";
    }

    @Override
    public void registerWithGame() {
        GameRegistry.registerBlock(this, ShapeBlockItem.class, name);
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

    /// Throws [IllegalStateException] before this block is registered with the game.
    @Override
    public ItemStack getStack(Material material, int amount) {
        Item item = Item.getItemFromBlock(this);
        if (item == null) {
            throw new IllegalStateException(
                "Cannot build a stack of " + Names.key(modid, name) +
                    " before its block is registered with the game. An owned shape's mod registers it through MaterialLibAPI.registerShapeWithGame in preInit.");
        }
        return new ItemStack(item, amount, material.getIndex());
    }

    @Override
    public int damageDropped(int meta) {
        return meta;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void getSubBlocks(Item item, CreativeTabs tab, List<ItemStack> list) {
        for (Material material : served.get()) {
            list.add(getStack(material, 1));
        }
    }

    /// The name this block's textures are filed under inside each texture set, defaulting to the shape name -- or,
    /// for one variant's backing block, to the variant group's name, which [#registerBlockIcons] then extends with
    /// the variant. A subclass registered through [MaterialLibAPI#registerBlockShape] may override this to share
    /// another shape's art; shapes built through [BlockShapeBuilder] use [BlockShapeBuilder#iconName] instead.
    protected String iconName() {
        if (iconNameOverride != null) return iconNameOverride;
        return groupName != null ? groupName : name;
    }

    void setIconName(String iconName) { this.iconNameOverride = Names.validate("block shape icon name", iconName); }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        if (MaterialLibClient.deferIconBinding()) {
            icons.bindPlaceholder(register);
            flattened = Int2ObjectMaps.emptyMap();
            if (baseTexture != null) baseIcon = register.registerIcon(ShapeIcons.EMPTY_ICON);
            return;
        }
        String iconName = iconName();
        List<String> candidates = groupName != null ?
            List.of(ShapeNaming.variantBlockName(iconName, variant), iconName) : List.of(iconName);
        icons.bind(register, served.get(), candidates, this::iconPathFor);
        if (baseTexture != null) {
            baseIcon = registerBaseIcon(register);
        }
        emissive = emissiveIndices(this, served.get());
        flattened = flattenTintedStacks(register);
        if (renderType == 0 && (hasLayeredMaterial() || !emissive.isEmpty())) {
            setRenderType(ShapeBlockRenderingHandler.RENDER_ID);
        }
    }

    /// The indices of the `served` materials whose icon layers `shape` draws full-bright; see
    /// [StandardProperties#EMISSIVE_LAYERS].
    static BitSet emissiveIndices(Shape shape, Material[] served) {
        BitSet indices = new BitSet();
        if (!shape.getProperty(StandardProperties.EMISSIVE_LAYERS)) return indices;
        for (Material material : served) {
            if (material.getProperty(StandardProperties.EMISSIVE)) indices.set(material.getIndex());
        }
        return indices;
    }

    /// Whether any served material bound more than one icon layer.
    @SideOnly(Side.CLIENT)
    private boolean hasLayeredMaterial() {
        for (Material material : served.get()) {
            if (icons.layerCount(material.getIndex()) > 1) return true;
        }
        return false;
    }

    /// The [FlattenedStackSprite] of each served material whose tinted stack binds more than one layer, keyed by
    /// material index. Empty for a variant with a base texture.
    @SideOnly(Side.CLIENT)
    private Int2ObjectMap<IIcon> flattenTintedStacks(IIconRegister register) {
        Int2ObjectMap<IIcon> sprites = new Int2ObjectOpenHashMap<>();
        if (baseTexture != null) return sprites;
        for (Material material : served.get()) {
            int index = material.getIndex();
            ShapeIcons.StackPaths stack = icons.tintedStack(index);
            if (stack == null) continue;
            int[] tints = new int[icons.layerCount(index)];
            for (int layer = 0; layer < tints.length; layer++) {
                tints[layer] = layerTint(index, layer);
            }
            IIcon sprite = FlattenedStackSprite.register(register, stack, tints);
            if (sprite != null) sprites.put(index, sprite);
        }
        return sprites;
    }

    /// Registers the first existing file of [ShapeIcons#preferredFirst]`(baseTexture)`, or the
    /// [ShapeIcons#EMPTY_ICON] placeholder when neither exists.
    private IIcon registerBaseIcon(IIconRegister register) {
        String path = ShapeIcons.preferredExisting(baseTexture, false);
        if (path != null) return register.registerIcon(path);
        if (!warnedMissingBaseTexture) {
            warnedMissingBaseTexture = true;
            MaterialLib.LOG.warn(
                "Block shape {} variant {} has no base texture at {}; it will render the empty placeholder instead",
                name,
                variant,
                baseTexture);
        }
        return register.registerIcon(ShapeIcons.EMPTY_ICON);
    }

    /// Whether this variant draws a base texture layer under the tinted material icon; see [#registerBlockIcons].
    public boolean hasBaseTexture() {
        return baseTexture != null;
    }

    /// Sets the render type [#getRenderType] reports: [ShapeBlockRenderingHandler]'s render ID for a composite,
    /// or the vanilla full-cube default (0).
    @SideOnly(Side.CLIENT)
    public void setRenderType(int renderType) { this.renderType = renderType; }

    @Override
    public int getRenderType() { return renderType; }

    @Override
    @SideOnly(Side.CLIENT)
    public int getRenderBlockPass() { return rendersComposite() ? 1 : 0; }

    /// A composite renders in both world passes. See [ShapeBlockRenderingHandler] for the layers each pass draws.
    @Override
    @SideOnly(Side.CLIENT)
    public boolean canRenderInPass(int pass) {
        return pass == 0 || pass == 1 && rendersComposite();
    }

    /// This variant's base texture icon, or null when it declares none.
    @SideOnly(Side.CLIENT)
    IIcon baseIcon() {
        return baseIcon;
    }

    /// The number of material icon layers bound at the given metadata; see [ShapeIcons#layerCount].
    @SideOnly(Side.CLIENT)
    int materialLayerCount(int meta) {
        return icons.layerCount(meta);
    }

    /// Whether the material at the given metadata draws its icon layers full-bright on this shape.
    @SideOnly(Side.CLIENT)
    boolean emissive(int meta) {
        return emissive.get(meta);
    }

    /// The material icon layer bound at the given metadata; see [ShapeIcons#layer].
    @SideOnly(Side.CLIENT)
    IIcon materialLayer(int meta, int layer) {
        return icons.layer(meta, layer);
    }

    /// The icon path to try for `material` before this shape's texture-set candidates, or null to skip straight
    /// to them. The default implementation defers to this block's [IconPather]. A subclass may override this
    /// directly.
    protected String iconPathFor(Material material) {
        return iconPather != null ? iconPather.iconPath(this, material) : null;
    }

    /// The base texture of a variant with one, else the [FlattenedStackSprite] of the material's stack, else the
    /// stack's first layer.
    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int meta) {
        if (baseTexture != null) {
            return baseIcon;
        }
        IIcon flat = flattened.get(meta);
        return flat != null ? flat : icons.get(meta);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean addDestroyEffects(World world, int x, int y, int z, int meta, EffectRenderer effectRenderer) {
        // Manually fire destroy effects since EndlessIDs caps normal effect meta at 8 bits
        if (world.getBlock(x, y, z) != this) return false;
        final int worldMeta = world.getBlockMetadata(x, y, z);
        if (worldMeta == meta) return false;
        effectRenderer.addBlockDestroyEffects(x, y, z, this, worldMeta);
        return true;
    }

    /// The first layer of `material`'s icon stack on this shape, or the transparent placeholder when none resolved.
    /// Valid only after the block atlas has stitched; the caching contract of [ShapeItem#getMaterialIcon] applies.
    @SideOnly(Side.CLIENT)
    public IIcon getMaterialIcon(Material material) {
        return icons.get(material.getIndex());
    }

    /// The number of icon layers bound for `material` on this shape; see [TextureSet].
    @SideOnly(Side.CLIENT)
    public int getMaterialLayerCount(Material material) {
        return materialLayerCount(material.getIndex());
    }

    /// The icon at `layer` of `material`'s stack on this shape, or the transparent placeholder outside the stack's
    /// bounds; see [#getMaterialIcon] for the caching contract.
    @SideOnly(Side.CLIENT)
    public IIcon getMaterialLayerIcon(Material material, int layer) {
        return materialLayer(material.getIndex(), layer);
    }

    /// The ARGB tint `material`'s layer `layer` takes on this shape; see [ShapeItem#getMaterialLayerColor]. Layer 0
    /// and the `_TOP` layer report the material's [StandardProperties#TINT], not [StandardProperties#BLOCK_TINT].
    @SideOnly(Side.CLIENT)
    public int getMaterialLayerColor(Material material, int layer) {
        return icons.layerColor(material, layer);
    }

    /// Whether `material`'s icon stack carries its own colors; see [ShapeItem#drawsUntinted].
    @SideOnly(Side.CLIENT)
    public boolean drawsUntinted(Material material) {
        return icons.drawsUntinted(material.getIndex());
    }

    /// The color of the [#getIcon] icon: white for a variant with a base texture or a stack flattened into one sprite,
    /// else the material's [#tintFor] tint. A renderer that draws [#getIcon] in this color matches the block. On a
    /// composite, the vertex colors of [ShapeBlockRenderingHandler] override the tint that vanilla's item renderers
    /// take from this value.
    @Override
    @SideOnly(Side.CLIENT)
    public int getRenderColor(int meta) {
        if (baseTexture != null || flattened.containsKey(meta)) return 0xFFFFFF;
        return tintFor(meta);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int colorMultiplier(IBlockAccess world, int x, int y, int z) {
        return getRenderColor(world.getBlockMetadata(x, y, z));
    }

    /// Whether [ShapeBlockRenderingHandler] draws this block and supplies each layer's color itself.
    @SideOnly(Side.CLIENT)
    private boolean rendersComposite() {
        return renderType == ShapeBlockRenderingHandler.RENDER_ID;
    }

    /// The RGB tint of the material at the given metadata, or white when the metadata maps to no live material:
    /// [StandardProperties#BLOCK_OVERLAY_TINT] for a [#hasBaseTexture] composite's overlay layer,
    /// [StandardProperties#BLOCK_TINT] for a plain block, [StandardProperties#TINT] when the specific property is
    /// unset. A stack that [#drawsUntinted] is white as well. Block render colors carry no alpha, so the resolved
    /// ARGB value is masked to its low 24 bits.
    @SideOnly(Side.CLIENT)
    int tintFor(int meta) {
        if (icons.drawsUntinted(meta)) return 0xFFFFFF;
        Material material = MaterialRegistry.instance().getMaterialByIndex(meta);
        if (material == null) return 0xFFFFFF;
        Property<Integer> specific = baseTexture != null ? StandardProperties.BLOCK_OVERLAY_TINT :
            StandardProperties.BLOCK_TINT;
        Property<Integer> tint = material.getProperty(specific) != null ? specific : StandardProperties.TINT;
        return MaterialTints.color(material, tint) & 0xFFFFFF;
    }

    /// The RGB tint of a material icon layer at the given metadata, or white when the metadata maps to no live
    /// material. The base and `_TOP` layers take [#tintFor] unless drawn from the resource-pack override location.
    /// Other layers take the colors of [ShapeItem#getMaterialLayerColor], masked to 24 bits like [#tintFor].
    @SideOnly(Side.CLIENT)
    int layerTint(int meta, int layer) {
        if (icons.takesBaseTint(meta, layer)) return tintFor(meta);
        Material material = MaterialRegistry.instance().getMaterialByIndex(meta);
        if (material == null) return 0xFFFFFF;
        return icons.layerColor(material, layer) & 0xFFFFFF;
    }

    @Override
    public float getBlockHardness(World world, int x, int y, int z) {
        Material material = behavior.hardness() != null ? materialAt(world, x, y, z) : null;
        return material != null ? behavior.hardness().apply(material, variant) : super.getBlockHardness(world, x, y, z);
    }

    @Override
    public float getExplosionResistance(Entity exploder, World world, int x, int y, int z, double explosionX,
                                        double explosionY, double explosionZ) {
        Material material = behavior.resistance() != null ? materialAt(world, x, y, z) : null;
        // The hook takes setResistance units; vanilla stores blockResistance * 3 and getExplosionResistance
        // divides by 5, so the same conversion keeps hook values comparable to setResistance calls.
        return material != null ? behavior.resistance().apply(material, variant) * 3.0F / 5.0F :
            super.getExplosionResistance(exploder, world, x, y, z, explosionX, explosionY, explosionZ);
    }

    /// Forge's harvest gate only consults [#getHarvestLevel] when a harvest tool class is set (see
    /// ForgeHooks.canHarvestBlock), so a harvest level hook with no declared tool defaults to pickaxe.
    @Override
    public String getHarvestTool(int metadata) {
        if (behavior.harvestTool() != null) return behavior.harvestTool();
        return behavior.harvestLevel() != null ? "pickaxe" : super.getHarvestTool(metadata);
    }

    @Override
    public int getHarvestLevel(int metadata) {
        Material material = behavior.harvestLevel() != null ? materialFor(metadata) : null;
        return material != null ? behavior.harvestLevel().apply(material, variant) : super.getHarvestLevel(metadata);
    }

    /// Returns the stacks from the shape's [BlockDropFunction], silk-touch breaks included, or the default drops for
    /// a shape without one.
    @Override
    public ArrayList<ItemStack> getDrops(World world, int x, int y, int z, int metadata, int fortune) {
        Material material = behavior.drops() != null ? materialFor(metadata) : null;
        if (material == null) return super.getDrops(world, x, y, z, metadata, fortune);
        EntityPlayer harvester = harvesters.get();
        boolean silkTouch = harvester != null && EnchantmentHelper.getSilkTouchModifier(harvester);
        return new ArrayList<>(behavior.drops().drops(material, variant, fortune, silkTouch, harvester));
    }

    /// False for a shape with a drop function, which decides silk-touch drops through [#getDrops].
    @Override
    public boolean canSilkHarvest(World world, EntityPlayer player, int x, int y, int z, int metadata) {
        return behavior.drops() == null && super.canSilkHarvest(world, player, x, y, z, metadata);
    }

    @Override
    public void onBlockAdded(World world, int x, int y, int z) {
        super.onBlockAdded(world, x, y, z);
        if (behavior.onPlace() != null) behavior.onPlace().run(world, x, y, z);
    }

    @Override
    public void breakBlock(World world, int x, int y, int z, Block block, int meta) {
        if (behavior.onBreak() != null) behavior.onBreak().run(world, x, y, z);
        super.breakBlock(world, x, y, z, block, meta);
    }

    @Override
    public boolean isBeaconBase(IBlockAccess world, int x, int y, int z, int beaconX, int beaconY, int beaconZ) {
        return behavior.beaconBase();
    }

    @Override
    public boolean canCreatureSpawn(EnumCreatureType type, IBlockAccess world, int x, int y, int z) {
        return behavior.creatureSpawns() && super.canCreatureSpawn(type, world, x, y, z);
    }

    private static Material materialAt(World world, int x, int y, int z) {
        return materialFor(world.getBlockMetadata(x, y, z));
    }

    private static Material materialFor(int metadata) {
        return MaterialRegistry.instance().getMaterialByIndex(metadata);
    }

    /// The item form of a [ShapeBlock], carrying the placed metadata onto the stack so each material is a separate
    /// item, and showing the same display name and tooltip as an item shape.
    public static class ShapeBlockItem extends ItemBlock {

        private final ShapeBlock shape;

        public ShapeBlockItem(Block block) {
            super(block);
            if (!(block instanceof ShapeBlock shapeBlock)) {
                throw new IllegalArgumentException("ShapeBlockItem must back a ShapeBlock, got " + block);
            }
            this.shape = shapeBlock;
            setHasSubtypes(true);
            setMaxDamage(0);
        }

        @Override
        public int getMetadata(int damage) {
            return damage;
        }

        @Override
        public String getItemStackDisplayName(ItemStack stack) {
            return ShapeText.displayName(shape, stack);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public void addInformation(ItemStack stack, EntityPlayer player, List<String> lines, boolean advanced) {
            super.addInformation(stack, player, lines, advanced);
            ShapeText.appendTooltip(lines, shape.getModId(), stack, advanced);
        }
    }
}
