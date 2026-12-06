package catdata.provers;

import catdata.Pair;
import catdata.TemporaryFiles;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class EProver<T, C, V> extends DPKB<T, C, V> {

  // done elsewhere for convenience
  // TODO CQL empty sorts check
  public EProver(String exePath, KBTheory<T, C, V> th, long seconds, boolean isAuto) {
    super(th);
    this.seconds = seconds;
    this.exePath = exePath;
    this.auto = isAuto;
  }

  public static Pair<Optional<Boolean>, String> check(
      String exePath, long seconds, String s, boolean auto) {
    Process proc;
    BufferedReader reader;

    File f = new File(exePath);
    if (!f.exists()) {
      throw new RuntimeException("File does not exist: " + exePath);
    }

    Path g = null;
    try {
      g = TemporaryFiles.file("AqlEProver", ".tptp", s);
      proc = new ProcessBuilder(command(exePath, auto, "--proof-object", seconds, g)).start();

      reader = new BufferedReader(new InputStreamReader(proc.getInputStream()));

      String line;
      StringBuffer sb = new StringBuffer();

      while ((line = reader.readLine()) != null) {
        sb.append(line);
        sb.append("\n");
        if (line.contains("# Proof found!")) {
          return new Pair<>(Optional.of(true), sb.toString());
        } else if (line.contains("# No proof found!")) {
          return new Pair<>(Optional.of(false), sb.toString());
        } else if (line.contains("# Failure:")) {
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
      TemporaryFiles.delete(g);
    }
  }

  /**
   * E's command line for a problem in a file, as a list of arguments, so that no path in it is
   * split at its spaces.
   */
  static List<String> command(
      String exePath, boolean auto, String output, long seconds, Path problem) {
    List<String> command = new ArrayList<>();
    command.add(exePath);
    if (auto) {
      command.add("--auto");
    }
    command.add(output);
    command.add("--cpu-limit=" + seconds);
    command.add(problem.toString());
    return command;
  }

  private long seconds;
  private String exePath;
  private final boolean auto;

  @Override
  public synchronized boolean eq(Map<V, T> ctx, KBExp<C, V> lhs, KBExp<C, V> rhs) {

    Process proc;
    BufferedReader reader;

    File f = new File(exePath);
    if (!f.exists()) {
      throw new RuntimeException("File does not exist: " + exePath);
    }

    Path g = null;
    try {
      g = TemporaryFiles.file("AqlEProver", ".tptp", kb.tff(ctx, lhs, rhs));
      proc = new ProcessBuilder(command(exePath, auto, "--silent", seconds, g)).start();

      reader = new BufferedReader(new InputStreamReader(proc.getInputStream()));

      String line;

      while ((line = reader.readLine()) != null) {
        // System.out.println(line);
        if (line.contains("# Proof found!")) {
          return true;
        } else if (line.contains("# No proof found!")) {
          return false;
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
      TemporaryFiles.delete(g);
    }
  }

  @Override
  public String toString() {
    return "E prover";
  }

  @Override
  public void add(C c, T t) {}

  @Override
  public boolean supportsTrivialityCheck() {
    return true;
  }
}
