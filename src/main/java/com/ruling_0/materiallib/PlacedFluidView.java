package com.ruling_0.materiallib;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;

import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.RenderBlockOverlayEvent;

import com.ruling_0.materiallib.api.FluidBehavior;
import com.ruling_0.materiallib.api.ShapeFluidBlock;
import com.ruling_0.materiallib.mixins.early.client.AccessorEntityRenderer;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;

/// Draws the fog and screen overlay of the placed fluid at the player's eyes, as its [FluidBehavior] sets them.
public final class PlacedFluidView {

    @SubscribeEvent
    public void onFogDensity(EntityViewRenderEvent.FogDensity event) {
        if (!(event.block instanceof ShapeFluidBlock fluid)) return;
        float density = fluid.getBehavior().getFogDensity(event.entity);
        if (density < 0) return;
        GL11.glFogi(GL11.GL_FOG_MODE, GL11.GL_EXP);
        event.density = density;
        event.setCanceled(true);
    }

    @SubscribeEvent
    public void onFogColors(EntityViewRenderEvent.FogColors event) {
        if (!(event.block instanceof ShapeFluidBlock fluid)) return;
        FluidBehavior behavior = fluid.getBehavior();
        if (behavior.getFogDensity(event.entity) < 0) return;
        int color = behavior.getFogColor(fluid.getFluid());
        float light = light(event.renderer, (float) event.renderPartialTicks);
        event.red = (color >> 16 & 255) / 255F * light;
        event.green = (color >> 8 & 255) / 255F * light;
        event.blue = (color & 255) / 255F * light;
    }

    /// The light level vanilla multiplies its own fog colors by.
    private static float light(EntityRenderer renderer, float partialTicks) {
        AccessorEntityRenderer fog = (AccessorEntityRenderer) renderer;
        float previous = fog.materiallib$getFogColor2();
        return previous + (fog.materiallib$getFogColor1() - previous) * partialTicks;
    }

    /// Replaces the water overlay vanilla shows for a placed fluid at the eyes with the fluid's own.
    @SubscribeEvent
    public void onOverlay(RenderBlockOverlayEvent event) {
        if (event.overlayType != RenderBlockOverlayEvent.OverlayType.WATER) return;
        FluidBehavior eyes = FluidBehavior.atEyes(event.player);
        if (eyes == null) return;
        event.setCanceled(true);
        String texture = eyes.getOverlayTexture();
        if (texture != null) drawOverlay(event.player, new ResourceLocation(texture), event.renderPartialTicks);
    }

    /// Draws `texture` as vanilla draws its underwater overlay: shifted by the player's rotation, at the player's
    /// brightness.
    private static void drawOverlay(EntityPlayer player, ResourceLocation texture, float partialTicks) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
        float brightness = player.getBrightness(partialTicks);
        GL11.glColor4f(brightness, brightness, brightness, 0.5F);
        GL11.glEnable(GL11.GL_BLEND);
        OpenGlHelper.glBlendFunc(770, 771, 1, 0);
        GL11.glPushMatrix();
        float u = -player.rotationYaw / 64.0F;
        float v = player.rotationPitch / 64.0F;
        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        tessellator.addVertexWithUV(-1, -1, -0.5, 4 + u, 4 + v);
        tessellator.addVertexWithUV(1, -1, -0.5, u, 4 + v);
        tessellator.addVertexWithUV(1, 1, -0.5, u, v);
        tessellator.addVertexWithUV(-1, 1, -0.5, 4 + u, v);
        tessellator.draw();
        GL11.glPopMatrix();
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        GL11.glDisable(GL11.GL_BLEND);
    }
}
