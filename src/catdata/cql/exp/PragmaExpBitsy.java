package catdata.cql.exp;

import catdata.Pair;
import catdata.TemporaryFiles;
import catdata.Unit;
import catdata.Util;
import catdata.cql.AqlOptions;
import catdata.cql.AqlOptions.AqlOption;
import catdata.cql.Kind;
import catdata.cql.Pragma;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import org.apache.commons.text.StringEscapeUtils;
import org.apache.tinkerpop.gremlin.server.GremlinServer;
import org.apache.tinkerpop.gremlin.server.Settings;

public final class PragmaExpBitsy extends PragmaExp {
  private final Map<String, String> options;

  @Override
  public Map<String, String> options() {
    return options;
  }

  @Override
  public Unit type(AqlTyping G) {
    return Unit.unit;
  }

  public PragmaExpBitsy(List<Pair<String, String>> options) {
    this.options = Util.toMapSafely(options);
  }

  public <R, P, E extends Exception> R accept(P params, PragmaExpVisitor<R, P, E> v) throws E {
    return v.visit(params, this);
  }

  @Override
  public int hashCode() {
    int prime = 31;
    int result = 1;
    result = prime * result + ((options == null) ? 0 : options.hashCode());
    return result;
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if (obj == null) return false;
    if (getClass() != obj.getClass()) return false;
    PragmaExpBitsy other = (PragmaExpBitsy) obj;

    if (options == null) {
      if (other.options != null) return false;
    } else if (!options.equals(other.options)) return false;
    return true;
  }

  @Override
  public Pragma eval0(AqlEnv env, boolean isC) {
    if (isC) {
      throw new IgnoreException();
    }
    return new Pragma() {
      String str;
      GremlinServer srv;

      @Override
      public void execute() {
        if (str != null) {
          return;
        }

        AqlOptions ops = new AqlOptions(options, env.defaults);

        try {
          srv = prepareGremlin(ops);
          str = "Bitsy Tinkerpop-Gremlin-Groovy Server spawned: " + srv + "\n\n";
        } catch (Exception ex) {
          ex.printStackTrace();
          str = ex.getMessage();
        }
      }

      @Override
      public String toString() {
        return str;
      }
    };
  }

  private static GremlinServer prepareGremlin(AqlOptions ops) throws Exception {
    String host = (String) ops.getOrDefault(AqlOption.tinkerpop_host);
    Integer port = (Integer) ops.getOrDefault(AqlOption.tinkerpop_port);
    long timeout = 1000 * (Long) ops.getOrDefault(AqlOption.timeout);
    String path = (String) ops.getOrDefault(AqlOption.bitsy_db_path);
    String gname = (String) ops.getOrDefault(AqlOption.tinkerpop_graph_name);

    // The server reads the graph's properties and its script when it starts, and runs until Java
    // ends: those two files, and a folder made for the database, are deleted when Java ends. Its
    // settings are read from memory and have no file.
    if (path.isEmpty()) {
      path = TemporaryFiles.folder("bitsyDB").toString();
    }

    String toH =
        "gremlin.graph=com.lambdazen.bitsy.BitsyGraph\n" + "dbPath=" + Util.escapeProperty(path);
    Path h = TemporaryFiles.file("bitsySrc", ".properties", toH);

    File ff = new File(path);
    if (!ff.exists()) {
      ff.mkdir();
    } else if (!ff.isDirectory()) {
      throw new RuntimeException("Bitsy path exists but is not a folder: " + path);
    }

    String aa =
        "host: "
            + host
            + "\nport: "
            + port
            + " \nevaluationTimeout: "
            + timeout
            + "\ngraphs: {\n  graph: "
            + h
            + " }\n";

    String grvy = "def addItUp(x, y) { x + y }\ndef globals = [:]\nglobals << [";
    String grvy2 =
        gname + " : traversal().withEmbedded(graph).withStrategies(ReferenceElementStrategy)]";
    Path g = TemporaryFiles.file("tempfile3", ".groovy", grvy + grvy2);

    String a2 =
        """
        scriptEngines: {
          gremlin-groovy: {
            plugins: { org.apache.tinkerpop.gremlin.server.jsr223.GremlinServerGremlinPlugin: {},
                       com.lambdazen.bitsy.jsr223.BitsyGremlinPlugin: {},
                       org.apache.tinkerpop.gremlin.jsr223.ScriptFileGremlinPlugin: {files: [\
        """;
    String a3 =
        """
        ]},
                       org.apache.tinkerpop.gremlin.jsr223.ImportGremlinPlugin: {classImports: [java.lang.Math], methodImports: [java.lang.Math#*]}}}}
        serializers:
          - { className: org.apache.tinkerpop.gremlin.driver.ser.GryoMessageSerializerV3d0, config: { ioRegistries: [com.lambdazen.bitsy.BitsyIoRegistryV3d0] }}
          - { className: org.apache.tinkerpop.gremlin.driver.ser.GryoMessageSerializerV3d0, config: { serializeResultToString: true }}
          - { className: org.apache.tinkerpop.gremlin.driver.ser.GraphSONMessageSerializerV3d0, config: { ioRegistries: [com.lambdazen.bitsy.BitsyIoRegistryV3d0] }}
        processors:
          - { className: org.apache.tinkerpop.gremlin.server.op.session.SessionOpProcessor, config: { sessionTimeout: 28800000 }}
          - { className: org.apache.tinkerpop.gremlin.server.op.traversal.TraversalOpProcessor, config: { cacheExpirationTime: 600000, cacheMaxSize: 1000 }}
        strictTransactionManagement: false
        maxInitialLineLength: 4096
        maxHeaderSize: 8192
        maxChunkSize: 8192
        graphManager: org.apache.tinkerpop.gremlin.server.util.CheckedGraphManager
        maxContentLength: 65536
        maxAccumulationBufferComponents: 1024
        resultIterationBatchSize: 64
        """;

    String www = aa + a2 + g + a3;
    // Settings.read(String) never closes the file it reads, and Windows cannot delete an open file
    Settings settings =
        Settings.read(new ByteArrayInputStream(www.getBytes(StandardCharsets.UTF_8)));
    GremlinServer server = new GremlinServer(settings);
    server.start();
    return server;
  }

  public static String maybeQuote(String s) {
    String z = StringEscapeUtils.escapeEcmaScript(s);
    return z;
  }

  @Override
  protected void allowedOptions(Set<AqlOption> set) {
    set.add(AqlOption.tinkerpop_host);
    set.add(AqlOption.tinkerpop_port);
    set.add(AqlOption.tinkerpop_graph_name);
    set.add(AqlOption.bitsy_db_path);
  }

  @Override
  public String toString() {
    final StringBuilder sb = new StringBuilder().append("spawn_bitsy {");

    if (!options.isEmpty()) {
      sb.append("\n\toptions").append(Util.sep(options, "\n\t\t", " = "));
    }
    return sb.append("}").toString();
  }

  @Override
  public Collection<Pair<String, Kind>> deps() {
    return Collections.emptyList();
  }

  @Override
  public void mapSubExps(Consumer<Exp<?>> f) {}
}
