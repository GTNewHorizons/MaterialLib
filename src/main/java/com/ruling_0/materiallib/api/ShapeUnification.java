package com.ruling_0.materiallib.api;

import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.ruling_0.materiallib.MaterialLib;

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;

/// Collapses shapes that share a name down to a single canonical shape with one owning mod.
///
/// Two mods may each declare a shape called `gear` without knowing about each other; their gears should end up
/// as one item. Every shape registered for a name is a candidate to own it. The owner is elected once, at
/// [#resolve], through [OwnerElection] with the owners persisted in the instance's [ShapeOwnerStore]. A candidate
/// registered through [#registerLowPrio] loses to any candidate not registered that way. [#canonical] maps any
/// candidate back to the canonical shape, so a material that generated a non-owning shape still resolves to the one
/// backing item.
///
/// Shapes registered through `MaterialLibAPI.registerXShape` are owned: they are never elected and must have a
/// unique name. Any other candidate for an owned shape's name fails [#resolve].
final class ShapeUnification {

    private final Object2ObjectLinkedOpenHashMap<String, List<ServedShape>> candidatesByName = new Object2ObjectLinkedOpenHashMap<>();
    private final Object2ObjectLinkedOpenHashMap<String, ServedShape> canonicalByName = new Object2ObjectLinkedOpenHashMap<>();
    private final Reference2ObjectOpenHashMap<ServedShape, ServedShape> aliasToCanonical = new Reference2ObjectOpenHashMap<>();
    private final Set<ServedShape> ownedShapes = new ReferenceOpenHashSet<>();
    private final Set<ServedShape> lowPrioShapes = new ReferenceOpenHashSet<>();
    private boolean resolved;

    /// Records a shape as a candidate to own its name and returns it. The owner is not chosen until [#resolve].
    /// Registering the same instance twice records it once.
    Shape register(ServedShape shape) {
        return register(shape, false);
    }

    /// As [#register(ServedShape)], for a candidate that loses the election to any candidate not registered this way.
    Shape registerLowPrio(ServedShape shape) {
        register(shape);
        lowPrioShapes.add(shape);
        return shape;
    }

    /// Records a shape as a candidate, or as the owner of its name when `owned`. Registering the same instance
    /// twice records it once.
    Shape register(ServedShape shape, boolean owned) {
        requireRegistration("register a shape");
        Names.validate(shape);
        List<ServedShape> candidates = candidatesByName.get(shape.getName());
        if (candidates == null) {
            candidates = new ObjectArrayList<>();
            candidatesByName.put(shape.getName(), candidates);
        }
        if (!candidates.contains(shape)) {
            candidates.add(shape);
        }
        if (owned) ownedShapes.add(shape);
        return shape;
    }

    boolean isOwned(Shape shape) {
        return ownedShapes.contains(shape);
    }

    /// Chooses the owner of every registered name and returns the full `name -> ownerModid` assignment to persist,
    /// keeping a persisted name's owner even when it has no candidate this session. Records the canonical shape and
    /// the alias mappings, and logs a name whose candidates declare differing oredict prefixes. Throws for a name
    /// whose candidates declare different variants.
    Map<String, String> resolve(Map<String, String> persistedOwners) {
        requireRegistration("resolve shape unification");
        Map<String, String> owners = new LinkedHashMap<>(persistedOwners);
        for (Map.Entry<String, List<ServedShape>> entry : candidatesByName.entrySet()) {
            String name = entry.getKey();
            List<ServedShape> candidates = entry.getValue();
            ServedShape owned = ownedCandidate(candidates);
            ServedShape canonical = owned != null ? requireSoleCandidate(name, owned, candidates) :
                OwnerElection.chooseCandidate("Shape", name, candidates, Shape::getModId, lowPrioShapes::contains,
                    persistedOwners.get(name), "registered");
            String ownerModid = canonical.getModId();
            canonicalByName.put(name, canonical);
            for (ServedShape candidate : candidates) {
                if (candidate != canonical) {
                    aliasToCanonical.put(candidate, canonical);
                    MaterialLib.LOG.info("Unified shape {}:{} onto owner {}", candidate.getModId(), name, ownerModid);
                }
            }
            requireIdenticalVariants(name, candidates, canonical);
            logOreDictDivergence(name, candidates, canonical);
            owners.put(name, ownerModid);
        }
        resolved = true;
        return owners;
    }

    /// The shape owning `name`, or null when nothing registered it or before [#resolve].
    ServedShape ownerOf(String name) {
        return canonicalByName.get(name);
    }

