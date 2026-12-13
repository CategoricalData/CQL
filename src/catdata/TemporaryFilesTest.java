package catdata;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Unit tests for {@link TemporaryFiles}: a file or a folder is made for its owner only, is in use
 * until it is deleted, and is deleted whole; nothing it did not make is touched.
 */
class TemporaryFilesTest {

  @SuppressWarnings("resource")
private static boolean posix() {
    return FileSystems.getDefault().supportedFileAttributeViews().contains("posix");
  }

  @Test
  void makesAFileForItsOwnerAndDeletesIt() throws Exception {
    Path file = TemporaryFiles.file("cql-test-", ".txt", "some text");
    try {
      assertTrue(TemporaryFiles.inUse(file));
      assertEquals("some text", Files.readString(file));
      assertTrue(file.getFileName().toString().startsWith("cql-test-"), file.toString());
      assertTrue(file.getFileName().toString().endsWith(".txt"), file.toString());
      if (posix()) {
        assertEquals(
            PosixFilePermissions.fromString("rw-------"), Files.getPosixFilePermissions(file));
      }
    } finally {
      TemporaryFiles.delete(file);
    }
    assertFalse(Files.exists(file));
    assertFalse(TemporaryFiles.inUse(file));
  }

  @Test
  void makesAnEmptyFile() throws Exception {
    Path file = TemporaryFiles.file("cql-test-", null);
    try {
      assertEquals(0, Files.size(file));
      assertTrue(file.isAbsolute());
    } finally {
      TemporaryFiles.delete(file);
    }
    assertFalse(Files.exists(file));
  }

  @Test
  void deletesAFolderWithWhatIsInIt() throws Exception {
    Path folder = TemporaryFiles.folder("cql-test-");
    assertTrue(TemporaryFiles.inUse(folder));
    if (posix()) {
      assertEquals(
          PosixFilePermissions.fromString("rwx------"), Files.getPosixFilePermissions(folder));
    }
    Files.createDirectories(folder.resolve("a").resolve("b"));
    Files.writeString(folder.resolve("a").resolve("b").resolve("c.txt"), "c");
    Files.writeString(folder.resolve("d.txt"), "d");
    TemporaryFiles.delete(folder);
    assertFalse(Files.exists(folder));
    assertFalse(TemporaryFiles.inUse(folder));
  }

  @Test
  void leavesAloneWhatItDidNotMake(@TempDir Path dir) throws Exception {
    Path file = Files.writeString(dir.resolve("kept.txt"), "kept");
    TemporaryFiles.delete(file);
    TemporaryFiles.delete(dir);
    TemporaryFiles.delete(null);
    assertTrue(Files.exists(file));
    assertFalse(TemporaryFiles.inUse(file));
  }

  /** A link inside a folder is deleted as a link: what it points to stays. */
  @Test
  void deletesALinkAndNotWhatItPointsTo(@TempDir Path dir) throws Exception {
    Path outside = Files.writeString(dir.resolve("outside.txt"), "outside");
    Path folder = TemporaryFiles.folder("cql-test-");
    boolean linked;
    try {
      Files.createSymbolicLink(folder.resolve("link"), dir);
      linked = true;
    } catch (IOException | UnsupportedOperationException e) {
      linked = false;
    }
    TemporaryFiles.delete(folder);
    assumeTrue(linked, "this system does not make symbolic links");
    assertFalse(Files.exists(folder));
    assertTrue(Files.exists(outside));
  }
}
