package catdata.cql.gui;

import catdata.cql.Kind;
import catdata.cql.exp.ICqlParser;
import javax.swing.text.Segment;
import org.fife.ui.rsyntaxtextarea.AbstractTokenMaker;
import org.fife.ui.rsyntaxtextarea.RSyntaxUtilities;
import org.fife.ui.rsyntaxtextarea.Token;
import org.fife.ui.rsyntaxtextarea.TokenMap;
import org.fife.ui.rsyntaxtextarea.TokenTypes;

public class CqlTokenMaker extends AbstractTokenMaker {

  @Override
  public synchronized void addToken(
      Segment segment, int start, int end, int tokenType, int startOffset) {
    // This assumes all keywords, etc. were parsed as "identifiers."
    // if (tokenType==Token.IDENTIFIER) {
    int value = wordsToHighlight.get(segment, start, end);
    if (value != -1) {
      tokenType = value;
    }
    // }
    super.addToken(segment, start, end, tokenType, startOffset);
  }

  int currentTokenStart = -1;
  int currentTokenType = -1;

  @Override
  public synchronized Token getTokenList(Segment text, int startTokenType, int startOffset) {
    resetTokenList();
    char[] array = text.array;
    int offset = text.offset;
    int count = text.count;
    int end = offset + count;
    int newStartOffset = startOffset - offset;

    currentTokenStart = offset;
    currentTokenType = startTokenType;

    outer:
    for (int i = offset; i < end; i++) {
      char c = array[i];
      if (currentTokenType == TokenTypes.WHITESPACE
          || currentTokenType == TokenTypes.IDENTIFIER
          || currentTokenType == TokenTypes.OPERATOR
          || currentTokenType == TokenTypes.NULL) {
        for (char z : ICqlParser.opsC) {
          if (z == c) {
            if (currentTokenType != TokenTypes.OPERATOR && currentTokenType != TokenTypes.NULL) {
              addToken(
                  text,
                  currentTokenStart,
                  i - 1,
                  currentTokenType,
                  newStartOffset + currentTokenStart);
            }
            currentTokenStart = i;
            currentTokenType = TokenTypes.NULL;
            addToken(
                text,
                currentTokenStart,
                i,
                TokenTypes.OPERATOR,
                newStartOffset + currentTokenStart);

            continue outer;
          }
        }
      }
      boolean condition =
          (currentTokenType == TokenTypes.WHITESPACE
                  || currentTokenType == TokenTypes.IDENTIFIER
                  || currentTokenType == TokenTypes.OPERATOR
                  || currentTokenType == TokenTypes.NULL)
              && (c == '{' || c == '}');
      if (condition) {
        if (currentTokenType != TokenTypes.OPERATOR && currentTokenType != TokenTypes.NULL) {
          addToken(
              text, currentTokenStart, i - 1, currentTokenType, newStartOffset + currentTokenStart);
        }
        currentTokenStart = i;
        currentTokenType = TokenTypes.NULL;
        addToken(
            text, currentTokenStart, i, TokenTypes.SEPARATOR, newStartOffset + currentTokenStart);

        continue outer;
      }

      switch (currentTokenType) {
        // case Token.SEPARATOR:
        // addToken(text, currentTokenStart, i - 1, currentTokenType, newStartOffset +
        // currentTokenStart);
        // currentTokenStart = i;
        // currentTokenType = Token.SEPARATOR;
        // break;

        //                                        addToken(text, currentTokenStart, i,
        // Token.OPERATOR,
        // newStartOffset + currentTokenStart);

        case TokenTypes.NULL:
          currentTokenStart = i; // Starting a new token here.
          start(c);
          break;
        case TokenTypes.WHITESPACE:
          whitespace(text, newStartOffset, i, c);
          break;
        case TokenTypes.LITERAL_NUMBER_DECIMAL_INT:
          i = literalNumber(text, newStartOffset, i, c);
          break;
        case TokenTypes.COMMENT_EOL:
          i = end - 1;
          addToken(
              text, currentTokenStart, i, currentTokenType, newStartOffset + currentTokenStart);
          currentTokenType = TokenTypes.NULL;
          break;
        case TokenTypes.LITERAL_BACKQUOTE:
          currentTokenType = TokenTypes.LITERAL_STRING_DOUBLE_QUOTE;
          break;
        case TokenTypes.LITERAL_STRING_DOUBLE_QUOTE:
          if (c == '\\') {
            currentTokenType = TokenTypes.LITERAL_BACKQUOTE;
          } else if (c == '"') {
            addToken(
                text,
                currentTokenStart,
                i,
                TokenTypes.LITERAL_STRING_DOUBLE_QUOTE,
                newStartOffset + currentTokenStart);
            currentTokenType = TokenTypes.NULL;
          }
          break;
        default:
        case TokenTypes.IDENTIFIER:
          identifier(text, newStartOffset, i, c);
          break;
      } // End of switch (currentTokenType).
    } // End of for (int i=offset; i<end; i++).

    switch (currentTokenType) {
      case TokenTypes.LITERAL_STRING_DOUBLE_QUOTE ->
          addToken(
              text,
              currentTokenStart,
              end - 1,
              currentTokenType,
              newStartOffset + currentTokenStart);
      case TokenTypes.NULL -> addNullToken();
      case TokenTypes.SEPARATOR -> addNullToken();
      default -> {
        addToken(
            text, currentTokenStart, end - 1, currentTokenType, newStartOffset + currentTokenStart);
        addNullToken();
      }
    }
    return firstToken;
  }

