package com.ruling_0.materiallib.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.gtnewhorizon.gtnhmixins.IEarlyMixinLoader;

import cpw.mods.fml.relauncher.FMLLaunchHandler;
import cpw.mods.fml.relauncher.IFMLLoadingPlugin;

/// Loads MaterialLib's early mixins, which ask a placed material fluid's
/// [com.ruling_0.materiallib.api.FluidBehavior] wherever vanilla asks whether a block is water or lava.
@IFMLLoadingPlugin.MCVersion("1.7.10")
public final class MaterialLibCore implements IFMLLoadingPlugin, IEarlyMixinLoader {

    private static final List<String> COMMON_MIXINS = List.of(
        "MixinBlockDynamicLiquid_FluidBehavior",
        "MixinBlockFalling_FluidBehavior",
        "MixinBlockFarmland_FluidBehavior",
        "MixinBlockLilyPad_FluidBehavior",
        "MixinBlock_FluidBehavior",
        "MixinEntityBoat_FluidBehavior",
        "MixinEntityFishHook_FluidBehavior",
        "MixinEntityLivingBase_FluidBehavior",
        "MixinEntity_FluidBehavior",
        "MixinItems_FluidBehavior",
        "MixinPathFinder_FluidBehavior",
        "MixinPathNavigate_FluidBehavior",
        "MixinWorld_FluidBehavior");
    private static final List<String> CLIENT_MIXINS = List
        .of("client.AccessorEntityRenderer", "client.MixinEntityRenderer_FluidBehavior",
            "client.MixinGuiIngameForge_FluidBehavior");

    @Override
    public String getMixinConfig() { return "mixins.materiallib.early.json"; }

    @Override
    public List<String> getMixins(Set<String> loadedCoreMods) {
        List<String> mixins = new ArrayList<>(COMMON_MIXINS);
        if (FMLLaunchHandler.side().isClient()) mixins.addAll(CLIENT_MIXINS);
        return mixins;
    }

    @Override
    public String[] getASMTransformerClass() { return null; }

    @Override
    public String getModContainerClass() { return null; }

    @Override
    public String getSetupClass() { return null; }

    @Override
    public void injectData(Map<String, Object> data) {}

    @Override
    public String getAccessTransformerClass() { return null; }
}
