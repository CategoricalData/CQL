package catdata.cql.exp;

import catdata.Util;
import catdata.cql.Kind;
import gnu.trove.set.hash.THashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public class KindCtx<V, G, T, S, I, H, F, Q, P, C, SC, ED, AT, AI, AM, ASch, AMap> {

  public final Map<V, G> gs = Util.mk();
  public final Map<V, T> tys = Util.mk();
  public final Map<V, S> schs = Util.mk();
  public final Map<V, I> insts = Util.mk();
  public final Map<V, H> trans = Util.mk();
  public final Map<V, F> maps = Util.mk();
  public final Map<V, Q> qs = Util.mk();
  public final Map<V, P> ps = Util.mk();
  public final Map<V, C> cs = Util.mk();
  public final Map<V, SC> scs = Util.mk();
  public final Map<V, ED> eds = Util.mk();
  public final Map<V, Object> tms = Util.mk();
  public final Map<V, AT> apgts = Util.mk();
  public final Map<V, AI> apgis = Util.mk();
  public final Map<V, AM> apgms = Util.mk();
  public final Map<V, ASch> apgschemas = Util.mk();
  public final Map<V, AMap> apgmappings = Util.mk();

  public Map<V, ?> get(Kind kind) {
    return switch (kind) {
	case INSTANCE -> insts;
	case MAPPING -> maps;
	case SCHEMA -> schs;
	case TRANSFORM -> trans;
	case TYPESIDE -> tys;
	case QUERY -> qs;
	case PRAGMA -> ps;
	case GRAPH -> gs;
	case COMMENT -> cs;
	case SCHEMA_COLIMIT -> scs;
	case CONSTRAINTS -> eds;
	case THEORY_MORPHISM -> tms;
	case APG_instance -> apgis;
	case APG_morphism -> apgms;
	case APG_typeside -> apgts;
	case APG_mapping -> apgmappings;
	case APG_schema -> apgschemas;
	default -> throw new RuntimeException();
	};
  }

  public Object get(V k, Kind kind) {
    return get(kind).get(k);
  }

  @SuppressWarnings("unchecked")
  public void put(V k, Kind kind, Object o) {
    switch (kind) {
	case INSTANCE -> insts.put(k, (I) o);
	case MAPPING -> maps.put(k, (F) o);
	case SCHEMA -> schs.put(k, (S) o);
	case TRANSFORM -> trans.put(k, (H) o);
	case TYPESIDE -> tys.put(k, (T) o);
	case QUERY -> qs.put(k, (Q) o);
	case PRAGMA -> ps.put(k, (P) o);
	case GRAPH -> gs.put(k, (G) o);
	case COMMENT -> cs.put(k, (C) o);
	case SCHEMA_COLIMIT -> scs.put(k, (SC) o);
	case CONSTRAINTS -> eds.put(k, (ED) o);
	case THEORY_MORPHISM -> tms.put(k, o);
	case APG_instance -> apgis.put(k, (AI) o);
	case APG_morphism -> apgms.put(k, (AM) o);
	case APG_typeside -> apgts.put(k, (AT) o);
	case APG_schema -> apgschemas.put(k, (ASch) o);
	case APG_mapping -> apgmappings.put(k, (AMap) o);
	default -> throw new RuntimeException();
	}
  }

  public Set<V> keySet() {
    Set<V> ret = new THashSet<>();
    ret.addAll(insts.keySet());
    ret.addAll(maps.keySet());
    ret.addAll(ps.keySet());
    ret.addAll(qs.keySet());
    ret.addAll(schs.keySet());
    ret.addAll(trans.keySet());
    ret.addAll(tys.keySet());
    ret.addAll(qs.keySet());
    ret.addAll(gs.keySet());
    ret.addAll(cs.keySet());
    ret.addAll(scs.keySet());
    ret.addAll(eds.keySet());
    ret.addAll(apgts.keySet());
    ret.addAll(apgis.keySet());
    ret.addAll(apgms.keySet());
    ret.addAll(apgschemas.keySet());
    ret.addAll(apgmappings.keySet());
    return ret;
  }

  public int size(Kind k) {
    switch (k) {
	case COMMENT -> {
		return cs.size();
	}
	case CONSTRAINTS -> {
		return eds.size();
	}
	case GRAPH -> {
		return gs.size();
	}
	case INSTANCE -> {
		return insts.size();
	}
	case MAPPING -> {
		return maps.size();
	}
	case PRAGMA -> {
		return ps.size();
	}
	case QUERY -> {
		return qs.size();
	}
	case SCHEMA -> {
		return schs.size();
	}
	case SCHEMA_COLIMIT -> {
		return scs.size();
	}
	case TRANSFORM -> {
		return trans.size();
	}
	case TYPESIDE -> {
		return tys.size();
	}
	case THEORY_MORPHISM -> {
		return tms.size();
	}
	case APG_instance -> {
		return apgis.size();
	}
	case APG_morphism -> {
		return apgms.size();
	}
	case APG_typeside -> {
		return apgts.size();
	}
	case APG_schema -> {
		return apgschemas.size();
	}
	case APG_mapping -> {
		return apgmappings.size();
	}
	default -> {
	}
	}
    return Util.anomaly();
  }

  @Override
  public int hashCode() {
    return Objects.hash(cs, eds, gs, insts, maps, ps, qs, schs, scs, trans,
			tys, apgms, apgts, apgis);
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if ((obj == null) || (getClass() != obj.getClass())) return false;
    var other = (KindCtx) obj;
    if (!Objects.equals(cs, other.cs)) {
      return false;
    }
    if (!Objects.equals(eds, other.eds)) {
      return false;
    }
    if (!Objects.equals(gs, other.gs)) {
      return false;
    }
    if (!Objects.equals(insts, other.insts)) {
      return false;
    }
    if (!Objects.equals(maps, other.maps)) {
      return false;
    }
    if (!Objects.equals(ps, other.ps)) {
      return false;
    }
    if (!Objects.equals(qs, other.qs)) {
      return false;
    }
    if (!Objects.equals(schs, other.schs)) {
      return false;
    }
    if (!Objects.equals(scs, other.scs)) {
      return false;
    }
    if (!Objects.equals(trans, other.trans)) {
      return false;
    }
    if (!Objects.equals(tys, other.tys)) {
      return false;
    }
    if (!Objects.equals(apgts, other.apgts)) {
      return false;
    }
    if (!Objects.equals(apgis, other.apgis)) {
      return false;
    }
    if (!Objects.equals(apgms, other.apgms)) {
      return false;
    }
    return true;
  }

  @Override
  public String toString() {
    return "KindCtx [gs="
        + gs
        + ", tys="
        + tys
        + ", schs="
        + schs
        + ", insts="
        + insts
        + ", trans="
        + trans
        + ", maps="
        + maps
        + ", qs="
        + qs
        + ", ps="
        + ps
        + ", cs="
        + cs
        + ", scs="
        + scs
        + ", eds="
        + eds
        + ", tms="
        + tms
        + ", apgts="
        + apgts
        + ", apgis="
        + apgis
        + ", apgms="
        + apgms
        + ", apgschemas="
        + apgschemas
        + ", apgmappings="
        + apgmappings
        + "]";
  }
}
