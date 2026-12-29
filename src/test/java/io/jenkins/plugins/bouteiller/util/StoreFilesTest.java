package io.jenkins.plugins.bouteiller.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import hudson.XmlFile;
import hudson.util.XStream2;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Loading of the store files: an unreadable file is never overwritten. */
class StoreFilesTest {
    private static final Logger LOGGER = Logger.getLogger(StoreFilesTest.class.getName());
    private static final String TRUNCATED = "<io.jenkins.plugins.bouteiller.util.StoreFilesTest_-Store><names><str";

    /** A store as the plugin has them: a list filled by XStream. */
    static final class Store {
        List<String> names = new ArrayList<>();
    }

    private static XmlFile xml(Path file) {
        return new XmlFile(new XStream2(), file.toFile());
    }

    private static List<Path> asideOf(Path file) throws Exception {
        try (var files = Files.list(file.getParent())) {
            return files.filter(path -> path.getFileName().toString().startsWith(file.getFileName() + ".unreadable-"))
                    .toList();
        }
    }

    @Test
    void aMissingFileLeavesTheStoreEmptyAndWritable(@TempDir Path folder) {
        Store store = new Store();
        assertTrue(StoreFiles.load(xml(folder.resolve("store.xml")), store, store.names::clear, LOGGER, "the test store"));
        assertTrue(store.names.isEmpty());
    }

    @Test
    void aReadableFileIsLoaded(@TempDir Path folder) throws Exception {
        Path file = folder.resolve("store.xml");
        Store saved = new Store();
        saved.names.add("alice");
        xml(file).write(saved);
        Store store = new Store();
        assertTrue(StoreFiles.load(xml(file), store, store.names::clear, LOGGER, "the test store"));
        assertEquals(List.of("alice"), store.names);
        assertTrue(asideOf(file).isEmpty());
    }

    @Test
    void anUnreadableFileIsMovedAsideAndTheStoreReset(@TempDir Path folder) throws Exception {
        Path file = folder.resolve("store.xml");
        Files.writeString(file, TRUNCATED);
        Store store = new Store();
        store.names.add("half read");
        boolean[] reset = {false};
        assertTrue(StoreFiles.load(xml(file), store, () -> {
            reset[0] = true;
            store.names.clear();
        }, LOGGER, "the test store"));
        assertTrue(reset[0]);
        assertTrue(store.names.isEmpty());
        assertFalse(Files.exists(file));
        List<Path> aside = asideOf(file);
        assertEquals(1, aside.size());
        assertEquals(TRUNCATED, Files.readString(aside.get(0)));
    }

    @Test
    void aFileThatCannotBeMovedAsideIsLeftUntouchedAndTheStoreMayNotWrite(@TempDir Path folder) throws Exception {
        Path file = folder.resolve("store.xml");
        Files.writeString(file, TRUNCATED);
        File directory = folder.toFile();
        // A read-only folder forbids the move; root ignores the permission, and the case cannot be reproduced then.
        assumeTrue(directory.setWritable(false) && !directory.canWrite(), "the folder cannot be made read-only");
        try {
            Store store = new Store();
            assertFalse(StoreFiles.load(xml(file), store, store.names::clear, LOGGER, "the test store"));
            assertEquals(TRUNCATED, Files.readString(file));
            assertTrue(asideOf(file).isEmpty());
        } finally {
            directory.setWritable(true);
        }
    }
}
