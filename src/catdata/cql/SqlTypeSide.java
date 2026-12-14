package catdata.cql;

import catdata.Chc;
import catdata.Pair;
import catdata.Triple;
import catdata.Util;
import catdata.cql.exp.Att;
import catdata.cql.exp.Fk;
import catdata.cql.exp.Sym;
import gnu.trove.map.hash.THashMap;
import java.math.BigDecimal;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

// TODO CQL add dates
public class SqlTypeSide extends TypeSide<String, Sym> {

  private static Map<CqlOptions, SqlTypeSide> cache = new THashMap<>();

  public static synchronized SqlTypeSide SqlTypeSide(CqlOptions ops) {
    SqlTypeSide ret = cache.get(ops);
    if (ret != null) {
      return ret;
    }
    ret = new SqlTypeSide(ops);
    cache.put(ops, ret);
    return ret;
  }

  /** Force language to JavaScript to match hard-coded parsers and functions. */
  private static CqlOptions modifyOps(CqlOptions ops) {
    Map<String, String> opsMod = Util.mk();
    opsMod.put("graal_language", ExternalCodeUtils.LANG_JS);
    return new CqlOptions(opsMod, ops);
  }

  private SqlTypeSide(CqlOptions ops) {
    super(tys(), syms(), eqs(), jts(), jps(), jfs(), modifyOps(ops));
  }

  public static Set<String> tys() {
    return Collections.unmodifiableSet(jts().keySet());
  }

  private static Set<
          Triple<
              Map<String, String>,
              Term<String, Void, Sym, Void, Void, Void, Void>,
              Term<String, Void, Sym, Void, Void, Void, Void>>>
      eqs() {
    return Collections.emptySet();
  }

  // bit tinyint real numeric date time timestamp
  // TODO cql do this generically
  public static int getSqlType(String s) {
    switch (s.toLowerCase()) {
      case "varbinary":
        return Types.VARBINARY;
      case "longvarbinary":
        return Types.LONGVARBINARY;
      case "binary":
        return Types.BINARY;
      case "date":
        return Types.DATE;
      case "time":
        return Types.TIME;
      case "timestamp":
        return Types.TIMESTAMP;
      case "bigint":
        return Types.BIGINT;
      case "boolean":
        return Types.BOOLEAN;
      case "char":
        return Types.CHAR;
      case "double":
        return Types.DOUBLE;
      case "double precision":
        return Types.DOUBLE;
      case "numeric":
        return Types.NUMERIC;
      case "decimal":
        return Types.DECIMAL;
      case "real":
        return Types.REAL;
      case "float":
        return Types.FLOAT;
      case "integer":
        return Types.INTEGER;
      case "tinyint":
        return Types.TINYINT;
      case "bit":
        return Types.BIT;
      case "smallint":
        return Types.SMALLINT;
      case "nvarchar":
        return Types.NVARCHAR;
      case "longvarchar":
        return Types.LONGVARCHAR;
      case "text":
        return Types.VARCHAR;
      case "varchar":
        return Types.VARCHAR;
      case "string":
        return Types.VARCHAR;
      case "blob":
        return Types.BLOB;
      case "other":
        return Types.OTHER;
      case "clob":
        return Types.CLOB;
      case "array":
        return Types.ARRAY;
      case "datalink":
        return Types.DATALINK;
      case "distinct":
        return Types.DISTINCT;
      case "java_object":
        return Types.JAVA_OBJECT;
      case "longnvarchar":
        return Types.LONGNVARCHAR;
      case "nchar":
        return Types.NCHAR;
      case "nclob":
        return Types.NCLOB;
      case "null":
        return Types.NULL;
      case "ref":
        return Types.REF;
      case "ref_cursor":
        return Types.REF_CURSOR;
      case "rowid":
        return Types.ROWID;
      case "sqlxml":
        return Types.SQLXML;
      case "struct":
        return Types.STRUCT;
      case "time_with_timezone":
        return Types.TIME_WITH_TIMEZONE;
      case "timestamp_with_timezone":
        return Types.TIMESTAMP_WITH_TIMEZONE;
      default:
    	  throw new RuntimeException("Unknown sql type: " + s);
    }
   
  }

