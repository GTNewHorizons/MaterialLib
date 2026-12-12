package com.ruling_0.materiallib.api;

import java.util.List;

import net.minecraft.item.ItemStack;

final class TestBackedShape implements BackedShape {

    private final String modid;
    private final String name;
    private Material[] served = new Material[0];
    private final ShapeProperties props = new ShapeProperties();

    TestBackedShape(String modid, String name) {
        this.modid = modid;
        this.name = name;
    }

    @Override
    public String getModId() { return modid; }

    @Override
    public String getName() { return name; }

    @Override
    public List<String> getOreDicts() { return List.of(name); }

    @Override
    public List<String> getVariants() { return List.of(); }

    @Override
    public void registerWithGame() {}

    @Override
    public ItemStack getStack(Material material, int amount) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void bindServedMaterials(Material[] materials) {
        this.served = materials;
    }

    @Override
    public Material[] getServedMaterials() { return served; }

    @Override
    public ShapeProperties properties() {
        return props;
    }
}
