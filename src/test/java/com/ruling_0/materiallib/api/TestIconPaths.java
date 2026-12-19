package com.ruling_0.materiallib.api;

import java.util.function.Predicate;

/// Existence predicates for icon-binding tests that accept art by rule rather than by a fixed set of paths.
final class TestIconPaths {

    /// Accepts every path outside [ShapeIcons#PREFERRED_DOMAIN], so a test sees each source's file in its own domain.
    static final Predicate<String> OWN_DOMAINS = path -> !path.startsWith(ShapeIcons.PREFERRED_DOMAIN + ":");

    /// As [#OWN_DOMAINS], also rejecting the resource-pack override directories, so a chain test runs with that source
    /// missing.
    static final Predicate<String> NO_OVERRIDE = OWN_DOMAINS.and(path -> !ShapeIcons.isOverridePath(path));

    /// As [#OWN_DOMAINS], also rejecting every numbered layer sibling, bounding the layer probe.
    static final Predicate<String> NO_LAYERS = OWN_DOMAINS.and(path -> !path.contains(ShapeIcons.LAYER_SUFFIX));

    private TestIconPaths() {}
}