  /**
   * The type of this typeside for a column of JDBC type {@code jdbcType}, a {@link java.sql.Types}
   * constant. Each of the JDBC types of Java 17 has the type named after it, for instance {@code
   * Integer} for {@code INTEGER} and {@code Time_with_timezone} for {@code TIME_WITH_TIMEZONE}, so
   * that {@link #getSqlType} maps it back. Any other code, such as SQL Server's -155 for {@code
   * datetimeoffset} or a JDBC type added after Java 17, is {@code Other}, as is JDBC's own {@code
   * OTHER}.
   */
  public static String typeOfJdbcType(int jdbcType) {
    return switch (jdbcType) {
      case Types.ARRAY -> "Array";
      case Types.BIGINT -> "Bigint";
      case Types.BINARY -> "Binary";
      case Types.BIT -> "Bit";
      case Types.BLOB -> "Blob";
      case Types.BOOLEAN -> "Boolean";
      case Types.CHAR -> "Char";
      case Types.CLOB -> "Clob";
      case Types.DATALINK -> "Datalink";
      case Types.DATE -> "Date";
      case Types.DECIMAL -> "Decimal";
      case Types.DISTINCT -> "Distinct";
      case Types.DOUBLE -> "Double";
      case Types.FLOAT -> "Float";
      case Types.INTEGER -> "Integer";
      case Types.JAVA_OBJECT -> "Java_object";
      case Types.LONGNVARCHAR -> "Longnvarchar";
      case Types.LONGVARBINARY -> "Longvarbinary";
      case Types.LONGVARCHAR -> "Longvarchar";
      case Types.NCHAR -> "Nchar";
      case Types.NCLOB -> "Nclob";
      case Types.NULL -> "Null";
      case Types.NUMERIC -> "Numeric";
      case Types.NVARCHAR -> "Nvarchar";
      case Types.REAL -> "Real";
      case Types.REF -> "Ref";
      case Types.REF_CURSOR -> "Ref_cursor";
      case Types.ROWID -> "Rowid";
      case Types.SMALLINT -> "Smallint";
      case Types.SQLXML -> "Sqlxml";
      case Types.STRUCT -> "Struct";
      case Types.TIME -> "Time";
      case Types.TIME_WITH_TIMEZONE -> "Time_with_timezone";
      case Types.TIMESTAMP -> "Timestamp";
      case Types.TIMESTAMP_WITH_TIMEZONE -> "Timestamp_with_timezone";
      case Types.TINYINT -> "Tinyint";
      case Types.VARBINARY -> "Varbinary";
      case Types.VARCHAR -> "Varchar";
      default -> "Other";
    };
  }

  public static Map<String, String> jts() {
    Map<String, String> m = new THashMap<>(32);
    m.put(("Longvarbinary"), "java.util.Optional"); // TODO cql
    m.put(("Varbinary"), "java.util.Optional"); // TODO cql
    m.put(("Binary"), "java.util.Optional"); // TODO cql
    m.put(("Bigint"), "java.util.Optional");
    m.put(("Boolean"), "java.util.Optional");
    m.put(("Bit"), "java.util.Optional");
    m.put(("Char"), "java.util.Optional"); // TODO cql
    m.put(("Double"), "java.util.Optional");
    m.put(("Double precision"), "java.util.Optional");
    m.put(("Decimal"), "java.util.Optional");
    m.put(("Numeric"), "java.util.Optional");
    m.put(("Float"), "java.util.Optional");
    m.put(("Real"), "java.util.Optional");
    m.put(("Integer"), "java.util.Optional");
    m.put(("Smallint"), "java.util.Optional");
    m.put(("Tinyint"), "java.util.Optional");
    m.put(("Text"), "java.util.Optional");
    m.put(("Nvarchar"), "java.util.Optional");
    m.put(("Varchar"), "java.util.Optional");
    m.put(("Longvarchar"), "java.util.Optional");
    m.put(("String"), "java.util.Optional");
    m.put(("Custom"), "java.util.Optional");
    m.put(("Blob"), "java.util.Optional");
    m.put(("Clob"), "java.util.Optional");
    m.put(("Other"), "java.util.Optional");
    m.put(("Date"), "java.util.Optional");
    m.put(("Time"), "java.util.Optional");
    m.put(("Timestamp"), "java.util.Optional");
    // the remaining JDBC types, so that every java.sql.Types constant has a type
    m.put(("Array"), "java.util.Optional");
    m.put(("Datalink"), "java.util.Optional");
    m.put(("Distinct"), "java.util.Optional");
    m.put(("Java_object"), "java.util.Optional");
    m.put(("Longnvarchar"), "java.util.Optional");
    m.put(("Nchar"), "java.util.Optional");
    m.put(("Nclob"), "java.util.Optional");
    m.put(("Null"), "java.util.Optional");
    m.put(("Ref"), "java.util.Optional");
    m.put(("Ref_cursor"), "java.util.Optional");
    m.put(("Rowid"), "java.util.Optional");
    m.put(("Sqlxml"), "java.util.Optional");
    m.put(("Struct"), "java.util.Optional");
    m.put(("Time_with_timezone"), "java.util.Optional");
    m.put(("Timestamp_with_timezone"), "java.util.Optional");

    return m;
  }

