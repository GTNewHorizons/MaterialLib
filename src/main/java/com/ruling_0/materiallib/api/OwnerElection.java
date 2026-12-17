package com.ruling_0.materiallib.api;

import java.util.List;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.function.Predicate;

import com.ruling_0.materiallib.MaterialLib;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

/// The owner-election policy shared by the material, shape, and empty container unifications, kept in one place so
/// they cannot drift. Low-priority candidates are passed over when any other candidate exists. Among the rest, a name
/// is owned by its persisted owner when that mod supplied a candidate this session, else by the alphabetically first
/// candidate modid.
final class OwnerElection {

    private OwnerElection() {}

    /// Elects the owning modid for `name`, logging when a persisted owner loses. `kind` and `candidateVerb` fill the
    /// log message, e.g. "Material" and "declared".
    static <T> String choose(String kind, String name, List<T> candidates, Function<T, String> modidOf,
                             Predicate<T> lowPrio, String persistedOwner, String candidateVerb) {
        TreeSet<String> modids = modids(electable(candidates, lowPrio), modidOf);
        if (persistedOwner != null && modids.contains(persistedOwner)) {
            return persistedOwner;
        }
        String owner = modids.first();
        if (persistedOwner != null) {
            String supplied = modids(candidates, modidOf).contains(persistedOwner) ? "only a low-priority candidate" :
                "no candidate";
            MaterialLib.LOG.info(
                "{} {} was owned by {}, which {} {} this session; reassigning to {}",
                kind,
                name,
                persistedOwner,
                candidateVerb,
                supplied,
                owner);
        }
        return owner;
    }

    /// Elects the owning candidate for `name`; as [#choose], returning the candidate rather than its modid.
    static <T> T chooseCandidate(String kind, String name, List<T> candidates, Function<T, String> modidOf,
                                 Predicate<T> lowPrio, String persistedOwner, String candidateVerb) {
        String owner = choose(kind, name, candidates, modidOf, lowPrio, persistedOwner, candidateVerb);
        for (T candidate : electable(candidates, lowPrio)) {
            if (modidOf.apply(candidate).equals(owner)) {
                return candidate;
            }
        }
        throw new IllegalStateException("No " + kind + " candidate for " + name + " is owned by " + owner);
    }

    /// The candidates not marked low priority, or every candidate when all are.
    private static <T> List<T> electable(List<T> candidates, Predicate<T> lowPrio) {
        List<T> electable = new ObjectArrayList<>();
        for (T candidate : candidates) {
            if (!lowPrio.test(candidate)) electable.add(candidate);
        }
        return electable.isEmpty() ? candidates : electable;
    }

    private static <T> TreeSet<String> modids(List<T> candidates, Function<T, String> modidOf) {
        TreeSet<String> modids = new TreeSet<>();
        for (T candidate : candidates) {
            modids.add(modidOf.apply(candidate));
        }
        return modids;
    }
}
