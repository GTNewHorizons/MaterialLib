package com.ruling_0.materiallib.api;

import it.unimi.dsi.fastutil.objects.Reference2BooleanLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2BooleanMap;

/// Tracks which owned backed shapes their mod has registered with the game.
///
/// An owned shape is registered by its own mod, through [MaterialLibAPI#registerShapeWithGame] from that mod's preInit.
final class OwnedShapes {

    private final Reference2BooleanMap<Shape> registered = new Reference2BooleanLinkedOpenHashMap<>();

    void add(BackedShape shape) {
        registered.putIfAbsent(shape, false);
    }

    boolean contains(Shape shape) {
        return registered.containsKey(shape);
    }

    /// Records `shape` as registered. Throws [IllegalStateException] for a shape that is not owned, is already
    /// registered, or belongs to a mod other than `activeModId`.
    void markRegistered(Shape shape, String activeModId) {
        if (!contains(shape)) {
            throw new IllegalStateException(
                name(shape) +
                    " is not an owned shape. Only shapes registered through MaterialLibAPI.registerXShape are " +
                    "registered by their mod.");
        }
        if (!shape.getModId().equals(activeModId)) {
            throw new IllegalStateException(
                "Cannot register " + name(shape) + " from mod " + activeModId + ". Call registerShapeWithGame from " +
                    shape.getModId() + "'s preInit.");
        }
        if (registered.getBoolean(shape)) {
            throw new IllegalStateException(name(shape) + " is already registered with the game.");
        }
        registered.put(shape, true);
    }

    /// Throws [IllegalStateException] listing each owned shape that is not yet registered.
    void requireAllRegistered() {
        StringBuilder missing = new StringBuilder();
        for (Reference2BooleanMap.Entry<Shape> entry : registered.reference2BooleanEntrySet()) {
            if (entry.getBooleanValue()) continue;
            if (missing.length() > 0) missing.append(", ");
            missing.append(name(entry.getKey()));
        }
        if (missing.length() > 0) {
            throw new IllegalStateException(
                "Owned shapes not registered with the game: " + missing +
                    ". Each owner must call registerShapeWithGame " + "in its preInit.");
        }
    }

    private static String name(Shape shape) {
        return shape.getModId() + ":" + shape.getName();
    }
}
