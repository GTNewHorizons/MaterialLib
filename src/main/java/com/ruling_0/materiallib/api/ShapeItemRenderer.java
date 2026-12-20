package com.ruling_0.materiallib.api;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import net.minecraftforge.client.IItemRenderer;

import com.gtnewhorizon.gtnhlib.util.ItemRenderUtil;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

/// The renderer registered for every [ShapeItem]. A stack whose material has a custom [IItemRenderer], set through
/// [MaterialLibClient], renders through it in the views that renderer handles. Either way, the stack draws inside
/// GTNHLib's standard item transform ([ItemRenderUtil#applyStandardItemTransform]).
///
/// Every other view draws the stack's layers here, each in its [ShapeItem#getColorFromItemStack] color. Blending is on,
/// so partly transparent layer art blends over the layers beneath it. [ShapeItem] does not ask vanilla for multiple
/// render passes, so each view calls this renderer once for the whole stack.
@SideOnly(Side.CLIENT)
public final class ShapeItemRenderer implements IItemRenderer {

    @Override
    public boolean handleRenderType(ItemStack stack, ItemRenderType type) {
        return type != ItemRenderType.FIRST_PERSON_MAP || customRenderer(stack, type) != null;
    }

    @Override
    public boolean shouldUseRenderHelper(ItemRenderType type, ItemStack stack, ItemRendererHelper helper) {
        IItemRenderer renderer = customRenderer(stack, type);
        if (renderer != null) return renderer.shouldUseRenderHelper(type, stack, helper);
        return type == ItemRenderType.ENTITY && (helper == ItemRendererHelper.ENTITY_BOBBING ||
            helper == ItemRendererHelper.ENTITY_ROTATION && Minecraft.getMinecraft().gameSettings.fancyGraphics);
    }

    @Override
    public void renderItem(ItemRenderType type, ItemStack stack, Object... data) {
        IItemRenderer renderer = customRenderer(stack, type);
        ItemRenderUtil.applyStandardItemTransform(type);
        if (renderer != null) renderer.renderItem(type, stack, data);
        else renderLayers(type, stack);
        ItemRenderUtil.undoStandardItemTransform(type);
    }

    private static void renderLayers(ItemRenderType type, ItemStack stack) {
        Item item = stack.getItem();
        GL11.glEnable(GL11.GL_BLEND);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        for (int layer = 0, layers = item.getRenderPasses(stack.getItemDamage()); layer < layers; layer++) {
            int color = item.getColorFromItemStack(stack, layer);
            GL11.glColor4f((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F, 1F);
            ItemRenderUtil.renderItem(type, item.getIcon(stack, layer));
        }
        GL11.glColor4f(1F, 1F, 1F, 1F);
        GL11.glDisable(GL11.GL_BLEND);
    }

    /// The custom renderer of the stack's material when it handles `type`, or null.
    private static IItemRenderer customRenderer(ItemStack stack, ItemRenderType type) {
        Material material = MaterialRegistry.instance().getMaterialByIndex(stack.getItemDamage());
        IItemRenderer renderer = material != null ? MaterialLibClient.getItemRenderer(material) : null;
        return renderer != null && renderer.handleRenderType(stack, type) ? renderer : null;
    }
}