  private static Map<String, String> jps() {
    Map<String, String> m = (new THashMap<>(32));

    final String ID =
        "x => { if (!(x.toLowerCase() === \"null\")) { return java.util.Optional.of(x) } else { return java.util.Optional.empty() } }";

    m.put(("Longvarbinary"), ID); // TODO CQL
    m.put(("Varbinary"), ID); // TODO CQL
    m.put(("Binary"), ID); // TODO CQL
    m.put(("Clob"), ID);
    m.put(("Date"), ID); // java.sql.Date.valueOf(input[0])");
    m.put(
        ("Time"),
        "x => { if (!(x.toLowerCase() === \"null\")) { return java.util.Optional.of(java.sql.Time.valueOf(x)) } else { return java.util.Optional.empty() } }");
    m.put(
        ("Timestamp"),
        "x => { if (!(x.toLowerCase() === \"null\")) { return java.util.Optional.of(java.sql.Timestamp.valueOf(x)) } else { return java.util.Optional.empty() } } ");
    m.put(
        ("Bigint"),
        " x => { if (!(x.toLowerCase() === \"null\" )) { return java.util.Optional.of(new java.lang.Long(x)) } else { return java.util.Optional.empty() } } ");
    m.put(
        ("Boolean"),
        "x => { if (!(x.toLowerCase() === \"null\" )) { return java.util.Optional.of(new java.lang.Boolean(x.toLowerCase())) } else { return java.util.Optional.empty() } } ");
    m.put(("Char"), ID); // TODO cql
    m.put(
        ("Bit"),
        "x => { if (!(x.toLowerCase() === \"null\")) { return java.util.Optional.of(new java.lang.Boolean(x)) } else { return java.util.Optional.empty() } }");
    m.put(
        ("Double"),
        "x => { if (!(x.toLowerCase() === \"null\")) { return java.util.Optional.of(new java.lang.Double(x)) } else { return java.util.Optional.empty() } }");
    m.put(
        ("Double precision"),
        " x => { if ( (!(x.toLowerCase() === \"null\")) { return java.util.Optional.of(new java.lang.Double(x)) } else { return java.util.Optional.empty() } } ");
    m.put(
        ("Numeric"),
        "x => { if (!(x.toLowerCase() === \"null\")) { return java.util.Optional.of(new java.math.BigDecimal(x))} else { java.util.Optional.empty() } }");
    m.put(
        ("Decimal"),
        "x => { if (!(x.toLowerCase() === \"null\")) { return java.util.Optional.of(new java.math.BigDecimal(x))} else { java.util.Optional.empty() } }");
    m.put(
        ("Real"),
        "x => { if (!(x.toLowerCase() === \"null\")) { return java.util.Optional.of(new java.lang.Double(x))} else { return java.util.Optional.empty() } }");
    m.put(
        ("Float"),
        "x => { if (!(x.toLowerCase() === \"null\")) { return  java.util.Optional.of(new java.lang.Double(x))} else { return java.util.Optional.empty() } }");
    m.put(
        ("Integer"),
        "x => { if (!(x.toLowerCase() === \"null\")) { return java.util.Optional.of(new java.lang.Integer(x)) } else { return java.util.Optional.empty() } }");
    m.put(
        ("Tinyint"),
        "x => { if (!(x.toLowerCase( )=== \"null\")) { return java.util.Optional.of(new java.lang.Integer(x)) } else { return java.util.Optional.empty() } } ");
    m.put(
        ("Smallint"),
        "x => { if (!(x.toLowerCase() ===\"null\")) { return java.util.Optional.of(new java.lang.Integer(x)) } else { return ava.util.Optional.empty() } }");
    m.put(("Text"), ID);
    m.put(("String"), ID);
    m.put(("Nvarchar"), ID);
    m.put(("Varchar"), ID);
    m.put(("Longvarchar"), ID);
    m.put(("Custom"), ID);
    m.put(("Other"), ID);
    m.put(("Blob"), ID);
    m.put(("Array"), ID);
    m.put(("Datalink"), ID);
    m.put(("Distinct"), ID);
    m.put(("Java_object"), ID);
    m.put(("Longnvarchar"), ID);
    m.put(("Nchar"), ID);
    m.put(("Nclob"), ID);
    m.put(("Null"), ID);
    m.put(("Ref"), ID);
    m.put(("Ref_cursor"), ID);
    m.put(("Rowid"), ID);
    m.put(("Sqlxml"), ID);
    m.put(("Struct"), ID);
    m.put(
        ("Time_with_timezone"),
        "x => { if (!(x.toLowerCase() === \"null\")) { return java.util.Optional.of(java.time.OffsetTime.parse(x)) } else { return java.util.Optional.empty() } }");
    m.put(
        ("Timestamp_with_timezone"),
        "x => { if (!(x.toLowerCase() === \"null\")) { return java.util.Optional.of(java.time.OffsetDateTime.parse(x)) } else { return java.util.Optional.empty() } }");

    return m;
  }

