package com.ruling_0.materiallib.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.EnumCreatureType;

import org.junit.jupiter.api.Test;

class BlockShapeBuilderTest {

    @Test
    void aVariantBaseWithoutVariantsFailsLoudly() {
        BlockShapeBuilder builder = new BlockShapeBuilder("testmod", "ore").variantBase("stone", "minecraft:stone");

        assertThrows(IllegalStateException.class, builder::build);
    }

    @Test
    void harvestToolDefaultsToPickaxeOnlyWithAHarvestLevelHook() {
        assertEquals("wrench",
            blockWith(new BlockBehavior(null, null, null, (m, v) -> 1, "wrench", null, null, false, true))
                .getHarvestTool(0));
        assertEquals("wrench",
            blockWith(new BlockBehavior(null, null, null, null, "wrench", null, null, false, true)).getHarvestTool(0));
        assertEquals("pickaxe",
            blockWith(new BlockBehavior(null, null, null, (m, v) -> 1, null, null, null, false, true))
                .getHarvestTool(0));
        assertNull(blockWith(BlockBehavior.NONE).getHarvestTool(0));
    }

    @Test
    void placeAndBreakCallbacksRunAtThePosition() {
        List<String> calls = new ArrayList<>();
        ShapeBlock block = build(
            new BlockShapeBuilder("testmod", "block").onPlace((w, x, y, z) -> calls.add("place " + x + y + z))
                .onBreak((w, x, y, z) -> calls.add("break " + x + y + z)));

        block.onBlockAdded(null, 1, 2, 3);
        block.breakBlock(null, 4, 5, 6, block, 0);

        assertEquals(List.of("place 123", "break 456"), calls);
    }

    @Test
    void beaconBaseAndSpawnsDefaultOffAndOnAndFlipWhenSet() {
        ShapeBlock plain = build(new BlockShapeBuilder("testmod", "plain"));
        ShapeBlock set = build(new BlockShapeBuilder("testmod", "set").beaconBase().disableCreatureSpawns());

        assertFalse(plain.isBeaconBase(null, 0, 0, 0, 0, 1, 0));
        assertTrue(set.isBeaconBase(null, 0, 0, 0, 0, 1, 0));
        assertFalse(set.canCreatureSpawn(EnumCreatureType.monster, null, 0, 0, 0));
    }

    private static ShapeBlock build(BlockShapeBuilder builder) {
        return (ShapeBlock) builder.create();
    }

    private static ShapeBlock blockWith(BlockBehavior behavior) {
        return new ShapeBlock(
            "testmod",
            "frame",
            new String[] { "frame" },
            null,
            null,
            null,
            behavior,
            null);
    }
}
