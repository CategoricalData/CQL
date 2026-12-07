package catdata.cql.exp;

import catdata.LocStr;
import catdata.Pair;
import catdata.Unit;
import catdata.apg.exp.ApgInstExp;
import catdata.apg.exp.ApgInstExp.ApgInstExpCoEqualize;
import catdata.apg.exp.ApgInstExp.ApgInstExpDelta;
import catdata.apg.exp.ApgInstExp.ApgInstExpEqualize;
import catdata.apg.exp.ApgInstExp.ApgInstExpInitial;
import catdata.apg.exp.ApgInstExp.ApgInstExpPlus;
import catdata.apg.exp.ApgInstExp.ApgInstExpRaw;
import catdata.apg.exp.ApgInstExp.ApgInstExpTerminal;
import catdata.apg.exp.ApgInstExp.ApgInstExpTimes;
import catdata.apg.exp.ApgInstExp.ApgInstExpVar;
import catdata.apg.exp.ApgMapExp;
import catdata.apg.exp.ApgMapExp.ApgMapExpRaw;
import catdata.apg.exp.ApgMapExp.ApgMapExpVar;
import catdata.apg.exp.ApgSchExp;
import catdata.apg.exp.ApgSchExp.ApgSchExpInitial;
import catdata.apg.exp.ApgSchExp.ApgSchExpPlus;
import catdata.apg.exp.ApgSchExp.ApgSchExpRaw;
import catdata.apg.exp.ApgSchExp.ApgSchExpTerminal;
import catdata.apg.exp.ApgSchExp.ApgSchExpTimes;
import catdata.apg.exp.ApgSchExp.ApgSchExpVar;
import catdata.apg.exp.ApgTransExp;
import catdata.apg.exp.ApgTransExp.ApgTransExpCase;
import catdata.apg.exp.ApgTransExp.ApgTransExpCoEqualize;
import catdata.apg.exp.ApgTransExp.ApgTransExpCoEqualizeU;
import catdata.apg.exp.ApgTransExp.ApgTransExpCompose;
import catdata.apg.exp.ApgTransExp.ApgTransExpDelta;
import catdata.apg.exp.ApgTransExp.ApgTransExpEqualize;
import catdata.apg.exp.ApgTransExp.ApgTransExpEqualizeU;
import catdata.apg.exp.ApgTransExp.ApgTransExpFst;
import catdata.apg.exp.ApgTransExp.ApgTransExpId;
import catdata.apg.exp.ApgTransExp.ApgTransExpInl;
import catdata.apg.exp.ApgTransExp.ApgTransExpInr;
import catdata.apg.exp.ApgTransExp.ApgTransExpPair;
import catdata.apg.exp.ApgTransExp.ApgTransExpRaw;
import catdata.apg.exp.ApgTransExp.ApgTransExpSnd;
import catdata.apg.exp.ApgTransExp.ApgTransExpVar;
import catdata.apg.exp.ApgTyExp;
import catdata.apg.exp.ApgTyExp.ApgTyExpRaw;
import catdata.apg.exp.ApgTyExp.ApgTyExpVar;
import catdata.cql.exp.ColimSchExp.ColimSchExpVar;
import catdata.cql.exp.EdsExp.EdsExpSch;
import catdata.cql.exp.EdsExp.EdsExpVar;
import catdata.cql.exp.GraphExp.GraphExpLiteral;
import catdata.cql.exp.GraphExp.GraphExpRaw;
import catdata.cql.exp.GraphExp.GraphExpVar;
import catdata.cql.exp.InstExp.InstExpLit;
import catdata.cql.exp.InstExp.InstExpVar;
import catdata.cql.exp.MapExp.MapExpLit;
import catdata.cql.exp.MapExp.MapExpVar;
import catdata.cql.exp.PragmaExp.PragmaExpVar;
import catdata.cql.exp.QueryExp.QueryExpLit;
import catdata.cql.exp.QueryExp.QueryExpVar;
import catdata.cql.exp.SchExp.SchExpLit;
import catdata.cql.exp.SchExp.SchExpVar;
import catdata.cql.exp.TransExp.TransExpLit;
import catdata.cql.exp.TransExp.TransExpVar;
import catdata.cql.exp.TyExp.TyExpLit;
import catdata.cql.exp.TyExp.TyExpVar;
import gnu.trove.map.hash.THashMap;
import gnu.trove.set.hash.THashSet;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;

@SuppressWarnings({"unchecked", "rawtypes"})
public class TypingInversion implements ExpCoVisitor<CqlTyping, Unit, RuntimeException> {

  @Override
  public TyExpSch visitTyExpSch(Unit params, CqlTyping exp) {
    SchExpVar e = new SchExpVar("s");
    TyExpVar x = new TyExpVar("t");
    TyExpSch t = new TyExpSch(e);
    exp.defs.schs.put("s", x);
    exp.defs.tys.put("t", Unit.unit);
    return t;
  }

  @Override
  public TyExpEmpty visitTyExpEmpty(Unit params, CqlTyping exp) {
    return new TyExpEmpty();
  }

  @Override
  public TyExpLit visitTyExpLit(Unit params, CqlTyping exp) {
    return null;
  }

  @Override
  public TyExpVar visitTyExpVar(Unit params, CqlTyping exp) {
    exp.defs.tys.put("t", Unit.unit);
    TyExpVar e = new TyExpVar("t");
    return e;
  }

  @Override
  public TyExpRaw visitTyExpRaw(Unit params, CqlTyping exp) {
    return new TyExpRaw(
        Collections.emptyList(),
        Collections.emptyList(),
        Collections.emptyList(),
        Collections.emptyList(),
        Collections.emptyList(),
        Collections.emptyList(),
        Collections.emptyList(),
        Collections.emptyList());
  }

  @Override
  public TyExpSql visitTyExpSql(Unit params, CqlTyping exp) {
    return new TyExpSql();
  }

  @Override
  public TyExpRdf visitTyExpRdf(Unit params, CqlTyping exp) {
    return new TyExpRdf();
  }

  @Override
  public SchExpCod visitSchExpCod(Unit params, CqlTyping exp) {
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    TyExp t = new TyExpVar("t");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.qs.put("q", new Pair(s1, s2));
    return new SchExpCod(new QueryExpVar("q"));
  }

  @Override
  public SchExpDom visitSchExpDom(Unit params, CqlTyping exp) {
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    TyExp t = new TyExpVar("t");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.qs.put("q", new Pair(s1, s2));
    return new SchExpDom(new QueryExpVar("q"));
  }

  @Override
  public SchExpDst visitSchExpDst(Unit params, CqlTyping exp) {
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    TyExp t = new TyExpVar("t");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.maps.put("m", new Pair(s1, s2));
    return new SchExpDst(new MapExpVar("m"));
  }

  @Override
  public SchExpSrc visitSchExpSrc(Unit params, CqlTyping exp) {
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    TyExp t = new TyExpVar("t");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.maps.put("m", new Pair(s1, s2));
    return new SchExpSrc(new MapExpVar("m"));
  }

  @Override
  public SchExpEmpty visitSchExpEmpty(Unit params, CqlTyping exp) {
    TyExp t = new TyExpVar("t");
    exp.defs.tys.put("t", Unit.unit);
    return new SchExpEmpty(t);
  }

  // Documentation-only prototype: SchExpDiff is dispatched via visitSchExpPrefix in
  // coaccept, so it has no interface method; CqlHelp reaches it reflectively by name.
  public SchExpDiff visitSchExpDiff(Unit params, CqlTyping exp) {
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    TyExp t = new TyExpVar("t");
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    return new SchExpDiff(s1, s2);
  }

  @Override
  public SchExpInst visitSchExpInst(Unit params, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    InstExp i = new InstExpVar("i");
    exp.defs.schs.put("s", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s);
    exp.prog.exps.put("i", i);
    return new SchExpInst(i);
  }

  @Override
  public SchExpLit visitSchExpLit(Unit params, CqlTyping exp) {
    return null;
    //    return new SchExpLit(Schema.terminal(TypeSide.initial()));
  }

