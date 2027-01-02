package catdata.cql.exp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import catdata.cql.Kind;
import catdata.cql.Query;
import java.util.Set;
import org.junit.jupiter.api.Test;

class QueryExpRawSimpleTest {
  private static final String BASE =
      """
      typeside Ty = literal { types String }
      schema S = literal : Ty { entities A attributes n : A -> String }
      """;

  private static void check(String defaults, String options, String entity) throws Exception {
    String program =
        defaults
            + BASE
            + "query q = simple : S { from a:A attributes name -> a.n "
            + options
            + " }\n";
    Query<String, String, Sym, Fk, Att, String, Fk, Att> q =
        ExpTestHelpers.eval(program, "q", Kind.QUERY);
    assertEquals(Set.of(entity), q.dst.ens);
    assertEquals(entity, q.dst.atts.keySet().iterator().next().en);
    assertEquals(Set.of(Att.Att(entity, "name")), q.dst.atts.keySet());
    assertEquals(q.dst.atts.keySet(), q.atts.keySet());
  }

  @Test
  void anotherQueryCanUseTheReturnedAttribute() throws Exception {
    var program =
        BASE
            + """
            query q = simple : S { from a:A attributes name -> a.n options simple_query_entity = Output }
            schema T = cod_q q
            query nextQuery = simple : T { from x:Output attributes copiedName -> x.name }
            """;
    Query<String, String, Sym, Fk, Att, String, Fk, Att> next =
        ExpTestHelpers.eval(program, "nextQuery", Kind.QUERY);
    assertEquals(Set.of(Att.Att("Q", "copiedName")), next.atts.keySet());
  }

  @Test
  void defaultEntity() throws Exception {
    check("", "", "Q");
  }

  @Test
  void explicitAttributeUsesTheConfiguredEntity() throws Exception {
    check("", "options simple_query_entity = Output", "Output");
  }

  @Test
  void inheritsTheProgramDefaultUnlessOverridden() throws Exception {
    var defaults = "options simple_query_entity = Result\n";
    check(defaults, "", "Result");
    check(defaults, "options simple_query_entity = Local", "Local");
  }
}
