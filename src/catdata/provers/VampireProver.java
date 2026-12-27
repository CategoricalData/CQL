package catdata.provers;

import catdata.Pair;
import catdata.TemporaryFiles;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;

public class VampireProver<T, C, V> extends DPKB<T, C, V> {

  private static final String TRUE = "% SZS status Theorem";

  private static final String FALSE = "% SZS status CounterSatisfiable";

  private static final String FAILURE = "% Exception";

  private final long seconds;
  private final String exePath;

  // done elsewhere for convenience
  // TODO CQL empty sorts check
  public VampireProver(String exePath, KBTheory<T, C, V> th, long seconds) {
    super(th);
    this.seconds = seconds;
    this.exePath = exePath;
  }

  /** Checks that the prover is there, before a file is made for it. */
  private static void exists(String exePath) {
    var f = new File(exePath);
    if (!f.exists()) {
      throw new RuntimeException("File does not exist: " + exePath);
    }
  }

  /**
   * Starts Vampire on a problem in a file. The arguments go as a list, so that no path in them is
   * split at its spaces.
   */
  private static Process runProver(String exePath, long seconds, Path problem) throws IOException {
    return new ProcessBuilder(
            exePath, "--mode", "casc", "-t", Long.toString(seconds), problem.toString())
        .start();
  }

  public static Pair<Optional<Boolean>, String> check(String exePath, long seconds, String s) {
    exists(exePath);
    Path problem = null;
    try {
      problem = TemporaryFiles.file("CqlVampireProver", ".tptp", s);
      var proc = runProver(exePath, seconds, problem);
      var reader = new BufferedReader(new InputStreamReader(proc.getInputStream()));

      String line;
      var sb = new StringBuffer();

      while ((line = reader.readLine()) != null) {
        sb.append(line);
        sb.append("\n");
        if (line.contains(TRUE)) {
          return new Pair<>(Optional.of(true), sb.toString());
        } else if (line.contains(FALSE)) {
          return new Pair<>(Optional.of(false), sb.toString());
        } else if (line.contains(FAILURE)) {
          return new Pair<>(Optional.empty(), sb.toString());
        }
      }
      System.err.println(sb.toString());
      reader = new BufferedReader(new InputStreamReader(proc.getErrorStream()));

      while ((line = reader.readLine()) != null) {
        System.err.print(line);
      }

      throw new RuntimeException("0Internal theorem prover anomaly.");
    } catch (IOException e) {
      e.printStackTrace();
      throw new RuntimeException("1Internal theorem prover anomaly: " + e.getLocalizedMessage());
    } finally {
      TemporaryFiles.delete(problem);
    }
  }

  @Override
  public synchronized boolean eq(Map<V, T> ctx, KBExp<C, V> lhs, KBExp<C, V> rhs) {
    exists(exePath);
    Path problem = null;
    try {
      problem = TemporaryFiles.file("CqlVampireProver", ".tptp", kb.tff(ctx, lhs, rhs));
      var proc = runProver(exePath, seconds, problem);
      var reader = new BufferedReader(new InputStreamReader(proc.getInputStream()));

      String line;

      while ((line = reader.readLine()) != null) {
        System.out.println(line);
        if (line.contains(TRUE)) {
          return true;
        } else if (line.contains(FALSE)) {
          return false;
        } else if (line.contains(FAILURE)) {
          throw new RuntimeException("Theorem prover error: did not decide " + lhs + " = " + rhs);
        }
      }
      reader = new BufferedReader(new InputStreamReader(proc.getErrorStream()));

      while ((line = reader.readLine()) != null) {
        System.err.print(line);
      }
      throw new RuntimeException("Theorem prover error: did not decide " + lhs + " = " + rhs);
    } catch (IOException e) {
      throw new RuntimeException(e);
    } finally {
      TemporaryFiles.delete(problem);
    }
  }

  @Override
  public String toString() {
    return "Vampire prover";
  }

  @Override
  public void add(C c, T t) {}

  @Override
  public boolean supportsTrivialityCheck() {
    return true;
  }
}
