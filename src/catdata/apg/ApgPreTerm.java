package catdata.apg;

import catdata.Pair;
import catdata.Util;
import java.util.List;
import java.util.Objects;

public class ApgPreTerm {

  @Override
  public String toString() {
    if (str != null & ty == null) {
      return str;
    }
    if (str != null) {
      return str + "@" + ty;
    }
    if (fields != null) {
      return "(" + Util.sep(fields.iterator(), " , ", x -> x.first + ": " + x.second) + ")";
    }
    if (inj != null) {
      return "<" + inj + ": " + arg + ">"; // + Util.sep(m, ": ", " ");
    }
    if (proj != null) {
      return "." + proj + "(" + arg + ")";
    }
    if (deref != null) {
      return "!" + deref + "(" + arg + ")";
    }
    if (cases != null) {
      var s = "case " + arg + " where ";
      for (var w : cases) {
        s += "\n" + w.first + " -> lambda " + w.second.first + ". " + w.second.second;
      }
      return s;
    }
    if (head != null) {
      return head + "(" + Util.sep(args, ", ") + ")";
    }
    return Util.anomaly();
  }

  private ApgPreTerm(
      String str,
      List<Pair<String, ApgPreTerm>> fields,
      ApgPreTerm inj,
      String field,
      ApgTy<Object> ty,
      String proj,
      String deref,
      List<Pair<String, Pair<String, ApgPreTerm>>> cases,
      String head,
      List<ApgPreTerm> args) {
    this.str = str;
    this.fields = fields;
    this.arg = inj;
    this.inj = field;
    this.ty = ty;
    this.proj = proj;
    this.deref = deref;
    this.cases = cases;
    this.head = head;
    this.args = args;
  }

  public static ApgPreTerm ApgPreTermStr(String str) {
    return new ApgPreTerm(str, null, null, null, null, null, null, null, null, null);
  }

  public static ApgPreTerm ApgPreTermTuple(List<Pair<String, ApgPreTerm>> fields) {
    return new ApgPreTerm(null, fields, null, null, null, null, null, null, null, null);
  }

  public static ApgPreTerm ApgPreTermInj(String field, ApgPreTerm inj) {
    return new ApgPreTerm(null, null, inj, field, null, null, null, null, null, null);
  }

  public static ApgPreTerm ApgPreTermBase(String str, ApgTy<Object> ty) {
    return new ApgPreTerm(str, null, null, null, ty, null, null, null, null, null);
  }

  public static ApgPreTerm ApgPreTermInjAnnot(String field, ApgPreTerm inj, ApgTy ty) {
    return new ApgPreTerm(null, null, inj, field, ty, null, null, null, null, null);
  }

  public static ApgPreTerm ApgPreTermProj(String proj, ApgPreTerm e) {
    return new ApgPreTerm(null, null, e, null, null, proj, null, null, null, null);
  }

  public static ApgPreTerm ApgPreTermDeref(String deref, ApgPreTerm e) {
    return new ApgPreTerm(null, null, e, null, null, null, deref, null, null, null);
  }

  public static ApgPreTerm ApgPreTermCase(
      ApgPreTerm x, List<Pair<String, Pair<String, ApgPreTerm>>> cases, ApgTy ty) {
    return new ApgPreTerm(null, null, x, null, ty, null, null, cases, null, null);
  }

  public static ApgPreTerm ApgPreTermApp(String head, List<ApgPreTerm> l) {
    return new ApgPreTerm(null, null, null, null, null, null, null, null, head, l);
  }

  public final ApgTy<Object> ty;
  public final String str;
  public final List<Pair<String, ApgPreTerm>> fields;

  public final List<ApgPreTerm> args;
  public final String head;

  public final ApgPreTerm arg;
  public final String inj;
  public final String proj;
  public final String deref;

  public final List<Pair<String, Pair<String, ApgPreTerm>>> cases;

  @Override
  public int hashCode() {
    return Objects.hash(inj, fields, arg, str, ty, proj, deref, cases, args, head);
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if ((obj == null) || (getClass() != obj.getClass())) return false;
    var other = (ApgPreTerm) obj;
    if (!Objects.equals(inj, other.inj)) {
      return false;
    }
    if (!Objects.equals(cases, other.cases)) {
      return false;
    }
    if (!Objects.equals(proj, other.proj)) {
      return false;
    }
    if (!Objects.equals(deref, other.deref)) {
      return false;
    }
    if (!Objects.equals(fields, other.fields)) {
      return false;
    }
    if (!Objects.equals(ty, other.ty)) {
      return false;
    }
    if (!Objects.equals(arg, other.arg)) {
      return false;
    }
    if (!Objects.equals(str, other.str)) {
      return false;
    }
    if (!Objects.equals(args, other.args)) {
      return false;
    }
    if (!Objects.equals(head, other.head)) {
      return false;
    }
    return true;
  }
}
