package catdata.cql.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import javax.swing.text.Segment;
import org.fife.ui.rsyntaxtextarea.TokenTypes;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link CqlTokenMaker}, which splits a line of CQL into the tokens to color. */
class CqlTokenMakerTest {

  /** The numbers of a line, one for each token. */
  private static List<String> numbers(String line) {
    var text = new Segment(line.toCharArray(), 0, line.length());
    List<String> ret = new ArrayList<>();
    var token = new CqlTokenMaker().getTokenList(text, TokenTypes.NULL, 0);
    while (token != null && token.isPaintable()) {
      if (token.getType() == TokenTypes.LITERAL_NUMBER_DECIMAL_INT) {
        ret.add(token.getLexeme());
      }
      token = token.getNextToken();
    }
    return ret;
  }

  @Test
  void keepsTheDigitsOfANumberInOneToken() {
    assertEquals(List.of("480"), numbers("timeout = 480"));
    assertEquals(List.of("12", "345"), numbers("a 12 345 b"));
  }
}
