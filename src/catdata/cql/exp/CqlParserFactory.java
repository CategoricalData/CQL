package catdata.cql.exp;

public abstract class CqlParserFactory {

  public enum Mode {
    COMBINATOR,
    ANTLR4
  }

  public static Mode mode =
      // Mode.ANTLR4;
      Mode.COMBINATOR;

  protected CqlParserFactory() {}

  public static IAqlParser getParser() {
    /*
     * if(CqlParserFactory.mode == Mode.COMBINATOR) { return new CombinatorParser();
     * } else if(CqlParserFactory.mode == Mode.ANTLR4) { return new Antlr4Parser();
     * } else {
     */
    return new CombinatorParser();
    // }
  }

  public static IAqlParser getParser(final Mode mode) {
    // if(mode == Mode.COMBINATOR) {
    return new CombinatorParser();
    // }
    // else if(mode == Mode.ANTLR4) {
    // return new Antlr4Parser();
    // }
    // else {
    // return new CombinatorParser();
    // }
  }
}
