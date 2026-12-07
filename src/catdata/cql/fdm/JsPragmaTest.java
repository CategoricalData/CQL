package catdata.cql.fdm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import catdata.Program;
import catdata.cql.exp.CqlEnv;
import catdata.cql.exp.Exp;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class JsPragmaTest {

  private static CqlEnv env() {
    Program<Exp<?>> prog = new Program<>(Collections.emptyList(), "");
    return new CqlEnv(prog);
  }

  @Test
  void constructorCreatesInstance() {
    var pragma = new JsPragma(Collections.emptyList(), Collections.emptyMap(), env());
    assertNotNull(pragma);
  }

  @Test
  void toStringReturnsEmptyBeforeExecute() {
    var pragma = new JsPragma(Collections.emptyList(), Collections.emptyMap(), env());
    assertEquals("", pragma.toString());
  }

  @Test
  void bindsTheEnvironmentToCqlEnvByDefault() {
    var pragma = new JsPragma(List.of("typeof cql_env"), Collections.emptyMap(), env());

    pragma.execute();

    assertTrue(pragma.toString().contains("typeof cql_env : object"), pragma.toString());
  }

  /** A script written before the rename keeps its variable name by asking for it. */
  @Test
  void bindsTheEnvironmentToAnOlderNameWhenTheOptionAsksForIt() {
    var pragma = new JsPragma(List.of("typeof aql_env"), Map.of("js_env_name", "aql_env"), env());

    pragma.execute();

    assertTrue(pragma.toString().contains("typeof aql_env : object"), pragma.toString());
  }
}
