package catdata.cql.exp;

import catdata.Program;
import catdata.Util;
import catdata.apg.ApgInstance;
import catdata.apg.ApgMapping;
import catdata.apg.ApgSchema;
import catdata.apg.ApgTransform;
import catdata.apg.ApgTypeside;
import catdata.cql.ColimitSchema;
import catdata.cql.Comment;
import catdata.cql.Constraints;
import catdata.cql.CqlOptions;
import catdata.cql.Instance;
import catdata.cql.Kind;
import catdata.cql.Mapping;
import catdata.cql.Pragma;
import catdata.cql.Query;
import catdata.cql.Schema;
import catdata.cql.Semantics;
import catdata.cql.Transform;
import catdata.cql.TypeSide;
import catdata.graph.DMG;
import java.util.Map;

public final class CqlEnv {

  public CqlEnv(Program<Exp<?>> prog) {
    Util.assertNotNull(prog);
    this.prog = prog;
    defaults = prog.options;
  }

  public final Program<Exp<?>> prog;

  @SuppressWarnings("rawtypes")
  public final KindCtx<
          String,
          DMG,
          TypeSide,
          Schema,
          Instance,
          Transform,
          Mapping,
          Query,
          Pragma,
          Comment,
          ColimitSchema,
          Constraints,
          ApgTypeside,
          ApgInstance,
          ApgTransform,
          ApgSchema,
          ApgMapping>
      defs = new KindCtx<>();

  public RuntimeException exn = null;

  public CqlTyping typing = null;

  public CqlOptions defaults;

  public final Map<String, Float> performance = Util.mk();

  Map<Exp<?>, Object> cache = Util.mk();

  public long fd = Long.MAX_VALUE; // memory deltas

  public long md = Long.MAX_VALUE;

  public long ud = Long.MAX_VALUE;
  public long fl = Long.MAX_VALUE;

  public long mh = Long.MIN_VALUE;

  public long uh = Long.MIN_VALUE;

  public Semantics get(Kind k, String s) {
    return (Semantics) defs.get(s, k);
  }

  @Override
  public String toString() {
    return defs.toString();
  }
}