    /// Every registered candidate, owners and merged-away declarations alike.
    List<ServedShape> allCandidates() {
        List<ServedShape> all = new ObjectArrayList<>();
        for (List<ServedShape> candidates : candidatesByName.values()) {
            for (ServedShape candidate : candidates) {
                all.add(candidate);
            }
        }
        return all;
    }

    /// Folds each merged-away declaration's property values into the shape owning its name, keeping the owner's
    /// value where both set a property, then points the loser's holder at the owner's. Losers merge per name in
    /// modid order, keeping the result independent of registration order.
    void mergeProperties() {
        requireResolved("merge shape properties");
        for (Map.Entry<String, List<ServedShape>> entry : candidatesByName.entrySet()) {
            List<ServedShape> candidates = entry.getValue();
            if (candidates.size() == 1) continue;
            ServedShape winner = canonicalByName.get(entry.getKey());
            List<ServedShape> losers = new ObjectArrayList<>();
            for (ServedShape candidate : candidates) {
                if (candidate != winner) losers.add(candidate);
            }
            losers.sort(Comparator.comparing(Shape::getModId));
            for (ServedShape loser : losers) {
                winner.properties().mergeFrom(winner, loser.getModId(), loser.properties());
                loser.properties().redirectTo(winner.properties());
            }
        }
    }

    private ServedShape ownedCandidate(List<ServedShape> candidates) {
        for (ServedShape candidate : candidates) {
            if (ownedShapes.contains(candidate)) return candidate;
        }
        return null;
    }

    private static ServedShape requireSoleCandidate(String name, ServedShape owned, List<ServedShape> candidates) {
        if (candidates.size() == 1) return owned;
        List<String> keys = new ObjectArrayList<>();
        for (ServedShape candidate : candidates) {
            keys.add(candidate.getModId() + ":" + name);
        }
        throw new IllegalStateException(
            "Shape " + name + " is owned by " + owned.getModId() +
                ". An owned shape's name must be unique, but it has candidates " + keys);
    }

    /// Rejects a name whose candidates declare different variant lists.
    private void requireIdenticalVariants(String name, List<? extends Shape> candidates, Shape canonical) {
        List<String> ownerVariants = canonical.getVariants();
        for (Shape candidate : candidates) {
            if (candidate == canonical) continue;
            if (!ownerVariants.equals(candidate.getVariants())) {
                throw new IllegalStateException(
                    "Shapes " + canonical.getModId() + ":" + name + " and " + candidate.getModId() + ":" + name +
                        " share a name but declare different variants (" + ownerVariants + " vs " +
                        candidate.getVariants() + ")");
            }
        }
    }

    private void logOreDictDivergence(String name, List<? extends Shape> candidates, Shape canonical) {
        Set<String> ownerPrefixes = Set.copyOf(canonical.getOreDicts());
        for (Shape candidate : candidates) {
            if (candidate == canonical) continue;
            if (!ownerPrefixes.equals(Set.copyOf(candidate.getOreDicts()))) {
                MaterialLib.LOG.error(
                    "Shapes {}:{} and {}:{} share a name but declare different oredict prefixes ({} vs {}); " +
                        "registering only the owner's prefixes, so recipes using the others will not resolve",
                    canonical.getModId(),
                    name,
                    candidate.getModId(),
                    name,
                    canonical.getOreDicts(),
                    candidate.getOreDicts());
            }
        }
    }

    /// The canonical shape for a shape: itself if it owns its name or was never registered, otherwise the shape
    /// its name unified onto. Only available after [#resolve].
    Shape canonical(Shape shape) {
        requireResolved("look up the canonical shape");
        Shape canonical = aliasToCanonical.get(shape);
        return canonical != null ? canonical : shape;
    }

    /// Every canonical shape, in the order their names were first registered. Only available after [#resolve].
    Collection<ServedShape> canonicalShapes() {
        requireResolved("list canonical shapes");
        return canonicalByName.values();
    }

    /// Every shape registered as a candidate for `shape`'s name, in registration order, or the shape alone when
    /// its name was never contested. Only available after [#resolve].
    List<Shape> candidatesOf(Shape shape) {
        requireResolved("list name candidates");
        List<ServedShape> candidates = candidatesByName.get(shape.getName());
        return candidates != null ? Collections.unmodifiableList(candidates) : List.of(shape);
    }

    private void requireResolved(String what) {
        if (!resolved) {
            throw new IllegalStateException("Cannot " + what + ": shape unification has not resolved yet");
        }
    }

    private void requireRegistration(String what) {
        if (resolved) {
            throw new IllegalStateException("Cannot " + what + ": shape unification has already resolved");
        }
    }
}