  /*
  public static Optional<Float> plusFloat(Optional<Float> x, Optional<Float> y) {
  	if (x.isEmpty() || y.isEmpty()) {
  		return Optional.empty();
  	}
  	return Optional.of((Float)(x.get() + y.get()));
  } */
  public static Optional<BigDecimal> plusBigDecimal(
      Optional<BigDecimal> x, Optional<BigDecimal> y) {
    if (x.isEmpty() || y.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(x.get().add(y.get()));
  }

  public static Optional<Integer> plusInteger(Optional<Integer> x, Optional<Integer> y) {
    if (x.isEmpty() || y.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(x.get() + y.get());
  }

  public static Optional<Double> plusDouble(Optional<Double> x, Optional<Double> y) {
    if (x.isEmpty() || y.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(x.get() + y.get());
  }

  public static <X> Optional<Boolean> isNull(Optional<X> x) {
    return Optional.of(x.isEmpty());
  }

  public static <X> Optional<Boolean> isFalse(Optional<Boolean> x) {
    return Optional.of(!x.isEmpty() && !x.get());
  }

  public static <X> Optional<Boolean> eq(Optional<X> x, Optional<X> y) {
    if (x.isEmpty() || y.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(x.get().equals(y.get()));
  }

  public static Optional<Boolean> and(Optional<Boolean> x, Optional<Boolean> y) {
    // U,F
    if (x.isEmpty() && !y.isEmpty() && !y.get()) {
      return Optional.of(false);
    }
    // F,U
    if (y.isEmpty() && !x.isEmpty() && !x.get()) {
      return Optional.of(false);
    }

    // U,T
    if (x.isEmpty() && !y.isEmpty() && y.get()) {
      return Optional.empty();
    }
    // T,U
    if (y.isEmpty() && !x.isEmpty() && x.get()) {
      return Optional.empty();
    }
    // U,U
    if (x.isEmpty() && y.isEmpty()) {
      return Optional.empty();
    }

    // F,F
    // F,T
    // T,F
    // T,T
    return Optional.of(x.get() && y.get());
  }

  public static Optional<Boolean> or(Optional<Boolean> x, Optional<Boolean> y) {
    // U,F
    if (x.isEmpty() && !y.isEmpty() && !y.get()) {
      return Optional.empty();
    }
    // F,U
    if (y.isEmpty() && !x.isEmpty() && !x.get()) {
      return Optional.empty();
    }

    // U,T
    if (x.isEmpty() && !y.isEmpty() && y.get()) {
      return Optional.of(true);
    }
    // T,U
    if (y.isEmpty() && !x.isEmpty() && x.get()) {
      return Optional.of(true);
    }
    // U,U
    if (x.isEmpty() && y.isEmpty()) {
      return Optional.empty();
    }

    // F,F
    // F,T
    // T,F
    // T,T
    return Optional.of(x.get() || y.get());
  }

  public static Optional<Boolean> not(Optional<Boolean> x) {
    if (x.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(!x.get());
  }

  public static Pair<List<String>, String> boolSort =
      new Pair<>(Collections.emptyList(), "Boolean");

  // todo: change to obj
  public static Term<String, Void, Sym, Void, Void, Void, Void> t =
      Term.Obj(Optional.of(true), "Boolean");
  public static Term<String, Void, Sym, Void, Void, Void, Void> f =
      Term.Obj(Optional.of(false), "Boolean");
  public static Sym n = Sym.Sym("null", boolSort);

  public static Pair<List<String>, String> boolSort1 =
      new Pair<>(Collections.singletonList("Boolean"), "Boolean");
  public static Pair<List<String>, String> boolSort2 =
      new Pair<>(Util.list("Boolean", "Boolean"), "Boolean");

  private static Map<Sym, String> jfs() {
    Map<Sym, String> m = Util.mk();

    // makes it easier than writing true@bool everywhere
    //	m.put(t, "x => java.util.Optional.of(true)");
    //		m.put(f, "x => java.util.Optional.of(false)");
    m.put(
        Sym.Sym("not", new Pair<>(Collections.singletonList("Boolean"), "Boolean")),
        "Java.type('catdata.cql.SqlTypeSide').not");
    m.put(
        Sym.Sym("and", new Pair<>(Util.list("Boolean", "Boolean"), "Boolean")),
        "Java.type('catdata.cql.SqlTypeSide').and");
    m.put(
        Sym.Sym("or", new Pair<>(Util.list("Boolean", "Boolean"), "Boolean")),
        "Java.type('catdata.cql.SqlTypeSide').or");
    m.put(
        Sym.Sym("isFalse", new Pair<>(Collections.singletonList("Boolean"), "Boolean")),
        "Java.type('catdata.cql.SqlTypeSide').isFalse");

    for (String k : jps().keySet()) {
      //	m.put(Sym.Sym("null", new Pair<>(Collections.emptyList(), k)),
      // "Java.type('java.util.Optional').empty");
      m.put(
          Sym.Sym("eq", new Pair<>(Util.list(k, k), "Boolean")),
          "Java.type('catdata.cql.SqlTypeSide').eq");
      m.put(
          Sym.Sym("isNull", new Pair<>(Collections.singletonList(k), "Boolean")),
          "Java.type('catdata.cql.SqlTypeSide').isNull");
    }
    List<String> l = new LinkedList<>();
    l.add("Float");
    l.add("Float");

    m.put(Sym.Sym("+", new Pair<>(l, "Float")), "Java.type('catdata.cql.SqlTypeSide').plusDouble");

    List<String> l2 = new LinkedList<>();
    l2.add("Real");
    l2.add("Real");

    m.put(Sym.Sym("+", new Pair<>(l2, "Real")), "Java.type('catdata.cql.SqlTypeSide').plusDouble");

    List<String> l3 = new LinkedList<>();
    l3.add("Double");
    l3.add("Double");

    m.put(
        Sym.Sym("+", new Pair<>(l3, "Double")), "Java.type('catdata.cql.SqlTypeSide').plusDouble");

    List<String> l4 = new LinkedList<>();
    l4.add("Double precision");
    l4.add("Double precision");
    m.put(
        Sym.Sym("+", new Pair<>(l4, "Double precision")),
        "Java.type('catdata.cql.SqlTypeSide').plusDouble");

    List<String> l5 = new LinkedList<>();
    l5.add("Numeric");
    l5.add("Numeric");
    m.put(
        Sym.Sym("+", new Pair<>(l5, "Numeric")),
        "Java.type('catdata.cql.SqlTypeSide').plusBigDecimal");

    List<String> l6 = new LinkedList<>();
    l6.add("Numeric");
    l6.add("Numeric");
    m.put(
        Sym.Sym("+", new Pair<>(l6, "Decimal")),
        "Java.type('catdata.cql.SqlTypeSide').plusBigDecimal");

    List<String> l7 = new LinkedList<>();
    l7.add("Integer");
    l7.add("Integer");
    m.put(
        Sym.Sym("+", new Pair<>(l7, "Integer")),
        "Java.type('catdata.cql.SqlTypeSide').plusInteger");

    List<String> l8 = new LinkedList<>();
    l8.add("Tinyint");
    l8.add("Tinyint");
    m.put(
        Sym.Sym("+", new Pair<>(l8, "Tinyint")),
        "Java.type('catdata.cql.SqlTypeSide').plusInteger");

    List<String> l9 = new LinkedList<>();
    l9.add("Smallint");
    l9.add("Smallint");
    m.put(
        Sym.Sym("+", new Pair<>(l9, "Smallint")),
        "Java.type('catdata.cql.SqlTypeSide').plusInteger");

    //		m.put(("Integer"), "x => java.util.Optional.of(new java.lang.Integer(x))");
    //		m.put(("Tinyint"), "x => java.util.Optional.of(new java.lang.Integer(x))");
    //		m.put(("Smallint"), "x => java.util.Optional.of(new java.lang.Integer(x))");

    return m;
  }

  public static Map<Sym, Pair<List<String>, String>> syms() {
    Map<Sym, Pair<List<String>, String>> m = Util.mk();
    //	m.put(t, boolSort);
    //		m.put(f, boolSort);
    m.put(
        Sym.Sym("not", new Pair<>(Collections.singletonList("Boolean"), "Boolean")),
        new Pair<>(Collections.singletonList("Boolean"), "Boolean"));
    m.put(
        Sym.Sym("and", new Pair<>(Util.list("Boolean", "Boolean"), "Boolean")),
        new Pair<>(Util.list("Boolean", "Boolean"), "Boolean"));
    m.put(
        Sym.Sym("or", new Pair<>(Util.list("Boolean", "Boolean"), "Boolean")),
        new Pair<>(Util.list("Boolean", "Boolean"), "Boolean"));
    m.put(
        Sym.Sym("isFalse", new Pair<>(Collections.singletonList("Boolean"), "Boolean")),
        new Pair<>(Collections.singletonList("Boolean"), "Boolean"));

    for (String k : jps().keySet()) {
     // Pair<List<String>, String> x = new Pair<>(Collections.emptyList(), k);
      //	m.put(Sym.Sym("null", x), x);
      m.put(
          Sym.Sym("eq", new Pair<>(Util.list(k, k), "Boolean")),
          new Pair<>(Util.list(k, k), "Boolean"));
      m.put(
          Sym.Sym("isNull", new Pair<>(Collections.singletonList(k), "Boolean")),
          new Pair<>(Collections.singletonList(k), "Boolean"));
    }

    List<String> l = new LinkedList<>();
    l.add("Float");
    l.add("Float");

    m.put(Sym.Sym("+", new Pair<>(l, "Float")), new Pair<>(l, "Float"));

    List<String> l2 = new LinkedList<>();
    l2.add("Real");
    l2.add("Real");

    m.put(Sym.Sym("+", new Pair<>(l2, "Real")), new Pair<>(l2, "Real"));

    List<String> l3 = new LinkedList<>();
    l3.add("Double");
    l3.add("Double");

    m.put(Sym.Sym("+", new Pair<>(l3, "Double")), new Pair<>(l3, "Double"));

    List<String> l4 = new LinkedList<>();
    l4.add("Double precision");
    l4.add("Double precision");
    m.put(Sym.Sym("+", new Pair<>(l4, "Double precision")), new Pair<>(l4, "Double precision"));

    List<String> l5 = new LinkedList<>();
    l5.add("Numeric");
    l5.add("Numeric");
    m.put(Sym.Sym("+", new Pair<>(l5, "Numeric")), new Pair<>(l5, "Numeric"));

    List<String> l6 = new LinkedList<>();
    l6.add("Numeric");
    l6.add("Numeric");
    m.put(Sym.Sym("+", new Pair<>(l6, "Decimal")), new Pair<>(l6, "Decimal"));

    List<String> l7 = new LinkedList<>();
    l7.add("Integer");
    l7.add("Integer");
    m.put(Sym.Sym("+", new Pair<>(l7, "Integer")), new Pair<>(l7, "Integer"));

    List<String> l8 = new LinkedList<>();
    l8.add("Tinyint");
    l8.add("Tinyint");
    m.put(Sym.Sym("+", new Pair<>(l8, "Tinyint")), new Pair<>(l8, "Tinyint"));

    List<String> l9 = new LinkedList<>();
    l9.add("Smallint");
    l9.add("Smallint");
    m.put(Sym.Sym("+", new Pair<>(l9, "Smallint")), new Pair<>(l9, "Smallint"));

    return m;
  }

  public static String mediate(boolean isOracle, int len, String t) {
    switch (t.toLowerCase()) {
      case "varchar":
        return "varchar(" + len + ")";
      case "string":
        return "varchar(" + len + ")";
      case "numeric":
        if (isOracle) return "Number";
		return t;
      default:
      	return t;
    }
  }

  public static Constraints makeEds(Schema<String, String, Sym, Fk, Att> schT, CqlOptions op) {
    LinkedList<ED> ret = new LinkedList<>();
    String x = ("x");
    String y = ("y");
    String z = ("z");
    Term<String, String, Sym, Fk, Att, Void, Void> t = SqlTypeSide.t.convert();
    Term<String, String, Sym, Fk, Att, Void, Void> f = SqlTypeSide.f.convert();

    List<Term<String, String, Sym, Fk, Att, Void, Void>> lxx = new ArrayList<>(2);
    lxx.add(Term.Var(x));
    lxx.add(Term.Var(x));

    List<Term<String, String, Sym, Fk, Att, Void, Void>> lxy = new ArrayList<>(2);
    lxy.add(Term.Var(x));
    lxy.add(Term.Var(y));

    List<Term<String, String, Sym, Fk, Att, Void, Void>> lyx = new ArrayList<>(2);
    lyx.add(Term.Var(y));
    lyx.add(Term.Var(x));

    List<Term<String, String, Sym, Fk, Att, Void, Void>> lyz = new ArrayList<>(2);
    lyz.add(Term.Var(y));
    lyz.add(Term.Var(z));

    List<Term<String, String, Sym, Fk, Att, Void, Void>> lxz = new ArrayList<>(2);
    lxz.add(Term.Var(x));
    lxz.add(Term.Var(z));

    for (String ty : schT.typeSide.tys) {
      if (ty.equals("Boolean")) {
    	  //we're axiomatize boolean, so strange things happen when we use boolean as ty
        continue;
      }
      var ll = new ArrayList<String>(2);
      ll.add(ty);
      ll.add(ty);
      Pair<List<String>, String> p = new Pair<>(ll, "Boolean");
      var sss = Sym.Sym("eq", p);
      Term<String, String, Sym, Fk, Att, Void, Void> xx = Term.Sym(sss, lxx);
      Term<String, String, Sym, Fk, Att, Void, Void> xx0 =
          Term.Sym(Sym.Sym("isFalse", SqlTypeSide.boolSort1), Util.list(xx));
      ret.add(
          new ED(
              Collections.singletonMap(x, Chc.inLeft(ty)),
              Collections.emptyMap(),
              Collections.emptySet(),
              Collections.singleton(new Pair<>(xx0, f)),
              false,
              op));

      Term<String, String, Sym, Fk, Att, Void, Void> xy = Term.Sym(sss, lxy);
      Term<String, String, Sym, Fk, Att, Void, Void> yx = Term.Sym(sss, lyx);
      Map<String, Chc<String, String>> m2 = new THashMap<>(2, 2);
      m2.put(x, Chc.inLeft(ty));
      m2.put(y, Chc.inLeft(ty));
      ret.add(
          new ED(
              m2,
              Collections.emptyMap(),
              Collections.emptySet(),
              Collections.singleton(new Pair<>(xy, yx)),
              false,
              op));

      Map<String, Chc<String, String>> m3 = new THashMap<>(2, 2);
      m3.put(x, Chc.inLeft(ty));
      m3.put(y, Chc.inLeft(ty));
      m3.put(z, Chc.inLeft(ty));

      Term<String, String, Sym, Fk, Att, Void, Void> xy0 =
          Term.Sym(sss, Util.list(Term.Var(x), Term.Var(y)));

      ret.add(
          new ED(
              m2,
              Collections.emptyMap(),
              Collections.singleton(new Pair<>(xy0, t)),
              Collections.singleton(new Pair<>(Term.Var(x), Term.Var(y))),
              false,
              op));

      // other congruences
      // todo: eq(a,b)=false -> x<>y?

    }

    return new Constraints(schT, ret, op);
  }
}
