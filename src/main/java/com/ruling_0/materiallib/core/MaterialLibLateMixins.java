package com.ruling_0.materiallib.core;

import java.util.List;
import java.util.Set;

import com.gtnewhorizon.gtnhmixins.ILateMixinLoader;
import com.gtnewhorizon.gtnhmixins.LateMixin;

/// Loads MaterialLib's mixins into other mods, each only when its mod is present.
@LateMixin
public final class MaterialLibLateMixins implements ILateMixinLoader {

    @Override
    public String getMixinConfig() { return "mixins.materiallib.late.json"; }

    @Override
    public List<String> getMixins(Set<String> loadedMods) {
        return loadedMods.contains("etfuturum") ? List.of("MixinEntityNewBoat_FluidBehavior") : List.of();
    }
}