  @Override
  public SchExpPivot visitSchExpPivot(Unit params, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp x = new TyExpVar("t");
    InstExp q = new InstExpVar("i");
    exp.defs.schs.put("s", x);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s);
    return new SchExpPivot(q, new LinkedList());
  }

  @Override
  public SchExpVar visitSchExpVar(Unit params, CqlTyping exp) {
    exp.defs.tys.put("t", Unit.unit);
    TyExpVar e = new TyExpVar("t");
    exp.defs.schs.put("s", e);
    return new SchExpVar("s");
  }

  @Override
  public SchExpRaw visitSchExpRaw(Unit params, CqlTyping exp) {
    exp.defs.tys.put("t", Unit.unit);
    TyExpVar e = new TyExpVar("t");
    return new SchExpRaw(
        e,
        new LinkedList(),
        new LinkedList(),
        new LinkedList(),
        new LinkedList(),
        new LinkedList(),
        new LinkedList(),
        new LinkedList(),
        new LinkedList());
  }

  @Override
  public SchExpColim visitSchExpColim(Unit params, CqlTyping exp) {
    exp.defs.tys.put("t", Unit.unit);
    TyExpVar t = new TyExpVar("t");
    ColimSchExp x = new ColimSchExpVar("sc");
    exp.defs.scs.put("sc", new THashSet());
    ColimSchExpQuotient q =
        new ColimSchExpQuotient(
            t,
            Collections.emptyList(),
            Collections.emptyList(),
            Collections.emptyList(),
            Collections.emptyList(),
            Collections.emptyList());
    exp.prog.exps.put("sc", q);
    return new SchExpColim(x);
  }

  @Override
  public MapExpComp visitMapExpComp(Unit params, CqlTyping exp) {
    exp.defs.tys.put("t", Unit.unit);
    TyExpVar t = new TyExpVar("t");
    exp.prog.exps.put("t", new TyExpEmpty());

    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    exp.defs.schs.put("s3", t);

    SchExpVar s1 = new SchExpVar("s1");
    SchExpVar s2 = new SchExpVar("s2");
    SchExpVar s3 = new SchExpVar("s3");

    exp.prog.exps.put("s1", new SchExpEmpty(t));
    exp.prog.exps.put("s2", new SchExpEmpty(t));
    exp.prog.exps.put("s3", new SchExpEmpty(t));

    MapExpVar m12 = new MapExpVar("m12");
    MapExpVar m23 = new MapExpVar("m23");

    exp.defs.maps.put("m12", new Pair(s1, s2));
    exp.defs.maps.put("m23", new Pair(s2, s3));

    return new MapExpComp(m12, m23);
  }

  @Override
  public MapExpId visitMapExpId(Unit params, CqlTyping exp) {
    exp.defs.tys.put("t", Unit.unit);
    TyExpVar t = new TyExpVar("t");

    exp.defs.schs.put("s", t);
    SchExpVar s = new SchExpVar("s");

    return new MapExpId(s);
  }

  @Override
  public QueryExpVar visitQueryExpVar(Unit params, CqlTyping exp) {
    exp.defs.tys.put("t", Unit.unit);
    TyExpVar t = new TyExpVar("t");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    exp.defs.qs.put("q", new Pair(s1, s2));
    return new QueryExpVar("q");
  }

  @Override
  public QueryExpRaw visitQueryExpRaw(Unit params, CqlTyping exp) {
    exp.defs.tys.put("t", Unit.unit);
    TyExpVar t = new TyExpVar("t");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    // exp.defs.qs.put("q", new Pair(s1, s2));
    return new QueryExpRaw(
        Collections.emptyList(),
        Collections.emptyList(),
        s1,
        s2,
        Collections.emptyList(),
        Collections.emptyList(),
        Collections.emptyList());
  }

  @Override
  public <Gen, Sk, X, Y> MapExpPivot<Gen, Sk, X, Y> visitMapExpPivot(Unit params, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp x = new TyExpVar("t");
    InstExp i = new InstExpVar("i");
    exp.defs.schs.put("s", x);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s);
    //    String l = new SchExpPivot(q, new LinkedList());
    return new MapExpPivot(i, new LinkedList());
  }

  @Override
  public MapExpVar visitMapExpVar(Unit params, CqlTyping exp) {
    exp.defs.tys.put("t", Unit.unit);
    TyExpVar t = new TyExpVar("t");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    exp.defs.maps.put("m", new Pair(s1, s2));
    return new MapExpVar("m");
  }

  @Override
  public MapExpRaw visitMapExpRaw(Unit params, CqlTyping exp) {
    exp.defs.tys.put("t", Unit.unit);
    TyExpVar t = new TyExpVar("t");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    //    exp.defs.maps.put("m", new Pair(s1, s2));
    return new MapExpRaw(
        s1, s2, Collections.emptyList(), Collections.emptyList(), Collections.emptyList());
  }

  @Override
  public MapExpColim visitMapExpColim(Unit params, CqlTyping exp) {
    exp.defs.tys.put("t", Unit.unit);
    TyExpVar t = new TyExpVar("t");
    exp.defs.scs.put("sc", new THashSet());
    exp.defs.schs.put("s", t);
    ColimSchExpQuotient q =
        new ColimSchExpQuotient(
            t,
            Collections.singletonList(new LocStr(0, "s")),
            Collections.emptyList(),
            Collections.emptyList(),
            Collections.emptyList(),
            Collections.emptyList());
    exp.prog.exps.put("sc", q);
    return new MapExpColim("s", q);
  }

  @Override
  public QueryExpCompose visitQueryExpCompose(Unit params, CqlTyping exp) {
    exp.defs.tys.put("t", Unit.unit);
    TyExpVar t = new TyExpVar("t");
    exp.prog.exps.put("t", new TyExpEmpty());

    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    exp.defs.schs.put("s3", t);

    SchExpVar s1 = new SchExpVar("s1");
    SchExpVar s2 = new SchExpVar("s2");
    SchExpVar s3 = new SchExpVar("s3");

    exp.prog.exps.put("s1", new SchExpEmpty(t));
    exp.prog.exps.put("s2", new SchExpEmpty(t));
    exp.prog.exps.put("s3", new SchExpEmpty(t));

    QueryExpVar m12 = new QueryExpVar("q12");
    QueryExpVar m23 = new QueryExpVar("q23");

    exp.defs.qs.put("q12", new Pair(s1, s2));
    exp.defs.qs.put("q23", new Pair(s2, s3));

    return new QueryExpCompose(m12, m23, Collections.emptyList());
  }

  @Override
  public QueryExpId visitQueryExpId(Unit params, CqlTyping exp) {
    exp.defs.tys.put("t", Unit.unit);
    TyExpVar t = new TyExpVar("t");

    exp.defs.schs.put("s", t);
    SchExpVar s = new SchExpVar("s");

    return new QueryExpId(s);
  }

  @Override
  public QueryExpLit visitQueryExpLit(Unit params, CqlTyping exp) {
    return null;
  }

  @Override
  public QueryExpDeltaCoEval visitQueryExpDeltaCoEval(Unit params, CqlTyping exp) {

    exp.defs.tys.put("t", Unit.unit);
    TyExpVar t = new TyExpVar("t");
    exp.prog.exps.put("t", new TyExpEmpty());

    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);

    SchExpVar s1 = new SchExpVar("s1");
    SchExpVar s2 = new SchExpVar("s2");

    exp.prog.exps.put("s1", new SchExpEmpty(t));
    exp.prog.exps.put("s2", new SchExpEmpty(t));

    MapExp m = new MapExpVar("m");

    exp.defs.maps.put("m", new Pair(s1, s2));

    return new QueryExpDeltaCoEval(m, Collections.emptyList());
  }

  @Override
  public QueryExpDeltaEval visitQueryExpDeltaEval(Unit params, CqlTyping exp) {

    exp.defs.tys.put("t", Unit.unit);
    TyExpVar t = new TyExpVar("t");
    exp.prog.exps.put("t", new TyExpEmpty());

    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);

    SchExpVar s1 = new SchExpVar("s1");
    SchExpVar s2 = new SchExpVar("s2");

    exp.prog.exps.put("s1", new SchExpEmpty(t));
    exp.prog.exps.put("s2", new SchExpEmpty(t));

    MapExpVar m = new MapExpVar("m");

    exp.defs.maps.put("m", new Pair(s1, s2));

    return new QueryExpDeltaEval(m, Collections.emptyList());
  }

  @Override
  public QueryExpRawSimple visitQueryExpRawSimple(Unit params, CqlTyping exp) {
    exp.defs.tys.put("t", Unit.unit);
    TyExpVar t = new TyExpVar("t");
    exp.defs.schs.put("s", t);
    SchExp s1 = new SchExpVar("s");
    return new QueryExpRawSimple(s1);
  }

  @Override
  public EdsExpVar visitEdsExpVar(Unit params, CqlTyping exp) {
    exp.defs.tys.put("t", Unit.unit);
    TyExpVar t = new TyExpVar("t");
    SchExpVar s = new SchExpVar("s");

    exp.defs.schs.put("s", t);
    exp.defs.eds.put("c", s);

    return new EdsExpVar("c");
  }

  @Override
  public EdsExpRaw visitEdsExpRaw(Unit params, CqlTyping exp) {
    exp.defs.tys.put("t", Unit.unit);
    TyExpVar t = new TyExpVar("t");
    SchExpVar s = new SchExpVar("s");
    exp.defs.schs.put("s", t);

    return new EdsExpRaw(s, Collections.emptyList(), Collections.emptyList(), Unit.unit);
  }

  @Override
  public GraphExpRaw visitGraphExpRaw(Unit params, CqlTyping exp) {
    return new GraphExpRaw(
        Collections.emptyList(), Collections.emptyList(), Collections.emptyList());
  }

  @Override
  public GraphExpVar visitGraphExpVar(Unit params, CqlTyping exp) {
    exp.defs.gs.put("g", Unit.unit);
    return new GraphExpVar("g");
  }

  @Override
  public GraphExpLiteral visitGraphExpLiteral(Unit params, CqlTyping exp) {
    return null;
  }

  @Override
  public <X, Y> PragmaExpConsistent<X, Y> visitPragmaExpConsistent(Unit params, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    InstExp<String, String, X, Y> i = (InstExp<String, String, X, Y>) (Object) new InstExpVar("i");
    exp.defs.schs.put("s", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s);
    return new PragmaExpConsistent(i);
  }

  @Override
  public <X, Y> PragmaExpCheck<X, Y> visitPragmaExpCheck(Unit params, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    InstExp<String, String, X, Y> i = (InstExp<String, String, X, Y>) (Object) new InstExpVar("i");
    exp.defs.schs.put("s", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s);
    EdsExp c = new EdsExpVar("c");
    exp.defs.eds.put("c", s);
    return new PragmaExpCheck(i, c, Collections.emptyList());
  }

  @Override
  public PragmaExpMatch visitPragmaExpMatch(Unit params, CqlTyping exp) {
    exp.defs.gs.put("g1", Unit.unit);
    exp.defs.gs.put("g2", Unit.unit);
    GraphExp g1 = new GraphExpVar("g1");
    GraphExp g2 = new GraphExpVar("g2");
    return new PragmaExpMatch("method", g1, g2, Collections.emptyList());
  }

  @Override
  public PragmaExpSql visitPragmaExpSql(Unit params, CqlTyping exp) {
    return new PragmaExpSql("jdbc_string", Collections.emptyList(), new LinkedList());
  }

  @Override
  public <X, Y> PragmaExpToCsvInst<X, Y> visitPragmaExpToCsvInst(Unit params, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    InstExp<String, String, X, Y> i = (InstExp<String, String, X, Y>) (Object) new InstExpVar("i");
    exp.defs.schs.put("s", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s);
    return new PragmaExpToCsvInst(i, "directory", new LinkedList());
  }

  @Override
  public PragmaExpVar visitPragmaExpVar(Unit params, CqlTyping exp) {
    exp.defs.ps.put("p", Unit.unit);
    PragmaExpVar e = new PragmaExpVar("p");
    return e;
  }

  @Override
  public PragmaExpJs visitPragmaExpJs(Unit params, CqlTyping exp) {
    return new PragmaExpJs(Collections.emptyList(), Collections.emptyList());
  }

  @Override
  public PragmaExpProc visitPragmaExpProc(Unit params, CqlTyping exp) {
    return new PragmaExpProc(Collections.emptyList(), Collections.emptyList());
  }

  @Override
  public <X, Y> PragmaExpToJdbcInst<X, Y> visitPragmaExpToJdbcInst(Unit params, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    InstExp<String, String, X, Y> i = (InstExp<String, String, X, Y>) (Object) new InstExpVar("i");
    exp.defs.schs.put("s", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s);
    return new PragmaExpToJdbcInst(i, "jdbc_string", "prefix", new LinkedList());
  }

  @Override
  public <Gen1, Sk1, X1, Y1, Gen2, Sk2, X2, Y2>
      PragmaExpToJdbcTrans<Gen1, Sk1, X1, Y1, Gen2, Sk2, X2, Y2> visitPragmaExpToJdbcTrans(
          Unit params, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    InstExp<Object, Object, Object, Object> i1 = new InstExpVar("i1");
    exp.defs.schs.put("s", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i1", s);
    exp.defs.insts.put("i2", s);
    InstExp<Object, Object, Object, Object> i2 = new InstExpVar("i2");
    TransExp<Object, Object, Object, Object, Object, Object, Object, Object> h =
        new TransExpVar("h");
    exp.defs.trans.put("h", new Pair(i1, i2));
    return new PragmaExpToJdbcTrans(h, "jdbc_string", "prefix", new LinkedList(), new LinkedList());
  }

  @Override
  public PragmaExpToJdbcQuery visitPragmaExpToJdbcQuery(Unit params, CqlTyping exp) {
    exp.defs.tys.put("t", Unit.unit);
    TyExpVar t = new TyExpVar("t");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    exp.defs.qs.put("q", new Pair(s1, s2));
    QueryExpVar q = new QueryExpVar("q");
    return new PragmaExpToJdbcQuery(q, "jdbc_string", "prefix_src", "prefix_dst", new LinkedList());
  }

  @Override
  public <Gen1, Sk1, X1, Y1, Gen2, Sk2, X2, Y2>
      PragmaExpToCsvTrans<Gen1, Sk1, X1, Y1, Gen2, Sk2, X2, Y2> visitPragmaExpToCsvTrans(
          Unit params, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    InstExp<Object, Object, Object, Object> i1 = new InstExpVar("i1");
    exp.defs.schs.put("s", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i1", s);
    exp.defs.insts.put("i2", s);
    InstExp<Object, Object, Object, Object> i2 = new InstExpVar("i2");
    TransExp<Object, Object, Object, Object, Object, Object, Object, Object> h =
        new TransExpVar("h");
    exp.defs.trans.put("h", new Pair(i1, i2));
    return new PragmaExpToCsvTrans(h, "directory", new LinkedList(), new LinkedList());
  }

  @Override
  public PragmaExpCheck2 visitPragmaExpCheck2(Unit params, CqlTyping exp) {
    TyExpVar t = new TyExpVar("t");

    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    exp.defs.qs.put("q", new Pair(s1, s2));
    QueryExp q = new QueryExpVar("q");

    exp.defs.eds.put("c1", s1);
    exp.defs.eds.put("c2", s2);

    EdsExp c1 = new EdsExpVar("c1");
    EdsExp c2 = new EdsExpVar("c2");

    return new PragmaExpCheck2(q, c1, c2);
  }

  @Override
  public ColimSchExpQuotient visitColimSchExpQuotient(Unit params, CqlTyping exp) {
    exp.defs.tys.put("t", Unit.unit);
    TyExpVar t = new TyExpVar("t");
    ColimSchExpQuotient q =
        new ColimSchExpQuotient(
            t,
            Collections.emptyList(),
            Collections.emptyList(),
            Collections.emptyList(),
            Collections.emptyList(),
            Collections.emptyList());
    return q;
  }

  @Override
  public ColimSchExpRaw visitColimSchExpRaw(Unit params, CqlTyping exp) {
    exp.defs.tys.put("t", Unit.unit);
    TyExpVar t = new TyExpVar("t");
    exp.defs.gs.put("g", Unit.unit);
    GraphExp g = new GraphExpVar("g");
    return new ColimSchExpRaw(g, t, new LinkedList(), new LinkedList(), new LinkedList());
  }

  @Override
  public ColimSchExpVar visitColimSchExpVar(Unit params, CqlTyping exp) {
    exp.defs.tys.put("t", Unit.unit);
    TyExpVar t = new TyExpVar("t");
    ColimSchExpVar x = new ColimSchExpVar("sc");
    exp.defs.scs.put("sc", new THashSet());
    ColimSchExpQuotient q =
        new ColimSchExpQuotient(
            t,
            Collections.emptyList(),
            Collections.emptyList(),
            Collections.emptyList(),
            Collections.emptyList(),
            Collections.emptyList());
    exp.prog.exps.put("sc", q);
    return x;
  }

  @Override
  public ColimSchExpWrap visitColimSchExpWrap(Unit params, CqlTyping exp) {
    exp.defs.tys.put("t", Unit.unit);
    TyExpVar t = new TyExpVar("t");
    ColimSchExpVar x = new ColimSchExpVar("sc");
    exp.defs.scs.put("sc", new THashSet());
    SchExp s = new SchExpVar("s");
    SchExp ss = new SchExpColim(x);

    ColimSchExpQuotient q =
        new ColimSchExpQuotient(
            t,
            Collections.emptyList(),
            Collections.emptyList(),
            Collections.emptyList(),
            Collections.emptyList(),
            Collections.emptyList());
    exp.prog.exps.put("sc", q);

    MapExp m1 = new MapExpVar("m1");
    MapExp m2 = new MapExpVar("m2");
    exp.defs.maps.put("m1", new Pair(ss, s));
    exp.defs.maps.put("m2", new Pair(s, ss));

    return new ColimSchExpWrap(x, m1, m2);
  }

  @Override
  public ColimSchExpModify visitColimSchExpModify(Unit params, CqlTyping exp) {
    exp.defs.tys.put("t", Unit.unit);
    TyExpVar t = new TyExpVar("t");
    ColimSchExpVar x = new ColimSchExpVar("sc");
    exp.defs.scs.put("sc", new THashSet());

    ColimSchExpQuotient q =
        new ColimSchExpQuotient(
            t,
            Collections.emptyList(),
            Collections.emptyList(),
            Collections.emptyList(),
            Collections.emptyList(),
            Collections.emptyList());
    exp.prog.exps.put("sc", q);

    return new ColimSchExpModify(
        x,
        Collections.emptyList(),
        Collections.emptyList(),
        Collections.emptyList(),
        Collections.emptyList(),
        Collections.emptyList(),
        Collections.emptyList());
  }

  @Override
  public <Gen, Sk, X, Y> InstExpSigma<Gen, Sk, X, Y> visitInstExpSigma(Unit param, CqlTyping exp) {
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    TyExp t = new TyExpVar("t");
    InstExp i = new InstExpVar("i");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.prog.exps.put("s1", new SchExpEmpty(t));
    exp.prog.exps.put("s2", new SchExpEmpty(t));
    exp.prog.exps.put("t", new TyExpEmpty());

    exp.defs.insts.put("i", s1);
    MapExpVar m = new MapExpVar("m");
    exp.defs.maps.put("m", new Pair(s1, s2));
    return new InstExpSigma(m, i, Collections.emptyMap());
  }

  @Override
  public <Gen, Sk, X, Y> InstExpSigmaChase<Gen, Sk, X, Y> visitInstExpSigmaChase(
      Unit param, CqlTyping exp) {
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    TyExp t = new TyExpVar("t");
    InstExp i = new InstExpVar("i");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.prog.exps.put("s1", new SchExpEmpty(t));
    exp.prog.exps.put("s2", new SchExpEmpty(t));
    exp.prog.exps.put("t", new TyExpEmpty());
    exp.defs.insts.put("i", s1);
    MapExpVar m = new MapExpVar("m");
    exp.defs.maps.put("m", new Pair(s1, s2));
    return new InstExpSigmaChase(m, i, Collections.emptyMap());
  }

  @Override
  public InstExpVar visitInstExpVar(Unit param, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    InstExpVar i = new InstExpVar("i");
    exp.defs.schs.put("s", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s);
    return i;
  }

  @Override
  public <Gen, Sk, X, Y> InstExpAnonymize<Gen, Sk, X, Y> visitInstExpAnonymize(
      Unit param, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    InstExp<Object, Object, Object, Object> i = new InstExpVar("i");
    exp.defs.schs.put("s", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s);
    return new InstExpAnonymize(i);
  }

  @Override
  public <Gen, Sk, X, Y> InstExpChase<Gen, Sk, X, Y> visitInstExpChase(Unit param, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    InstExp i = new InstExpVar("i");
    exp.defs.schs.put("s", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s);
    exp.defs.eds.put("c", s);
    exp.prog.exps.put("s", new SchExpEmpty(t));
    exp.prog.exps.put("t", new TyExpEmpty());
    EdsExpVar c = new EdsExpVar("c");
    return new InstExpChase(c, i, Collections.emptyList());
  }

  @Override
  public <Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2>
      InstExpCoEq<Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2> visitInstExpCoEq(
          Unit param, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    InstExp i1 = new InstExpVar("i1");
    InstExp i2 = new InstExpVar("i2");
    exp.defs.schs.put("s", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i1", s);
    exp.defs.insts.put("i2", s);
    TransExpVar h1 = new TransExpVar("h1");
    exp.defs.trans.put("h1", new Pair(i1, i2));
    TransExpVar h2 = new TransExpVar("h2");
    exp.defs.trans.put("h2", new Pair(i1, i2));

    return new InstExpCoEq(h1, h2, Collections.emptyList());
  }

  @Override
  public <Gen, Sk, X, Y> InstExpColim<Gen, Sk, X, Y> visitInstExpColim(Unit param, CqlTyping exp) {
    GraphExpVar g = new GraphExpVar("g");
    SchExp s = new SchExpVar("s");
    exp.defs.tys.put("t", Unit.unit);
    return new InstExpColim(
        g, s, Collections.emptyList(), Collections.emptyList(), Collections.emptyList());
  }

  @Override
  public <Gen, Sk, X, Y> InstExpCoProdFull<Gen, Sk, X, Y> visitInstExpCoProdFull(
      Unit param, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.schs.put("s", t);
    exp.prog.exps.put("s", new SchExpEmpty(t));
    exp.prog.exps.put("t", new TyExpEmpty());
    exp.defs.insts.put("i1", s);
    exp.defs.insts.put("i2", s);
    List<String> l = new LinkedList();
    l.add("i1");
    l.add("i2");
    return new InstExpCoProdFull(l, s, Collections.emptyList());
  }

  @Override
  public <Gen, Sk, X, Y, Gen1, Sk1, X1> InstExpDiff<Gen, Sk, X, Y, Gen1, Sk1, X1> visitInstExpDiff(
      Unit param, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    InstExp i1 = new InstExpVar("i1");
    InstExp i2 = new InstExpVar("i2");
    exp.defs.schs.put("s", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i1", s);
    exp.defs.insts.put("i2", s);
    return new InstExpDiff(i1, i2);
  }

  // Documentation-only prototype: InstExpInclude has no interface visit method;
  // CqlHelp reaches it reflectively by name to render its syntax page.
  public <Gen, Sk, X, Y> InstExpInclude<Gen, Sk, X, Y> visitInstExpInclude(
      Unit param, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    InstExp i = new InstExpVar("i");
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.schs.put("s", t);
    exp.defs.insts.put("i", s);
    return new InstExpInclude(i, s);
  }

  @Override
  public <Gen, Sk, X, Y> InstExpDistinct<Gen, Sk, X, Y> visitInstExpDistinct(
      Unit param, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    InstExp i = new InstExpVar("i");
    exp.defs.schs.put("s", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s);
    return new InstExpDistinct(i);
  }

  @Override
  public <Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2>
      InstExpDom<Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2> visitInstExpDom(Unit param, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    InstExp i1 = new InstExpVar("i1");
    InstExp i2 = new InstExpVar("i2");
    exp.defs.schs.put("s", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i1", s);
    exp.defs.insts.put("i2", s);
    TransExpVar h = new TransExpVar("h");
    exp.defs.trans.put("h", new Pair(i1, i2));
    return new InstExpDom(h);
  }

  @Override
  public <Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2>
      InstExpCod<Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2> visitInstExpCod(Unit param, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    InstExp i1 = new InstExpVar("i1");
    InstExp i2 = new InstExpVar("i2");
    exp.defs.schs.put("s", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i1", s);
    exp.defs.insts.put("i2", s);
    TransExpVar h = new TransExpVar("h");
    exp.defs.trans.put("h", new Pair(i1, i2));
    return new InstExpCod(h);
  }

  @Override
  public InstExpEmpty visitInstExpEmpty(Unit param, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    exp.defs.schs.put("s", t);
    exp.defs.tys.put("t", Unit.unit);
    return new InstExpEmpty(s);
  }

  @Override
  public <Gen, Sk, X, Y> InstExpEval<Gen, Sk, X, Y> visitInstExpEval(Unit param, CqlTyping exp) {
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    TyExp t = new TyExpVar("t");
    InstExp i = new InstExpVar("i");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    exp.prog.exps.put("s1", new SchExpEmpty(t));
    exp.prog.exps.put("s2", new SchExpEmpty(t));
    exp.prog.exps.put("t", new TyExpEmpty());

    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s1);
    QueryExpVar q = new QueryExpVar("q");
    exp.defs.qs.put("q", new Pair(s1, s2));
    return new InstExpEval(q, i, Collections.emptyList());
  }

  @Override
  public <Gen, Sk, X, Y> InstExpCoEval<Gen, Sk, X, Y> visitInstExpCoEval(
      Unit param, CqlTyping exp) {
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    TyExp t = new TyExpVar("t");
    InstExp i = new InstExpVar("i");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.prog.exps.put("s1", new SchExpEmpty(t));
    exp.prog.exps.put("s2", new SchExpEmpty(t));
    exp.prog.exps.put("t", new TyExpEmpty());

    exp.defs.insts.put("i", s2);
    QueryExpVar q = new QueryExpVar("q");
    exp.defs.qs.put("q", new Pair(s1, s2));
    return new InstExpCoEval(q, i, Collections.emptyList());
  }

  @Override
  public InstExpFrozen visitInstExpFrozen(Unit param, CqlTyping exp) {
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    TyExp t = new TyExpVar("t");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.prog.exps.put("s1", new SchExpEmpty(t));
    exp.prog.exps.put("s2", new SchExpEmpty(t));
    exp.prog.exps.put("t", new TyExpEmpty());

    QueryExpVar q = new QueryExpVar("q");
    exp.defs.qs.put("q", new Pair(s1, s2));
    return new InstExpFrozen(q, "an_entity_or_type");
  }

  @Override
  public <Gen, Sk, X, Y> InstExpLit<Gen, Sk, X, Y> visitInstExpLit(Unit param, CqlTyping exp) {
    return null;
  }

  @Override
  public <Gen, Sk, X, Y> InstExpPivot<Gen, Sk, X, Y> visitInstExpPivot(Unit param, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    InstExp i = new InstExpVar("i");
    exp.defs.schs.put("s", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s);
    return new InstExpPivot(i, Collections.emptyList());
  }

  @Override
  public <Gen, Sk, X, Y> InstExpPi<Gen, Sk, X, Y> visitInstExpPi(Unit param, CqlTyping exp) {
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    TyExp t = new TyExpVar("t");
    InstExp i = new InstExpVar("i");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s1);
    exp.prog.exps.put("s1", new SchExpEmpty(t));
    exp.prog.exps.put("s2", new SchExpEmpty(t));
    exp.prog.exps.put("t", new TyExpEmpty());
    MapExpVar m = new MapExpVar("m");
    exp.defs.maps.put("m", new Pair(s1, s2));
    return new InstExpPi(m, i, Collections.emptyMap());
  }

  @Override
  public InstExpCsv visitInstExpCsv(Unit param, CqlTyping exp) {
    TyExp t = new TyExpSql();
    return new InstExpCsv(t, new LinkedList(), new LinkedList(), "directory");
  }

  @Override
  public <Gen, Sk, X, Y> InstExpDelta<Gen, Sk, X, Y> visitInstExpDelta(Unit param, CqlTyping exp) {
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    TyExp t = new TyExpVar("t");
    InstExp i = new InstExpVar("i");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s1);
    exp.prog.exps.put("s1", new SchExpEmpty(t));
    exp.prog.exps.put("s2", new SchExpEmpty(t));
    exp.prog.exps.put("t", new TyExpEmpty());

    MapExpVar m = new MapExpVar("m");
    exp.defs.maps.put("m", new Pair(s2, s1));
    return new InstExpDelta(m, i);
  }

  @Override
  public InstExpJdbc visitInstExpJdbc(Unit param, CqlTyping exp) {
    TyExp t = new TyExpSql();
    return new InstExpJdbc(t, new LinkedList(), "jdbc_string", new LinkedList());
  }

  @Override
  public <Gen, Sk, X, Y> InstExpQueryQuotient<Gen, Sk, X, Y> visitInstExpQueryQuotient(
      Unit param, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    InstExp i = new InstExpVar("i");
    exp.defs.schs.put("s", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s);
    return new InstExpQueryQuotient(i, Collections.emptyList(), Collections.emptyList());
  }

  @Override
  public InstExpRandom visitInstExpRandom(Unit param, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    exp.defs.schs.put("s", t);
    exp.defs.tys.put("t", Unit.unit);
    return new InstExpRandom(s, new LinkedList(), new LinkedList());
  }

  @Override
  public InstExpRaw visitInstExpRaw(Unit param, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    exp.defs.schs.put("s", t);
    exp.defs.tys.put("t", Unit.unit);
    return new InstExpRaw(
        s,
        Collections.emptyList(),
        Collections.emptyList(),
        Collections.emptyList(),
        Collections.emptyList());
  }

  @Override
  public <Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2>
      TransExpEval<Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2> visitTransExpEval(
          Unit params, CqlTyping exp) {
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    TyExp t = new TyExpVar("t");
    InstExp j = new InstExpVar("j");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    QueryExp q = new QueryExpVar("q");
    exp.defs.qs.put("q", new Pair(s1, s2));
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s1);
    exp.defs.insts.put("j", s1);
    InstExp i = new InstExpVar("i");
    TransExp<Object, Object, Object, Object, Object, Object, Object, Object> h =
        new TransExpVar("h");
    exp.defs.trans.put("h", new Pair(i, j));
    exp.prog.exps.put("s1", new SchExpEmpty(t));
    exp.prog.exps.put("s2", new SchExpEmpty(t));
    exp.prog.exps.put("t", new TyExpEmpty());
    exp.prog.exps.put("i", new InstExpEmpty(s1));
    exp.prog.exps.put("j", new InstExpEmpty(s2));

    return new TransExpEval(q, h, Collections.emptyList());
  }

  @Override
  public <Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2>
      TransExpCoEval<Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2> visitTransExpCoEval(
          Unit params, CqlTyping exp) {
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    TyExp t = new TyExpVar("t");
    InstExp j = new InstExpVar("j");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    QueryExp q = new QueryExpVar("q");
    exp.defs.qs.put("q", new Pair(s2, s1));
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s1);
    exp.defs.insts.put("j", s1);
    InstExp i = new InstExpVar("i");
    TransExp<Object, Object, Object, Object, Object, Object, Object, Object> h =
        new TransExpVar("h");
    exp.defs.trans.put("h", new Pair(i, j));
    exp.prog.exps.put("s1", new SchExpEmpty(t));
    exp.prog.exps.put("s2", new SchExpEmpty(t));
    exp.prog.exps.put("t", new TyExpEmpty());
    exp.prog.exps.put("i", new InstExpEmpty(s1));
    exp.prog.exps.put("j", new InstExpEmpty(s2));

    return new TransExpCoEval(q, h, new LinkedList(), new LinkedList());
  }

  @Override
  public <Gen, Sk, X, Y> TransExpCoEvalEvalCoUnit<Gen, Sk, X, Y> visitTransExpCoEvalEvalCoUnit(
      Unit params, CqlTyping exp) {
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    TyExp t = new TyExpVar("t");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    QueryExp q = new QueryExpVar("q");
    exp.defs.qs.put("q", new Pair(s1, s2));
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s1);
    InstExp i = new InstExpVar("i");
    exp.prog.exps.put("s1", new SchExpEmpty(t));
    exp.prog.exps.put("s2", new SchExpEmpty(t));
    exp.prog.exps.put("t", new TyExpEmpty());
    exp.prog.exps.put("i", new InstExpEmpty(s1));

    return new TransExpCoEvalEvalCoUnit(q, i, new THashMap());
  }

  @Override
  public <Gen, Sk, X, Y> TransExpCoEvalEvalUnit<Gen, Sk, X, Y> visitTransExpCoEvalEvalUnit(
      Unit params, CqlTyping exp) {
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    TyExp t = new TyExpVar("t");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    QueryExp q = new QueryExpVar("q");
    exp.defs.qs.put("q", new Pair(s2, s1));
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s1);
    InstExp i = new InstExpVar("i");
    exp.prog.exps.put("s1", new SchExpEmpty(t));
    exp.prog.exps.put("s2", new SchExpEmpty(t));
    exp.prog.exps.put("t", new TyExpEmpty());
    exp.prog.exps.put("i", new InstExpEmpty(s1));

    return new TransExpCoEvalEvalUnit(q, i, new THashMap());
  }

  @Override
  public <Gen, Sk, X, Y> TransExpSigmaDeltaCounit<Gen, Sk, X, Y> visitTransExpSigmaDeltaCounit(
      Unit params, CqlTyping exp) {
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    TyExp t = new TyExpVar("t");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    MapExp m = new MapExpVar("m");
    exp.defs.maps.put("m", new Pair(s1, s2));
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s1);
    InstExp i = new InstExpVar("i");
    exp.prog.exps.put("s1", new SchExpEmpty(t));
    exp.prog.exps.put("s2", new SchExpEmpty(t));
    exp.prog.exps.put("t", new TyExpEmpty());
    exp.prog.exps.put("i", new InstExpEmpty(s1));

    return new TransExpSigmaDeltaCounit(m, i, new THashMap());
  }

  @Override
  public <Gen, Sk, X, Y> TransExpSigmaDeltaUnit<Gen, Sk, X, Y> visitTransExpSigmaDeltaUnit(
      Unit params, CqlTyping exp) {
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    TyExp t = new TyExpVar("t");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    MapExp m = new MapExpVar("m");
    exp.defs.maps.put("m", new Pair(s2, s1));
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s1);
    InstExp i = new InstExpVar("i");
    exp.prog.exps.put("s1", new SchExpEmpty(t));
    exp.prog.exps.put("s2", new SchExpEmpty(t));
    exp.prog.exps.put("t", new TyExpEmpty());
    exp.prog.exps.put("i", new InstExpEmpty(s1));

    return new TransExpSigmaDeltaUnit(m, i, new THashMap());
  }

  @Override
  public <Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2, Gen3, Sk3, X3, Y3>
      TransExpCompose<Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2, Gen3, Sk3, X3, Y3> visitTransExpCompose(
          Unit params, CqlTyping exp) {
    exp.defs.tys.put("t", Unit.unit);
    TyExpVar t = new TyExpVar("t");
    exp.prog.exps.put("t", new TyExpEmpty());

    exp.defs.schs.put("s", t);
    SchExpVar s = new SchExpVar("s");

    InstExpVar i1 = new InstExpVar("i1");
    InstExpVar i2 = new InstExpVar("i2");
    InstExpVar i3 = new InstExpVar("i3");

    exp.defs.insts.put("i1", s);
    exp.defs.insts.put("i2", s);
    exp.defs.insts.put("i3", s);

    exp.prog.exps.put("i1", new InstExpEmpty(s));
    exp.prog.exps.put("i2", new InstExpEmpty(s));
    exp.prog.exps.put("i3", new InstExpEmpty(s));
    exp.prog.exps.put("s", new SchExpEmpty(t));

    TransExpVar h12 = new TransExpVar("h12");
    TransExpVar h23 = new TransExpVar("h23");

    exp.defs.trans.put("h12", new Pair(i1, i2));
    exp.defs.trans.put("h23", new Pair(i2, i3));

    return new TransExpCompose(h12, h23);
  }

  @Override
  public <Gen, Sk, X, Y> TransExpId<Gen, Sk, X, Y> visitTransExpId(Unit params, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    InstExp i = new InstExpVar("i");
    exp.defs.schs.put("s", t);
    exp.defs.insts.put("i", s);
    return new TransExpId(i);
  }

  @Override
  public <Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2>
      TransExpDelta<Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2> visitTransExpDelta(
          Unit params, CqlTyping exp) {
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    TyExp t = new TyExpVar("t");
    InstExp j = new InstExpVar("j");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    MapExp m = new MapExpVar("m");
    exp.defs.maps.put("m", new Pair(s2, s1));
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s1);
    exp.defs.insts.put("j", s1);
    InstExp i = new InstExpVar("i");
    TransExp<Object, Object, Object, Object, Object, Object, Object, Object> h =
        new TransExpVar("h");
    exp.defs.trans.put("h", new Pair(i, j));
    exp.prog.exps.put("s1", new SchExpEmpty(t));
    exp.prog.exps.put("s2", new SchExpEmpty(t));
    exp.prog.exps.put("t", new TyExpEmpty());
    exp.prog.exps.put("i", new InstExpEmpty(s1));
    exp.prog.exps.put("j", new InstExpEmpty(s2));

    return new TransExpDelta(m, h);
  }

  @Override
  public <Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2>
      TransExpSigma<Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2> visitTransExpSigma(
          Unit params, CqlTyping exp) {
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    TyExp t = new TyExpVar("t");
    InstExp j = new InstExpVar("j");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    MapExp m = new MapExpVar("m");
    exp.defs.maps.put("m", new Pair(s1, s2));
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s1);
    exp.defs.insts.put("j", s1);
    InstExp i = new InstExpVar("i");
    TransExp<Object, Object, Object, Object, Object, Object, Object, Object> h =
        new TransExpVar("h");
    exp.defs.trans.put("h", new Pair(i, j));
    exp.prog.exps.put("s1", new SchExpEmpty(t));
    exp.prog.exps.put("s2", new SchExpEmpty(t));
    exp.prog.exps.put("t", new TyExpEmpty());
    exp.prog.exps.put("i", new InstExpEmpty(s1));
    exp.prog.exps.put("j", new InstExpEmpty(s2));

    return new TransExpSigma(m, h, new THashMap(), new THashMap());
  }

  @Override
  public <Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2>
      TransExpPi<Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2> visitTransExpPi(Unit params, CqlTyping exp) {
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    TyExp t = new TyExpVar("t");
    InstExp j = new InstExpVar("j");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    MapExp m = new MapExpVar("m");
    exp.defs.maps.put("m", new Pair(s1, s2));
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s1);
    exp.defs.insts.put("j", s1);
    InstExp i = new InstExpVar("i");
    TransExp<Object, Object, Object, Object, Object, Object, Object, Object> h =
        new TransExpVar("h");
    exp.defs.trans.put("h", new Pair(i, j));
    exp.prog.exps.put("s1", new SchExpEmpty(t));
    exp.prog.exps.put("s2", new SchExpEmpty(t));
    exp.prog.exps.put("t", new TyExpEmpty());
    exp.prog.exps.put("i", new InstExpEmpty(s1));
    exp.prog.exps.put("j", new InstExpEmpty(s2));

    return new TransExpPi(m, h, new THashMap(), new THashMap());
  }

  @Override
  public TransExpRaw visitTransExpRaw(Unit params, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    InstExp i1 = new InstExpVar("i1");
    InstExp i2 = new InstExpVar("i2");
    exp.defs.schs.put("s", t);
    exp.defs.insts.put("i1", s);
    exp.defs.insts.put("i2", s);
    exp.defs.trans.put("h", new Pair(i1, i2));
    exp.prog.exps.put("s", new SchExpEmpty(t));
    exp.prog.exps.put("t", new TyExpEmpty());
    return new TransExpRaw(i1, i2, new LinkedList(), new LinkedList(), new LinkedList());
  }

  @Override
  public TransExpVar visitTransExpVar(Unit params, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    InstExp i1 = new InstExpVar("i1");
    InstExp i2 = new InstExpVar("i2");
    exp.defs.schs.put("s", t);
    exp.defs.insts.put("i1", s);
    exp.defs.insts.put("i2", s);
    TransExpVar h = new TransExpVar("h");
    exp.defs.trans.put("h", new Pair(i1, i2));
    exp.prog.exps.put("s", new SchExpEmpty(t));
    exp.prog.exps.put("t", new TyExpEmpty());
    return h;
  }

  @Override
  public <X1, Y1, X2, Y2> TransExpCsv<X1, Y1, X2, Y2> visitTransExpCsv(Unit params, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    InstExp i1 = new InstExpVar("i1");
    InstExp i2 = new InstExpVar("i2");
    exp.defs.schs.put("s", t);
    exp.defs.insts.put("i1", s);
    exp.defs.insts.put("i2", s);
    exp.defs.trans.put("h", new Pair(i1, i2));
    exp.prog.exps.put("s", new SchExpEmpty(t));
    exp.prog.exps.put("t", new TyExpEmpty());
    return new TransExpCsv(i1, i2, new LinkedList(), new LinkedList());
  }

  @Override
  public <X1, Y1, X2, Y2> TransExpJdbc<X1, Y1, X2, Y2> visitTransExpJdbc(
      Unit params, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    InstExp i1 = new InstExpVar("i1");
    InstExp i2 = new InstExpVar("i2");
    exp.defs.schs.put("s", t);
    exp.defs.insts.put("i1", s);
    exp.defs.insts.put("i2", s);
    exp.defs.trans.put("h", new Pair(i1, i2));
    exp.prog.exps.put("s", new SchExpEmpty(t));
    exp.prog.exps.put("t", new TyExpEmpty());
    return new TransExpJdbc("jdbc_string", i1, i2, new LinkedList(), new LinkedList());
  }

  @Override
  public <Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2>
      TransExpDistinct<Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2> visitTransExpDistinct(
          Unit params, CqlTyping exp) {
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    TyExp t = new TyExpVar("t");
    InstExp j = new InstExpVar("j");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s1);
    exp.defs.insts.put("j", s1);
    InstExp i = new InstExpVar("i");
    TransExp<Object, Object, Object, Object, Object, Object, Object, Object> h =
        new TransExpVar("h");
    exp.defs.trans.put("h", new Pair(i, j));
    exp.prog.exps.put("s1", new SchExpEmpty(t));
    exp.prog.exps.put("s2", new SchExpEmpty(t));
    exp.prog.exps.put("t", new TyExpEmpty());
    exp.prog.exps.put("i", new InstExpEmpty(s1));
    exp.prog.exps.put("j", new InstExpEmpty(s2));

    return new TransExpDistinct(h);
  }

  @Override
  public <Gen, Sk, X, Y> TransExpDistinct2<Gen, Sk, X, Y> visitTransExpDistinct2(
      Unit params, CqlTyping exp) {
    SchExp s1 = new SchExpVar("s1");
    TyExp t = new TyExpVar("t");
    InstExp i = new InstExpVar("i");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s1);
    exp.prog.exps.put("s1", new SchExpEmpty(t));
    exp.prog.exps.put("s2", new SchExpEmpty(t));
    exp.prog.exps.put("t", new TyExpEmpty());
    exp.prog.exps.put("i", new InstExpEmpty(s1));

    return new TransExpDistinct2(i);
  }

  @Override
  public <Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2>
      TransExpLit<Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2> visitTransExpLit(
          Unit params, CqlTyping exp) {
    return null;
  }

  @Override
  public MapExpLit visitMapExpLit(Unit params, CqlTyping exp) {
    return null;
  }

  @Override
  public CommentExp visitCommentExp(Unit params, CqlTyping exp) {
    return new CommentExp("hello world", false);
  }

  @Override
  public <Gen, Sk, X, Y> TransExpDiffReturn<Gen, Sk, X, Y> visitTransExpDiffReturn(
      Unit params, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    InstExp i1 = new InstExpVar("i1");
    InstExp i2 = new InstExpVar("i2");
    exp.defs.schs.put("s", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i1", s);
    exp.defs.insts.put("i2", s);
    return new TransExpDiffReturn(i1, i2);
  }

  @Override
  public <Gen, Sk, X, Y, Gen1, Gen2, Sk1, Sk2, X1, X2>
      TransExpDiff<Gen, Sk, X, Y, Gen1, Gen2, Sk1, Sk2, X1, X2> visitTransExpDiff(
          Unit params, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    InstExp i = new InstExpVar("i");
    InstExp i1 = new InstExpVar("i1");
    InstExp i2 = new InstExpVar("i2");
    exp.defs.schs.put("s", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s);
    exp.defs.insts.put("i1", s);
    exp.defs.insts.put("i2", s);
    TransExp h = new TransExpVar("h");
    exp.defs.trans.put("h", new Pair(i1, i2));
    return new TransExpDiff(i, h);
  }

  @Override
  public TransExpFrozen visitTransExpFrozen(Unit params, CqlTyping exp) {
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    TyExp t = new TyExpVar("t");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.prog.exps.put("s1", new SchExpEmpty(t));
    exp.prog.exps.put("s2", new SchExpEmpty(t));
    exp.prog.exps.put("t", new TyExpEmpty());

    QueryExpVar q = new QueryExpVar("q");
    exp.defs.qs.put("q", new Pair(s1, s2));
    return new TransExpFrozen(
        q, "var", "entity", new RawTerm("term", Collections.emptyList()), "entity_or_type");
  }

  @Override
  public QueryExpFromCoSpan visitQueryExpFromCoSpan(Unit params, CqlTyping exp) {
    exp.defs.tys.put("t", Unit.unit);
    TyExpVar t = new TyExpVar("t");
    exp.prog.exps.put("t", new TyExpEmpty());

    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    exp.defs.schs.put("s3", t);

    SchExpVar s1 = new SchExpVar("s1");
    SchExpVar s2 = new SchExpVar("s2");
    SchExpVar s3 = new SchExpVar("s3");

    exp.prog.exps.put("s1", new SchExpEmpty(t));
    exp.prog.exps.put("s2", new SchExpEmpty(t));
    exp.prog.exps.put("s3", new SchExpEmpty(t));

    MapExpVar m12 = new MapExpVar("m12");
    MapExpVar m32 = new MapExpVar("m32");

    exp.defs.maps.put("m12", new Pair(s1, s2));
    exp.defs.maps.put("m32", new Pair(s3, s2));

    return new QueryExpFromCoSpan(m12, m32, Collections.emptyList());
  }

  @Override
  public <Gen, Sk, X, Y> InstExpCascadeDelete<Gen, Sk, X, Y> visitInstExpCascadeDelete(
      Unit param, CqlTyping exp) {
    exp.defs.tys.put("t", Unit.unit);
    TyExpVar t = new TyExpVar("t");
    exp.prog.exps.put("t", new TyExpEmpty());

    exp.defs.schs.put("s1", t);
    // exp.defs.schs.put("s2", t);

    SchExpVar s1 = new SchExpVar("s1");
    //    SchExpVar s2 = new SchExpVar("s2");

    exp.prog.exps.put("s1", new SchExpEmpty(t));
    //    exp.prog.exps.put("s2", new SchExpEmpty(t));

    InstExp i = new InstExpVar("i");
    exp.defs.insts.put("i", s1);

    return new InstExpCascadeDelete(i, s1);
  }

  @Override
  public SchExpJdbcAll visitSchExpJdbcAll(Unit params, CqlTyping r) {
    return new SchExpJdbcAll("jdbc_string", new LinkedList());
  }

  @Override
  public QueryExpFromEds visitQueryExpFromEds(Unit params, CqlTyping exp) {
    exp.defs.tys.put("t", Unit.unit);
    TyExpVar t = new TyExpVar("t");
    exp.prog.exps.put("t", new TyExpEmpty());
    exp.defs.schs.put("s", t);
    exp.defs.eds.put(
        "eds",
        new SchExpVar("s")); // , Collections.emptyList(), Collections.emptyList(), Unit.unit));
    EdsExpVar eds = new EdsExpVar("eds");

    return new QueryExpFromEds(eds, 0);
  }

  @Override
  public EdsExpSch visitEdsExpSch(Unit params, CqlTyping exp) {
    exp.defs.tys.put("t", Unit.unit);
    TyExpVar t = new TyExpVar("t");
    exp.prog.exps.put("t", new TyExpEmpty());
    exp.defs.schs.put("s", t);
    SchExpVar s = new SchExpVar("s");
    exp.prog.exps.put("s", new SchExpEmpty(t));

    return new EdsExpSch(s);
  }

  @Override
  public TyExp visitTyExpAdt(Unit params, CqlTyping r) {
    return new TyExpAdt(
        Collections.emptyMap(),
        Collections.emptyList(),
        Collections.emptyList(),
        Collections.emptyList());
  }

  @Override
  public ApgTyExpVar visitApgTyExpVar(Unit params, CqlTyping r) {
    r.defs.apgts.put("t", Unit.unit);
    ApgTyExpVar e = new ApgTyExpVar("t");
    return e;
  }

  @Override
  public ApgTyExpRaw visitApgTyExpRaw(Unit params, CqlTyping r) {
    return new ApgTyExpRaw(
        Collections.emptyList(), Collections.emptyList(), Collections.emptyList());
  }

  @Override
  public ApgInstExpInitial visitApgInstExpInitial(Unit params, CqlTyping r) {
    ApgTyExp t = new ApgTyExpVar("t");
    r.defs.apgts.put("t", Unit.unit);
    ApgSchExp s = new ApgSchExpVar("s");
    r.defs.apgschemas.put("s", t);
    return new ApgInstExpInitial(s);
  }

  @Override
  public ApgInstExpTerminal visitApgInstExpTerminal(Unit params, CqlTyping r) {
    ApgTyExp t = new ApgTyExpVar("t");
    r.defs.apgts.put("t", Unit.unit);
    return new ApgInstExpTerminal(t);
  }

  @Override
  public ApgInstExpTimes visitApgInstExpTimes(Unit params, CqlTyping r) {
    ApgTyExp t = new ApgTyExpVar("t");
    r.defs.apgts.put("t", Unit.unit);
    ApgSchExp s = new ApgSchExpVar("s");
    r.defs.apgschemas.put("s", t);
    ApgInstExpVar a = new ApgInstExpVar("G1");
    ApgInstExpVar b = new ApgInstExpVar("G2");
    r.defs.apgis.put("G1", s);
    r.defs.apgis.put("G2", s);
    return new ApgInstExpTimes(a, b);
  }

  @Override
  public ApgInstExpPlus visitApgInstExpPlus(Unit params, CqlTyping r) {
    ApgTyExp t = new ApgTyExpVar("t");
    r.defs.apgts.put("t", Unit.unit);
    ApgSchExp s = new ApgSchExpVar("s");
    r.defs.apgschemas.put("s", t);
    ApgInstExpVar a = new ApgInstExpVar("G1");
    ApgInstExpVar b = new ApgInstExpVar("G2");
    r.defs.apgis.put("G1", s);
    r.defs.apgis.put("G2", s);
    return new ApgInstExpPlus(a, b);
  }

  @Override
  public ApgInstExpVar visitApgInstExpVar(Unit param, CqlTyping r) {
    ApgTyExp t = new ApgTyExpVar("t");
    r.defs.apgts.put("t", Unit.unit);
    ApgSchExp s = new ApgSchExpVar("s");
    r.defs.apgschemas.put("s", t);
    ApgInstExpVar a = new ApgInstExpVar("G");
    r.defs.apgis.put("G", s);
    return a;
  }

  @Override
  public ApgInstExpRaw visitApgInstExpRaw(Unit param, CqlTyping r) {
    ApgTyExp t = new ApgTyExpVar("t");
    r.defs.apgts.put("t", Unit.unit);
    ApgSchExp s = new ApgSchExpVar("s");
    r.defs.apgschemas.put("s", t);
    ApgInstExpRaw a = new ApgInstExpRaw(s, Collections.emptyList(), Collections.emptyList());
    r.defs.apgis.put("G", s);
    return a;
  }

  @Override
  public ApgTransExpRaw visitApgTransExpRaw(Unit params, CqlTyping r) {
    ApgTyExp t = new ApgTyExpVar("t");
    r.defs.apgts.put("t", Unit.unit);

    ApgSchExp s1 = new ApgSchExpVar("s1");
    r.defs.apgschemas.put("s1", t);
    ApgSchExp s2 = new ApgSchExpVar("s2");
    r.defs.apgschemas.put("s2", t);

    ApgInstExp G1 = new ApgInstExpVar("G1");
    r.defs.apgis.put("G1", s1);
    ApgInstExp G2 = new ApgInstExpVar("G2");
    r.defs.apgis.put("G2", s2);

    return new ApgTransExpRaw(
        G1, G2, Collections.emptyList(), Collections.emptyList(), Collections.emptyList());
  }

  @Override
  public ApgTransExpVar visitApgTransExpVar(Unit params, CqlTyping r) {
    ApgTyExp t = new ApgTyExpVar("t");
    r.defs.apgts.put("t", Unit.unit);

    ApgInstExp G1 = new ApgInstExpVar("G1");
    ApgInstExp G2 = new ApgInstExpVar("G2");
    ApgSchExp s1 = new ApgSchExpVar("s1");
    r.defs.apgschemas.put("s1", t);
    ApgSchExp s2 = new ApgSchExpVar("s2");
    r.defs.apgschemas.put("s2", t);

    r.defs.apgis.put("G1", s1);
    r.defs.apgis.put("G2", s2);

    r.defs.apgms.put("h", new Pair<>(G1, G2));
    return new ApgTransExpVar("h");
  }

  @Override
  public ApgTransExp visitApgTransExpInitial(Unit params, CqlTyping r) {
    ApgTyExp t = new ApgTyExpVar("t");
    r.defs.apgts.put("t", Unit.unit);
    ApgSchExp s = new ApgSchExpVar("s");
    r.defs.apgschemas.put("s", t);

    ApgInstExp G = new ApgInstExpVar("G");
    r.defs.apgis.put("G", s);

    r.defs.apgms.put("h", new Pair<>(new ApgInstExpInitial(s), G));
    return new ApgTransExpVar("h");
  }

  @Override
  public ApgTransExp visitApgTransExpTerminal(Unit params, CqlTyping r) {
    ApgTyExp t = new ApgTyExpVar("t");
    r.defs.apgts.put("t", Unit.unit);
    ApgSchExp s = new ApgSchExpVar("s");
    r.defs.apgschemas.put("s", t);

    ApgInstExp G = new ApgInstExpVar("G");
    r.defs.apgis.put("G", s);

    r.defs.apgms.put("h", new Pair<>(G, new ApgInstExpTerminal(t)));
    return new ApgTransExpVar("h");
  }

  @Override
  public ApgTransExp visitApgTransExpFst(Unit params, CqlTyping r) {
    ApgTyExp t = new ApgTyExpVar("t");
    r.defs.apgts.put("t", Unit.unit);

    ApgSchExp s1 = new ApgSchExpVar("s1");
    r.defs.apgschemas.put("s1", t);
    ApgSchExp s2 = new ApgSchExpVar("s2");
    r.defs.apgschemas.put("s2", t);

    ApgInstExp G1 = new ApgInstExpVar("G1");
    r.defs.apgis.put("G1", s1);
    ApgInstExp G2 = new ApgInstExpVar("G2");
    r.defs.apgis.put("G2", s2);

    return new ApgTransExpFst(G1, G2);
  }

  @Override
  public ApgTransExp visitApgTransExpSnd(Unit params, CqlTyping r) {
    ApgTyExp t = new ApgTyExpVar("t");
    r.defs.apgts.put("t", Unit.unit);

    ApgSchExp s1 = new ApgSchExpVar("s1");
    r.defs.apgschemas.put("s1", t);
    ApgSchExp s2 = new ApgSchExpVar("s2");
    r.defs.apgschemas.put("s2", t);

    ApgInstExp G1 = new ApgInstExpVar("G1");
    r.defs.apgis.put("G1", s1);
    ApgInstExp G2 = new ApgInstExpVar("G2");
    r.defs.apgis.put("G2", s2);

    return new ApgTransExpSnd(G1, G2);
  }

  @Override
  public ApgTransExp visitApgTransExpInl(Unit params, CqlTyping r) {
    ApgTyExp t = new ApgTyExpVar("t");
    r.defs.apgts.put("t", Unit.unit);

    ApgSchExp s1 = new ApgSchExpVar("s1");
    r.defs.apgschemas.put("s1", t);
    ApgSchExp s2 = new ApgSchExpVar("s2");
    r.defs.apgschemas.put("s2", t);

    ApgInstExp G1 = new ApgInstExpVar("G1");
    r.defs.apgis.put("G1", s1);
    ApgInstExp G2 = new ApgInstExpVar("G2");
    r.defs.apgis.put("G2", s2);

    return new ApgTransExpInl(G1, G2);
  }

  @Override
  public ApgTransExp visitApgTransExpInr(Unit params, CqlTyping r) {
    ApgTyExp t = new ApgTyExpVar("t");
    r.defs.apgts.put("t", Unit.unit);

    ApgSchExp s1 = new ApgSchExpVar("s1");
    r.defs.apgschemas.put("s1", t);
    ApgSchExp s2 = new ApgSchExpVar("s2");
    r.defs.apgschemas.put("s2", t);

    ApgInstExp G1 = new ApgInstExpVar("G1");
    r.defs.apgis.put("G1", s1);
    ApgInstExp G2 = new ApgInstExpVar("G2");
    r.defs.apgis.put("G2", s2);

    return new ApgTransExpInr(G1, G2);
  }

  @Override
  public ApgTransExp visitApgTransExpId(Unit params, CqlTyping r) {
    ApgTyExp t = new ApgTyExpVar("t");
    r.defs.apgts.put("t", Unit.unit);
    ApgSchExp s = new ApgSchExpVar("s");
    r.defs.apgschemas.put("s", t);

    ApgInstExp G1 = new ApgInstExpVar("G");
    r.defs.apgis.put("G", s);

    return new ApgTransExpId(G1);
  }

  @Override
  public ApgTransExp visitApgTransExpCase(Unit params, CqlTyping r) {
    ApgTyExp t = new ApgTyExpVar("t");
    r.defs.apgts.put("t", Unit.unit);

    ApgSchExp s1 = new ApgSchExpVar("s1");
    r.defs.apgschemas.put("s1", t);
    ApgSchExp s2 = new ApgSchExpVar("s2");
    r.defs.apgschemas.put("s2", t);
    ApgSchExp s3 = new ApgSchExpVar("s3");
    r.defs.apgschemas.put("s3", t);

    ApgInstExp G1 = new ApgInstExpVar("G1");
    r.defs.apgis.put("G1", s1);
    ApgInstExp G2 = new ApgInstExpVar("G2");
    r.defs.apgis.put("G2", s2);
    ApgInstExp G = new ApgInstExpVar("G");
    r.defs.apgis.put("G", s3);

    ApgTransExpVar h1 = new ApgTransExpVar("h");
    ApgTransExpVar h2 = new ApgTransExpVar("h'");

    r.defs.apgms.put("h", new Pair<>(G1, G));
    r.defs.apgms.put("h'", new Pair<>(G2, G));

    return new ApgTransExpCase(h1, h2);
  }

  @Override
  public ApgTransExp visitApgTransExpPair(Unit params, CqlTyping r) {
    ApgTyExp t = new ApgTyExpVar("t");
    r.defs.apgts.put("t", Unit.unit);

    ApgSchExp s = new ApgSchExpVar("s");
    r.defs.apgschemas.put("s", t);
    ApgSchExp s1 = new ApgSchExpVar("s1");
    r.defs.apgschemas.put("s1", t);
    ApgSchExp s2 = new ApgSchExpVar("s2");
    r.defs.apgschemas.put("s2", t);

    ApgInstExp G1 = new ApgInstExpVar("G1");
    r.defs.apgis.put("G1", s1);
    ApgInstExp G2 = new ApgInstExpVar("G2");
    r.defs.apgis.put("G2", s2);
    ApgInstExp G = new ApgInstExpVar("G");
    r.defs.apgis.put("G", s);

    ApgTransExpVar h1 = new ApgTransExpVar("h");
    ApgTransExpVar h2 = new ApgTransExpVar("h'");

    r.defs.apgms.put("h", new Pair<>(G, G1));
    r.defs.apgms.put("h'", new Pair<>(G, G2));

    return new ApgTransExpPair(h1, h2);
  }

  @Override
  public ApgTransExp visitApgTransExpCompose(Unit params, CqlTyping r) {
    ApgTyExp t = new ApgTyExpVar("t");
    r.defs.apgts.put("t", Unit.unit);

    ApgSchExp s3 = new ApgSchExpVar("s3");
    r.defs.apgschemas.put("s3", t);
    ApgSchExp s1 = new ApgSchExpVar("s1");
    r.defs.apgschemas.put("s1", t);
    ApgSchExp s2 = new ApgSchExpVar("s2");
    r.defs.apgschemas.put("s2", t);

    ApgInstExp G1 = new ApgInstExpVar("G1");
    r.defs.apgis.put("G1", s1);
    ApgInstExp G2 = new ApgInstExpVar("G2");
    r.defs.apgis.put("G2", s2);
    ApgInstExp G3 = new ApgInstExpVar("G3");
    r.defs.apgis.put("G3", s3);

    ApgTransExpVar h1 = new ApgTransExpVar("h");
    ApgTransExpVar h2 = new ApgTransExpVar("h'");

    r.defs.apgms.put("h", new Pair<>(G1, G2));
    r.defs.apgms.put("h'", new Pair<>(G2, G3));

    return new ApgTransExpCompose(h1, h2);
  }

  @Override
  public ApgInstExpEqualize visitApgInstExpEqualize(Unit params, CqlTyping r) {
    ApgTyExp t = new ApgTyExpVar("t");
    r.defs.apgts.put("t", Unit.unit);

    ApgSchExp s1 = new ApgSchExpVar("s1");
    r.defs.apgschemas.put("s1", t);
    ApgSchExp s2 = new ApgSchExpVar("s2");
    r.defs.apgschemas.put("s2", t);

    ApgInstExp G1 = new ApgInstExpVar("G1");
    r.defs.apgis.put("G1", s1);
    ApgInstExp G2 = new ApgInstExpVar("G2");
    r.defs.apgis.put("G2", s2);

    ApgTransExpVar h1 = new ApgTransExpVar("h");
    ApgTransExpVar h2 = new ApgTransExpVar("h'");

    r.defs.apgms.put("h", new Pair<>(G1, G2));
    r.defs.apgms.put("h'", new Pair<>(G1, G2));

    return new ApgInstExpEqualize(h1, h2);
  }

  @Override
  public ApgTransExp visitApgTransExpEqualize(Unit params, CqlTyping r) {
    ApgTyExp t = new ApgTyExpVar("t");
    r.defs.apgts.put("t", Unit.unit);

    ApgSchExp s1 = new ApgSchExpVar("s1");
    r.defs.apgschemas.put("s1", t);
    ApgSchExp s2 = new ApgSchExpVar("s2");
    r.defs.apgschemas.put("s2", t);

    ApgInstExp G1 = new ApgInstExpVar("G1");
    r.defs.apgis.put("G1", s1);
    ApgInstExp G2 = new ApgInstExpVar("G2");
    r.defs.apgis.put("G2", s2);

    ApgTransExpVar h1 = new ApgTransExpVar("h");
    ApgTransExpVar h2 = new ApgTransExpVar("h'");

    r.defs.apgms.put("h", new Pair<>(G1, G2));
    r.defs.apgms.put("h'", new Pair<>(G1, G2));

    return new ApgTransExpEqualize(h1, h2);
  }

  @Override
  public ApgTransExp visitApgTransExpEqualizeU(Unit params, CqlTyping r) {
    ApgTyExp t = new ApgTyExpVar("t");
    r.defs.apgts.put("t", Unit.unit);

    ApgSchExp s1 = new ApgSchExpVar("s1");
    r.defs.apgschemas.put("s1", t);
    ApgSchExp s2 = new ApgSchExpVar("s2");
    r.defs.apgschemas.put("s2", t);
    ApgSchExp s = new ApgSchExpVar("s1");
    r.defs.apgschemas.put("s", t);

    ApgInstExp G1 = new ApgInstExpVar("G1");
    r.defs.apgis.put("G1", s1);
    ApgInstExp G2 = new ApgInstExpVar("G2");
    r.defs.apgis.put("G2", s2);
    ApgInstExp G = new ApgInstExpVar("G");
    r.defs.apgis.put("G", s);

    ApgTransExpVar h1 = new ApgTransExpVar("h");
    ApgTransExpVar h2 = new ApgTransExpVar("h'");
    ApgTransExpVar k = new ApgTransExpVar("k");

    r.defs.apgms.put("h", new Pair<>(G1, G2));
    r.defs.apgms.put("h'", new Pair<>(G1, G2));
    r.defs.apgms.put("k", new Pair<>(G, G1));

    return new ApgTransExpEqualizeU(h1, h2, k);
  }

  @Override
  public ApgInstExpCoEqualize visitApgInstExpCoEqualize(Unit params, CqlTyping r) {
    ApgTyExp t = new ApgTyExpVar("t");
    r.defs.apgts.put("t", Unit.unit);

    ApgSchExp s = new ApgSchExpVar("s1");
    r.defs.apgschemas.put("s", t);

    ApgInstExp G1 = new ApgInstExpVar("G1");
    r.defs.apgis.put("G1", s);
    ApgInstExp G2 = new ApgInstExpVar("G2");
    r.defs.apgis.put("G2", s);

    ApgTransExpVar h1 = new ApgTransExpVar("h");
    ApgTransExpVar h2 = new ApgTransExpVar("h'");

    r.defs.apgms.put("h", new Pair<>(G1, G2));
    r.defs.apgms.put("h'", new Pair<>(G1, G2));

    return new ApgInstExpCoEqualize(h1, h2);
  }

  @Override
  public ApgTransExp visitApgTransExpCoEqualize(Unit params, CqlTyping r) {
    ApgTyExp t = new ApgTyExpVar("t");
    r.defs.apgts.put("t", Unit.unit);

    ApgSchExp s = new ApgSchExpVar("s");
    r.defs.apgschemas.put("s", t);

    ApgInstExp G1 = new ApgInstExpVar("G1");
    r.defs.apgis.put("G1", s);
    ApgInstExp G2 = new ApgInstExpVar("G2");
    r.defs.apgis.put("G2", s);

    ApgTransExpVar h1 = new ApgTransExpVar("h");
    ApgTransExpVar h2 = new ApgTransExpVar("h'");

    r.defs.apgms.put("h", new Pair<>(G1, G2));
    r.defs.apgms.put("h'", new Pair<>(G1, G2));

    return new ApgTransExpCoEqualize(h1, h2);
  }

  @Override
  public ApgTransExp visitApgTransExpCoEqualizeU(Unit params, CqlTyping r) {
    ApgTyExp t = new ApgTyExpVar("t");
    r.defs.apgts.put("t", Unit.unit);

    ApgSchExp s = new ApgSchExpVar("s");
    r.defs.apgschemas.put("s", t);

    ApgInstExp G1 = new ApgInstExpVar("G1");
    r.defs.apgis.put("G1", s);
    ApgInstExp G2 = new ApgInstExpVar("G2");
    r.defs.apgis.put("G2", s);
    ApgInstExp G = new ApgInstExpVar("G");
    r.defs.apgis.put("G", s);

    ApgTransExpVar h1 = new ApgTransExpVar("h");
    ApgTransExpVar h2 = new ApgTransExpVar("h'");
    ApgTransExpVar k = new ApgTransExpVar("k");

    r.defs.apgms.put("h", new Pair<>(G1, G2));
    r.defs.apgms.put("h'", new Pair<>(G1, G2));
    r.defs.apgms.put("k", new Pair<>(G2, G));

    return new ApgTransExpCoEqualizeU(h1, h2, k);
  }

  @Override
  public ApgInstExpDelta visitApgInstExpDelta(Unit params, CqlTyping r) {
    ApgTyExp ty = new ApgTyExpVar("ty");
    r.defs.apgts.put("ty", Unit.unit);

    ApgSchExp t = new ApgSchExpVar("T");
    r.defs.apgschemas.put("T", ty);
    ApgSchExp s = new ApgSchExpVar("S");
    r.defs.apgschemas.put("S", ty);

    ApgInstExp G = new ApgInstExpVar("G");
    r.defs.apgis.put("G", t);

    ApgMapExp F = new ApgMapExpVar("F");
    r.defs.apgmappings.put("F", new Pair<>(s, t));

    return new ApgInstExpDelta(F, G);
  }

  @Override
  public ApgTransExpDelta visitApgTransExpDelta(Unit params, CqlTyping r) {
    ApgTyExp ty = new ApgTyExpVar("ty");
    r.defs.apgts.put("ty", Unit.unit);

    ApgSchExp t = new ApgSchExpVar("T");
    r.defs.apgschemas.put("T", ty);
    ApgSchExp s = new ApgSchExpVar("S");
    r.defs.apgschemas.put("S", ty);

    ApgInstExp G1 = new ApgInstExpVar("G1");
    r.defs.apgis.put("G1", t);
    ApgInstExp G2 = new ApgInstExpVar("G2");
    r.defs.apgis.put("G2", t);

    ApgMapExp F = new ApgMapExpVar("F");
    r.defs.apgmappings.put("F", new Pair<>(s, t));

    ApgTransExp h = new ApgTransExpVar("h");
    r.defs.apgms.put("h", new Pair<>(G1, G2));

    return new ApgTransExpDelta(F, h);
  }

  @Override
  public ApgSchExpInitial visitApgSchExpInitial(Unit params, CqlTyping r) {
    ApgTyExp ty = new ApgTyExpVar("ty");
    r.defs.apgts.put("ty", Unit.unit);

    return new ApgSchExpInitial(ty);
  }

  @Override
  public ApgSchExpTerminal visitApgSchExpTerminal(Unit params, CqlTyping r) {
    ApgTyExp ty = new ApgTyExpVar("ty");
    r.defs.apgts.put("ty", Unit.unit);

    return new ApgSchExpTerminal(ty);
  }

  @Override
  public ApgSchExpTimes visitApgSchExpTimes(Unit params, CqlTyping r) {
    ApgTyExp ty = new ApgTyExpVar("ty");
    r.defs.apgts.put("ty", Unit.unit);

    ApgSchExp S = new ApgSchExpVar("S");
    r.defs.apgschemas.put("S", ty);
    ApgSchExp T = new ApgSchExpVar("T");
    r.defs.apgschemas.put("T", ty);

    return new ApgSchExpTimes(S, T);
  }

  @Override
  public ApgSchExpPlus visitApgSchExpPlus(Unit params, CqlTyping r) {
    ApgTyExp ty = new ApgTyExpVar("ty");
    r.defs.apgts.put("ty", Unit.unit);

    ApgSchExp S = new ApgSchExpVar("S");
    r.defs.apgschemas.put("S", ty);
    ApgSchExp T = new ApgSchExpVar("T");
    r.defs.apgschemas.put("T", ty);

    return new ApgSchExpPlus(S, T);
  }

  @Override
  public ApgSchExpVar visitApgSchExpVar(Unit param, CqlTyping r) {
    ApgTyExp ty = new ApgTyExpVar("ty");
    r.defs.apgts.put("ty", Unit.unit);

    ApgSchExpVar x = new ApgSchExpVar("v");
    r.defs.apgschemas.put("v", ty);
    return x;
  }

  @Override
  public ApgSchExpRaw visitApgSchExpRaw(Unit param, CqlTyping r) {
    ApgTyExp ty = new ApgTyExpVar("ty");
    r.defs.apgts.put("ty", Unit.unit);

    return new ApgSchExpRaw(ty, Collections.emptyList(), Collections.emptyList());
  }

  @Override
  public ApgMapExpVar visitApgMapExpVar(Unit param, CqlTyping r) {
    ApgTyExp ty = new ApgTyExpVar("ty");
    r.defs.apgts.put("ty", Unit.unit);

    ApgSchExp S = new ApgSchExpVar("S");
    r.defs.apgschemas.put("S", ty);
    ApgSchExp T = new ApgSchExpVar("T");
    r.defs.apgschemas.put("T", ty);

    ApgMapExpVar x = new ApgMapExpVar("v");
    r.defs.apgmappings.put("v", new Pair<>(S, T));
    return x;
  }

  @Override
  public ApgMapExpRaw visitApgMapExpRaw(Unit param, CqlTyping r) {
    ApgTyExp ty = new ApgTyExpVar("ty");
    r.defs.apgts.put("ty", Unit.unit);

    ApgSchExp S = new ApgSchExpVar("S");
    r.defs.apgschemas.put("S", ty);
    ApgSchExp T = new ApgSchExpVar("T");
    r.defs.apgschemas.put("T", ty);

    return new ApgMapExpRaw(S, T, Collections.emptyList(), Collections.emptyList());
  }

  @Override
  public SchExpCsv visitSchExpCsv(Unit params, CqlTyping r) {
    return new SchExpCsv("filename", Collections.emptyList(), new TyExpSql());
  }

  @Override
  public InstExpRdfAll visitInstExpRdfAll(Unit param, CqlTyping exp) {
    return new InstExpRdfAll("rdf_uri", Collections.emptyList(), new TyExpRdf());
  }

  @Override
  public InstExpJsonAll visitInstExpJsonAll(Unit param, CqlTyping exp) {
    return new InstExpJsonAll("json_uri", Collections.emptyList(), new TyExpRdf());
  }

  @Override
  public InstExpXmlAll visitInstExpXmlAll(Unit param, CqlTyping exp) {
    return new InstExpXmlAll("xml_uri", Collections.emptyList(), new TyExpRdf());
  }

  @Override
  public <X, Y> PragmaExpJsonInstExport<X, Y> visitPragmaExpJsonInstExport(
      Unit params, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    InstExp<String, String, X, Y> i = (InstExp<String, String, X, Y>) (Object) new InstExpVar("i");
    exp.defs.schs.put("s", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s);
    return new PragmaExpJsonInstExport(i, "json_file", new LinkedList<>(), new LinkedList<>());
  }

  @Override
  public <X, Y> PragmaExpRdfInstExport<X, Y> visitPragmaExpRdfInstExport(
      Unit params, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    InstExp<String, String, X, Y> i = (InstExp<String, String, X, Y>) (Object) new InstExpVar("i");
    exp.defs.schs.put("s", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s);
    return new PragmaExpRdfInstExport(i, "rdf_file", new LinkedList<>(), new LinkedList<>());
  }

  @Override
  public InstExpXmlAll visitInstExpMarkdown(Unit param, CqlTyping exp) {
    return new InstExpXmlAll("md_uri", Collections.emptyList(), new TyExpRdf());
  }

  @Override
  public InstExpSpanify visitInstExpSpanify(Unit param, CqlTyping exp) {
    SchExp s = InstExpRdfAll.makeSch(new TyExpRdf());
    InstExp i = new InstExpVar("i");
    exp.defs.schs.put("s", new TyExpRdf());
    exp.defs.insts.put("i", s);
    return new InstExpSpanify(i, Collections.emptyList());
  }

  @Override
  public <X, Y> PragmaExpRdfDirectExport<X, Y> visitPragmaExpRdfDirectExport(
      Unit params, CqlTyping exp) {
    TyExp t = new TyExpVar("t");
    SchExp s = InstExpRdfAll.makeSch(t);
    InstExp<String, String, X, Y> i = (InstExp<String, String, X, Y>) (Object) new InstExpVar("i");
    exp.defs.schs.put("s", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s);
    return new PragmaExpRdfDirectExport(i, "rdf_file", new LinkedList<>(), new LinkedList<>());
  }

  @Override
  public SchExpSpan visitSchExpSpan(Unit params, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpRdf();
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.schs.put("s", t);
    return new SchExpSpan(s);
  }

  @Override
  public SchExpRdf visitSchExpRdf(Unit params, CqlTyping exp) {
    return new SchExpRdf(new TyExpRdf());
  }

  @Override
  public SchExpMsCatalog visitSchExpMsCatalog(Unit params, CqlTyping r) {
    return new SchExpMsCatalog(new TyExpSql(), "Other");
  }

  @Override
  public SchExpMsQuery visitSchExpMsQuery(Unit params, CqlTyping r) {
    return new SchExpMsQuery(new TyExpSql(), "Other");
  }

  @Override
  public InstExpJdbcDirect visitInstExpJdbcDirect(Unit param, CqlTyping exp) {
    return new InstExpJdbcDirect(
        new SchExpEmpty(new TyExpEmpty()),
        Collections.emptyList(),
        "jdbcString",
        "ROW_NUMBER() OVER()");
  }

  @Override
  public QueryExpSpanify visitQueryExpSpanify(Unit params, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpRdf();
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.schs.put("s", t);
    return new QueryExpSpanify(s);
  }

  @Override
  public QueryExpMapToSpanQuery visitQueryExpMapToSpanQuery(Unit params, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpRdf();
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.schs.put("s", t);
    SchExp s2 = new SchExpVar("s2");
    exp.defs.schs.put("s2", t);
    return new QueryExpMapToSpanQuery(
        new MapExpRaw(
            s, s2, Collections.emptyList(), Collections.emptyList(), Collections.emptyList()));
  }

  @Override
  public SchExpPrefix visitSchExpPrefix(Unit params, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpRdf();
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.schs.put("s", t);
    return new SchExpPrefix(s, "prefix");
  }

  @Override
  public MapExpToPrefix visitMapExpToPrefix(Unit params, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpRdf();
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.schs.put("s", t);
    return new MapExpToPrefix(s, "prefix");
  }

  @Override
  public MapExpFromPrefix visitMapExpFromPrefix(Unit params, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpRdf();
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.schs.put("s", t);
    return new MapExpFromPrefix(s, "prefix");
  }

  @Override
  public EdsExpSqlNull visitEdsExpSqlNull(Unit params, CqlTyping exp) {
    TyExp ty = new TyExpVar("ty");
    exp.defs.tys.put("ty", Unit.unit);
    return new EdsExpSqlNull(ty);
  }

  @Override
  public EdsExpInclude visitEdsExpInclude(Unit params, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpRdf();
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.schs.put("s", t);
    return new EdsExpInclude(s, "old", "new", Collections.emptyList());
  }

  // Documentation-only prototype: EdsExpAll has no interface visit method;
  // CqlHelp reaches it reflectively by name to render its syntax page.
  public <Gen, Sk, X, Y> EdsExpAll<Gen, Sk, X, Y> visitEdsExpAll(Unit params, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    InstExp i = new InstExpVar("i");
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.schs.put("s", t);
    exp.defs.insts.put("i", s);
    return new EdsExpAll(i, s);
  }

  @Override
  public SchExpMsError visitSchExpMsError(Unit params, CqlTyping exp) {
    return new SchExpMsError("Other", "jdbc_string", new TyExpSql());
  }

  @Override
  public InstExpMsError visitInstExpMsError(Unit param, CqlTyping exp) {
    return new InstExpMsError("Other", "jdbc_string", new TyExpSql());
  }

  @Override
  public SchExpMsErrorShallow visitSchExpMsErrorShallow(Unit param, CqlTyping exp) {
    return new SchExpMsErrorShallow("Other", new TyExpSql());
  }

  @Override
  public SchExpFromMsCatalog visitSchExpFromMsCatalog(Unit params, CqlTyping exp) {
    SchExp s = new SchExpMsQuery(new TyExpSql(), "Other");
    InstExp i = new InstExpVar("i");
    exp.defs.insts.put("i", s);
    return new SchExpFromMsCatalog(i, Collections.emptyList());
  }

  @Override
  public QueryExpFront visitQueryExpFront(Unit params, CqlTyping exp) {
    SchExpVar e = new SchExpVar("s");
    TyExpVar x = new TyExpVar("t");
    EdsExpVar eds = new EdsExpVar("eds");
    exp.defs.eds.put("eds", e);
    exp.defs.schs.put("s", x);
    return new QueryExpFront(eds, "0", true, Collections.emptyList());
  }

  @Override
  public SchExpFront visitSchExpFront(Unit params, CqlTyping exp) {
    SchExpVar e = new SchExpVar("s");
    TyExpVar x = new TyExpVar("t");
    EdsExpVar eds = new EdsExpVar("eds");
    exp.defs.eds.put("eds", e);
    exp.defs.schs.put("s", x);
    return new SchExpFront(eds, "0");
  }

  @Override
  public InstExpTinkerpop visitInstExpTinkerpop(Unit param, CqlTyping exp) {
    TyExp t = new TyExpSql();
    exp.defs.schs.put("s", t);
    return new InstExpTinkerpop(new LinkedList());
  }

  @Override
  public SchExpTinkerpop visitSchExpTinkerpop(Unit params, CqlTyping exp) {
    return new SchExpTinkerpop();
  }

  @Override
  public EdsExpTinkerpop visitEdsExpTinkerpop(Unit params, CqlTyping exp) {
    return new EdsExpTinkerpop();
  }

  @Override
  public PragmaExpBitsy visitPragmaExpBitsy(Unit params, CqlTyping exp) {
    return new PragmaExpBitsy(Collections.emptyList());
  }

  @Override
  public PragmaExpTinkerpopInstExport visitPragmaExpTinkerpopInstExport(
      Unit params, CqlTyping exp) {
    SchExpVar e = new SchExpVar("s");
    TyExpVar x = new TyExpVar("t");
    InstExpVar i = new InstExpVar("i");
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.schs.put("s", x);
    exp.defs.insts.put("i", e);
    return new PragmaExpTinkerpopInstExport(i, Collections.emptyList());
  }

  @Override
  public PragmaExpTinkerpop visitPragmaExpTinkerpop(Unit params, CqlTyping exp) {
    return new PragmaExpTinkerpop(Collections.emptyList(), Collections.emptyList());
  }

  @Override
  public EdsExpFromMsCatalog visitEdsExpFromMsCatalog(Unit params, CqlTyping exp) {
    SchExp s = new SchExpMsQuery(new TyExpSql(), "Other");
    InstExp i = new InstExpVar("i");
    exp.defs.insts.put("i", s);
    return new EdsExpFromMsCatalog(i, s, Collections.emptyList());
  }

  @Override
  public ColimSchExpSimplify visitColimSchExpSimplify(Unit params, CqlTyping exp) {
    ColimSchExp x = new ColimSchExpVar("sc");
    exp.defs.scs.put("sc", new THashSet());

    return new ColimSchExpSimplify(x, Collections.emptyList());
  }

  @Override
  public EdsExpSigma visitEdsExpSigma(Unit params, CqlTyping exp) {
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    TyExp t = new TyExpVar("t");
    EdsExp c = new EdsExpVar("c");
    MapExp m = new MapExpVar("m");

    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    exp.defs.maps.put("m", new Pair(s1, s2));
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.eds.put("c", s1);
    exp.prog.exps.put("s1", new SchExpEmpty(t));
    exp.prog.exps.put("s2", new SchExpEmpty(t));
    exp.prog.exps.put("t", new TyExpEmpty());
    exp.prog.exps.put(
        "c", new EdsExpRaw(s1, Collections.emptyList(), Collections.emptyList(), Unit.unit));
    exp.prog.exps.put("m", m);

    return new EdsExpSigma(m, c);
  }

  @Override
  public EdsExpSql visitEdsExpSql(Unit params, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpSql();
    exp.defs.schs.put("s", t);
    exp.defs.tys.put("t", Unit.unit);
    return new EdsExpSql(s);
  }

  @Override
  public ColimSchExpPseudo visitColimSchExpPseudo(Unit params, CqlTyping exp) {
    TyExp t = new TyExpVar("t");
    exp.defs.tys.put("t", Unit.unit);
    return new ColimSchExpPseudo(
        t,
        Collections.emptyList(),
        Collections.emptyList(),
        Collections.emptyList(),
        Collections.emptyList());
  }

  @Override
  public MapExpPseudo visitMapExpPseudo(Unit params, CqlTyping exp) {
    exp.defs.scs.put("c", Collections.emptySet());
    return new MapExpPseudo(new ColimSchExpVar("c"));
  }

  @Override
  public QueryExpForeignKeys visitQueryExpForeignKeys(Unit params, CqlTyping exp) {
    exp.defs.tys.put("t", Unit.unit);
    TyExpVar t = new TyExpVar("t");
    exp.prog.exps.put("t", new TyExpEmpty());
    exp.defs.schs.put("s", t);
    exp.prog.exps.put("s", new SchExpEmpty(t));
    return new QueryExpForeignKeys(
        new SchExpVar("s"),
        Collections.singletonList(
            new QueryExpForeignKeys.Key(
                "f", "A", "B", Collections.singletonList(new Pair<>("a", "b")))),
        Collections.emptyList());
  }

  @Override
  public QueryExpRext visitQueryExpRext(Unit params, CqlTyping exp) {
    exp.defs.tys.put("t", Unit.unit);
    TyExpVar t = new TyExpVar("t");
    exp.prog.exps.put("t", new TyExpEmpty());

    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    exp.defs.schs.put("s3", t);

    SchExpVar s1 = new SchExpVar("s1");
    SchExpVar s2 = new SchExpVar("s2");
    SchExpVar s3 = new SchExpVar("s3");

    exp.prog.exps.put("s1", new SchExpEmpty(t));
    exp.prog.exps.put("s2", new SchExpEmpty(t));
    exp.prog.exps.put("s3", new SchExpEmpty(t));

    QueryExpVar m12 = new QueryExpVar("q12");
    QueryExpVar m13 = new QueryExpVar("q13");

    exp.defs.qs.put("q12", new Pair(s1, s2));
    exp.defs.qs.put("q13", new Pair(s1, s3));

    return new QueryExpRext(m12, m13, Collections.emptyList());
  }

  @Override
  public SchExpUnit visitSchExpUnit(Unit params, CqlTyping r) {
    TyExp t = new TyExpVar("t");
    r.defs.tys.put("t", Unit.unit);
    return new SchExpUnit(t);
  }

  @Override
  public QueryExpFromInst visitQueryExpFromInst(Unit params, CqlTyping exp) {
    SchExp s1 = new SchExpVar("s1");
    TyExp t = new TyExpVar("t");
    InstExp i = new InstExpVar("i");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s1);
    return new QueryExpFromInst(i);
  }

  @Override
  public EdsExpLearn visitEdsExpLearn(Unit params, CqlTyping exp) {
    SchExp s1 = new SchExpVar("s1");
    TyExp t = new TyExpVar("t");
    InstExp i = new InstExpVar("i1");
    InstExp j = new InstExpVar("i2");
    exp.defs.schs.put("s1", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i1", s1);
    exp.defs.insts.put("i2", s1);

    return new EdsExpLearn(i, j);
  }

  @Override
  public QueryExpChase visitQueryExpChase(Unit params, CqlTyping exp) {
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    TyExp t = new TyExpVar("t");
    QueryExp q = new QueryExpVar("q");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);

    exp.defs.tys.put("t", Unit.unit);
    exp.defs.qs.put("q", new Pair<>(s1, s2));
    exp.defs.eds.put("c", s1);
    exp.prog.exps.put("s1", new SchExpEmpty(t));
    exp.prog.exps.put("s2", new SchExpEmpty(t));
    exp.prog.exps.put("t", new TyExpEmpty());
    EdsExpVar c = new EdsExpVar("c");
    return new QueryExpChase(q, c);
  }

  @Override
  public QueryExpReformulate visitQueryExpReformulate(Unit params, CqlTyping exp) {
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    TyExp t = new TyExpVar("t");
    QueryExp q = new QueryExpVar("q");
    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);

    exp.defs.tys.put("t", Unit.unit);
    exp.defs.qs.put("q", new Pair<>(s1, s2));
    exp.defs.eds.put("c", s1);
    exp.prog.exps.put("s1", new SchExpEmpty(t));
    exp.prog.exps.put("s2", new SchExpEmpty(t));
    exp.prog.exps.put("t", new TyExpEmpty());
    EdsExpVar c = new EdsExpVar("c");
    return new QueryExpReformulate(q, c, s2, "0");
  }

  @Override
  public <Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2>
      TransExpSubseteq<Gen1, Sk1, Gen2, Sk2, X1, Y1, X2, Y2> visitTransExpSubseteq(
          Unit params, CqlTyping exp) {
    SchExp s1 = new SchExpVar("s1");
    SchExp s2 = new SchExpVar("s2");
    TyExp t = new TyExpVar("t");
    QueryExp q1 = new QueryExpVar("q1");
    QueryExp q2 = new QueryExpVar("q2");

    exp.defs.schs.put("s1", t);
    exp.defs.schs.put("s2", t);

    exp.defs.tys.put("t", Unit.unit);
    exp.defs.qs.put("q1", new Pair<>(s1, s2));
    exp.defs.qs.put("q2", new Pair<>(s1, s2));

    exp.prog.exps.put("s1", new SchExpEmpty(t));
    exp.prog.exps.put("s2", new SchExpEmpty(t));
    exp.prog.exps.put("t", new TyExpEmpty());

    return new TransExpSubseteq(q1, q2);
  }

  @Override
  public <Gen, Sk, X, Y> InstExpCore<Gen, Sk, X, Y> visitInstExpCore(Unit param, CqlTyping exp) {
    SchExp s = new SchExpVar("s");
    TyExp t = new TyExpVar("t");
    InstExp i = new InstExpVar("i");
    exp.defs.schs.put("s", t);
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.insts.put("i", s);
    return new InstExpCore(i);
  }

  @Override
  public EdsExpInfer visitEdsExpInfer(Unit params, CqlTyping exp) {
    TyExp t = new TyExpVar("t");
    SchExp s = new SchExpVar("s");
    EdsExp c1 = new EdsExpVar("c1");
    EdsExp c2 = new EdsExpVar("c2");
    exp.defs.tys.put("t", Unit.unit);
    exp.defs.schs.put("s", t);
    exp.defs.eds.put("c1", s);
    exp.defs.eds.put("c2", s);
    return new EdsExpInfer(c1, c2, s, Collections.emptyList());
  }
}
