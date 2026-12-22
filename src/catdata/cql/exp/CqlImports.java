package catdata.cql.exp;

import catdata.Pair;
import catdata.ParseException;
import catdata.Program;
import catdata.Program.ImportSpec;
import catdata.cql.CqlOptions.CqlOption;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Resolves file imports in place and adds their definitions at the import's position. */
final class CqlImports {

  private CqlImports() {}

  static void resolve(Program<Exp<?>> program) {
    new Resolver().resolve(program);
  }

  static Path resolvePath(String rawPath) {
    return Path.of(rawPath).toAbsolutePath().normalize();
  }

  private static final class Resolver {
    private final List<Path> activePaths = new ArrayList<>();
    private final Set<Path> importedPaths = new HashSet<>();

    void resolve(Program<Exp<?>> program) {
      expand(program);
    }

    private void expand(Program<Exp<?>> program) {
      if (program.importSpecs.isEmpty()) {
        return;
      }
      List<String> originalOrder = new ArrayList<>(program.order);
      List<ImportSpec> imports = new ArrayList<>(program.importSpecs);
      List<String> resolvedOrder = new ArrayList<>(originalOrder.size());
      int nextImport = 0;
      for (int boundary = 0; boundary <= originalOrder.size(); boundary++) {
        while (nextImport < imports.size()
            && imports.get(nextImport).declarationIndex <= boundary) {
          ImportSpec spec = imports.get(nextImport++);
          Program<Exp<?>> imported = load(spec.file);
          merge(program, imported, spec);
          resolvedOrder.addAll(imported.order);
        }
        if (boundary < originalOrder.size()) {
          resolvedOrder.add(originalOrder.get(boundary));
        }
      }
      if (nextImport != imports.size()) {
        throw new RuntimeException("Invalid import position");
      }
      program.order.clear();
      program.order.addAll(resolvedOrder);
      program.importSpecs.clear();
    }

    private Program<Exp<?>> load(String rawPath) {
      Path path;
      try {
        path = resolvePath(rawPath).toRealPath();
      } catch (IOException e) {
        throw new RuntimeException("Imported file not found or not readable: " + rawPath, e);
      }
      int cycleStart = activePaths.indexOf(path);
      if (cycleStart >= 0) {
        List<String> cycle = new ArrayList<>();
        for (int i = cycleStart; i < activePaths.size(); i++) {
          cycle.add(activePaths.get(i).toString());
        }
        cycle.add(path.toString());
        throw new RuntimeException("Import cycle detected: " + String.join(" -> ", cycle));
      }
      if (!importedPaths.add(path)) {
        throw new RuntimeException("File imported more than once: " + rawPath);
      }
      activePaths.add(path);
      try {
        String text;
        try {
          text = Files.readString(path, StandardCharsets.UTF_8);
        } catch (IOException e) {
          throw new RuntimeException(
              "Could not read imported file " + rawPath + ": " + e.getMessage(), e);
        }
        Program<Exp<?>> child;
        try {
          child = new CombinatorParser().parseProgram(text);
        } catch (ParseException | RuntimeException e) {
          throw nestedImportError(rawPath, e);
        }
        expand(child);
        return child;
      } finally {
        activePaths.remove(activePaths.size() - 1);
      }
    }

    private static void merge(Program<Exp<?>> program, Program<Exp<?>> imported, ImportSpec spec) {
      String rawPath = spec.file;
      try {
        for (Map.Entry<CqlOption, Object> option : imported.options.options.entrySet()) {
          if (program.options.options.containsKey(option.getKey())
              && !Objects.equals(program.options.options.get(option.getKey()), option.getValue())) {
            throw new RuntimeException(
                "Imported option already set: " + option.getKey() + " in " + rawPath);
          }
          program.options.options.putIfAbsent(option.getKey(), option.getValue());
        }
        for (String name : imported.order) {
          if (program.exps.containsKey(name)) {
            throw new RuntimeException("Imported definition already exists: " + name);
          }
          program.exps.put(name, imported.exps.get(name));
          program.lines.put(name, new Pair<>(spec.sourceOffset, spec.sourceOffset));
        }
      } catch (RuntimeException e) {
        throw nestedImportError(rawPath, e);
      }
    }

    private static RuntimeException nestedImportError(String rawPath, Throwable cause) {
      return new RuntimeException(
          "Nested Import Error (line numbers refer to import file "
              + rawPath
              + "):\n\n"
              + cause.getMessage(),
          cause);
    }
  }
}
