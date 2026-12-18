package com.ruling_0.materiallib.core;

import java.util.List;
import java.util.Map;
import java.util.Set;

import com.gtnewhorizon.gtnhmixins.IEarlyMixinLoader;

import cpw.mods.fml.relauncher.IFMLLoadingPlugin;

/// Loads MaterialLib's early mixins, which let entity physics treat placed material fluids as the vanilla liquid their
/// kind mimics; see [com.ruling_0.materiallib.FluidKindMaterial].
@IFMLLoadingPlugin.MCVersion("1.7.10")
public final class MaterialLibCore implements IFMLLoadingPlugin, IEarlyMixinLoader {

    @Override
    public String getMixinConfig() { return "mixins.materiallib.early.json"; }

    @Override
    public List<String> getMixins(Set<String> loadedCoreMods) {
        return List.of("MixinEntity_FluidKinds", "MixinWorld_FluidKinds");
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
