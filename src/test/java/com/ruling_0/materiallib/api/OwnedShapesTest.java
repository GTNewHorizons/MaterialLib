package com.ruling_0.materiallib.api;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class OwnedShapesTest {

    private final OwnedShapes owned = new OwnedShapes();

    @Test
    void registeringAnUnownedShapeFails() {
        IllegalStateException e = assertThrows(IllegalStateException.class,
            () -> owned.markRegistered(new TestBackedShape("amod", "gear"), "amod"));
        assertTrue(e.getMessage().contains("amod:gear is not an owned shape"));
    }

    @Test
    void registeringFromAnotherModFails() {
        TestBackedShape pipe = new TestBackedShape("gregtech", "pipeTiny");
        owned.add(pipe);
        IllegalStateException e = assertThrows(IllegalStateException.class,
            () -> owned.markRegistered(pipe, "materiallib"));
        assertTrue(e.getMessage().contains("preInit"));
    }

    @Test
    void registeringTwiceFails() {
        TestBackedShape pipe = new TestBackedShape("gregtech", "pipeTiny");
        owned.add(pipe);
        owned.markRegistered(pipe, "gregtech");
        assertThrows(IllegalStateException.class, () -> owned.markRegistered(pipe, "gregtech"));
    }

    @Test
    void anUnregisteredOwnedShapeFailsTheCheckByName() {
        TestBackedShape done = new TestBackedShape("gregtech", "pipeTiny");
        TestBackedShape missed = new TestBackedShape("gregtech", "frameGt");
        owned.add(done);
        owned.add(missed);
        owned.markRegistered(done, "gregtech");
        IllegalStateException e = assertThrows(IllegalStateException.class, owned::requireAllRegistered);
        assertTrue(e.getMessage().contains("gregtech:frameGt"));
        assertFalse(e.getMessage().contains("pipeTiny"));
    }

    @Test
    void registeringBeforeShapesResolveFails() {
        IllegalStateException e = assertThrows(
            IllegalStateException.class,
            () -> new ShapeRegistry().registerShapeWithGame(new TestBackedShape("gregtech", "pipeTiny")));
        assertTrue(e.getMessage().contains("preInit"));
        assertTrue(e.getMessage().contains("gregtech:pipeTiny"));
    }
}
