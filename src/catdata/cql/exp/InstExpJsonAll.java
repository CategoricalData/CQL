package catdata.cql.exp;

import catdata.Null;
import catdata.Pair;
import catdata.TemporaryFiles;
import catdata.Util;
import catdata.cql.CqlOptions.CqlOption;
import catdata.cql.Instance;
import catdata.cql.Kind;
import com.atomgraph.etl.json.JsonStreamRDFWriter;
import jakarta.json.Json;
import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import javax.json.stream.JsonLocation;
import javax.json.stream.JsonParser;
import org.apache.jena.riot.system.StreamRDFLib;

public class InstExpJsonAll extends InstExp<String, Null<?>, String, Null<?>> {

  private final Map<String, String> options;

  private final String jdbcString;

  private final TyExp ty;

  @Override
  public void mapSubExps(Consumer<Exp<?>> f) {}

  public <R, P, E extends Exception> R accept(P param, InstExpVisitor<R, P, E> v) throws E {
    return v.visit(param, this);
  }

  @Override
  public Collection<InstExp<?, ?, ?, ?>> direct(CqlTyping G) {
    return Collections.emptySet();
  }

  @Override
  public Map<String, String> options() {
    return options;
  }

  public InstExpJsonAll(String jdbcString, List<Pair<String, String>> options, TyExp ty) {
    this.jdbcString = jdbcString;
    this.options = Util.toMapSafely(options);
    this.ty = ty;
  }

  @Override
  protected void allowedOptions(Set<CqlOption> set) {
    set.add(CqlOption.jena_reasoner);
  }

  @Override
  public synchronized Instance<String, String, Sym, Fk, Att, String, Null<?>, String, Null<?>>
      eval0(CqlEnv env, boolean isC) {
    if (isC) {
      throw new IgnoreException();
    }

    // Open a valid json(-ld) input file, and write it as Turtle to a temporary file, which is
    // deleted once it has been read
    Path out = null;
    try (var inputStream = new FileInputStream(jdbcString)) {
      out = TemporaryFiles.file("jsonload", ".ttl");
      try (var outs = Files.newOutputStream(out)) {
        writeTurtle(inputStream, outs);
      }
      return new InstExpRdfAll(out.toString(), Collections.emptyList(), ty).eval(env, isC);
    } catch (Exception e) {
      e.printStackTrace();
      throw new RuntimeException(e.getMessage());
    } finally {
      TemporaryFiles.delete(out);
    }
  }

  private static void writeTurtle(InputStream in, OutputStream out) throws IOException {
    if (in.available() == 0) {
      throw new IllegalStateException("JSON input not provided");
    }
    var reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
    try (var parser = new JakartaParser(Json.createParser(reader))) {
      // json2rdf percent-encodes keys, but CQL programs name predicates by the key as written
      new JsonStreamRDFWriter(parser, StreamRDFLib.writer(out), "cql://json") {
        @Override
        protected String encodeUriComponent(String key) {
          return key;
        }
      }.convert();
    }
  }

  /** Lets json2rdf, which takes a {@code javax.json} parser, read with CQL's jakarta.json one. */
  private record JakartaParser(jakarta.json.stream.JsonParser parser) implements JsonParser {

    @Override
    public boolean hasNext() {
      return parser.hasNext();
    }

    @Override
    public Event next() {
      return Event.valueOf(parser.next().name());
    }

    @Override
    public String getString() {
      return parser.getString();
    }

    @Override
    public boolean isIntegralNumber() {
      return parser.isIntegralNumber();
    }

    @Override
    public int getInt() {
      return parser.getInt();
    }

    @Override
    public long getLong() {
      return parser.getLong();
    }

    @Override
    public BigDecimal getBigDecimal() {
      return parser.getBigDecimal();
    }

    @Override
    public JsonLocation getLocation() {
      throw new UnsupportedOperationException();
    }

    @Override
    public void close() {
      parser.close();
    }
  }

  @Override
  public String toString() {
    final var sb =
        new StringBuilder()
            .append("import_json_ld_all : " + ty + " ")
            .append(Util.quote(jdbcString));
    if (!options.isEmpty()) {
      sb.append(" {\n\t")
          .append("\n\toptions\n\t\t")
          .append(Util.sep(options, " = ", "\n\t\t"))
          .append("}");
    }
    return sb.toString();
  }

  @Override
  public Collection<Pair<String, Kind>> deps() {
    return ty.deps();
  }

  @Override
  public SchExp type(CqlTyping G) {
    ty.type(G);
    return new SchExpRdf(ty); // InstExpRdfAll.makeSch();
  }

  @Override
  public int hashCode() {
    return Objects.hash(jdbcString, options, ty);
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if (obj == null || getClass() != obj.getClass()) return false;
    var other = (InstExpJsonAll) obj;
    return Objects.equals(jdbcString, other.jdbcString)
        && Objects.equals(options, other.options)
        && Objects.equals(ty, other.ty);
  }
}
