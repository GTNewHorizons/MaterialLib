package com.ruling_0.materiallib.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;

import it.unimi.dsi.fastutil.ints.Int2IntMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorldMaterialIdsTest {

    @TempDir
    File dir;

    private final MaterialRegistry registry = new MaterialRegistry();
    private final TextureSet texture = TextureSet.of("testmod", "shiny");

    private File storeFile() {
        return new File(dir, "material-ids.json");
    }

    private File transitionsDir() {
        return new File(dir, "transitions");
    }

    private MaterialRegistry resolvedWith(String... names) {
        for (String name : names) {
            registry.newMaterial("testmod", name, texture).build();
        }
        registry.resolve();
        return registry;
    }

    @Test
    void diffReportsNothingWhenTheWorldAgreesWithTheCurrentAssignment() {
        Map<String, Integer> stored = Map.of("Iron", 0, "Gold", 1);
        Map<String, Integer> current = Map.of("Iron", 0, "Gold", 1, "Tin", 2);

        assertFalse(WorldMaterialIds.diff(stored, current).isMismatch());
    }

    @Test
    void diffReportsAMovedMaterial() {
        WorldMaterialIds.Diff diff = WorldMaterialIds.diff(Map.of("Iron", 0), Map.of("Iron", 5));

        assertTrue(diff.isMismatch());
        assertEquals(Map.of(0, 5), diff.movedIndices());
        assertTrue(diff.removedIndices().isEmpty());
    }

    @Test
    void diffReportsARemovedMaterial() {
        WorldMaterialIds.Diff diff = WorldMaterialIds.diff(Map.of("Iron", 0, "Gone", 1), Map.of("Iron", 0));

        assertTrue(diff.isMismatch());
        assertEquals(List.of(1), diff.removedIndices());
        assertTrue(diff.movedIndices().isEmpty());
    }

    @Test
    void checkStampsAFreshWorldAtListVersionOne() {
        MaterialRegistry resolved = resolvedWith("Gold", "Iron");

        WorldMaterialIds.check(resolved, "", dir);

        MaterialIdStore.WorldIds stored = MaterialIdStore.read(storeFile());
        assertEquals(1, stored.listVersion());
        assertEquals(resolved.getContentHash(), stored.hash());
        assertEquals(resolved.getAssignedIndices(), stored.materials());
        assertEquals(1, WorldMaterialIds.currentListVersion());
        assertFalse(transitionsDir().exists());
    }

    @Test
    void checkLeavesAMatchingWorldUntouched() {
        MaterialRegistry resolved = resolvedWith("Gold", "Iron");
        MaterialIdStore.write(storeFile(), 3, resolved.getContentHash(), "", resolved.getAssignedIndices());

        WorldMaterialIds.check(resolved, "", dir);

        assertEquals(3, MaterialIdStore.read(storeFile()).listVersion());
        assertEquals(3, WorldMaterialIds.currentListVersion());
        assertFalse(transitionsDir().exists());
    }

    @Test
    void aChangedOverrideDigestAdvancesTheListVersionWithoutMovingAnIndex() {
        MaterialRegistry resolved = resolvedWith("Gold", "Iron");
        MaterialIdStore.write(storeFile(), 3, resolved.getContentHash(), "", resolved.getAssignedIndices());

        WorldMaterialIds.check(resolved, "digest", dir);

        MaterialIdStore.WorldIds stored = MaterialIdStore.read(storeFile());
        assertEquals(4, stored.listVersion());
        assertEquals("digest", stored.overrides());
        assertTrue(
            WorldMaterialIds.transitions()
                .remap(3, 4)
                .isEmpty());
    }

    @Test
    void checkWritesATransitionAndAdvancesTheStoreOnMismatch() {
        MaterialRegistry resolved = resolvedWith("Iron");
        MaterialIdStore
            .write(storeFile(), 1, MaterialRegistry.contentHash(List.of("Gone", "Iron")), "",
                Map.of("Gone", 0, "Iron", 1));

        WorldMaterialIds.check(resolved, "", dir);

        Int2IntMap remap = WorldMaterialIds.transitions()
            .remap(1, 2);
        assertEquals(0, remap.get(1));
        assertEquals(MaterialIdTransitions.DELETE, remap.get(0));
        MaterialIdStore.WorldIds stored = MaterialIdStore.read(storeFile());
        assertEquals(2, stored.listVersion());
        assertEquals(resolved.getContentHash(), stored.hash());
        assertEquals(resolved.getAssignedIndices(), stored.materials());
        assertEquals(2, WorldMaterialIds.currentListVersion());
        assertEquals(0, MaterialIdTransitions.load(transitionsDir()).compose(1, 2).get(1));
        assertEquals(MaterialIdTransitions.DELETE, MaterialIdTransitions.load(transitionsDir()).compose(1, 2).get(0));
    }

    @Test
    void checkKeepsTheTransitionChainContiguousAcrossRepeatedMismatches() {
        MaterialRegistry resolved = resolvedWith("Iron");
        MaterialIdStore
            .write(storeFile(), 4, MaterialRegistry.contentHash(List.of("Gone", "Iron")), "",
                Map.of("Gone", 0, "Iron", 1));

        WorldMaterialIds.check(resolved, "", dir);

        assertEquals(5, MaterialIdStore.read(storeFile()).listVersion());
        assertEquals(0, MaterialIdTransitions.load(transitionsDir()).compose(4, 5).get(1));
    }

    @Test
    void aPureAdditionAdvancesTheVersionWithoutAMigration() {
        MaterialRegistry resolved = resolvedWith("Iron", "Zinc");
        MaterialIdStore.write(storeFile(), 1, MaterialRegistry.contentHash(List.of("Iron")), "", Map.of("Iron", 0));

        WorldMaterialIds.check(resolved, "", dir);

        assertEquals(2, MaterialIdStore.read(storeFile()).listVersion());
        assertTrue(WorldMaterialIds.transitions()
            .remap(1, 2)
            .isEmpty());
    }

    @Test
    void checkRejectsATransitionToAnUnassignedIndex() {
        MaterialRegistry resolved = resolvedWith("Iron");
        MaterialIdStore.write(storeFile(), 2, resolved.getContentHash(), "", resolved.getAssignedIndices());
        MaterialIdTransitions.write(transitionsDir(), 1, 2, Map.of(0, 1), List.of());

        assertThrows(IllegalStateException.class, () -> WorldMaterialIds.check(resolved, "", dir));
    }

    /// Only the index at the end of the chain has to be assigned: a step may move a material past the end of the
    /// current assignment when a later step moves it back or removes it.
    @Test
    void checkAcceptsAnUnassignedIndexThatALaterTransitionLeaves() {
        MaterialRegistry resolved = resolvedWith("Iron");
        MaterialIdStore.write(storeFile(), 3, resolved.getContentHash(), "", resolved.getAssignedIndices());
        MaterialIdTransitions.write(transitionsDir(), 1, 2, Map.of(0, 1, 1, 2), List.of());
        MaterialIdTransitions.write(transitionsDir(), 2, 3, Map.of(1, 0), List.of(2));

        WorldMaterialIds.check(resolved, "", dir);

        assertEquals(3, WorldMaterialIds.currentListVersion());
    }

    @Test
    void checkRefusesAStoreOrTransitionsLinkedOutsideTheWorld() throws Exception {
        MaterialRegistry resolved = resolvedWith("Iron");
        File store = new File(dir, "world/materiallib");
        File transitions = new File(store, "transitions");
        File outside = new File(dir, "outside");
        assertTrue(store.getParentFile().mkdir() && outside.mkdir());

        linkDirectory(store, outside);
        assertThrows(IllegalStateException.class, () -> WorldMaterialIds.check(resolved, "", store));
        assertEquals(0, outside.list().length);
        Files.delete(store.toPath());

        assertTrue(store.mkdir());
        linkDirectory(transitions, outside);
        assertThrows(IllegalStateException.class, () -> WorldMaterialIds.check(resolved, "", store));
        Files.delete(transitions.toPath());
    }

    @Test
    void checkDoesNotWriteThroughALinkedTempFile() throws Exception {
        File victim = new File(dir, "victim.txt");
        Files.writeString(victim.toPath(), "untouched");
        Files.createLink(new File(dir, "material-ids.json.tmp").toPath(), victim.toPath());

        WorldMaterialIds.check(resolvedWith("Iron"), "", dir);

        assertEquals("untouched", Files.readString(victim.toPath()));
    }

    /// Links with a junction on Windows, where a symbolic link takes administrator rights. JUnit cannot clean up a
    /// junction, so a test deletes its own.
    private static void linkDirectory(File link, File target) throws Exception {
        if (File.separatorChar == '/') {
            Files.createSymbolicLink(link.toPath(), target.toPath());
            return;
        }
        Process mklink = new ProcessBuilder("cmd", "/c", "mklink", "/J", link.getPath(), target.getPath())
            .redirectErrorStream(true)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .start();
        assertEquals(0, mklink.waitFor());
    }
}
