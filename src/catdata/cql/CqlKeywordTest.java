package catdata.cql;

import static org.junit.jupiter.api.Assertions.assertTrue;

import catdata.cql.exp.ICqlParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class CqlKeywordTest {

  @Test
  void reservedWordsAreUnique() {
    Set<String> seen = new HashSet<>();
    Set<String> duplicates = new TreeSet<>();
    for (String word : ICqlParser.res) {
      if (!seen.add(word)) {
        duplicates.add(word);
      }
    }
    assertTrue(duplicates.isEmpty(), "Duplicate reserved words: " + duplicates);
  }

  @Test
  void grammarKeywordsAreReserved() throws IOException {
    String source = Files.readString(Path.of("src/catdata/cql/exp/CombinatorParser.java"));
    // Ignore disabled grammar rules and punctuation. Declaration names also pass through token(s).
    String grammar = source.replaceAll("//[^\\r\\n]*|/\\*(?s:.*?)\\*/", "");
    Matcher calls = Pattern.compile("\\b(?:token|decl)\\s*\\(\\s*\"(\\w+)\"").matcher(grammar);
    Set<String> reserved = new HashSet<>(List.of(ICqlParser.res));
    reserved.addAll(List.of(ICqlParser.opts));
    for (Kind kind : Kind.values()) {
      reserved.add(kind.toString());
    }

    Set<String> missing = new TreeSet<>();
    while (calls.find()) {
      if (!reserved.contains(calls.group(1))) {
        missing.add(calls.group(1));
      }
    }
    assertTrue(missing.isEmpty(), "Unreserved grammar keywords: " + missing);
  }
}
