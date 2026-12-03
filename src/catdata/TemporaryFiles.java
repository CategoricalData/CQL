package catdata;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * The temporary files and folders that CQL makes for its own use, in Java's temporary directory.
 * Each is made by {@link Files#createTempFile} or {@link Files#createTempDirectory}, so that where
 * the file system has POSIX permissions only its owner can read it. Each is in the set of those in
 * use from the moment it is made until it is deleted, and one shutdown hook deletes what is still
 * in the set when Java ends, as when Java ends while one is in use. Code that makes one deletes it
 * with {@link #delete(Path)} in a {@code finally} block once it has been read; one that cannot be
 * deleted then, as on Windows while another program has it open, stays in the set. The set holds
 * only what is in use, where {@link java.io.File#deleteOnExit()} would keep every path until Java
 * ends.
 */
public final class TemporaryFiles {
  private static final Set<Path> IN_USE = ConcurrentHashMap.newKeySet();

  static {
    try {
      Runtime.getRuntime()
          .addShutdownHook(new Thread(TemporaryFiles::deleteInUse, "cql-temporary-files"));
    } catch (IllegalStateException e) {
      // Java is ending already, and delete() deletes what it is given
    }
  }

  private TemporaryFiles() {}

  /** A new, empty file, whose name begins with the prefix and ends with the suffix. */
  public static Path file(String prefix, String suffix) throws IOException {
    Path file = Files.createTempFile(prefix, suffix).toAbsolutePath();
    IN_USE.add(file);
    return file;
  }

  /** A new file holding the text, in UTF-8. */
  public static Path file(String prefix, String suffix, String text) throws IOException {
    Path file = file(prefix, suffix);
    Files.writeString(file, text, StandardCharsets.UTF_8);
    return file;
  }

  /** A new, empty folder, whose name begins with the prefix. */
  public static Path folder(String prefix) throws IOException {
    Path folder = Files.createTempDirectory(prefix).toAbsolutePath();
    IN_USE.add(folder);
    return folder;
  }

  /**
   * Deletes a file or a folder made here, a folder with everything in it. What cannot be deleted
   * now stays in use, and is deleted when Java ends. A path that was not made here, or that is
   * null, is left alone.
   */
  public static void delete(Path path) {
    if (path != null && IN_USE.contains(path) && deleteTree(path)) {
      IN_USE.remove(path);
    }
  }

  /** Whether a file or a folder was made here and has not been deleted yet. */
  public static boolean inUse(Path path) {
    return IN_USE.contains(path);
  }

  /** Deletes a file, or a folder with everything in it; false when something is left. */
  private static boolean deleteTree(Path path) {
    try {
      if (Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS)) {
        List<Path> all;
        try (Stream<Path> walk = Files.walk(path)) {
          all = walk.sorted(Comparator.reverseOrder()).toList();
        }
        for (Path p : all) {
          Files.deleteIfExists(p);
        }
      } else {
        Files.deleteIfExists(path);
      }
      return true;
    } catch (IOException | UncheckedIOException e) {
      return false;
    }
  }

  /** Deletes what is in use, when Java ends. */
  private static void deleteInUse() {
    for (Path path : IN_USE) {
      deleteTree(path);
    }
  }
}