  private int literalNumber(Segment text, int newStartOffset, int i, char c) {
    currentTokenType =
        switch (c) {
          case ' ', '\t' -> {
            addToken(
                text,
                currentTokenStart,
                i - 1,
                TokenTypes.LITERAL_NUMBER_DECIMAL_INT,
                newStartOffset + currentTokenStart);
            currentTokenStart = i;
            yield TokenTypes.WHITESPACE;
          }
          case '"' -> {
            addToken(
                text,
                currentTokenStart,
                i - 1,
                TokenTypes.LITERAL_NUMBER_DECIMAL_INT,
                newStartOffset + currentTokenStart);
            currentTokenStart = i;
            yield TokenTypes.LITERAL_STRING_DOUBLE_QUOTE;
          }
          default -> {
            if (RSyntaxUtilities.isDigit(c)) {
              yield currentTokenType; // Still a literal number.
            }
            // Otherwise, remember this was a number and start over.
            addToken(
                text,
                currentTokenStart,
                i - 1,
                TokenTypes.LITERAL_NUMBER_DECIMAL_INT,
                newStartOffset + currentTokenStart);
            i--;
            yield TokenTypes.NULL;
          }
        };
    return i;
  }

  private void identifier(Segment text, int newStartOffset, int i, char c) {
    switch (c) {
      case '"' -> {
        addToken(
            text,
            currentTokenStart,
            i - 1,
            TokenTypes.IDENTIFIER,
            newStartOffset + currentTokenStart);
        currentTokenStart = i;
        currentTokenType = TokenTypes.LITERAL_STRING_DOUBLE_QUOTE;
      }
      default -> {
        if (Character.isWhitespace(c)) {
          addToken(
              text,
              currentTokenStart,
              i - 1,
              TokenTypes.IDENTIFIER,
              newStartOffset + currentTokenStart);
          currentTokenStart = i;
          currentTokenType = TokenTypes.WHITESPACE;
        } else if (RSyntaxUtilities.isLetterOrDigit(c) || c == '/' || c == '_') {
          break; // Still an identifier of some type.
        }
        addToken(
            text,
            currentTokenStart,
            i - 1,
            TokenTypes.IDENTIFIER,
            newStartOffset + currentTokenStart);
        currentTokenStart = i;
        // start(c);
      }
    }
  }

  private void whitespace(Segment text, int newStartOffset, int i, char c) {
    switch (c) {
      case '"' -> {
        addToken(
            text,
            currentTokenStart,
            i - 1,
            TokenTypes.WHITESPACE,
            newStartOffset + currentTokenStart);
        currentTokenStart = i;
        currentTokenType = TokenTypes.LITERAL_STRING_DOUBLE_QUOTE;
      }
      case '#' -> {
        addToken(
            text,
            currentTokenStart,
            i - 1,
            TokenTypes.WHITESPACE,
            newStartOffset + currentTokenStart);
        currentTokenStart = i;
        currentTokenType = TokenTypes.COMMENT_EOL;
      }
      default -> {
        addToken(
            text,
            currentTokenStart,
            i - 1,
            TokenTypes.WHITESPACE,
            newStartOffset + currentTokenStart);
        currentTokenStart = i;
        if (RSyntaxUtilities.isDigit(c)) {
          currentTokenType = TokenTypes.LITERAL_NUMBER_DECIMAL_INT;
          break;
        } else if (Character.isWhitespace(c)) {
          currentTokenType = TokenTypes.WHITESPACE;
          break;
        }
        // Anything not currently handled - mark as identifier
        currentTokenType = TokenTypes.IDENTIFIER;
      }
    }
  }

  private void start(char c) {

    switch (c) {
      case '"' -> currentTokenType = TokenTypes.LITERAL_STRING_DOUBLE_QUOTE;
      case '#' -> currentTokenType = TokenTypes.COMMENT_EOL;
      default -> {
        if (RSyntaxUtilities.isDigit(c)) {
          currentTokenType = TokenTypes.LITERAL_NUMBER_DECIMAL_INT;
          break;
        } else if (Character.isWhitespace(c)) {
          currentTokenType = TokenTypes.WHITESPACE;
          break;
        }
        // Anything not currently handled - mark as an identifier
        currentTokenType = TokenTypes.IDENTIFIER;
      }
    }
  }

  @Override
  public synchronized TokenMap getWordsToHighlight() {
    var tokenMap = new TokenMap();

    for (var x : Kind.values()) {
      tokenMap.put(x.toString(), TokenTypes.RESERVED_WORD);
    }
    for (var x : ICqlParser.res) {
      tokenMap.put(x, TokenTypes.RESERVED_WORD_2);
    }
    for (var x : ICqlParser.opts) {
      tokenMap.put(x, TokenTypes.FUNCTION);
    }
    for (var x : ICqlParser.ops) {
      tokenMap.put(x, TokenTypes.OPERATOR);
    }

    return tokenMap;
  }
}
