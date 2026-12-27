package catdata.ide;

import catdata.Util;
import gnu.trove.map.hash.THashMap;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Vector;
import java.util.stream.Stream;


public class Examples {

  public static Map<Language, List<Example>> getExamples(File f) {
    if (!f.exists()) {
      System.out.println(
          "File does not exist: "
              + f
              + " Warning: no built-in examples folder found.  If you are building from source, make sure words.txt is on the classpath.");
      return Collections.emptyMap();
    }
    Map<Language, List<Example>> es0 = new THashMap<>(Language.values().length);
    for (var l : Language.values()) {
      List<Example> es = new LinkedList<>();
      es0.put(l, es);
    }
    for (var dir : f.listFiles()) {
      if (dir.isHidden()) {
        continue;
      }
      for (var l : Language.values()) {
        if (dir.getName().equals(l.filePath())) {
          for (var ex : dir.listFiles()) {
            if (ex.isHidden()) {
              continue;
            }
            var s = GuiUtil.readFile(ex);
            es0.get(l)
                .add(
                    new Example() {

                      @Override
                      public String getName() {
                        return ex.getName().replaceAll("." + l.fileExtension(), "");
                      }

                      @Override
                      public String getText() {
                        return s;
                      }

                      @Override
                      public Language lang() {
                        return l;
                      }
                    });
          }
        }
      }
    }

    return es0;
  }

  private static Map<Language, List<Example>> examples2;

  public static Map<Language, List<Example>> getAllExamples2() {
    if (examples2 != null) {
      return examples2;
    }
    try {
      var l = ClassLoader.getSystemResource("examples");
      if (l != null) {
        var uri = l.toURI();
        if (uri.getScheme().equals("jar")) {
          examples2 = getExamplesFromJar(uri);
        } else {
          var f = new File(uri);
          examples2 = getExamples(f);
        }
      } else {
        final var classpath = System.getProperty("java.class.path");
        new RuntimeException("Cannot locate 'examples' from : " + classpath).printStackTrace();
        Map<Language, List<Example>> ret = new THashMap<>();
        for (var ll : Language.values()) {
          ret.put(ll, new LinkedList<>());
        }
        examples2 = ret;
      }
      return examples2;
    } catch (Exception e) {
      e.printStackTrace();
      return Collections.emptyMap();
    }
  }

  private static Map<Language, List<Example>> getExamplesFromJar(URI uri) throws IOException {
    Map<Language, List<Example>> examples2 = new THashMap<>();
    for (var l : Language.values()) {
      examples2.put(l, new LinkedList<>());
    }
    try (var fileSystem = FileSystems.newFileSystem(uri, Collections.emptyMap())) {
      for (var l : Language.values()) {
        var list = examples2.get(l);
        var myPath = fileSystem.getPath("examples/" + l.filePath() + "/");
        if (!Files.exists(myPath)) continue;
        try (var walk = Files.walk(myPath, 1)) {
          for (var it = walk.iterator(); it.hasNext(); ) {
            var p = it.next();
            var s = p.toString().replace("/examples", "examples");
            if (s.endsWith(l.fileExtension())) {
              try (var in = ClassLoader.getSystemResourceAsStream(s)) {
                var text = GuiUtil.readFile(in);
                Util.assertNotNull(text);
                if (text.trim().length() != 0) {

                  list.add(
                      new Example() {

                        @Override
                        public String getName() {
                          return s.replaceAll("." + l.fileExtension(), "")
                              .replaceAll("/examples/", "")
                              .replaceAll("examples/", "")
                              .replaceAll("/examples_extra/", "")
                              .replaceAll("examples_extra/", "");
                        }

                        @Override
                        public String getText() {
                          return text;
                        }

                        @Override
                        public Language lang() {
                          return l;
                        }
                      });
                }
              }
            }
          }
        }
        examples2.put(l, list);
      }

      return examples2;
    }
  }

  private static Example[] examples;

  private static Example[] getAllExamples() {
    if (examples != null) {
      return examples;
    }

    List<Example> e = new LinkedList<>();
    for (var l : Language.values()) {
      e.addAll(l.getExamples());
    }

    examples = e.toArray(new Example[0]);
    Arrays.sort(examples);

    return examples;
  }

  public static List<Example> getExamples(Language l) {
    return getAllExamples2().get(l);
  }

  public static Vector<Example> filterBy(String string) {
    Vector<Example> ret = new Vector<>();
    for (var e : getAllExamples()) {
      if (e.lang().toString().equals(string)) {
        ret.add(e);
      }
    }
    return ret;
  }
}
